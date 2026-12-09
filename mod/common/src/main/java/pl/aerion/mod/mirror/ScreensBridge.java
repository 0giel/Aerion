package pl.aerion.mod.mirror;

import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Cost;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.EditorScreen;
import pl.aerion.mod.platform.Game;
import pl.aerion.screens.client.Screens;

/**
 * Windows in the world live in Aerion Screens (its own mod, carried inside this one). Here Aerion
 * gives it its settings (hud.json, which the launcher writes too), its menus in the launcher's look
 * and its cost meter, so nothing changes for Aerion players.
 */
public final class ScreensBridge {
	private ScreensBridge() {}

	/** The least Aerion Screens API this mod knows how to use. */
	private static final int NEEDS = 1;

	private static boolean food;

	/** The saturation a server with Aerion Screens sent, or NaN (no such server, or an older Aerion Screens). */
	public static float saturation() {
		if (!food) return Float.NaN;
		try {
			return Screens.saturation;
		} catch (LinkageError e) {
			food = false;
			return Float.NaN;
		}
	}

	/**
	 * The API of the Aerion Screens that is loaded, read while the game runs: {@code Screens.API} is
	 * a constant, so the compiler would put this build's own number here, not that of an older copy
	 * a player keeps in mods/.
	 */
	private static int api() {
		try {
			return Screens.class.getField("API").getInt(null);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return 0;
		}
	}

	public static void install() {
		if (!FabricLoader.getInstance().isModLoaded("aerion_screens")) return;
		try {
			int api = api();
			if (api < NEEDS) {
				AerionClient.LOG.warn("Aerion: Aerion Screens is too old here (API {}), its own menus stay", api);
				return;
			}
			food = api >= 2;
			Screens.settings = new Settings();
			Screens.ui = new Screens.Ui() {
				@Override
				public void openPicker() {
					Game.setScreen(new EditorScreen(new MirrorsPage(), null));
				}

				@Override
				public void openTyping(long window, String title) {
					Game.setScreen(new EditorScreen(new TypePage(window, title), null));
				}
			};
			Screens.cost = new Screens.Cost() {
				@Override
				public void frame(long startedNanos) {
					Cost.part("mirrors").add(startedNanos);
				}

				@Override
				public void background(long nanos) {
					Cost.background(nanos);
				}
			};
		} catch (LinkageError e) {
			// An Aerion Screens this mod doesn't fit: it keeps working on its own.
			AerionClient.LOG.warn("Aerion: Aerion Screens couldn't be joined: {}", e.toString());
		}
	}

	/** The "mirrors" feature in hud.json: enabled, and its options. */
	private static final class Settings implements Screens.Settings {
		private static JsonObject feature() {
			return AerionClient.feature("mirrors");
		}

		@Override
		public String opt(String key, String fallback) {
			JsonObject f = feature();
			return f == null ? fallback : HudConfig.opt(f, key, fallback);
		}

		@Override
		public void set(String key, String value) {
			JsonObject f = feature();
			if (f == null) return;
			JsonObject options = f.get("options") instanceof JsonObject o ? o : new JsonObject();
			f.add("options", options);
			options.addProperty(key, value);
			AerionClient.saveHud();
		}

		@Override
		public boolean enabled() {
			return HudConfig.bool(feature(), "enabled", false);
		}

		@Override
		public void setEnabled(boolean on) {
			JsonObject f = feature();
			if (f == null) return;
			f.addProperty("enabled", on);
			AerionClient.saveHud();
		}

		@Override
		public int accent() {
			return AerionClient.theme() != null ? AerionClient.theme().accent : 0xFF7AA2FF;
		}
	}
}
