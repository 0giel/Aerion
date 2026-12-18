package pl.aerion.mod;

import pl.aerion.mod.hud.HudConfig;

/**
 * The game's themed buttons in the menu look (menus feature, `look`, the same choice as the
 * Aerion menu's): from the theme, glass, solid, blocky or neon. A change fades over a short time.
 */
public final class ButtonLook {
	private ButtonLook() {}

	/**
	 * A button's colours: body at rest and under the pointer, edge at rest and under the pointer,
	 * how opaque the body is at rest and lit (0..1), and the corner radius.
	 */
	public record Palette(int rest, int lit, int edge, int edgeLit, float shown, float shownLit, float radius) {
		public int body(float k, int a) {
			return Colors.alpha(Colors.forWhiteText(Colors.mix(rest, lit, k)), Math.round(a * (shown + (shownLit - shown) * k)));
		}

		public int edge(float k, int a) {
			int c = Colors.mix(edge, edgeLit, k);
			return Colors.alpha(c, Math.round(a * ((c >>> 24) & 0xFF) / 255f));
		}

		public int corners() {
			return Math.round(radius);
		}
	}

	private static final float FADE_S = 0.45f;
	private static String shownLook;
	private static Palette from, last;
	private static long at;

	public static String look() {
		return MenuLook.look();
	}

	/** This frame's colours for the buttons in theme `t`. */
	public static Palette of(Theme t) {
		String look = look();
		Palette to = palette(look, t);
		long now = System.nanoTime();
		// A new look or colour fades from what was on screen.
		String key = look + MenuLook.buttonColor();
		if (shownLook == null) shownLook = key;
		if (!key.equals(shownLook)) {
			from = from != null && (now - at) / 1e9f < FADE_S ? between(from, last, progress(now)) : last != null ? last : to;
			shownLook = key;
			at = now;
		}
		if (from == null || !Motion.on()) return last = to;
		float p = progress(now);
		if (p >= 1f) {
			from = null;
			return last = to;
		}
		return last = between(from, to, p);
	}

	private static float progress(long now) {
		return Motion.smooth(Math.min(1f, (now - at) / 1e9f / FADE_S));
	}

	private static Palette between(Palette a, Palette b, float t) {
		return new Palette(Colors.mix(a.rest, b.rest, t), Colors.mix(a.lit, b.lit, t), Colors.mix(a.edge, b.edge, t), Colors.mix(a.edgeLit, b.edgeLit, t),
				a.shown + (b.shown - a.shown) * t, a.shownLit + (b.shownLit - a.shownLit) * t, a.radius + (b.radius - a.radius) * t);
	}

	/** The buttons' colour: the one picked in the Look panel, or the theme's accent. */
	public static int accent(Theme t) {
		String c = MenuLook.buttonColor();
		return "theme".equals(c) ? t.accent : 0xFF000000 | Theme.color(c, t.accent);
	}

	private static Palette palette(String look, Theme t) {
		int s = t.surface2, acc = accent(t);
		// A colour of their own shows clearly in the body; the theme's stays a hint.
		boolean own = !"theme".equals(MenuLook.buttonColor());
		float tint = own ? 2.6f : 1f, lift = own ? 1.75f : 1f;
		return switch (look) {
			case "lookSolid" -> new Palette(Colors.mix(s, acc, 0.12f * tint), Colors.mix(s, acc, 0.35f * lift), Colors.mix(s, acc, 0.4f), acc, 1f, 1f, t.radius);
			case "lookGlass" -> new Palette(Colors.mix(s, acc, 0.08f * tint), Colors.mix(s, acc, 0.3f * lift),
					Colors.alpha(Colors.mix(s, 0xFFFFFFFF, 0.4f), 0x99), acc, 0.42f, 0.62f, t.radius);
			// The game's own grey: square, with a black edge that turns white under the pointer.
			case "lookBlocky" -> new Palette(0xFF4A4A4A, Colors.mix(0xFF5C5C5C, acc, 0.2f), 0xFF000000, 0xFFFFFFFF, 1f, 1f, 0f);
			case "lookNeon" -> {
				int dark = Colors.mix(t.surface, 0xFF000000, 0.45f);
				yield new Palette(Colors.mix(dark, acc, 0.08f), Colors.mix(dark, acc, 0.25f), acc, Colors.mix(acc, 0xFFFFFFFF, 0.4f), 0.9f, 1f, t.radius);
			}
			default -> new Palette(Colors.mix(s, acc, 0.12f * tint), Colors.mix(s, acc, 0.35f * lift), Colors.mix(s, acc, 0.4f), acc, 0.92f, 1f, t.radius);
		};
	}

	/** How much the buttons are Aerion's now (1) or the game's (0); eased while that changes. */
	private static Boolean styledOn;
	private static float styledFrom, styledNow;
	private static long styledAt;

	public static float styled() {
		boolean on = AerionClient.colors() != null && MenuLook.buttons();
		long now = System.nanoTime();
		if (styledOn == null) {
			styledOn = on;
			styledNow = on ? 1f : 0f;
			return styledNow;
		}
		if (on != styledOn) {
			styledOn = on;
			styledFrom = styledNow;
			styledAt = now;
		}
		float target = on ? 1f : 0f;
		if (styledNow == target) return target;
		float p = Motion.on() ? Math.min(1f, (now - styledAt) / 1e9f / FADE_S) : 1f;
		styledNow = p >= 1f ? target : styledFrom + (target - styledFrom) * Motion.smooth(p);
		return styledNow;
	}
}
