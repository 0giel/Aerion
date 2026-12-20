package pl.aerion.mod.hud;

import net.minecraft.client.Minecraft;
import pl.aerion.mod.Colors;
import pl.aerion.mod.platform.Gfx;

import pl.aerion.mod.hud.Hud.Module;

import static pl.aerion.mod.hud.Hud.*;

/** FPS over the last seconds, one sample every quarter second, the current value on top. */
final class FpsGraph implements Module {
	private static final int SAMPLES = 100;
	private static final int[] HISTORY = new int[SAMPLES];
	private static int next, count;
	private static long lastSample;

	private static void sample(Minecraft mc) {
		long now = System.currentTimeMillis();
		if (now - lastSample < 250) return;
		lastSample = now;
		HISTORY[next] = mc.getFps();
		next = (next + 1) % SAMPLES;
		count = Math.min(SAMPLES, count + 1);
	}

	private static int graphW(Ctx c) {
		return Math.max(50, Math.min(200, c.num("width", 100)));
	}

	private static int graphH(Ctx c) {
		return Math.max(20, Math.min(80, c.num("height", 40)));
	}

	@Override
	public int[] size(Ctx c) {
		int p = c.style().padding();
		return new int[] {graphW(c) + 2 * p, (c.flag("value", true) ? LINE + 2 : 0) + graphH(c) + 2 * p};
	}

	@Override
	public void draw(Ctx c, Gfx g) {
		Minecraft mc = c.mc();
		sample(mc);
		int p = c.style().padding(), w = graphW(c), h = graphH(c), y = p;
		boolean colored = c.flag("colored", true);
		boolean showLow = c.flag("low", false);
		if (c.flag("value", true)) {
			int fps = mc.getFps();
			String value = fps + " FPS" + (showLow ? "  1% " + lowText() : "");
			Hud.text(c, g, value, p, y, colored ? gradeColor(c, grading(c, fps, 60, 30, true)) : c.style().text(), c.style().shadow());
			y += LINE + 2;
		}
		int top = y, bottom = y + h;
		g.fill(p, bottom - 1, p + w, bottom, Colors.alpha(c.style().text(), 0x40));
		int peak = 60;
		for (int i = 0; i < count; i++) peak = Math.max(peak, HISTORY[i]);
		// A faint line at 60 FPS, the usual target.
		int line60 = bottom - Math.round(h * 60f / peak);
		if (line60 > top) g.fill(p, line60, p + w, line60 + 1, Colors.alpha(c.style().text(), 0x22));
		int cols = Math.min(count, w / 2);
		for (int i = 0; i < cols; i++) {
			int v = HISTORY[Math.floorMod(next - 1 - i, SAMPLES)];
			int bh = Math.max(1, Math.round(h * Math.min(1f, (float) v / peak)));
			int bx = p + w - (i + 1) * 2;
			int color = colored ? gradeColor(c, grading(c, v, 60, 30, true)) : c.style().text();
			g.fill(bx, bottom - bh, bx + 1, bottom, Colors.alpha(color, 0xCC));
		}
		// A line at the "1% low": how far the slowest frames drop.
		int low = showLow ? FrameTimes.low1() : 0;
		if (low > 0) {
			int ly = bottom - Math.max(1, Math.round(h * Math.min(1f, (float) low / peak)));
			int lc = colored ? gradeColor(c, grading(c, low, 60, 30, true)) : c.style().text();
			for (int lx = p; lx < p + w; lx += 4) g.fill(lx, ly, Math.min(p + w, lx + 2), ly + 1, Colors.alpha(lc, 0xEE));
		}
	}
}
