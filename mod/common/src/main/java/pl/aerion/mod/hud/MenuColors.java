package pl.aerion.mod.hud;

import pl.aerion.mod.Colors;
import pl.aerion.mod.Theme;

/** The Aerion menu's colours, for what is drawn in its style outside of it too (the title screen's island). */
public record MenuColors(int surface, int tile, int control, int line, int text, int muted, int accent, int accentText, int glass, float corners) {
	/** The theme's colours before the look: surface, sidebar, tile, control, line, track, text, muted. */
	static int[] base(Theme t) {
		int text = t != null ? t.text : 0xFFFFFFFF, muted = t != null ? t.textMuted : 0xFFAAAAAA;
		int surface = Colors.alpha(t != null ? t.surface : 0xFF1A1A1A, 0xFF);
		return new int[] {surface, Colors.mix(surface, 0xFF000000, t != null && t.light ? 0.04f : 0.18f), Colors.mix(surface, text, 0.05f), Colors.mix(surface, text, 0.09f),
			Colors.mix(surface, text, 0.14f), Colors.mix(surface, text, 0.2f), text, muted};
	}

	static int accent(Theme t) {
		return t != null ? t.accent : 0xFF7AA2FF;
	}

	/** In the look the player picked. */
	public static MenuColors now(Theme t) {
		int accent = accent(t);
		int[] p = MenuBase.lookPalette(MenuBase.menuLook(), base(t), accent);
		return new MenuColors(p[0], p[2], p[3], p[4], p[6], p[7], accent, t != null ? t.accentText : 0xFF111111, p[8], p[9] / 1000f);
	}
}
