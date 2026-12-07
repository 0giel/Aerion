package pl.aerion.mod;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.hud.HudConfig;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads the theme the launcher writes (`-Daerion.theme=<file>`) and re-reads it when it changes,
 * so switching themes in the launcher restyles a running game within a second. Without the file
 * the game keeps its normal look.
 */
public final class AerionClient implements ClientModInitializer {
	public static final Logger LOG = LoggerFactory.getLogger("Aerion");
	private static volatile Theme theme;
	private static volatile HudConfig hud = HudConfig.defaults();
	private static Path file;
	/** hud.json, shared with the launcher. */
	private static Path hudFile;
	private static long hudModified = Long.MIN_VALUE;
	/** Where the launcher reads the game's FPS for its performance page. */
	private static Path status;
	private static long modified = Long.MIN_VALUE;
	private static int ticks;

	@Override
	public void onInitializeClient() {
		String hp = System.getProperty("aerion.hud");
		if (hp != null && !hp.isBlank()) {
			hudFile = Path.of(hp);
			reloadHud();
		}
		if (!MixinGate.skipped().isEmpty()) LOG.info("Aerion: off at start, so their mixins are left out: {}", MixinGate.skipped());
		Badges.init();
		pl.aerion.mod.mirror.ScreensBridge.install();
		String st = System.getProperty("aerion.status");
		if (st != null && !st.isBlank()) status = Path.of(st);
		String p = System.getProperty("aerion.theme");
		if (p == null || p.isBlank()) {
			LOG.info("Aerion UI: no theme file given, keeping the default look");
		} else {
			file = Path.of(p);
			reload();
		}
	}

	/** The active theme, or null for the game's own look. */
	public static Theme theme() {
		return theme;
	}

	/**
	 * Ask the launcher for another theme: it switches to it and writes the theme file again, which
	 * this mod then reads like any other change. Nothing happens while the launcher is closed.
	 */
	public static void requestTheme(String id) {
		if (file == null || id == null || id.isEmpty()) return;
		try {
			Path req = file.resolveSibling("theme-request.json");
			JsonObject o = new JsonObject();
			o.addProperty("id", id);
			Path tmp = file.resolveSibling("theme-request.json.tmp");
			Files.writeString(tmp, o.toString());
			Files.move(tmp, req, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
		} catch (Exception e) {
			LOG.warn("Aerion UI: can't ask for theme {}: {}", id, e.toString());
		}
	}

	/** HUD layout and features (defaults until the launcher has written hud.json). */
	public static HudConfig hud() {
		return hud;
	}

	/** Store the in-game editor's changes; the file stamp is noted so it isn't read back. */
	public static void saveHud() {
		if (hudFile == null) return;
		hud.write(hudFile);
		try {
			hudModified = Files.getLastModifiedTime(hudFile).toMillis();
		} catch (Exception ignored) {
			// next poll reads it again, which is harmless
		}
	}

	private static void reloadHud() {
		try {
			long m = Files.getLastModifiedTime(hudFile).toMillis();
			if (m == hudModified) return;
			hudModified = m;
			hud = HudConfig.read(hudFile);
		} catch (java.nio.file.NoSuchFileException e) {
			hudModified = -2;
		} catch (Exception e) {
			if (hudModified != -1) LOG.warn("Aerion: can't read {}: {}", hudFile, e.toString());
			hudModified = -1;
		}
	}

	private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

	/** Log a problem once instead of every frame. */
	public static void warnOnce(String key, Throwable e) {
		if (WARNED.add(key)) LOG.warn("Aerion: {} failed: {}", key, e.toString());
	}

	/** The theme when its colours should replace the game's (buttons, backgrounds). */
	public static Theme colors() {
		Theme t = theme;
		return t != null && t.colors ? t : null;
	}

	/** The theme when buttons and sliders should be drawn in its colours. */
	public static Theme buttons() {
		Theme t = colors();
		return t != null && MenuLook.buttons() ? t : null;
	}

	/** The theme when the menu backgrounds should be drawn in its colours. */
	public static Theme backdrop() {
		Theme t = colors();
		return t != null && MenuLook.background() ? t : null;
	}

	private static boolean keysSorted;

	/** Called every client tick (20 per second, also in menus); checks the file once a second. */
	public static void tick() {
		if (!keysSorted && Minecraft.getInstance().options != null) {
			keysSorted = true;
			try {
				Features.sortKeysOnce(Minecraft.getInstance());
			} catch (RuntimeException e) {
				warnOnce("keys", e);
			}
		}
		try {
			Features.tick(Minecraft.getInstance());
		} catch (RuntimeException e) {
			warnOnce("features", e);
		}
		try {
			pl.aerion.mod.features.CommandKeys.tick(Minecraft.getInstance());
		} catch (RuntimeException e) {
			warnOnce("commands", e);
		}
		try {
			pl.aerion.mod.features.Reconnect.tick(Minecraft.getInstance());
		} catch (RuntimeException e) {
			warnOnce("reconnect", e);
		}
		try {
			Host.tick(Minecraft.getInstance());
		} catch (RuntimeException e) {
			warnOnce("host", e);
		}
		try {
			MenuPicture.tick(Minecraft.getInstance());
			MenuScene.tick(Minecraft.getInstance());
		} catch (RuntimeException e) {
			warnOnce("menu-picture", e);
		}
		if (++ticks % 20 != 0) return;
		if (file != null) reload();
		if (hudFile != null) reloadHud();
		Badges.reload();
		restartNotice();
		try {
			pl.aerion.mod.hud.Profiles.tick(hud);
		} catch (RuntimeException e) {
			warnOnce("profiles", e);
		}
		if (status != null) {
			writeStatus();
			restartRequest();
		}
	}

	/**
	 * The launcher asks for a restart (mods were changed while playing) by leaving a file beside
	 * the status: the mod notes where the player is (the world's folder or the server) for the
	 * launcher to come straight back there, and closes the game the normal way, which saves the
	 * world first, as closing the window does.
	 */
	private static void restartRequest() {
		Path req = status.resolveSibling(status.getFileName() + ".restart");
		if (!Files.exists(req)) return;
		try {
			Files.deleteIfExists(req);
			Minecraft mc = Minecraft.getInstance();
			JsonObject back = new JsonObject();
			var server = mc.getSingleplayerServer();
			if (server != null) {
				Path world = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
				if (world.getFileName() != null) back.addProperty("world", world.getFileName().toString());
			} else if (mc.getCurrentServer() != null && mc.level != null) {
				back.addProperty("server", mc.getCurrentServer().ip);
			}
			Path out = status.resolveSibling(status.getFileName() + ".rejoin");
			Path tmp = status.resolveSibling(status.getFileName() + ".rejoin.tmp");
			Files.writeString(tmp, back.toString(), StandardCharsets.UTF_8);
			Files.move(tmp, out, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			LOG.info("Aerion: the launcher asked for a restart; closing the game to come back to {}", back);
			mc.stop();
		} catch (Exception e) {
			LOG.warn("Aerion: can't restart for the launcher: {}", e.toString());
		}
	}

	private static final java.util.Set<String> TOLD = new java.util.HashSet<>();

	/** A feature whose mixins were left out at start was switched on: it works after a restart. */
	private static void restartNotice() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		for (String f : MixinGate.skipped()) {
			if (TOLD.contains(f) || !HudConfig.bool(hud.feature(f), "enabled", false)) continue;
			TOLD.add(f);
			pl.aerion.mod.platform.Game.chat(net.minecraft.network.chat.Component.literal(
					"[Aerion] " + (Lang.get("aerion.feature." + f) != null ? Lang.tr("aerion.feature." + f) : Lang.tr("aerion.nav." + f)) + ": " + Lang.tr("aerion.hint.restart")));
		}
	}

	private static boolean statusFailed;

	private static void writeStatus() {
		try {
			Files.createDirectories(status.getParent());
			Path tmp = status.resolveSibling(status.getFileName() + ".tmp");
			// FPS, used heap and whether a world is open: the launcher's after-game summary.
			Minecraft mc = Minecraft.getInstance();
			Runtime rt = Runtime.getRuntime();
			long heapMb = (rt.totalMemory() - rt.freeMemory()) >> 20;
			String json = "{\"fps\":" + mc.getFps() + ",\"heapMb\":" + heapMb + ",\"heapMaxMb\":" + (rt.maxMemory() >> 20)
					+ ",\"inWorld\":" + (mc.level != null) + Cost.report() + ",\"time\":" + System.currentTimeMillis() + "}";
			Files.writeString(tmp, json, StandardCharsets.UTF_8);
			Files.move(tmp, status, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (Exception e) {
			if (!statusFailed) LOG.warn("Aerion UI: can't write {}: {}", status, e.toString());
			statusFailed = true;
		}
	}

	private static void reload() {
		try {
			long m = Files.getLastModifiedTime(file).toMillis();
			if (m == modified) return;
			modified = m;
			JsonObject o = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
			theme = Theme.parse(o);
			LOG.info("Aerion UI: theme \"{}\"", theme.name);
		} catch (Exception e) {
			if (modified != -1) LOG.warn("Aerion UI: can't read {}: {}", file, e.toString());
			modified = -1;
		}
	}
}
