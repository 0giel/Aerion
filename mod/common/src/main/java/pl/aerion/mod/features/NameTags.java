package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Game;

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

	/**
	 * The name in the chosen colour. Parts with a colour of their own (teams, ranks) keep it unless
	 * "recolour those too" is on; white is the game's own and changes nothing.
	 */
	public static Component colored(Component name) {
		JsonObject f = on();
		if (f == null || name == null) return name;
		String chosen = HudConfig.opt(f, "color", "#ffffff");
		boolean all = HudConfig.flag(f, "recolor", false);
		if (!all && chosen.equalsIgnoreCase("#ffffff")) return name;
		TextColor color = TextColor.fromRgb(Chroma.parse(chosen, 0xFFFFFFFF) & 0xFFFFFF);
		if (!all) return Component.empty().withStyle(Style.EMPTY.withColor(color)).append(name);
		MutableComponent out = Component.empty();
		Game.eachPart(name, (style, text) -> out.append(Component.literal(text).setStyle(style.withColor(color))));
		return out;
	}

	/** The box behind the name: the chosen colour with the opacity it was given. */
	public static int boxColor(int argb) {
		JsonObject f = on();
		if (f == null || argb >>> 24 == 0) return argb;
		return argb & 0xFF000000 | Chroma.parse(HudConfig.opt(f, "backgroundColor", "#000000"), 0) & 0xFFFFFF;
	}
}
