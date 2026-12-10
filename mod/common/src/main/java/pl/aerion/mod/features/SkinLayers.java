package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Vector3f;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Textures;

/**
 * 3D skin layers: the outer layer of a player's skin (hat, jacket, sleeves, trousers) as small
 * blocks standing out of the body, one per pixel, instead of a flat second skin. Only near the
 * camera; farther away, or until a skin's blocks are built, the game's flat layer stays.
 */
public final class SkinLayers {
	private SkinLayers() {}

	/** Which outer parts a player's render state draws as blocks this frame. */
	public interface State {
		int aerion$layers3d();

		void aerion$layers3d(int mask);
	}

	public static final int HAT = 1, JACKET = 2, LEFT_SLEEVE = 4, RIGHT_SLEEVE = 8, LEFT_PANTS = 16, RIGHT_PANTS = 32;

	/** One skin's blocks, each in its body part's own space (as the game's outer layer is). */
	public record Mesh(ModelPart hat, ModelPart jacket, ModelPart leftSleeve, ModelPart rightSleeve, ModelPart leftPants, ModelPart rightPants) {}

	/** A skin's blocks being built or built; null result = the skin couldn't be read yet. */
	private record Entry(CompletableFuture<Mesh> mesh, long startedAt) {}

	private static final Map<String, Entry> MESHES = new ConcurrentHashMap<>();
	/** How much finer than the skin a block's own texture patch is measured (see {@link #part}). */
	private static final int FINE = 1000;
	/** Which face closes a corner between two: y (top, bottom) before x before z. */
	private static final int[] PRIORITY = {1, 2, 0};
	private static final int MAX_SKINS = 256;
	/** The thickness (% of a pixel) the kept blocks were built with. */
	private static volatile int builtThickness = -1;
	private static final long RETRY_MS = 3000;
	private static final ExecutorService BUILDER = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Aerion skin layers");
		t.setDaemon(true);
		return t;
	});

	/** After the game filled a player's render state: hides the flat parts drawn as blocks. */
	public static void extract(AvatarRenderState s) {
		State state = (State) s;
		state.aerion$layers3d(0);
		JsonObject f = AerionClient.featureOn("skinLayers");
		if (f == null || s.isInvisible || s.skin == null) return;
		int distance = HudConfig.number(f, "distance", 24, 4, 64);
		// The distance is for other players: the player's own body (F5 puts the camera 4 blocks
		// away) always gets its blocks.
		var me = Minecraft.getInstance().player;
		if ((me == null || s.id != me.getId()) && s.distanceToCameraSq > (double) distance * distance) return;
		Mesh m = mesh(s.skin);
		if (m == null) return;
		int mask = 0;
		if (HudConfig.flag(f, "head", true) && s.showHat && m.hat() != null) {
			mask |= HAT;
			s.showHat = false;
		}
		if (HudConfig.flag(f, "body", true) && s.showJacket && m.jacket() != null) {
			mask |= JACKET;
			s.showJacket = false;
		}
		if (HudConfig.flag(f, "arms", true)) {
			if (s.showLeftSleeve && m.leftSleeve() != null) {
				mask |= LEFT_SLEEVE;
				s.showLeftSleeve = false;
			}
			if (s.showRightSleeve && m.rightSleeve() != null) {
				mask |= RIGHT_SLEEVE;
				s.showRightSleeve = false;
			}
		}
		if (HudConfig.flag(f, "legs", true)) {
			if (s.showLeftPants && m.leftPants() != null) {
				mask |= LEFT_PANTS;
				s.showLeftPants = false;
			}
			if (s.showRightPants && m.rightPants() != null) {
				mask |= RIGHT_PANTS;
				s.showRightPants = false;
			}
		}
		state.aerion$layers3d(mask);
	}

	/** A skin's blocks when they are ready; starts building them the first time. */
	public static Mesh mesh(PlayerSkin skin) {
		Identifier texture = skin.body().texturePath();
		boolean slim = skin.model() == PlayerModelType.SLIM;
		JsonObject f = AerionClient.featureOn("skinLayers");
		// Thickness in % of a pixel; a new value rebuilds every skin.
		int thickness = f == null ? 50 : HudConfig.number(f, "thickness", 50, 10, 100);
		if (thickness != builtThickness) {
			MESHES.clear();
			builtThickness = thickness;
		}
		float depth = thickness / 100f;
		String key = texture + (slim ? "#slim" : "#wide");
		Entry e = MESHES.get(key);
		long now = System.currentTimeMillis();
		if (e == null) {
			if (MESHES.size() >= MAX_SKINS) MESHES.clear();
			int[] alpha = alpha(texture);
			CompletableFuture<Mesh> built = alpha == null ? CompletableFuture.completedFuture(null) : CompletableFuture.supplyAsync(() -> build(alpha, slim, depth), BUILDER);
			MESHES.put(key, new Entry(built, now));
			return null;
		}
		if (!e.mesh().isDone()) return null;
		Mesh m = e.mesh().isCompletedExceptionally() ? null : e.mesh().getNow(null);
		// A skin still downloading can't be read yet: try again a little later.
		if (m == null && now - e.startedAt() > RETRY_MS) MESHES.remove(key);
		return m;
	}

	/** The skin's alpha per pixel (64×64, row by row), or null while it can't be read. */
	private static int[] alpha(Identifier texture) {
		try {
			Minecraft mc = Minecraft.getInstance();
			int[] held = Textures.heldSkin(texture);
			if (held != null) return alpha(held, held.length / 64);
			var resource = mc.getResourceManager().getResource(texture);
			if (resource.isEmpty()) return null;
			try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
				return alpha(image);
			}
		} catch (Exception e) {
			return null;
		}
	}

	private static int[] alpha(NativeImage image) {
		if (image.getWidth() != 64) return null;
		int h = image.getHeight();
		int[] argb = new int[64 * h];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < 64; x++) argb[y * 64 + x] = image.getPixel(x, y);
		}
		return alpha(argb, h);
	}

	/** Alpha from ARGB pixels, 64 wide and `h` (64, or 32 for an old skin) high. */
	private static int[] alpha(int[] argb, int h) {
		if (h != 64 && h != 32) return null;
		int[] a = new int[64 * 64];
		for (int i = 0; i < 64 * h; i++) a[i] = argb[i] >>> 24;
		return a;
	}

	/**
	 * First person, for one arm: -1 leave the game's choice, 0 no sleeve, 1 the flat sleeve, 2 the
	 * sleeve as blocks. Decided from the player's own skin settings, because on 26.4 the game takes
	 * the flag from the render state, where 3D skins have already hidden the flat sleeve.
	 */
	public static int firstPersonSleeve(PlayerModel model, ModelPart arm) {
		var player = Minecraft.getInstance().player;
		if (player == null || (arm != model.leftArm && arm != model.rightArm)) return -1;
		if (!player.isModelPartShown(arm == model.leftArm ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE)) return 0;
		JsonObject f = AerionClient.featureOn("skinLayers");
		if (f == null || !HudConfig.flag(f, "arms", true) || !HudConfig.flag(f, "firstPerson", true)) return 1;
		return mesh(player.getSkin()) != null ? 2 : 1;
	}

	/** First person, after the game drew the arm: the sleeve's blocks in the arm's place. */
	public static void drawFirstPersonSleeve(PlayerModel model, ModelPart arm, PoseStack pose, SubmitNodeCollector out, int light, Identifier texture) {
		var player = Minecraft.getInstance().player;
		if (player == null) return;
		Mesh m = mesh(player.getSkin());
		if (m == null) return;
		ModelPart blocks = arm == model.leftArm ? m.leftSleeve() : arm == model.rightArm ? m.rightSleeve() : null;
		if (blocks == null) return;
		pose.pushPose();
		arm.translateAndRotate(pose);
		out.submitModelPart(blocks, pose, RenderTypes.entityTranslucent(texture), light, OverlayTexture.NO_OVERLAY, null);
		pose.popPose();
	}

	// --- building the blocks --------------------------------------------------------------------

	/** The game's outer layer boxes: texture corner and box in the body part's space. */
	private static Mesh build(int[] alpha, boolean slim, float depth) {
		int arm = slim ? 3 : 4;
		return new Mesh(
				part(alpha, 32, 0, -4, -8, -4, 8, 8, 8, depth),
				part(alpha, 16, 32, -4, 0, -2, 8, 12, 4, depth),
				part(alpha, 48, 48, -1, -2, -2, arm, 12, 4, depth),
				part(alpha, 40, 32, slim ? -2 : -3, -2, -2, arm, 12, 4, depth),
				part(alpha, 0, 48, -2, 0, -2, 4, 12, 4, depth),
				part(alpha, 0, 32, -2, 0, -2, 4, 12, 4, depth));
	}

	/**
	 * One pixel's block: the centre of a whole-pixel block (in pixels), which way it stands out of
	 * the body and the pixel it shows.
	 */
	private record Voxel(float x, float y, float z, Vector3f out, int u, int v) {
		long key() {
			return key(Math.round(x * 2), Math.round(y * 2), Math.round(z * 2));
		}

		static long key(int x, int y, int z) {
			return ((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
		}
	}

	/**
	 * The blocks over one box: each face of the game's box, as it maps the skin, gives a block per
	 * visible pixel just outside that face. Faces between two blocks are left out.
	 */
	private static ModelPart part(int[] alpha, int u, int v, float x, float y, float z, int w, int h, int d, float depth) {
		ModelPart.Cube box = new ModelPart.Cube(u, v, x, y, z, w, h, d, 0, 0, 0, false, 64, 64, EnumSet.allOf(Direction.class));
		float cx = x + w / 2f, cy = y + h / 2f, cz = z + d / 2f;
		List<Voxel> voxels = new ArrayList<>();
		for (ModelPart.Polygon face : box.polygons) {
			ModelPart.Vertex[] vs = face.vertices();
			float umin = Float.MAX_VALUE, umax = -Float.MAX_VALUE, vmin = Float.MAX_VALUE, vmax = -Float.MAX_VALUE;
			for (ModelPart.Vertex p : vs) {
				umin = Math.min(umin, p.u() * 64);
				umax = Math.max(umax, p.u() * 64);
				vmin = Math.min(vmin, p.v() * 64);
				vmax = Math.max(vmax, p.v() * 64);
			}
			ModelPart.Vertex p00 = corner(vs, umin, vmin), p10 = corner(vs, umax, vmin), p01 = corner(vs, umin, vmax);
			if (p00 == null || p10 == null || p01 == null || umax - umin < 1 || vmax - vmin < 1) continue;
			// Which way the face looks out of the box, as a whole step along one axis.
			Vector3f out = new Vector3f(), centre = new Vector3f();
			for (ModelPart.Vertex p : vs) centre.add(p.x(), p.y(), p.z());
			centre.div(vs.length).sub(cx, cy, cz);
			// A face's middle lies on the box's edge along its own axis (1) and in the middle of the others (0).
			float nx = Math.abs(centre.x / (w / 2f)), ny = Math.abs(centre.y / (h / 2f)), nz = Math.abs(centre.z / (d / 2f));
			if (nx >= ny && nx >= nz) out.set(Math.signum(centre.x), 0, 0);
			else if (ny >= nz) out.set(0, Math.signum(centre.y), 0);
			else out.set(0, 0, Math.signum(centre.z));
			int u0 = Math.round(umin), u1 = Math.round(umax), v0 = Math.round(vmin), v1 = Math.round(vmax);
			for (int pv = v0; pv < v1; pv++) {
				for (int pu = u0; pu < u1; pu++) {
					if (pu < 0 || pu >= 64 || pv < 0 || pv >= 64 || alpha[pv * 64 + pu] == 0) continue;
					float fu = (pu + 0.5f - umin) / (umax - umin), fv = (pv + 0.5f - vmin) / (vmax - vmin);
					float px = p00.x() + (p10.x() - p00.x()) * fu + (p01.x() - p00.x()) * fv;
					float py = p00.y() + (p10.y() - p00.y()) * fu + (p01.y() - p00.y()) * fv;
					float pz = p00.z() + (p10.z() - p00.z()) * fu + (p01.z() - p00.z()) * fv;
					voxels.add(new Voxel(px + out.x * 0.5f, py + out.y * 0.5f, pz + out.z * 0.5f, out, pu, pv));
				}
			}
		}
		if (voxels.isEmpty()) return null;
		Set<Long> taken = new HashSet<>();
		for (Voxel vx : voxels) taken.add(vx.key());
		Map<Long, Direction> sides = sides();
		List<ModelPart.Cube> cubes = new ArrayList<>(voxels.size());
		for (Voxel vx : voxels) {
			int kx = Math.round(vx.x() * 2), ky = Math.round(vx.y() * 2), kz = Math.round(vx.z() * 2);
			EnumSet<Direction> shown = EnumSet.noneOf(Direction.class);
			for (Map.Entry<Long, Direction> side : sides.entrySet()) {
				long step = side.getKey();
				int sx = (int) (step >> 16 & 0xFF) - 1, sy = (int) (step >> 8 & 0xFF) - 1, sz = (int) (step & 0xFF) - 1;
				if (!taken.contains(Voxel.key(kx + 2 * sx, ky + 2 * sy, kz + 2 * sz))) shown.add(side.getValue());
			}
			if (shown.isEmpty()) continue;
			// A one-pixel box spreads its faces over a 4×2 patch of the texture. Measured against a
			// texture FINE times as large, that patch shrinks to a dot in the middle of this one pixel,
			// so every face shows it. Done through the box's own numbers (not by changing its faces
			// afterwards) because renderers like Sodium copy a box when it is made.
			// As deep as set (a share of a pixel), from the body's face outwards.
			float t = depth;
			float[] min = {vx.x() - 0.5f, vx.y() - 0.5f, vx.z() - 0.5f}, size = {1, 1, 1};
			int[] o = {Math.round(vx.out().x), Math.round(vx.out().y), Math.round(vx.out().z)}, k = {kx, ky, kz};
			int n = o[0] != 0 ? 0 : o[1] != 0 ? 1 : 2;
			size[n] = t;
			if (o[n] < 0) min[n] += 1 - t;
			// Where two faces of the body meet, the blocks of one stand out ahead and the other's to
			// the side, which leaves the corner between them open. The face that comes first (top
			// and bottom, then the sides along x) reaches over the corner when the other face has a
			// block there.
			for (int e = 0; e < 3; e++) {
				if (e == n || PRIORITY[e] > PRIORITY[n]) continue;
				for (int dir = -1; dir <= 1; dir += 2) {
					int[] at = k.clone();
					at[e] += 2 * dir;
					at[n] -= 2 * o[n];
					if (!taken.contains(Voxel.key(at[0], at[1], at[2]))) continue;
					size[e] += t;
					if (dir < 0) min[e] -= t;
				}
			}
			float sx = size[0], sy = size[1], sz = size[2], mx = min[0], my = min[1], mz = min[2];
			// The patch is 2(w+d) wide and h+d high: centred on the pixel.
			int tu = Math.round((vx.u() + 0.5f) * FINE - (sx + sz)), tv = Math.round((vx.v() + 0.5f) * FINE - (sy + sz) / 2f);
			cubes.add(new ModelPart.Cube(tu, tv, mx, my, mz, sx, sy, sz, 0, 0, 0, false, 64 * FINE, 64 * FINE, shown));
		}
		return cubes.isEmpty() ? null : new ModelPart(cubes, Map.of());
	}

	private static ModelPart.Vertex corner(ModelPart.Vertex[] vs, float u, float v) {
		for (ModelPart.Vertex p : vs) {
			if (Math.abs(p.u() * 64 - u) < 0.01f && Math.abs(p.v() * 64 - v) < 0.01f) return p;
		}
		return null;
	}

	private static Map<Long, Direction> sides;

	/**
	 * For a one-pixel block: which direction label builds the face on each side (a step along an
	 * axis in the model's space, packed as three bytes of step + 1). Worked out once from the
	 * game's own block, so it doesn't depend on how the game names its faces.
	 */
	private static synchronized Map<Long, Direction> sides() {
		if (sides != null) return sides;
		Map<Long, Direction> found = new HashMap<>();
		for (Direction dir : Direction.values()) {
			ModelPart.Cube one = new ModelPart.Cube(0, 0, -0.5f, -0.5f, -0.5f, 1, 1, 1, 0, 0, 0, false, 64, 64, EnumSet.of(dir));
			if (one.polygons.length != 1) continue;
			float sx = 0, sy = 0, sz = 0;
			for (ModelPart.Vertex p : one.polygons[0].vertices()) {
				sx += p.x();
				sy += p.y();
				sz += p.z();
			}
			int ax = Math.round(Math.signum(sx)), ay = Math.round(Math.signum(sy)), az = Math.round(Math.signum(sz));
			found.put(((long) (ax + 1) << 16) | ((long) (ay + 1) << 8) | (az + 1), dir);
		}
		sides = found;
		return found;
	}
}
