package pl.aerion.mod;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Colours of the launcher theme, as ARGB ints, resolved by the launcher into theme.json. */
public final class Theme {
	public final String name;
	/** The launcher's id of this theme ("" from launchers before 1.2.1). */
	public final String id;
	/** Every theme the player has, to pick one from the game's menu (empty when not sent). */
	public final java.util.List<Choice> choices;
	/** This theme as a code to share (`aerion1:…`), or null from launchers that don't take codes. */
	public final String code;

	/** A theme offered in the menu: its id, name and the colours of its tile. */
	public record Choice(String id, String name, int bg, int surface, int accent) {}
	public final boolean light;
	public final int bg;
	public final int surface;
	public final int surface2;
	public final int border;
	public final int text;
	public final int textMuted;
	public final int accent;
	public final int accentText;
	/** Background from top to bottom (at least one colour). */
	public final int[] gradient;
	/** Corner radius in GUI pixels. */
	public final int radius;
	/** Player choices in the launcher (Settings → Appearance → In game). */
	public final boolean colors;
	/** `sparkles`, `dust`, `snow` or `none`. */
	public final String particles;
	public final boolean logo;
	/** Springy menus and fading modules (the theme's `motion.effects`); hud.json may override. */
	public final boolean animations;
	/** The launcher background's picture (absolute path, PNG/JPEG/GIF) for the menus, or null. */
	public final String backgroundFile;
	/** How much that picture is darkened, 0–1. */
	public final float backgroundDim;

	private Theme(JsonObject o) {
		name = str(o, "name", "Aerion");
		light = "light".equals(str(o, "base", "dark"));
		bg = color(str(o, "bg", null), 0xFF101218);
		surface = color(str(o, "surface", null), 0xFF181B22);
		surface2 = color(str(o, "surface2", null), 0xFF20242C);
		border = color(str(o, "border", null), 0x14FFFFFF);
		text = color(str(o, "text", null), 0xFFE9ECF2);
		textMuted = color(str(o, "textMuted", null), 0xFFA3A9B6);
		accent = color(str(o, "accent", null), 0xFF7AA2FF);
		accentText = color(str(o, "accentText", null), 0xFF0B1020);
		int[] stops = new int[0];
		if (o.get("gradient") instanceof JsonArray a) {
			stops = new int[a.size()];
			for (int i = 0; i < a.size(); i++) stops[i] = color(a.get(i).getAsString(), bg);
		}
		gradient = stops.length > 0 ? stops : new int[] {bg};
		// CSS pixels on a ~3× scaled GUI.
		radius = Math.max(1, Math.round((o.has("radius") ? o.get("radius").getAsInt() : 10) / 3.5f));
		colors = bool(o, "colors");
		animations = bool(o, "animations");
		particles = str(o, "particles", "none");
		logo = bool(o, "logo");
		backgroundFile = str(o, "backgroundFile", null);
		float dim;
		try {
			dim = o.has("backgroundDim") ? o.get("backgroundDim").getAsFloat() : 0f;
		} catch (RuntimeException e) {
			dim = 0f;
		}
		backgroundDim = dim;
		id = str(o, "id", "");
		String shared = str(o, "code", null);
		code = shared != null && shared.startsWith("aerion1:") ? shared : null;
		java.util.List<Choice> list = new java.util.ArrayList<>();
		try {
			if (o.has("choices")) {
				for (var e : o.getAsJsonArray("choices")) {
					JsonObject c = e.getAsJsonObject();
					list.add(new Choice(str(c, "id", ""), str(c, "name", "?"), color(str(c, "bg", null), 0xFF101010),
							color(str(c, "surface", null), 0xFF202020), color(str(c, "accent", null), 0xFF7AA2FF)));
				}
			}
		} catch (RuntimeException e) {
			list.clear();
		}
		choices = java.util.List.copyOf(list);
	}

	/** Halfway between two themes (`t` 0 = `a`, 1 = `b`): colours mixed, everything else from `b`. */
	private Theme(Theme a, Theme b, float t) {
		name = b.name;
		id = b.id;
		choices = b.choices;
		code = b.code;
		light = b.light;
		bg = Colors.mix(a.bg, b.bg, t);
		surface = Colors.mix(a.surface, b.surface, t);
		surface2 = Colors.mix(a.surface2, b.surface2, t);
		border = Colors.mix(a.border, b.border, t);
		text = Colors.mix(a.text, b.text, t);
		textMuted = Colors.mix(a.textMuted, b.textMuted, t);
		accent = Colors.mix(a.accent, b.accent, t);
		accentText = Colors.mix(a.accentText, b.accentText, t);
		int n = Math.max(a.gradient.length, b.gradient.length);
		gradient = new int[n];
		for (int i = 0; i < n; i++) gradient[i] = Colors.mix(a.gradient[Math.min(i, a.gradient.length - 1)], b.gradient[Math.min(i, b.gradient.length - 1)], t);
		radius = b.radius;
		colors = b.colors;
		particles = b.particles;
		logo = b.logo;
		animations = b.animations;
		backgroundFile = b.backgroundFile;
		backgroundDim = b.backgroundDim;
	}

	public static Theme between(Theme a, Theme b, float t) {
		return new Theme(a, b, t);
	}

	public static Theme parse(JsonObject o) {
		return new Theme(o);
	}

	/** Missing flags (themes written before they existed) count as on. */
	private static boolean bool(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e == null || !e.isJsonPrimitive() || e.getAsBoolean();
	}

	private static String str(JsonObject o, String key, String fallback) {
		JsonElement e = o.get(key);
		return e != null && e.isJsonPrimitive() ? e.getAsString() : fallback;
	}

	/** `#rgb`, `#rrggbb` or `#rrggbbaa` → ARGB. */
	public static int color(String hex, int fallback) {
		if (hex == null || !hex.startsWith("#")) return fallback;
		String h = hex.substring(1);
		try {
			if (h.length() == 3) {
				h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
			}
			if (h.length() == 6) return 0xFF000000 | Integer.parseInt(h, 16);
			if (h.length() == 8) {
				long v = Long.parseLong(h, 16);
				return (int) (((v & 0xFF) << 24) | (v >>> 8));
			}
		} catch (NumberFormatException ignored) {
			// fall through
		}
		return fallback;
	}
}
