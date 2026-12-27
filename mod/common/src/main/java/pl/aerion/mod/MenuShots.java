package pl.aerion.mod;

import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.HitResult;
import pl.aerion.mod.features.Screenshots;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Game;

/**
 * Pictures of the world for the menu's background: one clean picture (no HUD, hand or anything
 * Aerion draws in the world) or the six of a panorama that turns like the game's own. Taken with a
 * key or from the menu; single pictures also by themselves every few minutes, when chosen. They are
 * kept in `aerion-backgrounds` (`auto` for the ones taken by themselves, of which the newest
 * {@link #KEEP} stay, `panoramas` for panoramas).
 */
public final class MenuShots {
	private MenuShots() {}

	private static final int KEEP = 12;
	private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss");

	/** Ticks until the picture asked for is taken (the menu closes first); 0 when none is. */
	private static int asked;
	private static boolean askedAuto, askedTurn;
	/** The frame being drawn is for a picture: nothing but the world belongs in it. */
	private static boolean framing;
	private static boolean turning;
	private static long nextAuto;
	/** The panorama being written by the game, until all its files are there. */
	private static Path writing;
	private static long writingSince;
	/** What "Use as background" in the chat stands for: the last picture taken by hand. */
	private static String lastId;
	private static boolean lastTurns;

	private static JsonObject menus() {
		return AerionClient.feature("menus");
	}

	/** The background is a panorama of the player's world ("Your world"), not a single picture. */
	public static boolean panoramas() {
		return "world".equals(MenuScene.mode());
	}

	public static boolean framing() {
		return framing;
	}

	public static boolean turning() {
		return turning;
	}

	static Path auto() {
		return MenuScene.folder().resolve("auto");
	}

	/** The key and the wheel: what the chosen background shows, else a picture. */
	public static void ask() {
		ask(panoramas());
	}

	/** Takes a picture, or a panorama, as soon as no screen is open. */
	public static void ask(boolean turn) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		asked = Game.screen() == null ? 1 : 4;
		askedAuto = false;
		askedTurn = turn;
		if (Game.screen() != null) Game.setScreen(null);
	}

	static void tick(Minecraft mc) {
		MenuPanorama.tick(mc);
		finishPanorama();
		if (larger) drawLarger(mc);
		if (mc.level == null || mc.player == null) {
			asked = 0;
			nextAuto = 0;
			if (framing) done(mc);
			return;
		}
		if (Game.screen() != null) return;
		if (asked == 0) autoShot(mc);
		if (asked == 0 || --asked > 0) return;
		if (!askedAuto && askedTurn) {
			panorama(mc);
		} else {
			framing = true;
			mc.gameRenderer.setRenderBlockOutline(false);
		}
	}

	private static void autoShot(Minecraft mc) {
		if (!"picture".equals(MenuScene.mode()) || !HudConfig.flag(menus(), "autoShots", false)) {
			nextAuto = 0;
			return;
		}
		long now = System.currentTimeMillis();
		if (nextAuto == 0) nextAuto = now + 30_000;
		if (now < nextAuto || !worthIt(mc)) return;
		nextAuto = now + HudConfig.number(menus(), "shotEvery", 5, 1, 30) * 60_000L;
		asked = 1;
		askedAuto = true;
	}

	/** Not a wall, the floor, a cave, water or a fight: otherwise it waits for a better moment. */
	private static boolean worthIt(Minecraft mc) {
		var p = mc.player;
		if (Math.abs(p.getXRot()) > 25 || p.hurtTime > 0 || p.isUnderWater() || p.isSleeping() || !p.isAlive() || !mc.options.getCameraType().isFirstPerson()) return false;
		if (mc.level.dimensionType().hasSkyLight() && !mc.level.canSeeSky(BlockPos.containing(p.getEyePosition()))) return false;
		return p.pick(8, 1, false).getType() == HitResult.Type.MISS;
	}

	/** Who wants the next clean frame, also one behind an open screen (see {@link #next}). */
	private static java.util.function.Consumer<Game.Frame> wanted;
	/** The picture asked for is drawn on its own in the next tick, bigger than the window. */
	private static boolean larger;
	/** A window whose longest side is under this gives a picture too small for the launcher's Start page. */
	private static final int SMALL = 1920;
	/** The longest side of a picture drawn on its own. */
	private static final int LARGE = 2560;

	/**
	 * Hands over a picture of the world alone, without the HUD and the hand: the next frame, or in a small window one
	 * drawn bigger, off the screen. With a shader pack always the next frame: another size would make it start anew.
	 */
	public static void next(java.util.function.Consumer<Game.Frame> then) {
		if (framing || turning || larger) return;
		Minecraft mc = Minecraft.getInstance();
		wanted = then;
		if (longestSide(mc) < SMALL && !ShaderPacks.inUse()) {
			larger = true;
			return;
		}
		framing = true;
		mc.gameRenderer.setRenderBlockOutline(false);
	}

	private static int longestSide(Minecraft mc) {
		return Math.max(mc.getWindow().getWidth(), mc.getWindow().getHeight());
	}

	private static void drawLarger(Minecraft mc) {
		larger = false;
		if (mc.level == null || mc.player == null || longestSide(mc) == 0) {
			wanted = null;
			return;
		}
		double k = (double) LARGE / longestSide(mc);
		framing = true;
		mc.gameRenderer.setRenderBlockOutline(false);
		try {
			// It ends in afterLevel(), like any other frame.
			Game.drawWorld((int) Math.round(mc.getWindow().getWidth() * k), (int) Math.round(mc.getWindow().getHeight() * k));
		} catch (RuntimeException e) {
			AerionClient.warnOnce("menu-shot-large", e);
		} finally {
			if (framing) done(mc);
		}
	}

	/** Right after the world is drawn, before the HUD. */
	public static void afterLevel() {
		if (!framing || turning) return;
		Minecraft mc = Minecraft.getInstance();
		var then = wanted;
		done(mc);
		if (then != null) {
			try {
				Game.grabFrame(then);
			} catch (RuntimeException e) {
				AerionClient.warnOnce("menu-shot", e);
			}
			return;
		}
		boolean byItself = askedAuto;
		try {
			Game.grabFrame(f -> save(f, byItself));
		} catch (RuntimeException e) {
			AerionClient.warnOnce("menu-shot", e);
		}
	}

	private static void done(Minecraft mc) {
		framing = false;
		wanted = null;
		mc.gameRenderer.setRenderBlockOutline(true);
	}

	private static void save(Game.Frame f, boolean byItself) {
		int w = f.width(), h = f.height();
		int[] px = f.argb();
		String name = LocalDateTime.now().format(NAME) + ".png", chosen = HudConfig.opt(menus(), "picture", "");
		Thread t = new Thread(() -> {
			try {
				Path dir = byItself ? auto() : MenuScene.folder();
				Files.createDirectories(dir);
				BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
				img.setRGB(0, 0, w, h, px, 0, w);
				Path file = dir.resolve(name), tmp = dir.resolve(name + ".tmp");
				ImageIO.write(img, "png", tmp.toFile());
				Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				if (byItself) prune(chosen);
				else tell(MenuScene.pictureId(file), false);
			} catch (Exception e) {
				AerionClient.warnOnce("menu-shot-save", e);
				failed();
			}
		}, "Aerion menu picture");
		t.setDaemon(true);
		t.start();
	}

	/** Only the newest pictures taken by themselves stay, and the one in use. */
	private static void prune(String chosen) throws java.io.IOException {
		List<Path> all = MenuScene.listed(auto());
		for (int i = KEEP; i < all.size(); i++) {
			if (!MenuScene.pictureId(all.get(i)).equals(chosen)) Files.deleteIfExists(all.get(i));
		}
	}

	// --- Panorama --------------------------------------------------------------------------------

	private static void panorama(Minecraft mc) {
		if (writing != null) return;
		Path dir = MenuPanorama.folder().resolve(LocalDateTime.now().format(NAME));
		CameraType view = mc.options.getCameraType();
		framing = turning = true;
		try {
			Files.createDirectories(dir);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			// The game's own: six views, 1024 pixels each, written to `screenshots` in this folder.
			mc.grabPanoramixScreenshot(dir.toFile());
			writing = dir;
			writingSince = System.currentTimeMillis();
		} catch (Exception e) {
			AerionClient.warnOnce("menu-panorama", e);
			failed();
		} finally {
			turning = false;
			done(mc);
			mc.options.setCameraType(view);
		}
	}

	private static void finishPanorama() {
		if (writing == null) return;
		long waited = System.currentTimeMillis() - writingSince;
		if (waited < 1000) return;
		if (MenuPanorama.complete(writing)) {
			tell(writing.getFileName().toString(), true);
			writing = null;
		} else if (waited > 30_000) {
			writing = null;
			failed();
		}
	}

	// --- What the player is told -----------------------------------------------------------------

	private static void failed() {
		Minecraft.getInstance().execute(() -> Game.overlayMessage(Component.literal(Lang.tr("aerion.menuShot.failed"))));
	}

	private static void tell(String id, boolean turns) {
		Minecraft.getInstance().execute(() -> {
			lastId = id;
			lastTurns = turns;
			if (Minecraft.getInstance().player == null) return;
			Game.chat(Component.literal(Lang.tr(turns ? "aerion.menuShot.panorama" : "aerion.menuShot.photo"))
					.append(Screenshots.button("menu", "use", ChatFormatting.GREEN)));
		});
	}

	/** "[Use as background]" in the chat. */
	public static void useLast() {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null || lastId == null) return;
		JsonObject f = cfg.feature("menus");
		JsonObject o = f.get("options") instanceof JsonObject had ? had : new JsonObject();
		o.addProperty("background", "1");
		o.addProperty("scene", lastTurns ? "world" : "picture");
		o.addProperty(lastTurns ? "panorama" : "picture", lastId);
		if (!lastTurns) o.addProperty("rotate", "0");
		f.add("options", o);
		AerionClient.saveHud();
		Game.overlayMessage(Component.literal(Lang.tr("aerion.menuShot.used")));
	}
}
