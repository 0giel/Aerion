package pl.aerion.mod.title;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Motion;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Streamer;
import pl.aerion.mod.hud.MenuColors;
import pl.aerion.mod.platform.Gfx;
import pl.aerion.mod.platform.Textures;

/**
 * How the title screen's layouts look. The widgets are real buttons, drawn from the game's button drawing
 * ({@code AbstractButtonMixin}): cards and "Continue" always here, the others get an icon before their
 * text, and with the vanilla look stay the game's.
 */
public final class TitleParts {
	private TitleParts() {}

	private static final float TEXT = 8.5f, SMALL = 6.5f, SMALLEST = 7f;
	private static final int WHITE = 0xFFFFFFFF, PALE = 0xFFE4E4EA, RADIUS = 5;

	private static int fade(int color, float alpha) {
		return Colors.alpha(color, Math.round(((color >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, alpha))));
	}

	/** In streamer mode a server is only that. */
	static String name(RecentPlay.Entry e) {
		return e.server() && Streamer.hidesServer() ? Lang.tr("aerion.streamer.server") : e.name();
	}

	private static String detail(RecentPlay.Entry e) {
		return (e.server() ? Lang.tr("aerion.title.server") : e.detail()) + " · " + Lang.ago(e.at());
	}

	/** Whether a button belongs to one of the layouts. */
	public static boolean has(AbstractWidget b) {
		return TitleMenu.part(b) != null;
	}

	// --- what is under the buttons ---------------------------------------------------------------

	static void heading(Gfx g, String s, int x, int cy, float alpha) {
		shadowed(g, s, x, cy, 9.5f, WHITE, alpha, 400);
	}

	private static final Identifier SHADE = Identifier.fromNamespaceAndPath("aerion", "title_shade");
	private static boolean shadeMade;

	/** A dark cloud without edges behind the middle, so text on any background can be read. */
	static void softShade(Gfx g, int cx, int cy, int w, int h, float alpha) {
		int n = 64;
		if (!shadeMade) {
			int[] px = new int[n * n];
			for (int i = 0; i < px.length; i++) {
				double dx = (i % n + 0.5) / n * 2 - 1, dy = (i / n + 0.5) / n * 2 - 1, d = Math.min(1, Math.sqrt(dx * dx + dy * dy));
				px[i] = (int) Math.round(255 * Math.pow(Math.cos(d * Math.PI / 2), 1.8)) << 24;
			}
			Textures.registerSmooth(SHADE, n, n, px);
			shadeMade = true;
		}
		g.texture(SHADE, cx - w, cy - h / 2, 2 * w, h, n, n, fade(0x6CFFFFFF, alpha));
	}

	// --- buttons ---------------------------------------------------------------------------------

	/** Draws a card or "Continue" with all that is on it; false for any other button. */
	public static boolean body(Gfx g, AbstractWidget b) {
		TitleMenu.Part part = TitleMenu.part(b);
		if (part == null || part.kind == TitleMenu.Kind.BUTTON) return false;
		MenuColors c = MenuColors.now(AerionClient.theme());
		float before = Draw.corners;
		Draw.corners = c.corners();
		if (part.kind == TitleMenu.Kind.CARD) card(g, b, part, c, light(part, b.isHovered() || b.isFocused()));
		else resume(g, b, part, c, light(part, b.isHovered() || b.isFocused()));
		Draw.corners = before;
		return true;
	}

	/** The pointer's light, easing in and out. */
	private static float light(TitleMenu.Part part, boolean on) {
		long now = System.nanoTime();
		float dt = part.last == 0 ? 0f : Math.min(0.1f, (now - part.last) / 1e9f), to = on ? 1f : 0f;
		part.last = now;
		part.lit = Motion.on() ? part.lit + Math.max(-dt / 0.13f, Math.min(dt / 0.13f, to - part.lit)) : to;
		return Motion.smooth(part.lit);
	}

	private static void card(Gfx g, AbstractWidget b, TitleMenu.Part part, MenuColors c, float k) {
		RecentPlay.Entry e = part.menu.entry(part.slot);
		boolean first = part.slot == 0;
		float alpha = b.getAlpha();
		int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight();
		picture(g, e, x, y, w, h, RADIUS, true, c, alpha);
		if (k > 0.01f) Draw.rounded(g, x, y, w, h, RADIUS, fade(0x1CFFFFFF, alpha * k));
		int edge = first ? c.accent() : Colors.mix(0x50FFFFFF, c.accent(), k);
		if (first) Draw.control(g, x - 1, y - 1, w + 2, h + 2, RADIUS + 1, fade(edge, alpha), 0, 2);
		else Draw.control(g, x, y, w, h, RADIUS, fade(edge, alpha), 0);
		int disc = first ? 20 : 0, room = w - 14 - (first ? disc + 6 : 0);
		String name = e == null ? Lang.tr("aerion.title.first") : name(e), detail = e == null ? Lang.tr("aerion.title.firstHint") : detail(e);
		// When it is too long, the time alone says more than half of both.
		if (e != null && Txt.width(detail, SMALL) > room) detail = Lang.ago(e.at());
		float size = first ? 10f : TEXT;
		shadowed(g, name, x + 7, y + h - 19, shrunk(name, room, size, size * 0.8f), WHITE, alpha, room);
		shadowed(g, detail, x + 7, y + h - 8, SMALL, PALE, alpha, room);
		if (first) {
			int dx = x + w - disc - 7, dy = y + h - disc - 6;
			Draw.rounded(g, dx, dy, disc, disc, disc / 2, fade(Colors.mix(c.accent(), WHITE, 0.14f * k), alpha));
			Icons.draw(g, "play", dx + 5.5f, dy + 5, 10, fade(c.accentText(), alpha));
		}
	}

	/** "Continue" in the middle layout: the one loud button, standing on its darker edge like the menu's. */
	private static void resume(Gfx g, AbstractWidget b, TitleMenu.Part part, MenuColors c, float k) {
		RecentPlay.Entry e = part.menu.entry(part.slot);
		float alpha = b.getAlpha();
		int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight(), color = Colors.mix(c.accent(), WHITE, 0.12f * k);
		Draw.rounded(g, x, y, w, h, 4, fade(Colors.mix(color, 0xFF000000, 0.22f), alpha));
		Draw.rounded(g, x, y, w, h - 2, 4, fade(color, alpha));
		int size = h - 10, tx = x + size + 11, room = w - size - 11 - 20, ink = fade(c.accentText(), alpha), soft = fade(Colors.alpha(c.accentText(), 0xD0), alpha);
		picture(g, e, x + 4, y + 4, size, size, 3, false, c, alpha);
		write(g, Lang.tr(e == null ? "aerion.title.start" : "aerion.title.continue"), tx, y + 8.5f, SMALL, soft, room);
		write(g, e == null ? Lang.tr("aerion.title.first") : name(e), tx, y + 19, 9.5f, ink, room);
		// Lower than the arrow, so it may go on under it.
		write(g, e == null ? Lang.tr("aerion.title.firstHint") : detail(e), tx, y + 30, SMALL, soft, room + 14);
		Icons.draw(g, "play", x + w - 18, y + (h - 2) / 2f - 5, 10, ink);
	}

	/** The world as it was left, else its or the server's icon, else what it is. */
	private static void picture(Gfx g, RecentPlay.Entry e, int x, int y, int w, int h, int radius, boolean dark, MenuColors c, float alpha) {
		int k = Gfx.realGuiScale(), r = Math.round(radius * Draw.corners);
		Identifier id = e == null ? null : CardPictures.of(e, w * k, h * k, r * k, dark);
		if (id != null) {
			g.texture(id, x, y, w, h, w, h, fade(WHITE, alpha));
			return;
		}
		int back = Colors.mix(Colors.alpha(c.surface(), 0xFF), c.accent(), 0.22f), size = Math.min(w, h) * 4 / 10;
		Draw.roundedGradient(g, x, y, w, h, radius, fade(back, alpha), fade(dark ? 0xFF101014 : back, alpha));
		if (e == null || !CardPictures.coming(e)) Icons.draw(g, e != null && e.server() ? "server" : "minimap", x + (w - size) / 2f, y + (dark ? h * 0.38f : h / 2f) - size / 2f, size, fade(0xD0FFFFFF, alpha));
	}

	/** How wide a button wants to be for its icon and text. */
	static int buttonWidth(AbstractWidget b) {
		String s = b.getMessage().getString();
		TitleMenu.Part part = TitleMenu.part(b);
		int badges = part == null ? 0 : part.badges;
		// The game's own button keeps its text in the middle, so its icons need their room on both sides.
		return AerionClient.buttons() == null ? Gfx.textWidth(s) + 16 + 2 * badges : Math.round(Txt.width(s, TEXT)) + 32 + badges;
	}

	/** The text of one of the layouts' buttons, with its icon; false when the game's own is wanted. */
	public static boolean label(Gfx g, AbstractWidget b) {
		TitleMenu.Part part = TitleMenu.part(b);
		if (part == null) return false;
		if (part.kind != TitleMenu.Kind.BUTTON) return true;
		if (AerionClient.buttons() == null) return false;
		// A text too long gets smaller first, and only then cut.
		String s = b.getMessage().getString();
		int wide = b.getWidth() - part.badges, room = wide - 24;
		float size = shrunk(s, room, TEXT, SMALLEST);
		s = Txt.fit(s, room, size);
		float x = b.getX() + (wide - 14 - Txt.width(s, size)) / 2f, cy = b.getY() + b.getHeight() / 2f;
		int color = fade(b.active ? WHITE : 0xFFA0A0A0, b.getAlpha());
		Icons.draw(g, part.icon, x, cy - 5, 10, color);
		Txt.draw(g, s, x + 14, cy, size, color);
		return true;
	}

	/** The size at which a text fits, not under `least`. */
	private static float shrunk(String s, int room, float size, float least) {
		return Math.max(least, Math.min(size, size * room / Math.max(1f, Txt.width(s, size))));
	}

	private static void shadowed(Gfx g, String s, float x, float cy, float size, int color, float alpha, int room) {
		write(g, s, x + 0.6f, cy + 0.6f, size, fade(0x98000000, alpha), room);
		write(g, s, x, cy, size, fade(color, alpha), room);
	}

	/** One line, cut to the room it has. */
	private static void write(Gfx g, String s, float x, float cy, float size, int color, int room) {
		if (((color >>> 24) & 0xFF) >= 5) Txt.draw(g, Txt.fit(s, room, size), x, cy, size, color);
	}
}
