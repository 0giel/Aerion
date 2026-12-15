package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.hud.HudConfig;

/** The outline of the block being looked at, in the player's colours (hud.json "features.blockOutline"). */
public final class BlockOutline {
	private BlockOutline() {}

	private static JsonObject feature() {
		return AerionClient.featureOn("blockOutline");
	}

	/** True when this replaces the game's outline. */
	public static boolean active() {
		return feature() != null;
	}

	/** Called while the game collects the frame's debug shapes. */
	public static void emit() {
		JsonObject f = feature();
		Minecraft mc = Minecraft.getInstance();
		var level = mc.level;
		if (f == null || level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		if (state.isAir()) return;
		int color = Chroma.parse(HudConfig.opt(f, "color", "#ffffff"), 0xFFFFFFFF);
		int fillColor = Chroma.parse(HudConfig.opt(f, "fillColor", "accent"), 0xFFFFFFFF);
		int stroke = Colors.alpha(color, HudConfig.number(f, "opacity", 100, 0, 100) * 255 / 100);
		int fill = HudConfig.number(f, "fill", 0, 0, 100) * 255 / 100;
		float width = HudConfig.number(f, "width", 2, 1, 8);
		GizmoStyle style = GizmoStyle.strokeAndFill(stroke, width, fill == 0 ? 0 : Colors.alpha(fillColor, fill));
		VoxelShape shape = state.getShape(level, pos, CollisionContext.of(mc.player));
		if (shape.isEmpty()) return;
		Vec3 at = new Vec3(pos.getX(), pos.getY(), pos.getZ());
		// "simple": one frame around blocks made of many parts (a hopper, a cauldron, a lectern),
		// while slabs and stairs keep their shape; "box": one frame around everything.
		String lines = HudConfig.opt(f, "lines", "shape");
		if (lines.equals("box") || lines.equals("simple") && shape.toAabbs().size() > SIMPLE_PARTS) {
			Gizmos.cuboid(shape.bounds().move(at).inflate(GAP), style);
			return;
		}
		// The shape's own edges, as the game draws them: no lines where parts meet.
		Vec3 middle = shape.bounds().getCenter();
		shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> Gizmos.line(out(x1, y1, z1, middle).add(at), out(x2, y2, z2, middle).add(at), stroke, width));
		if (fill == 0) return;
		GizmoStyle inside = GizmoStyle.fill(Colors.alpha(fillColor, fill));
		shape.forAllBoxes((x1, y1, z1, x2, y2, z2) -> Gizmos.cuboid(new AABB(x1, y1, z1, x2, y2, z2).move(at).inflate(GAP), inside));
	}

	/** Shapes of more parts than this are drawn as one frame by "simple" (stairs have up to 3). */
	private static final int SIMPLE_PARTS = 3;
	private static final double GAP = 0.002;

	/** A point moved a hair away from the middle, so a line doesn't flicker in the block's face. */
	private static Vec3 out(double x, double y, double z, Vec3 middle) {
		return new Vec3(x + GAP * Math.signum(x - middle.x), y + GAP * Math.signum(y - middle.y), z + GAP * Math.signum(z - middle.z));
	}
}
