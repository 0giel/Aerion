package pl.aerion.mod.hud;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.platform.EditorScreen;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;

/**
 * Once, on the first title screen (or the first world, when the game goes straight into one):
 * the few keys that open everything else. Remembered in `aerion-mod/guide-seen`, beside
 * `hud.json`, so one look is enough for every instance.
 */
public final class GuidePage implements Page {
	private static final int W = 270, ROW = 19;

	private record Hit(int x, int y, int w, int h, Runnable action) {}

	private record Step(String key, String text) {}

	private static boolean shownThisRun;

	private final boolean fromTitle;
	private final List<Hit> hits = new ArrayList<>();
	private float toUnits = 1;

	private GuidePage(boolean fromTitle) {
		this.fromTitle = fromTitle;
	}

	private static Path file() {
		String hud = System.getProperty("aerion.hud");
		Path dir = hud != null && !hud.isBlank() ? Path.of(hud).getParent() : Minecraft.getInstance().gameDirectory.toPath().resolve("aerion-mod");
		return dir.resolve("guide-seen");
	}

	/** Each tick: opens the guide the first time there is a calm moment for it. */
	public static void tick(Minecraft mc) {
		if (shownThisRun) return;
		var screen = Game.screen();
		boolean title = screen instanceof TitleScreen;
		// In a world: a few seconds after joining, with nothing else open.
		boolean world = screen == null && mc.player != null && Features.sessionMillis() > 3000;
		if (!title && !world) return;
		shownThisRun = true;
		Path f = file();
		if (Files.exists(f)) return;
		try {
			Files.createDirectories(f.getParent());
			Files.writeString(f, "Aerion showed its first-run guide; delete this file to see it again.\n");
		} catch (Exception e) {
			AerionClient.warnOnce("guide", e);
		}
		Game.setScreen(new EditorScreen(new GuidePage(title), title ? screen : null));
	}

	private static String key(String id) {
		KeyMapping k = Features.key(id);
		if (k == null || k.isUnbound()) return null;
		String name = k.getTranslatedKeyMessage().getString();
		// A lone "`" is easy to miss: the same key carries "~" on most keyboards.
		return name.equals("`") ? "` ~" : name;
	}

	private List<Step> steps() {
		List<Step> s = new ArrayList<>();
		String menu = key("menu");
		if (menu != null) {
			s.add(new Step(menu, Lang.tr("aerion.guide.menu")));
			if (ControlPanel.wanted()) s.add(new Step(menu, Lang.tr("aerion.guide.panel")));
		}
		String find = key("quickSearch");
		if (find != null) s.add(new Step(find, Lang.tr("aerion.guide.search")));
		String wheel = key("wheel");
		if (wheel != null && Features.featureOn("wheel")) s.add(new Step(wheel, Lang.tr("aerion.guide.wheel")));
		String map = key("map");
		if (map != null) s.add(new Step(map, Lang.tr("aerion.guide.map")));
		return s;
	}

	@Override
	public boolean showParent() {
		return fromTitle;
	}

	@Override
	public void render(Gfx g, int mx, int my) {
		hits.clear();
		Theme t = AerionClient.theme();
		int text = t != null ? t.text : 0xFFFFFFFF, muted = t != null ? t.textMuted : 0xFFAAAAAA;
		int surface = Colors.alpha(t != null ? t.surface : 0xFF1A1A1A, 0xFF);
		int accent = t != null ? t.accent : 0xFF7C5CFF, accentText = t != null ? t.accentText : 0xFFFFFFFF;
		int k = Gfx.realGuiScale(), realH = g.height() * k, realW = g.width() * k;
		int p = Math.max(2, (int) (realH * 0.62f / 280));
		toUnits = (float) k / p;
		int unitsW = realW / p, unitsH = realH / p, x0 = (unitsW - W) / 2;
		List<Step> steps = steps();
		int h = 46 + steps.size() * ROW + 16 + 30, y0 = (unitsH - h) / 2;
		g.push();
		g.scale(1f / toUnits);
		Gfx.pixels(p);
		try {
			Draw.shadow(g, x0, y0, W, h, 8);
			Draw.control(g, x0, y0, W, h, 8, Colors.mix(surface, text, 0.14f), surface);
			Icons.draw(g, "help", x0 + 12, y0 + 13, 11, accent);
			Txt.Display.draw(g, Lang.tr("aerion.guide.title"), x0 + 28, y0 + 19, 11, text);
			Txt.draw(g, Lang.tr("aerion.guide.hint"), x0 + 12, y0 + 34, 7, muted);
			// The keys in one column of chips, as wide as the widest, the words beside them.
			int chipW = 0;
			for (Step s : steps) chipW = Math.max(chipW, Math.round(Txt.width(s.key, 8)) + 12);
			chipW = Math.min(chipW, W / 2);
			int y = y0 + 46;
			for (Step s : steps) {
				Draw.rounded(g, x0 + 12, y, chipW, 15, 3, Colors.mix(surface, text, 0.12f));
				Txt.center(g, fit(s.key, chipW - 6, 8), x0 + 12 + chipW / 2f, y + 7.5f, 8, text);
				Txt.draw(g, fit(s.text, W - chipW - 32, 8), x0 + 20 + chipW, y + 7.5f, 8, text);
				y += ROW;
			}
			Txt.draw(g, fit(Lang.tr("aerion.guide.layout"), W - 24, 7), x0 + 12, y + 5, 7, muted);
			// The one loud button opens the menu; the other only closes.
			String open = Lang.tr("aerion.guide.open"), close = Lang.tr("aerion.guide.close");
			int ow = Math.round(Txt.width(open, 8)) + 24, cw = Math.round(Txt.width(close, 8)) + 20, by = y0 + h - 26;
			int ox = x0 + (W - ow - cw - 6) / 2;
			button(g, ox, by, ow, open, mx, my, accent, accentText, () -> Page.go(fromTitle ? AerionMenu.fromTitleMenu() : AerionMenu.opened()));
			button(g, ox + ow + 6, by, cw, close, mx, my, Colors.mix(surface, text, 0.11f), text, GuidePage::leave);
		} finally {
			Gfx.pixels(0);
			g.pop();
		}
	}

	private static void leave() {
		if (Game.screen() instanceof EditorScreen s) s.onClose();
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

	private static String fit(String s, int width, float size) {
		if (Txt.width(s, size) <= width) return s;
		while (s.length() > 1 && Txt.width(s + "…", size) > width) s = s.substring(0, s.length() - 1);
		return s + "…";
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
	public void dragged(double x, double y, int screenW, int screenH) {}

	@Override
	public void released() {}

	@Override
	public void scrolled(double x, double y, double amount) {}

	@Override
	public void close() {}
}
