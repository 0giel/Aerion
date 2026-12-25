package pl.aerion.mod.title;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Streamer;
import pl.aerion.mod.hud.MenuColors;
import pl.aerion.mod.platform.Gfx;

/**
 * How the title screen's island and the buttons on it look. The buttons are real ones, drawn from the
 * game's button drawing ({@code AbstractButtonMixin}); with the vanilla look they are left to the game.
 */
public final class IslandParts {
	private IslandParts() {}

	private static final float TEXT = 8.5f, NAME = 9f, SMALL = 6.5f;

	private static int fade(int color, float alpha) {
		return Colors.alpha(color, Math.round(((color >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, alpha))));
	}

	/** The panel as the Aerion menu's pieces are. */
	static void panel(Gfx g, MenuColors c, int x, int y, int w, int h, float alpha) {
		float before = Draw.corners;
		Draw.corners = c.corners();
		if (alpha > 0.98f) Draw.shadow(g, x, y, w, h, 6);
		int lit = Colors.mix(c.surface(), c.text(), 0.03f);
		Draw.roundedGradient(g, x, y, w, h, 6, fade(Colors.alpha(lit, Math.max(0, c.glass() - 0x10)), alpha), fade(Colors.alpha(c.surface(), Math.min(0xFF, c.glass() + 0x10)), alpha));
		Draw.control(g, x, y, w, h, 6, fade(c.line(), alpha), 0);
		Draw.corners = before;
	}

	static void heading(Gfx g, MenuColors c, String s, int x, int cy, int w, float alpha) {
		write(g, s, x + 2, cy, SMALL, fade(c.muted(), alpha), w);
	}

	static void divider(Gfx g, MenuColors c, int x, int y, int w, float alpha) {
		Draw.hline(g, x, y, w, fade(Colors.alpha(c.line(), 0x80), alpha));
	}

	/** In streamer mode a server is only that. */
	static String name(RecentPlay.Entry e) {
		return e.server() && Streamer.hidesServer() ? Lang.tr("aerion.streamer.server") : e.name();
	}

	private static String detail(RecentPlay.Entry e) {
		String ago = Lang.ago(e.at());
		return e.detail().isEmpty() ? ago : e.detail() + " · " + ago;
	}

	/** Whether a button stands on an island. */
	public static boolean has(AbstractWidget b) {
		return TitleIsland.part(b) != null;
	}

	/** Draws a button of the island, lit by `k` (0..1); false when it isn't on one. */
	public static boolean body(Gfx g, AbstractWidget b, float k, int a) {
		TitleIsland.Part part = TitleIsland.part(b);
		if (part == null) return false;
		MenuColors c = MenuColors.now(AerionClient.theme());
		float alpha = a / 255f;
		int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight();
		float before = Draw.corners;
		Draw.corners = c.corners();
		if (part.kind() == TitleIsland.Kind.CONTINUE) {
			// The one loud button, standing on its darker edge like the menu's.
			int color = Colors.mix(c.accent(), 0xFFFFFFFF, 0.12f * k);
			Draw.rounded(g, x, y, w, h, 4, fade(Colors.mix(color, 0xFF000000, 0.22f), alpha));
			Draw.rounded(g, x, y, w, h - 2, 4, fade(color, alpha));
		} else {
			int color = b.active ? Colors.mix(Colors.mix(c.tile(), c.control(), 0.45f), Colors.mix(c.control(), c.accent(), 0.18f), k) : Colors.alpha(c.tile(), 0x60);
			Draw.rounded(g, x, y, w, h, 3, fade(color, alpha));
			if (k > 0.02f) {
				// A bar of the accent grows from the middle of the left edge, as on the other buttons.
				int half = Math.round((h / 2f - 4f) * k), cy = y + h / 2;
				g.fill(x + 1, cy - half, x + 2, cy + half, fade(Colors.alpha(c.accent(), Math.round(255 * k)), alpha));
			}
		}
		Draw.corners = before;
		return true;
	}

	/** Its text, with the icon or picture in front; false when it isn't on an island. */
	public static boolean label(Gfx g, AbstractWidget b, int a) {
		TitleIsland.Part part = TitleIsland.part(b);
		if (part == null) return false;
		MenuColors c = MenuColors.now(AerionClient.theme());
		float alpha = a / 255f, mid = b.getY() + b.getHeight() / 2f;
		int x = b.getX(), y = b.getY(), w = b.getWidth();
		if (part.kind() == TitleIsland.Kind.ROW) {
			int color = fade(b.active ? c.text() : c.muted(), alpha);
			Icons.draw(g, part.icon(), x + 7, mid - 5, 10, fade(b.active && b.isHovered() ? c.accent() : c.muted(), alpha));
			write(g, b.getMessage().getString(), x + 24, mid, TEXT, color, w - 30);
			return true;
		}
		RecentPlay.Entry e = part.island().entry(part.slot());
		if (e == null) return true;
		if (part.kind() == TitleIsland.Kind.CONTINUE) {
			int ink = fade(c.accentText(), alpha), size = b.getHeight() - 8;
			picture(g, e, x + 3, y + 3, size, ink, alpha);
			int tx = x + size + 9, room = w - size - 9 - 18;
			write(g, Lang.tr("aerion.title.continue"), tx, y + 7, SMALL, fade(Colors.alpha(c.accentText(), 0xD0), alpha), room);
			write(g, name(e), tx, y + 16.5f, NAME, ink, room);
			// Lower than the arrow, so it may go on under it.
			write(g, detail(e), tx, y + 26, SMALL, fade(Colors.alpha(c.accentText(), 0xD0), alpha), room + 13);
			Icons.draw(g, "play", x + w - 16, y + (b.getHeight() - 2) / 2f - 5, 10, ink);
			return true;
		}
		picture(g, e, x + 3, y + 3, b.getHeight() - 6, fade(c.muted(), alpha), alpha);
		String ago = Lang.ago(e.at());
		int agoW = Math.round(Txt.width(ago, SMALL));
		write(g, name(e), x + b.getHeight() + 2, mid, 7.5f, fade(c.text(), alpha), w - b.getHeight() - agoW - 12);
		write(g, ago, x + w - 5 - agoW, mid, SMALL, fade(c.muted(), alpha), agoW + 2);
		return true;
	}

	/** The world's or server's own picture, or an icon saying which of them it is. */
	private static void picture(Gfx g, RecentPlay.Entry e, int x, int y, int size, int ink, float alpha) {
		Identifier id = TitleIsland.picture(e);
		if (id != null) g.texture(id, x, y, size, size, RecentPlay.PICTURE, RecentPlay.PICTURE, fade(0xFFFFFFFF, alpha));
		else {
			Draw.rounded(g, x, y, size, size, 3, fade(0x30000000, alpha));
			Icons.draw(g, e.server() ? "server" : "minimap", x + size * 0.2f, y + size * 0.2f, size * 0.6f, ink);
		}
	}

	/** One line, cut to the room it has. */
	private static void write(Gfx g, String s, float x, float cy, float size, int color, int room) {
		if (((color >>> 24) & 0xFF) >= 5) Txt.draw(g, Txt.fit(s, room, size), x, cy, size, color);
	}
}
