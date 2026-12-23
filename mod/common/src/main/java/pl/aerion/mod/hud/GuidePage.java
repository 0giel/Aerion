package pl.aerion.mod.hud;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.sounds.SoundSource;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.ButtonLook;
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
 * Once, on the first title screen (or the first world, when the game goes straight into one): a
 * short first setup in four steps (theme and look, a ready set of HUD modules, the volume, and
 * a summary with the few keys that open everything else). Each choice works at once; "Skip" leaves the rest as it is.
 * Remembered in `aerion-mod/guide-seen`, beside `hud.json`, so one look is enough for every
 * instance.
 */
public final class GuidePage implements Page {
	private static final int W = 300, ROW = 17, STEPS = 4;

	private record Hit(int x, int y, int w, int h, Runnable action) {}

	private record Step(String key, String text) {}

	/** The ready HUD sets: their name, then the modules they switch on (all others go off). */
	private static final String[][] HUD_SETS = {
		{"pvp", "fps", "cps", "ping", "keystrokes", "armor", "potions", "combo"},
		{"build", "fps", "coords", "direction", "minimap", "clock", "armor", "potions"},
		{"minimal", "fps", "coords"},
	};

	private static final String[] LOOKS = {"lookTheme", "lookGlass", "lookSolid", "lookBlocky", "lookNeon"};

	private static boolean shownThisRun;

	private final boolean fromTitle;
	private final List<Hit> hits = new ArrayList<>();
	private float toUnits = 1, mouseUx, mouseUy;
	private int step;
	/** The HUD set picked ("keep": as it was) and the modules' state before, to put back. */
	private String hudSet = "keep";
	private Map<String, Boolean> before;
	/** The volume slider being dragged: its key, left edge and width, in units. */
	private String sliding;
	private int slideX, slideW;
	private boolean optionsChanged;

	private GuidePage(boolean fromTitle) {
		this.fromTitle = fromTitle;
	}

	private static Path file() {
		String hud = System.getProperty("aerion.hud");
		Path dir = hud != null && !hud.isBlank() ? Path.of(hud).getParent() : Minecraft.getInstance().gameDirectory.toPath().resolve("aerion-mod");
		return dir.resolve("guide-seen");
	}

	/** Each tick: opens the setup the first time there is a calm moment for it. */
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
			Files.writeString(f, "Aerion showed its first setup; delete this file to see it again.\n");
		} catch (Exception e) {
			AerionClient.warnOnce("guide", e);
		}
		Game.setScreen(new EditorScreen(new GuidePage(title), title ? screen : null));
	}

	/** The setup again, from the menu (the Look tab). */
	public static void open() {
		Game.setScreen(new EditorScreen(new GuidePage(false), null));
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

	// Colours of this frame.
	private int text, muted, surface, accent, accentText, tile, control, line;
	/** The look's corner roundness, 0 (vanilla: square) to 1. */
	private float corners = 1f;

	@Override
	public void render(Gfx g, int mx, int my) {
		hits.clear();
		Theme t = AerionClient.theme();
		text = t != null ? t.text : 0xFFFFFFFF;
		muted = t != null ? t.textMuted : 0xFFAAAAAA;
		surface = Colors.alpha(t != null ? t.surface : 0xFF1A1A1A, 0xFF);
		accent = t != null ? ButtonLook.accent(t) : 0xFF7C5CFF;
		accentText = Colors.luminance(accent) > 0.55f ? 0xFF1A1A1A : 0xFFFFFFFF;
		// The menu's colours in the look picked (glass, solid, vanilla, neon), so this window changes with it.
		int sidebar = Colors.mix(surface, 0xFF000000, t != null && t.light ? 0.04f : 0.18f);
		int[] base = {surface, sidebar, Colors.mix(surface, text, 0.08f), Colors.mix(surface, text, 0.13f), Colors.mix(surface, text, 0.14f), Colors.mix(surface, text, 0.2f), text, muted};
		int[] pal = MenuBase.lookPalette(pl.aerion.mod.MenuLook.look(), base, accent);
		surface = Colors.alpha(pal[0], pal[8]);
		tile = pal[2];
		control = pal[3];
		line = pal[4];
		text = pal[6];
		muted = pal[7];
		corners = pal[9] / 1000f;
		int k = Gfx.realGuiScale(), realH = g.height() * k, realW = g.width() * k;
		int p = Math.max(2, (int) (realH * 0.62f / 280));
		toUnits = (float) k / p;
		mouseUx = mx * toUnits;
		mouseUy = my * toUnits;
		int unitsW = realW / p, unitsH = realH / p, x0 = (unitsW - W) / 2;
		List<Step> keys = steps();
		// One height for every step, so the window doesn't jump between them.
		int themeRows = t == null || t.choices.isEmpty() ? 0 : (t.choices.size() + 4) / 5;
		int lookH = 22 + (themeRows > 0 ? 12 + themeRows * 30 : 0) + 12 + 18 + 14;
		int hudH = 22 + 2 * 52 + 14;
		int soundH = 22 + 3 * 30;
		int doneH = 22 + 4 * 13 + 8 + keys.size() * ROW;
		int h = 46 + Math.max(Math.max(lookH, hudH), Math.max(soundH, doneH)) + 30, y0 = (unitsH - h) / 2;
		g.push();
		g.scale(1f / toUnits);
		Gfx.pixels(p);
		try {
			Draw.shadow(g, x0, y0, W, h, r(8));
			Draw.control(g, x0, y0, W, h, r(8), line, surface);
			Icons.draw(g, "features", x0 + 12, y0 + 13, 11, accent);
			Txt.Display.draw(g, Lang.tr("aerion.guide.title"), x0 + 28, y0 + 19, 11, text);
			// Where in the setup: three dots and the step's name.
			int dx = x0 + W - 12 - (STEPS - 1) * 10 - 14;
			for (int i = 0; i < STEPS; i++) {
				int dw = i == step ? 14 : 6;
				Draw.rounded(g, dx, y0 + 15, dw, 6, r(3), i == step ? accent : control);
				dx += dw + 4;
			}
			String[] names = {"aerion.setup.look", "aerion.setup.hud", "aerion.setup.sound", "aerion.setup.done"};
			Txt.draw(g, (step + 1) + "/" + STEPS + " · " + Lang.tr(names[step]), x0 + 12, y0 + 34, 7, muted);
			int y = y0 + 46;
			switch (step) {
				case 0 -> lookStep(g, t, x0 + 12, y);
				case 1 -> hudStep(g, x0 + 12, y);
				case 2 -> soundStep(g, x0 + 12, y);
				default -> doneStep(g, t, keys, x0 + 12, y);
			}
			buttons(g, x0, y0 + h - 26);
		} finally {
			Gfx.pixels(0);
			g.pop();
		}
	}

	/** Step 1: the theme (the launcher's too) and the look of the menu and the HUD. */
	private void lookStep(Gfx g, Theme t, int x, int y) {
		int inner = W - 24;
		Txt.draw(g, Lang.tr("aerion.setup.lookHint"), x, y + 4, 7, muted);
		y += 16;
		if (t != null && !t.choices.isEmpty()) {
			Txt.draw(g, Lang.tr("aerion.sec.theme"), x, y + 4, 7, text);
			y += 12;
			int gap = 4, tw = (inner - gap * 4) / 5, th = 26;
			for (int i = 0; i < t.choices.size(); i++) {
				Theme.Choice c = t.choices.get(i);
				int tx = x + (i % 5) * (tw + gap), ty = y + (i / 5) * (th + gap);
				boolean on = c.id().equals(t.id) || (t.id.isEmpty() && c.name().equals(t.name));
				if (on) Draw.rounded(g, tx - 1, ty - 1, tw + 2, th + 2, r(5), accent);
				Draw.rounded(g, tx, ty, tw, th, r(4), c.bg());
				Draw.rounded(g, tx + 4, ty + 4, 8, 8, r(2), c.surface());
				Draw.rounded(g, tx + 14, ty + 4, 8, 8, r(2), c.accent());
				if (!on && over(tx, ty, tw, th)) Draw.outline(g, tx, ty, tw, th, Colors.alpha(text, 0x80));
				Txt.draw(g, fit(c.name(), tw - 8, 6.5f), tx + 4, ty + th - 6, 6.5f, Colors.luminance(c.bg()) > 0.55f ? 0xFF1A1A1A : 0xFFF2F2F2);
				if (!on) hit(tx, ty, tw, th, () -> AerionClient.requestTheme(c.id()));
			}
			y += ((t.choices.size() + 4) / 5) * (th + gap) + 2;
		}
		Txt.draw(g, Lang.tr("aerion.setup.style"), x, y + 4, 7, text);
		y += 12;
		String look = pl.aerion.mod.MenuLook.look();
		int gap = 3, cw = (inner - gap * (LOOKS.length - 1)) / LOOKS.length;
		for (int i = 0; i < LOOKS.length; i++) {
			String id = LOOKS[i];
			int cx = x + i * (cw + gap);
			boolean on = id.equals(look);
			Draw.rounded(g, cx, y, cw, 16, r(3), on ? accent : over(cx, y, cw, 16) ? control : tile);
			Txt.center(g, Lang.tr("aerion.choice." + id), cx + cw / 2f, y + 8, 7.5f, on ? accentText : text);
			if (!on) hit(cx, y, cw, 16, () -> setLook(id));
		}
		// What the picked style is like, in one line.
		Txt.draw(g, fit(Lang.tr("aerion.setup.styleDesc." + look), inner, 7), x, y + 24, 7, muted);
	}

	private static void setLook(String id) {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return;
		MenuBase.setOption(cfg.feature("menus"), "look", id);
		AerionClient.saveHud();
		pl.aerion.mod.MenuLook.refresh();
	}

	/** Step 2: a ready set of HUD modules, or the HUD as it is. */
	private void hudStep(Gfx g, int x, int y) {
		Txt.draw(g, Lang.tr("aerion.setup.hudHint"), x, y + 4, 7, muted);
		y += 16;
		String[] ids = {"pvp", "build", "minimal", "keep"};
		String[] icons = {"armor", "schematics", "fps", "check"};
		int gap = 6, cw = (W - 24 - gap) / 2, ch = 46;
		for (int i = 0; i < ids.length; i++) {
			String id = ids[i];
			int cx = x + (i % 2) * (cw + gap), cy = y + (i / 2) * (ch + gap);
			boolean on = id.equals(hudSet), hover = over(cx, cy, cw, ch);
			if (on) Draw.rounded(g, cx - 1, cy - 1, cw + 2, ch + 2, r(5), accent);
			Draw.rounded(g, cx, cy, cw, ch, r(4), hover && !on ? control : tile);
			Icons.draw(g, icons[i], cx + 7, cy + 7, 10, on ? accent : muted);
			Txt.draw(g, Lang.tr("aerion.setup.set." + id), cx + 21, cy + 12, 8, text);
			// What it shows, in two short lines.
			List<String> lines = wrap(setText(id), cw - 14, 6.5f);
			for (int l = 0; l < Math.min(2, lines.size()); l++) Txt.draw(g, lines.get(l), cx + 7, cy + 26 + l * 9, 6.5f, muted);
			hit(cx, cy, cw, ch, () -> pickHud(id));
		}
	}

	private static String setText(String id) {
		if (id.equals("keep")) return Lang.tr("aerion.setup.set.keepHint");
		for (String[] set : HUD_SETS) {
			if (!set[0].equals(id)) continue;
			List<String> names = new ArrayList<>();
			for (int i = 1; i < set.length; i++) names.add(Lang.tr("aerion.module." + set[i]));
			return String.join(", ", names);
		}
		return "";
	}

	/** Switches the modules of that set on and all others off (works at once; "keep" puts back how they were). */
	private void pickHud(String id) {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return;
		JsonObject modules = cfg.modules();
		if (before == null) {
			before = new HashMap<>();
			for (var e : modules.entrySet()) if (e.getValue() instanceof JsonObject m) before.put(e.getKey(), HudConfig.bool(m, "enabled", false));
		}
		Set<String> on = new HashSet<>();
		for (String[] set : HUD_SETS) if (set[0].equals(id)) for (int i = 1; i < set.length; i++) on.add(set[i]);
		for (var e : modules.entrySet()) {
			if (!(e.getValue() instanceof JsonObject m)) continue;
			boolean want = id.equals("keep") ? before.getOrDefault(e.getKey(), false) : on.contains(e.getKey());
			m.addProperty("enabled", want);
		}
		hudSet = id;
		AerionClient.saveHud();
	}

	/** Step 3: the game's volume, its music, and the Aerion menu's own sounds. */
	private void soundStep(Gfx g, int x, int y) {
		Txt.draw(g, Lang.tr("aerion.setup.soundHint"), x, y + 4, 7, muted);
		y += 18;
		var options = Minecraft.getInstance().options;
		slider(g, "master", Lang.tr("aerion.setup.vol.master"), (int) Math.round(options.getSoundSourceVolume(SoundSource.MASTER) * 100), x, y);
		slider(g, "music", Lang.tr("aerion.setup.vol.music"), (int) Math.round(options.getSoundSourceVolume(SoundSource.MUSIC) * 100), x, y + 30);
		slider(g, "menu", Lang.tr("aerion.setup.vol.menu"), menuVolume(), x, y + 60);
	}

	private static int menuVolume() {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return 40;
		if ("soundsOff".equals(HudConfig.opt(cfg.feature("menus"), "sounds", "soundsSoft"))) return 0;
		try {
			return Math.max(0, Math.min(100, Integer.parseInt(HudConfig.opt(cfg.feature("menus"), "soundVolume", "40"))));
		} catch (NumberFormatException e) {
			return 40;
		}
	}

	private void slider(Gfx g, String id, String label, int value, int x, int y) {
		int w = W - 24;
		String shown = value + "%";
		Txt.draw(g, label, x, y + 4, 8, text);
		Txt.draw(g, shown, x + w - Txt.width(shown, 8), y + 4, 8, accent);
		float f = value / 100f;
		boolean hot = id.equals(sliding) || over(x, y + 10, w, 14);
		Draw.slider(g, x, y + 16, w, 4, f, 9, control, accent, hot ? 0xFFFFFFFF : accent);
		hit(x, y + 10, w, 14, () -> {
			sliding = id;
			slideX = x;
			slideW = w;
			slideTo(mouseUx);
		});
	}

	/** Sets the dragged slider from the pointer (units); the game's options are saved on release. */
	private void slideTo(double ux) {
		if (sliding == null) return;
		int v = (int) Math.round(Math.max(0, Math.min(1, (ux - slideX) / slideW)) * 20) * 5;
		var options = Minecraft.getInstance().options;
		switch (sliding) {
			case "master" -> {
				options.getSoundSourceOptionInstance(SoundSource.MASTER).set(v / 100.0);
				optionsChanged = true;
			}
			case "music" -> {
				options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(v / 100.0);
				optionsChanged = true;
			}
			default -> {
				HudConfig cfg = AerionClient.hud();
				if (cfg == null) return;
				MenuBase.setOption(cfg.feature("menus"), "soundVolume", String.valueOf(v));
				if (v > 0 && "soundsOff".equals(HudConfig.opt(cfg.feature("menus"), "sounds", "soundsSoft"))) MenuBase.setOption(cfg.feature("menus"), "sounds", "soundsSoft");
				if (v == 0) MenuBase.setOption(cfg.feature("menus"), "sounds", "soundsOff");
			}
		}
	}

	/** Step 4: what was picked, and the few keys that open everything else. */
	private void doneStep(Gfx g, Theme t, List<Step> steps, int x, int y) {
		Txt.draw(g, Lang.tr("aerion.setup.doneHint"), x, y + 4, 7, muted);
		y += 16;
		var options = Minecraft.getInstance().options;
		String[][] rows = {
			{"aerion.sec.theme", t != null ? t.name : "—"},
			{"aerion.setup.style", Lang.tr("aerion.choice." + pl.aerion.mod.MenuLook.look())},
			{"aerion.setup.hud", Lang.tr("aerion.setup.set." + hudSet)},
			{"aerion.setup.vol.master", Math.round(options.getSoundSourceVolume(SoundSource.MASTER) * 100) + "%"},
		};
		for (String[] r : rows) {
			Icons.draw(g, "check", x, y + 1, 8, accent);
			Txt.draw(g, Lang.tr(r[0]), x + 12, y + 5, 7.5f, muted);
			Txt.draw(g, fit(r[1], W / 2 - 20, 7.5f), x + W / 2 - 20, y + 5, 7.5f, text);
			y += 13;
		}
		y += 8;
		// The keys in one column of chips, as wide as the widest, the words beside them.
		int chipW = 0;
		for (Step s : steps) chipW = Math.max(chipW, Math.round(Txt.width(s.key, 7.5f)) + 12);
		chipW = Math.min(chipW, W / 2);
		for (Step s : steps) {
			Draw.rounded(g, x, y, chipW, 14, r(3), control);
			Txt.center(g, fit(s.key, chipW - 6, 7.5f), x + chipW / 2f, y + 7, 7.5f, text);
			Txt.draw(g, fit(s.text, W - chipW - 32, 7.5f), x + 8 + chipW, y + 7, 7.5f, text);
			y += ROW;
		}
	}

	/** Skip on the left; Back and the one loud button (Next, or Open the menu at the end) on the right. */
	private void buttons(Gfx g, int x0, int by) {
		boolean last = step == STEPS - 1;
		String skip = Lang.tr(last ? "aerion.guide.close" : "aerion.setup.skip");
		int sw = Math.round(Txt.width(skip, 8)) + 16;
		boolean sover = over(x0 + 10, by, sw, 18);
		Txt.center(g, skip, x0 + 10 + sw / 2f, by + 8, 8, sover ? text : muted);
		hit(x0 + 10, by, sw, 18, GuidePage::leave);
		String next = Lang.tr(last ? "aerion.guide.open" : "aerion.setup.next");
		int nw = Math.round(Txt.width(next, 8)) + 24, nx = x0 + W - 12 - nw;
		button(g, nx, by, nw, next, accent, accentText, () -> {
			if (last) Page.go(fromTitle ? AerionMenu.fromTitleMenu() : AerionMenu.opened());
			else step++;
		});
		if (step > 0) {
			String back = Lang.tr("aerion.setup.back");
			int bw = Math.round(Txt.width(back, 8)) + 20;
			button(g, nx - 6 - bw, by, bw, back, control, text, () -> step--);
		}
	}

	private static void leave() {
		if (Game.screen() instanceof EditorScreen s) s.onClose();
	}

	private int r(int radius) {
		return Math.round(radius * corners);
	}

	private boolean over(int x, int y, int w, int h) {
		return mouseUx >= x && mouseUx < x + w && mouseUy >= y && mouseUy < y + h;
	}

	private void hit(int x, int y, int w, int h, Runnable action) {
		hits.add(new Hit(x, y, w, h, action));
	}

	private void button(Gfx g, int x, int y, int w, String label, int color, int ink, Runnable action) {
		int c = over(x, y, w, 18) ? Colors.mix(color, 0xFFFFFFFF, 0.12f) : color;
		Draw.rounded(g, x, y, w, 18, r(3), Colors.mix(c, 0xFF000000, 0.22f));
		Draw.rounded(g, x, y, w, 16, r(3), c);
		Txt.center(g, label, x + w / 2f, y + 8, 8, ink);
		hit(x, y, w, 18, action);
	}

	private static String fit(String s, int width, float size) {
		if (Txt.width(s, size) <= width) return s;
		while (s.length() > 1 && Txt.width(s + "…", size) > width) s = s.substring(0, s.length() - 1);
		return s + "…";
	}

	private static List<String> wrap(String s, int width, float size) {
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : s.split(" ")) {
			String tryLine = line.isEmpty() ? word : line + " " + word;
			if (Txt.width(tryLine, size) <= width || line.isEmpty()) {
				line.setLength(0);
				line.append(tryLine);
			} else {
				out.add(line.toString());
				line.setLength(0);
				line.append(word);
			}
		}
		if (!line.isEmpty()) out.add(line.toString());
		if (out.size() > 2) out.set(1, fit(out.get(1) + " " + out.get(2), width, size));
		return out;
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
	public void dragged(double x, double y, int screenW, int screenH) {
		if (sliding == null) return;
		mouseUx = (float) (x * toUnits);
		slideTo(mouseUx);
	}

	@Override
	public void released() {
		if (sliding == null) return;
		if (sliding.equals("menu")) {
			AerionClient.saveHud();
			MenuSounds.click();
		}
		sliding = null;
		if (optionsChanged) {
			Features.saveOptions();
			optionsChanged = false;
		}
	}

	@Override
	public void scrolled(double x, double y, double amount) {}

	@Override
	public void close() {}
}
