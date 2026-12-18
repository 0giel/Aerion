package pl.aerion.mod.hud;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Handover;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;

/** What this game shows while another one loads with the new mods, and why that one failed. */
public final class HandoverPage implements Page {
	private static final int W = 264, WARN = 0xFFF2A33A;

	private record Hit(int x, int y, int w, int h, Runnable action) {}

	private final List<Hit> hits = new ArrayList<>();
	private float toUnits = 1;

	private static boolean failed() {
		return Handover.state() == Handover.State.FAILED;
	}

	@Override
	public boolean veil() {
		return Handover.picture() == null && Minecraft.getInstance().level == null;
	}

	@Override
	public void render(Gfx g, int mx, int my) {
		hits.clear();
		if (Handover.picture() != null) g.texture(Handover.picture(), 0, 0, g.width(), g.height(), g.width(), g.height(), 0xFFFFFFFF);
		if (Handover.state() == Handover.State.ASKING && Minecraft.getInstance().level != null) {
			Handover.clear();
			return;
		}
		Theme t = AerionClient.theme();
		int text = t != null ? t.text : 0xFFFFFFFF, muted = t != null ? t.textMuted : 0xFFAAAAAA, accent = t != null ? t.accent : 0xFF7AA2FF;
		int accentText = t != null ? t.accentText : 0xFF111111, surface = Colors.alpha(t != null ? t.surface : 0xFF1A1A1A, 0xFF);
		// The same size as the menu: whole screen pixels per unit.
		int k = Gfx.realGuiScale(), realH = g.height() * k, realW = g.width() * k;
		int p = Math.max(2, (int) (realH * 0.62f / 280));
		toUnits = (float) k / p;
		int unitsW = realW / p, unitsH = realH / p, x0 = (unitsW - W) / 2;
		boolean failed = failed();
		if (!failed && Handover.picture() != null) {
			// The world as it was a moment ago, with only a small note.
			String note = Lang.tr(Handover.account ? "aerion.handover.account" : "aerion.handover.title");
			int w = Math.round(Txt.width(note, 8)) + 56, nx = (unitsW - w) / 2, ny = 10;
			g.push();
			g.scale(1f / toUnits);
			Gfx.pixels(p);
			try {
				Draw.rounded(g, nx, ny, w, 18, 6, surface);
				blocks(g, nx + 9, ny + 6, 6, 9, surface, text, accent);
				Txt.draw(g, note, nx + 43, ny + 9, 8, text);
			} finally {
				Gfx.pixels(0);
				g.pop();
			}
			return;
		}
		String title = Lang.tr(failed ? Handover.account ? "aerion.handover.accountStayed" : "aerion.handover.stayed" : Handover.account ? "aerion.handover.account" : "aerion.handover.title");
		String body = Lang.tr(failed ? Handover.reason() : "aerion.handover.wait").replace("{}", Handover.mod() == null ? "" : Handover.mod());
		List<String> rows = wrap(body, W - 40);
		int h = 46 + rows.size() * 11 + (failed ? 30 : 18), y0 = (unitsH - h) / 2;
		g.push();
		g.scale(1f / toUnits);
		Gfx.pixels(p);
		try {
			Draw.shadow(g, x0, y0, W, h, 8);
			Draw.control(g, x0, y0, W, h, 8, Colors.mix(surface, text, 0.14f), surface);
			float cx = x0 + W / 2f;
			if (failed) {
				float w = Txt.Display.width(title, 11);
				Icons.draw(g, "armorWarn", cx - w / 2 - 9, y0 + 14, 11, WARN);
				Txt.Display.center(g, title, cx + 8, y0 + 20, 11, text);
			} else {
				Txt.Display.center(g, title, cx, y0 + 20, 11, text);
			}
			int y = y0 + 38;
			for (String row : rows) {
				Txt.center(g, row, cx, y + 4, 8, muted);
				y += 11;
			}
			if (failed) {
				boolean inWorld = Minecraft.getInstance().level != null;
				String back = Lang.tr(inWorld ? "aerion.handover.back" : "aerion.handover.menu"), mods = Lang.tr(Handover.account ? "aerion.skins.account" : "aerion.handover.mods");
				int bw = Math.round(Txt.width(back, 8)) + 22, mw = Math.round(Txt.width(mods, 8)) + 22, x = Math.round(cx - (bw + mw + 6) / 2f);
				y += 8;
				button(g, x, y, bw, back, mx, my, Colors.mix(surface, text, 0.11f), text, () -> leave(null));
				button(g, x + bw + 6, y, mw, mods, mx, my, accent, accentText, () -> leave(Handover.account ? AerionMenu.accounts() : AerionMenu.mods()));
			} else {
				blocks(g, Math.round(cx) - 16, y + 8, 8, 12, surface, text, accent);
			}
		} finally {
			Gfx.pixels(0);
			g.pop();
		}
	}

	/** Three blocks, lit one after another. */
	private static void blocks(Gfx g, int x, int y, int size, int step, int surface, int text, int accent) {
		double at = System.currentTimeMillis() % 1200 / 1200.0 * 3;
		for (int i = 0; i < 3; i++) {
			double d = Math.abs(at - i - 0.5);
			float lit = (float) Math.max(0, 1 - Math.min(d, 3 - d));
			Draw.rounded(g, x + i * step, y, size, size, 2, Colors.mix(Colors.mix(surface, text, 0.16f), accent, lit));
		}
	}

	private void button(Gfx g, int x, int y, int w, String label, int mx, int my, int color, int ink, Runnable action) {
		float ux = mx * toUnits, uy = my * toUnits;
		boolean over = ux >= x && ux < x + w && uy >= y && uy < y + 18;
		int c = over ? Colors.mix(color, 0xFFFFFFFF, 0.12f) : color;
		Draw.rounded(g, x, y, w, 18, 3, Colors.mix(c, 0xFF000000, 0.22f));
		Draw.rounded(g, x, y, w, 16, 3, c);
		Txt.center(g, label, x + w / 2f, y + 8, 8, ink);
		hits.add(new Hit(x, y, w, 18, action));
	}

	private static List<String> wrap(String s, int width) {
		List<String> out = new ArrayList<>();
		StringBuilder row = new StringBuilder();
		for (String word : s.split(" ")) {
			if (row.length() > 0 && Txt.width(row + " " + word, 8) > width) {
				out.add(row.toString());
				row.setLength(0);
			}
			if (row.length() > 0) row.append(' ');
			row.append(word);
		}
		if (row.length() > 0) out.add(row.toString());
		return out;
	}

	private static void leave(Page next) {
		Handover.over();
		if (next != null) Page.go(next);
		else Game.setScreen(null);
	}

	@Override
	public boolean pressed(double x, double y, int button) {
		double ux = x * toUnits, uy = y * toUnits;
		for (Hit h : List.copyOf(hits)) {
			if (ux >= h.x && ux < h.x + h.w && uy >= h.y && uy < h.y + h.h) {
				h.action.run();
				break;
			}
		}
		return false;
	}

	@Override
	public boolean keyPressed(InputConstants.Key key) {
		// Nothing to go back to while the other game loads.
		return !failed();
	}

	@Override
	public void dragged(double x, double y, int screenW, int screenH) {}

	@Override
	public void released() {}

	@Override
	public void scrolled(double x, double y, double amount) {}

	@Override
	public void close() {
		Handover.over();
	}
}
