package pl.aerion.mod.hud;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.GameCloud;
import pl.aerion.mod.platform.Gfx;

/**
 * Every copy of a world on Google Drive, from the game's world list. Each one comes back beside
 * the world as a new one ("Nowy świat (17.12.2026 10.33)"), so nothing here can be overwritten;
 * replacing the world itself is the launcher's job.
 */
public final class CloudHistoryPage implements Page {
	private static final int W = 300, ROW = 22, ROWS = 7, ERR = 0xFFFF6B6B;

	private record Hit(int x, int y, int w, int h, Runnable action) {}

	private final String name;
	/** Opens the world list again (to show the new world), or goes back to it. */
	private final Runnable back, reopen;
	private final List<Hit> hits = new ArrayList<>();
	private List<GameCloud.Copy> copies;
	private boolean failed, restoreFailed;
	private int scroll;
	private float toUnits = 1;

	public CloudHistoryPage(String folder, String name, Runnable back, Runnable reopen) {
		this.name = name;
		this.back = back;
		this.reopen = reopen;
		GameCloud.history(folder, list -> {
			copies = list;
			failed = list == null;
		});
	}

	@Override
	public boolean pauses() {
		return false;
	}

	@Override
	public void render(Gfx g, int mx, int my) {
		hits.clear();
		Theme t = AerionClient.theme();
		int text = t != null ? t.text : 0xFFFFFFFF, muted = t != null ? t.textMuted : 0xFFAAAAAA;
		int surface = Colors.alpha(t != null ? t.surface : 0xFF1A1A1A, 0xFF);
		int k = Gfx.realGuiScale(), realH = g.height() * k, realW = g.width() * k;
		int p = Math.max(2, (int) (realH * 0.62f / 280));
		toUnits = (float) k / p;
		int unitsW = realW / p, unitsH = realH / p, x0 = (unitsW - W) / 2;
		int n = copies == null ? 0 : copies.size(), shown = Math.max(1, Math.min(ROWS, n));
		scroll = Math.max(0, Math.min(scroll, n - shown));
		int h = 50 + shown * ROW + 30, y0 = (unitsH - h) / 2;
		g.push();
		g.scale(1f / toUnits);
		Gfx.pixels(p);
		try {
			Draw.shadow(g, x0, y0, W, h, 8);
			Draw.control(g, x0, y0, W, h, 8, Colors.mix(surface, text, 0.14f), surface);
			Icons.draw(g, "clock", x0 + 12, y0 + 13, 11, text);
			Txt.Display.draw(g, fit(name, W - 44, 11, true), x0 + 28, y0 + 19, 11, text);
			Txt.draw(g, Lang.tr("aerion.cloud.historyHint"), x0 + 12, y0 + 36, 7, muted);
			int y = y0 + 48;
			if (copies == null || n == 0 || restoreFailed) {
				String msg = restoreFailed ? "aerion.cloud.failed" : failed ? "aerion.cloud.historyFailed" : copies == null ? "aerion.cloud.loading" : "aerion.cloud.noCopies";
				Txt.center(g, Lang.tr(msg), x0 + W / 2f, y + ROW / 2f, 8, restoreFailed || failed ? ERR : muted);
			} else {
				for (int i = scroll; i < scroll + shown; i++) row(g, copies.get(i), x0 + 8, y + (i - scroll) * ROW, i == 0, mx, my, text, muted, surface);
				if (n > shown) {
					// Where in the list: a thin bar on the right.
					int trackH = shown * ROW - 4, barH = Math.max(8, trackH * shown / n), barY = y + 2 + (trackH - barH) * scroll / (n - shown);
					Draw.rounded(g, x0 + W - 5, barY, 2, barH, 1, Colors.alpha(text, 90));
				}
			}
			String label = Lang.tr("aerion.cloud.back");
			int bw = Math.round(Txt.width(label, 8)) + 24;
			button(g, x0 + (W - bw) / 2, y0 + h - 26, bw, label, mx, my, Colors.mix(surface, text, 0.11f), text, back);
		} finally {
			Gfx.pixels(0);
			g.pop();
		}
	}

	private void row(Gfx g, GameCloud.Copy c, int x, int y, boolean newest, int mx, int my, int text, int muted, int surface) {
		boolean busy = GameCloud.downloading(c.id());
		String when = date(c.created()), more = GameCloud.ago(c.created()) + " · " + size(c.size());
		String label = Lang.tr(busy ? "aerion.cloud.downloading" : "aerion.cloud.asCopy");
		int bw = Math.round(Txt.width(label, 8)) + 18, bx = x + W - 16 - bw;
		Txt.draw(g, when, x + 4, y + ROW / 2f - 4, 8, text);
		Txt.draw(g, more + (newest ? " · " + Lang.tr("aerion.cloud.newest") : ""), x + 4, y + ROW / 2f + 5, 7, muted);
		int fill = Colors.mix(surface, text, GameCloud.busy() ? 0.06f : 0.11f);
		button(g, bx, y + 2, bw, label, mx, my, fill, GameCloud.busy() ? muted : text, GameCloud.busy() ? null : () -> GameCloud.restoreCopy(c, ok -> {
			if (ok) reopen.run();
			else restoreFailed = true;
		}));
	}

	private void button(Gfx g, int x, int y, int w, String label, int mx, int my, int color, int ink, Runnable action) {
		float ux = mx * toUnits, uy = my * toUnits;
		boolean over = action != null && ux >= x && ux < x + w && uy >= y && uy < y + 18;
		int c = over ? Colors.mix(color, 0xFFFFFFFF, 0.12f) : color;
		Draw.rounded(g, x, y, w, 18, 3, Colors.mix(c, 0xFF000000, 0.22f));
		Draw.rounded(g, x, y, w, 16, 3, c);
		Txt.center(g, label, x + w / 2f, y + 8, 8, ink);
		if (action != null) hits.add(new Hit(x, y, w, 18, action));
	}

	private static String fit(String s, int width, float size, boolean display) {
		if ((display ? Txt.Display.width(s, size) : Txt.width(s, size)) <= width) return s;
		while (s.length() > 1 && (display ? Txt.Display.width(s + "…", size) : Txt.width(s + "…", size)) > width) s = s.substring(0, s.length() - 1);
		return s + "…";
	}

	private static String date(long millis) {
		var at = java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), java.time.ZoneId.systemDefault());
		return at.format(java.time.format.DateTimeFormatter.ofPattern(Lang.polish() ? "dd.MM.yyyy HH:mm" : "yyyy-MM-dd HH:mm"));
	}

	private static String size(long bytes) {
		return String.format(java.util.Locale.ROOT, "%.1f MB", Math.max(0.1, bytes / 1048576.0));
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
		return false;
	}

	@Override
	public void dragged(double x, double y, int screenW, int screenH) {}

	@Override
	public void released() {}

	@Override
	public void scrolled(double x, double y, double amount) {
		scroll -= (int) Math.signum(amount);
	}

	@Override
	public void close() {}
}
