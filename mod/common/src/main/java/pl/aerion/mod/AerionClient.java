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
		// Joined glass frames go through Fabric API's models (Sodium draws those too); the mod works
		// without it, then only that option has nothing to do.
		var loader = net.fabricmc.loader.api.FabricLoader.getInstance();
		if (loader.isModLoaded("fabric-renderer-api-v1") && loader.isModLoaded("fabric-model-loading-api-v1")) {
			try {
				pl.aerion.mod.platform.JoinedGlass.register();
				pl.aerion.mod.features.ClearGlass.joinable();
			} catch (LinkageError | RuntimeException e) {
				warnOnce("joined glass", e);
			}
		}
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
		Theme from = themeFrom, to = theme;
		if (from == null || to == null) return to;
		long now = System.nanoTime();
		float t = (now - themeAt) / THEME_FADE_NS;
		if (t >= 1f) {
			themeFrom = null;
			return to;
		}
		// Worked out again about every 8 ms, not on each of the many calls in a frame.
		if (blended == null || now - blendedAt > 8_000_000L) {
			// Slow in, slow out: the change is seen as a move from one look to the other.
			float c = Math.max(0f, t), e = c * c * c * (c * (c * 6 - 15) + 10);
			blended = Theme.between(from, to, e);
			blendedAt = now;
		}
		return blended;
	}

	/** A new theme fades in from the old one instead of jumping (when animations are on). */
	private static volatile Theme themeFrom;
	private static Theme blended;
	private static long themeAt, blendedAt;
	private static final float THEME_FADE_NS = 6e8f;

	/**
	 * Ask the launcher for another theme: it switches to it and writes the theme file again, which
	 * this mod then reads like any other change. Nothing happens while the launcher is closed.
	 */
	private static volatile long fastThemeUntil;

	public static void requestTheme(String id) {
		if (id == null || id.isEmpty()) return;
		ask("id", id);
	}

	/** Ask the launcher to add the theme in a code someone shared, and switch to it. */
	public static void requestThemeCode(String code) {
		if (code == null || code.isEmpty()) return;
		ask("code", code);
	}

	private static void ask(String key, String value) {
		if (file == null) return;
		fastThemeUntil = System.currentTimeMillis() + 4000;
		try {
			Path req = file.resolveSibling("theme-request.json");
			JsonObject o = new JsonObject();
			o.addProperty(key, value);
			Path tmp = file.resolveSibling("theme-request.json.tmp");
			Files.writeString(tmp, o.toString());
			Files.move(tmp, req, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
		} catch (Exception e) {
			LOG.warn("Aerion UI: can't ask the launcher for a theme ({}): {}", key, e.toString());
		}
	}

	/** HUD layout and features (defaults until the launcher has written hud.json). */
	public static HudConfig hud() {
		return hud;
	}

	/** One feature's settings in hud.json, or null before they are read. */
	public static com.google.gson.JsonObject feature(String id) {
		HudConfig cfg = hud;
		return cfg == null ? null : cfg.feature(id);
	}

	/** One feature's settings while it is switched on (features are off unless set), or null. */
	public static com.google.gson.JsonObject featureOn(String id) {
		com.google.gson.JsonObject f = feature(id);
		return HudConfig.enabled(f, false) ? f : null;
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
			pl.aerion.mod.hud.GuidePage.tick(Minecraft.getInstance());
		} catch (RuntimeException e) {
			warnOnce("guide", e);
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
			pl.aerion.mod.features.SaturationGuess.tick(Minecraft.getInstance());
		} catch (RuntimeException e) {
			warnOnce("saturation-guess", e);
		}
		try {
			pl.aerion.mod.features.GameMods.tick();
		} catch (RuntimeException e) {
			warnOnce("game-mods", e);
		}
		try {
			pl.aerion.mod.features.GameChat.tick();
			pl.aerion.mod.features.FriendsKey.tick(Minecraft.getInstance());
		} catch (RuntimeException e) {
			warnOnce("game-chat", e);
		}
		try {
			pl.aerion.mod.features.Handover.tick();
			pl.aerion.mod.features.Takeover.tick();
		} catch (RuntimeException e) {
			warnOnce("handover", e);
		}
		try {
			Host.tick(Minecraft.getInstance());
		} catch (RuntimeException e) {
			warnOnce("host", e);
		}
		try {
			MenuPicture.tick(Minecraft.getInstance());
			MenuShots.tick(Minecraft.getInstance());
		} catch (RuntimeException e) {
			warnOnce("menu-picture", e);
		}
		// Just after a theme was picked in the game the file is watched every tick, so the fade starts at once.
		if (file != null && System.currentTimeMillis() < fastThemeUntil) reload();
		if (++ticks % 20 != 0) return;
		if (file != null) reload();
		if (hudFile != null) reloadHud();
		Badges.reload();
		Cost.second();
		restartNotice();
		try {
			pl.aerion.mod.hud.Profiles.tick(hud);
		} catch (RuntimeException e) {
			warnOnce("profiles", e);
		}
		// While another game takes over, the file is that one's.
		if (status != null && !pl.aerion.mod.features.Handover.waiting()) {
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
		} catch (Exception e) {
			LOG.warn("Aerion: can't restart for the launcher: {}", e.toString());
			return;
		}
		closeAndComeBack(false);
	}

	/**
	 * Whether the launcher that started this game brings it back after {@link #restartAndReturn}
	 * (launchers from 1.5.0 say so with {@code -Daerion.relaunch=1}; older ones would only see
	 * the game close).
	 */
	public static boolean canRelaunch() {
		return status != null && "1".equals(System.getProperty("aerion.relaunch"));
	}

	/**
	 * The player asked from the game to start it again and come back to the same world or server
	 * (mods or a feature's mixins need it). Where the launcher can, this game stays open until the
	 * next one is ready ({@link pl.aerion.mod.features.Handover}).
	 */
	public static void restartAndReturn() {
		restartAndReturn(false);
	}

	/** As {@link #restartAndReturn()}; `forAccount`: the game starts again with another account. */
	public static void restartAndReturn(boolean forAccount) {
		if (!canRelaunch()) return;
		if (pl.aerion.mod.features.GameMods.available()) pl.aerion.mod.features.Handover.begin(forAccount);
		else closeAndReturn();
	}

	/** Closes the game with a save and lets the launcher start it again into the same place. */
	public static void closeAndReturn() {
		closeAndComeBack(true);
	}

	/** The launcher waits for news: not only with the next second. */
	public static void reportNow() {
		if (status != null && !pl.aerion.mod.features.Handover.waiting()) writeStatus();
	}

	/** A file beside the status file, or null without a launcher. */
	public static Path statusSibling(String suffix) {
		return status == null ? null : status.resolveSibling(status.getFileName() + "." + suffix);
	}

	/** The place noted last: a second try from the menu still comes back to it. */
	private static JsonObject lastPlace = new JsonObject();

	/** Writes down the world or server the player is in, for the launcher to go there. */
	public static JsonObject notePlace() throws java.io.IOException {
		Minecraft mc = Minecraft.getInstance();
		JsonObject back = new JsonObject();
		var server = mc.getSingleplayerServer();
		if (server != null) {
			Path world = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
			if (world.getFileName() != null) back.addProperty("world", world.getFileName().toString());
		} else if (mc.getCurrentServer() instanceof net.minecraft.client.multiplayer.ServerData joined && mc.level != null) {
			back.addProperty("server", joined.ip);
		}
		if (mc.level == null) back = lastPlace;
		lastPlace = back;
		Path out = status.resolveSibling(status.getFileName() + ".rejoin");
		Path tmp = status.resolveSibling(status.getFileName() + ".rejoin.tmp");
		Files.writeString(tmp, back.toString(), StandardCharsets.UTF_8);
		Files.move(tmp, out, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		return back;
	}

	/**
	 * Notes where the player is (the world's folder or the server) for the launcher to come
	 * straight back there, and closes the game the normal way, which saves the world first, as
	 * closing the window does. {@code relaunch}: the game asked, so the launcher is told to start
	 * it again by a file of its own.
	 */
	private static void closeAndComeBack(boolean relaunch) {
		try {
			JsonObject back = notePlace();
			if (relaunch) Files.writeString(status.resolveSibling(status.getFileName() + ".relaunch"), "", StandardCharsets.UTF_8);
			LOG.info("Aerion: closing the game for a restart ({}), coming back to {}", relaunch ? "asked in the game" : "asked by the launcher", back);
			Minecraft.getInstance().stop();
		} catch (Exception e) {
			LOG.warn("Aerion: can't restart: {}", e.toString());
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

	/** Loaded: the loading screen is gone and a world or a menu shows. */
	private static boolean started(Minecraft mc) {
		return !pl.aerion.mod.features.Takeover.hidden() && !pl.aerion.mod.platform.Game.loading() && (mc.level != null || pl.aerion.mod.platform.Game.screen() != null);
	}

	private static void writeStatus() {
		try {
			Files.createDirectories(status.getParent());
			Path tmp = status.resolveSibling(status.getFileName() + ".tmp");
			// FPS (and what holds it down), used heap and whether a world is open: the launcher's after-game summary.
			Minecraft mc = Minecraft.getInstance();
			Runtime rt = Runtime.getRuntime();
			long heapMb = (rt.totalMemory() - rt.freeMemory()) >> 20;
			String json = "{\"fps\":" + mc.getFps() + ",\"heapMb\":" + heapMb + ",\"heapMaxMb\":" + (rt.maxMemory() >> 20)
					+ ",\"inWorld\":" + (mc.level != null && mc.player != null && !pl.aerion.mod.features.Takeover.hidden()) + ",\"started\":" + started(mc)
					+ ",\"held\":" + pl.aerion.mod.features.FrameLimit.held() + ",\"fpsMax\":" + pl.aerion.mod.features.FrameLimit.ceiling() + Cost.report() + ",\"time\":" + System.currentTimeMillis() + "}";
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
			Theme next = Theme.parse(o), shown = theme();
			if (shown != null && next.animations) {
				themeFrom = shown;
				blended = null;
				themeAt = System.nanoTime();
			} else {
				themeFrom = null;
			}
			theme = next;
			LOG.info("Aerion UI: theme \"{}\"", theme.name);
		} catch (Exception e) {
			if (modified != -1) LOG.warn("Aerion UI: can't read {}: {}", file, e.toString());
			modified = -1;
		}
	}
}
