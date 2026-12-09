package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;

/** The names above players and mobs: their size, the dark box behind them, a text shadow. */
public final class NameTags {
	private NameTags() {}

	private static JsonObject on() {
		return AerionClient.featureOn("nameTags");
	}

	/** How much bigger the names are (1 = the game's size). */
	public static float scale() {
		JsonObject f = on();
		return f == null ? 1f : HudConfig.number(f, "scale", 100, 50, 200) / 100f;
	}

	/** How far up a bigger name moves, so it grows away from the head (blocks). */
	public static float lift(float scale) {
		return (scale - 1f) * 9f * 0.025f;
	}

	/** The box's opacity (0–1); the game's own value while the feature is off. */
	public static float background(float game) {
		JsonObject f = on();
		return f == null ? game : HudConfig.number(f, "background", 25, 0, 100) / 100f;
	}

	public static boolean shadow() {
		JsonObject f = on();
		return f != null && HudConfig.flag(f, "shadow", false);
	}
}
