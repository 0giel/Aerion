package pl.aerion.mod;

import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Gfx;
import pl.aerion.mod.platform.Textures;

/**
 * What the menus show behind them (Game look → Menu background): the aurora in the theme's
 * colours (the default), two plain colours, a picture of the player's own (a file put in
 * `aerion-backgrounds`, a screenshot, or pictures and panoramas Aerion takes, see MenuShots), the game's own turning panorama tinted with the theme, or
 * the player's own world - a picture taken now and then while they play, blurred and drifting
 * slowly. The two colours, the aurora's colour and strength, the particles and how fast it all
 * moves can be chosen for any of them.
 */
public final class MenuScene {
	private MenuScene() {}

	private static String opt(String key, String fallback) {
		return HudConfig.opt(AerionClient.feature("menus"), key, fallback);
	}

	private static int number(String key, int fallback, int min, int max) {
		return HudConfig.number(AerionClient.feature("menus"), key, fallback, min, max);
	}

	/** One of {@link #SCENES}. */
	public static String mode() {
		return opt("scene", "aurora");
	}

	public static final String[] SCENES = {"aurora", "colors", "picture", "panorama", "world"};

	/** The next background in turn (the button on the title screen), saved like any setting. */
	public static String nextScene() {
		String now = mode();
		int i = java.util.Arrays.asList(SCENES).indexOf(now);
		String next = SCENES[(i + 1) % SCENES.length];
		if (next.equals("picture") && picture() == null && (!MenuShots.panoramas() || MenuPanorama.all().isEmpty())) next = "panorama";
		JsonObject f = AerionClient.feature("menus");
		if (f != null) {
			JsonObject o = f.has("options") && f.get("options").isJsonObject() ? f.getAsJsonObject("options") : new JsonObject();
			o.addProperty("scene", next);
			f.add("options", o);
			AerionClient.saveHud();
		}
		return next;
	}

	// --- colours and motion --------------------------------------------------------------------

	/** A chosen colour, or the theme's. */
	private static int color(String key, int theme) {
		String v = opt(key, "theme");
		return v.equals("theme") ? theme : Chroma.parse(v, theme);
	}

	public static int top(Theme t) {
		return color("bgTop", t.gradient[0]);
	}

	public static int bottom(Theme t) {
		return color("bgBottom", t.gradient[t.gradient.length - 1]);
	}

	public static int aurora(Theme t) {
		return color("auroraColor", t.accent);
	}

	/** The aurora's strength, 1 as it always was. */
	public static float auroraStrength() {
		return number("aurora", 100, 0, 200) / 100f;
	}

	/** Which particles float over the background: the theme's unless chosen. */
	public static String particles(Theme t) {
		String v = opt("bgParticles", "auto");
		return v.equals("auto") ? t.particles : v;
	}

	private static double clock;
	private static long clockAt;

	/** How fast the background moves, 1 as it always was, 0 still. */
	private static float speed() {
		return number("motion", 100, 0, 300) / 100f;
	}

	/** Seconds that pass at the chosen speed (a new speed doesn't make the picture jump). */
	public static double time() {
		long now = System.nanoTime();
		if (clockAt != 0) clock += Math.min(1.0, (now - clockAt) / 1e9) * speed();
		clockAt = now;
		return clock;
	}

	/** Everything behind a menu out of a world, except the game's own panorama. */
	public static void draw(Gfx g, Theme t) {
		if (drawPicture(g, t)) return;
		if (!"colors".equals(mode())) {
			Draw.background(g, t, 0xFF);
			Backdrop.draw(g, t);
			return;
		}
		g.gradient(0, 0, g.width(), g.height(), Draw.behindText(t, top(t)), Draw.behindText(t, bottom(t)));
	}

	// --- the player's own picture --------------------------------------------------------------

	/** Where the player can put pictures for the menu. */
	public static Path folder() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("aerion-backgrounds");
	}

	/** Pictures to choose from: the player's own first, then the ones taken by themselves and screenshots, the newest first. */
	public static List<Path> pictures() {
		List<Path> out = new ArrayList<>(listed(folder()));
		out.addAll(listed(MenuShots.auto()));
		out.addAll(listed(Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots")));
		return out.size() > 60 ? out.subList(0, 60) : out;
	}

	static List<Path> listed(Path dir) {
		if (!Files.isDirectory(dir)) return List.of();
		record Found(Path path, long time) {}
		List<Found> found = new ArrayList<>();
		try (var files = Files.list(dir)) {
			for (Path p : (Iterable<Path>) files::iterator) {
				String n = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
				if (n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg")) found.add(new Found(p, Files.getLastModifiedTime(p).toMillis()));
			}
		} catch (java.io.IOException e) {
			AerionClient.warnOnce("menu-pictures", e);
		}
		found.sort((a, b) -> Long.compare(b.time, a.time));
		return found.stream().map(Found::path).toList();
	}

	/** How a picture is kept in the settings: its folder and name ("s/…" for a screenshot, "a/…" for one taken by itself). */
	public static String pictureId(Path p) {
		return (p.startsWith(MenuShots.auto()) ? "a/" : p.startsWith(folder()) ? "b/" : "s/") + p.getFileName();
	}

	private static List<Path> shots = List.of();
	private static long shotsAt;

	/** The pictures Aerion took (and the player's own files), looked up every few seconds. */
	private static List<Path> shots() {
		long now = System.currentTimeMillis();
		if (shotsAt == 0 || now - shotsAt > 5000) {
			List<Path> all = new ArrayList<>(listed(folder()));
			all.addAll(listed(MenuShots.auto()));
			shots = all;
			shotsAt = now;
		}
		return shots;
	}

	/** Seconds a picture stays when they change by themselves. */
	private static final int ROTATE = 30;

	/** The picture to show: the chosen one, or each in turn; the newest when none was chosen; null without any. */
	private static Path picture() {
		List<Path> all = shots();
		if ("1".equals(opt("rotate", "0")) && all.size() > 1) return all.get((int) (System.nanoTime() / 1_000_000_000L / ROTATE % all.size()));
		String id = opt("picture", "");
		if (id.length() >= 3 && id.indexOf('/', 2) < 0 && id.indexOf('\\') < 0) {
			Path dir = id.startsWith("b/") ? folder() : id.startsWith("a/") ? MenuShots.auto() : Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
			Path p = dir.resolve(id.substring(2));
			if (Files.isRegularFile(p)) return p;
		}
		return all.isEmpty() ? null : all.get(0);
	}

	/** Whether a picture of the player's world exists yet (before the first game there is none). */
	public static boolean hasWorldPicture() {
		return Files.exists(file());
	}

	/**
	 * The game's turning panorama stays (with its own pictures or the player's), the theme laid over it.
	 * The game's is also there for a player who wants their own but has not made one yet.
	 */
	public static boolean vanillaPanorama() {
		return "panorama".equals(mode()) || "picture".equals(mode()) && MenuShots.panoramas();
	}

	/** The theme's colour over the panorama, stronger towards the bottom. */
	public static void tint(Gfx g, Theme t) {
		int dim = number("dim", 55, 0, 90) * 255 / 100;
		if (dim == 0) return;
		if (!white) {
			Textures.registerPixels(WHITE, 1, 1, new int[] {0xFFFFFFFF});
			white = true;
		}
		int w = g.width(), h = g.height(), bands = 24;
		int top = top(t), bottom = bottom(t);
		for (int i = 0; i < bands; i++) {
			float f = (i + 0.5f) / bands;
			int y0 = h * i / bands, y1 = h * (i + 1) / bands;
			int a = Math.round(dim * (0.66f + 0.34f * f));
			g.texture(WHITE, 0, y0, w, y1 - y0, 1, 1, (a << 24) | (Colors.mix(top, bottom, f) & 0xFFFFFF));
		}
	}

	private static final Identifier WHITE = Identifier.fromNamespaceAndPath("aerion", "menu/white");
	private static boolean white;

	// --- The player's world ---------------------------------------------------------------------

	private static final Identifier[] WORLD = {Identifier.fromNamespaceAndPath("aerion", "menu/world"), Identifier.fromNamespaceAndPath("aerion", "menu/world2")};
	/** A picture on the graphics card; the last one stays under the next while that fades in. */
	private record Shown(Identifier id, int w, int h) {}

	private static Shown shown, before;
	private static long shownAt;
	private static final float FADE = 1.2e9f;
	private static final int WIDTH = 640;
	private static int texW, texH, madeBlur = -1;
	private static long lastShot;
	/** The file and time of the picture that is loaded (or being loaded). */
	private static String loadedKey = "";
	private static boolean loading;
	private static int[] source;

	private static Path file() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("aerion-menu-world.png");
	}

	/**
	 * Every tick in a world: about once a minute, while nothing covers the view, a picture of it
	 * is kept for the menus. Only with this background chosen.
	 */
	public static void tick(Minecraft mc) {
		if (!"world".equals(mode()) || mc.level == null || mc.player == null || pl.aerion.mod.platform.Game.screen() != null) return;
		long now = System.currentTimeMillis();
		if (lastShot == 0) lastShot = now - 50_000; // the first one ten seconds after joining
		if (now - lastShot < 60_000) return;
		lastShot = now;
		wantShot = true;
	}

	private static volatile boolean wantShot;

	/** Right after the world is drawn (before the HUD): takes the picture asked for in the tick. */
	public static void afterLevel() {
		if (!wantShot) return;
		wantShot = false;
		try {
			pl.aerion.mod.platform.Game.grabFrame(MenuScene::save);
		} catch (RuntimeException e) {
			AerionClient.warnOnce("menu-world-shot", e);
		}
	}

	/** Keeps the frame small, without its bottom edge (the hand), on a thread of its own. */
	private static void save(int[] argb, int w, int h) {
		Thread t = new Thread(() -> {
			try {
				int cw = w, ch = Math.round(h * 0.85f);
				float k = Math.min(1f, (float) WIDTH / cw);
				int ow = Math.max(1, Math.round(cw * k)), oh = Math.max(1, Math.round(ch * k));
				BufferedImage out = new BufferedImage(ow, oh, BufferedImage.TYPE_INT_RGB);
				for (int y = 0; y < oh; y++) {
					int sy = Math.min(ch - 1, Math.round(y / k));
					for (int x = 0; x < ow; x++) out.setRGB(x, y, argb[sy * w + Math.min(cw - 1, Math.round(x / k))] & 0xFFFFFF);
				}
				Path tmp = file().resolveSibling("aerion-menu-world.png.tmp");
				ImageIO.write(out, "png", tmp.toFile());
				Files.move(tmp, file(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} catch (Exception e) {
				AerionClient.warnOnce("menu-world-save", e);
			}
		}, "Aerion menu picture");
		t.setDaemon(true);
		t.start();
	}

	private static void save(pl.aerion.mod.platform.Game.Frame f) {
		save(f.argb(), f.width(), f.height());
	}

	private static Path wanted;
	private static long wantedStamp = -1, wantedAt;
	private static String wantedFor = "";

	/** The picture file this background shows, looked up twice a second; null when there is none. */
	private static void look() {
		String mode = mode(), key = mode + opt("picture", "");
		long now = System.currentTimeMillis();
		if (key.equals(wantedFor) && now - wantedAt < 500) return;
		wantedFor = key;
		wantedAt = now;
		wanted = "world".equals(mode) ? file() : "picture".equals(mode) && !MenuShots.panoramas() ? picture() : null;
		try {
			wantedStamp = wanted != null && Files.exists(wanted) ? Files.getLastModifiedTime(wanted).toMillis() : -1;
		} catch (Exception e) {
			wantedStamp = -1;
		}
		if (wantedStamp < 0) wanted = null;
	}

	/** Draws the world or the player's picture; false when there is none yet (the aurora then shows). */
	private static boolean drawPicture(Gfx g, Theme t) {
		look();
		if (wanted == null) return false;
		int blur = number("blur", 6, 0, 20);
		// Without the blur more of the picture's detail is kept.
		String key = wanted + "|" + wantedStamp + (blur == 0 ? "|sharp" : "");
		if (!key.equals(loadedKey) && !loading) load(wanted, key, blur);
		if (source != null && blur != madeBlur) upload(blur);
		if (shown == null) return false;
		// Slowly drifting and breathing, a little bigger than the screen so no edge shows; with the
		// motion off it fills the screen exactly.
		double time = time();
		float move = Math.min(1f, speed());
		float zoom = 1f + move * (0.12f + 0.03f * (float) Math.sin(time / 23));
		int sw = g.width(), sh = g.height();
		float in = before == null ? 1f : Math.min(1f, (System.nanoTime() - shownAt) / FADE);
		if (in < 1f) fill(g, before, sw, sh, zoom, move, time, 0xFFFFFFFF);
		else before = null;
		fill(g, shown, sw, sh, zoom, move, time, Math.round(in * 255) << 24 | 0xFFFFFF);
		tint(g, t);
		return true;
	}

	private static void fill(Gfx g, Shown s, int sw, int sh, float zoom, float move, double time, int color) {
		float scale = Math.max((float) sw / s.w, (float) sh / s.h) * zoom;
		int dw = Math.round(s.w * scale), dh = Math.round(s.h * scale);
		int ox = Math.round((sw - dw) / 2f + move * (float) Math.sin(time / 31) * (dw - sw) / 2.2f);
		int oy = Math.round((sh - dh) / 2f + move * (float) Math.cos(time / 37) * (dh - sh) / 2.2f);
		g.texture(s.id, ox, oy, dw, dh, s.w, s.h, color);
	}

	/** A picture no wider than this (a big screenshot would take long to blur). */
	private static final int MAX_WIDTH = 1280, SHARP_WIDTH = 1920;

	private static void load(Path p, String key, int blur) {
		loading = true;
		Thread th = new Thread(() -> {
			try {
				BufferedImage img = ImageIO.read(p.toFile());
				if (img != null) {
					int most = blur == 0 ? SHARP_WIDTH : MAX_WIDTH;
					if (img.getWidth() > most) img = smaller(img, most);
					int w = img.getWidth(), h = img.getHeight();
					int[] px = img.getRGB(0, 0, w, h, null, 0, w);
					int[] done = blurred(px, w, h, blur);
					synchronized (MenuScene.class) {
						texW = w;
						texH = h;
						source = px;
						ready = done;
						readyBlur = blur;
						madeBlur = -2; // makes the next frame upload it
					}
				}
				loadedKey = key;
			} catch (Exception e) {
				AerionClient.warnOnce("menu-world-load", e);
				loadedKey = key;
			} finally {
				loading = false;
			}
		}, "Aerion menu picture");
		th.setDaemon(true);
		th.start();
	}

	static BufferedImage smaller(BufferedImage img, int width) {
		int h = Math.max(1, Math.round((float) img.getHeight() * width / img.getWidth()));
		BufferedImage out = new BufferedImage(width, h, BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = out.createGraphics();
		g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(img, 0, 0, width, h, null);
		g.dispose();
		return out;
	}

	private static synchronized void upload(int blur) {
		// A new picture was blurred where it was read; another blur is worked out here.
		int[] px = ready != null && readyBlur == blur ? ready : blurred(source, texW, texH, blur);
		ready = null;
		boolean next = madeBlur == -2 || shown == null;
		Identifier id = !next ? shown.id : shown != null && shown.id == WORLD[0] ? WORLD[1] : WORLD[0];
		if (next) {
			before = shown;
			shownAt = System.nanoTime();
		}
		Textures.registerSmooth(id, texW, texH, px);
		shown = new Shown(id, texW, texH);
		madeBlur = blur;
	}

	private static int[] ready;
	private static int readyBlur;

	/** The same look at any size: the world's picture is 640 wide, a screenshot up to three times that. */
	private static int[] blurred(int[] src, int w, int h, int blur) {
		int[] px = blur > 0 ? blur(src, w, h, Math.max(1, Math.round(blur * w / (float) WIDTH))) : src.clone();
		for (int i = 0; i < px.length; i++) px[i] |= 0xFF000000;
		return px;
	}

	/** Three box blurs (close to a Gaussian), across and then down. */
	private static int[] blur(int[] src, int w, int h, int r) {
		int[] a = src.clone(), b = new int[a.length];
		for (int pass = 0; pass < 3; pass++) {
			box(a, b, w, h, r, true);
			box(b, a, w, h, r, false);
		}
		return a;
	}

	private static void box(int[] in, int[] out, int w, int h, int r, boolean across) {
		int lines = across ? h : w, len = across ? w : h;
		for (int l = 0; l < lines; l++) {
			int sr = 0, sg = 0, sb = 0, n = 0;
			for (int i = -r; i <= r; i++) {
				int c = in[idx(l, Math.max(0, Math.min(len - 1, i)), w, across)];
				sr += (c >> 16) & 0xFF;
				sg += (c >> 8) & 0xFF;
				sb += c & 0xFF;
				n++;
			}
			for (int i = 0; i < len; i++) {
				out[idx(l, i, w, across)] = 0xFF000000 | (sr / n) << 16 | (sg / n) << 8 | (sb / n);
				int add = in[idx(l, Math.min(len - 1, i + r + 1), w, across)], drop = in[idx(l, Math.max(0, i - r), w, across)];
				sr += ((add >> 16) & 0xFF) - ((drop >> 16) & 0xFF);
				sg += ((add >> 8) & 0xFF) - ((drop >> 8) & 0xFF);
				sb += (add & 0xFF) - (drop & 0xFF);
			}
		}
	}

	private static int idx(int line, int i, int w, boolean across) {
		return across ? line * w + i : i * w + line;
	}
}
