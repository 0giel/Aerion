package pl.aerion.mod.hud;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.platform.Gfx;

/**
 * A short tour the first time the HUD editor opens: the screen darkens except for one thing at a
 * time (a module, the Modules button, the tools under it) with a card saying what it does, and
 * Next / Skip. While it shows, the editor takes no clicks. Remembered in
 * `aerion-mod/editor-tour-seen` beside `hud.json`; the help box (H) can start it again.
 */
final class EditorTour {
	/** The steps: their text key and what they point at. */
	private enum Target { MODULE, MODULE_BAR, MENU, TOOLS }

	private record Step(String key, Target target) {}

	private record Hit(int x, int y, int w, int h, Runnable action) {
		boolean contains(double px, double py) {
			return px >= x && py >= y && px < x + w && py < y + h;
		}
	}

	private static boolean checked;

	private final List<Step> steps = new ArrayList<>();
	private final List<Hit> hits = new ArrayList<>();
	private int step;
	private long stepAt = System.nanoTime();
	/** The module the first steps point at. */
	final String module;

	private EditorTour(String module) {
		this.module = module;
		if (module != null) {
			steps.add(new Step("aerion.tour.move", Target.MODULE));
			steps.add(new Step("aerion.tour.click", Target.MODULE_BAR));
		}
		steps.add(new Step("aerion.tour.menu", Target.MENU));
		steps.add(new Step("aerion.tour.tools", Target.TOOLS));
	}

	private static Path file() {
		String hud = System.getProperty("aerion.hud");
		Path dir = hud != null && !hud.isBlank()
				? Path.of(hud).getParent()
				: net.minecraft.client.Minecraft.getInstance().gameDirectory.toPath().resolve("aerion-mod");
		return dir.resolve("editor-tour-seen");
	}

	/** The tour if this is the first time the editor opens (once per game run is checked), else null. */
	static EditorTour first(String module) {
		if (checked) return null;
		checked = true;
		Path f = file();
		if (Files.exists(f)) return null;
		try {
			Files.createDirectories(f.getParent());
			Files.writeString(f, "Aerion showed the HUD editor tour; delete this file to see it again.\n");
		} catch (Exception e) {
			AerionClient.warnOnce("editorTour", e);
		}
		return new EditorTour(module);
	}

	/** The tour again, from the help box. */
	static EditorTour again(String module) {
		return new EditorTour(module);
	}

	/** True when the step wants the module picked, so its bar shows. */
	boolean wantsBar() {
		return steps.get(step).target == Target.MODULE_BAR;
	}

	/**
	 * Draws the dark veil with a hole over the step's target and the card beside it. `bar` is the
	 * module's bar (or null), `menu` the Modules button, `tools` the row under it: x, y, w, h.
	 */
	void render(Gfx g, Theme t, int accent, int sw, int sh, int[] bar, int[] menu, int[] tools, int mx, int my) {
		hits.clear();
		// Over the modules and their text, which the game would otherwise draw on top.
		g.layer();
		Step s = steps.get(step);
		int[] box = switch (s.target) {
			case MODULE -> Hud.BOUNDS.get(module);
			case MODULE_BAR -> join(Hud.BOUNDS.get(module), bar);
			case MENU -> menu;
			case TOOLS -> tools;
		};
		int pad = 3, veil = 0xB0000000;
		if (box == null) {
			g.fill(0, 0, sw, sh, veil);
		} else {
			int x0 = Math.max(0, box[0] - pad), y0 = Math.max(0, box[1] - pad);
			int x1 = Math.min(sw, box[0] + box[2] + pad), y1 = Math.min(sh, box[1] + box[3] + pad);
			g.fill(0, 0, sw, y0, veil);
			g.fill(0, y1, sw, sh, veil);
			g.fill(0, y0, x0, y1, veil);
			g.fill(x1, y0, sw, y1, veil);
			// A ring that breathes, so the eye finds it.
			float pulse = 0.5f + 0.5f * (float) Math.sin((System.nanoTime() - stepAt) / 2.2e8);
			Draw.outline(g, x0, y0, x1 - x0, y1 - y0, Colors.alpha(accent, 0xA0 + Math.round(0x5F * pulse)));
			Draw.outline(g, x0 - 1, y0 - 1, x1 - x0 + 2, y1 - y0 + 2, Colors.alpha(accent, Math.round(0x50 * pulse)));
		}
		card(g, t, accent, sw, sh, box, mx, my);
	}

	private static int[] join(int[] a, int[] b) {
		if (a == null) return b;
		if (b == null) return a;
		int x0 = Math.min(a[0], b[0]), y0 = Math.min(a[1], b[1]);
		int x1 = Math.max(a[0] + a[2], b[0] + b[2]), y1 = Math.max(a[1] + a[3], b[1] + b[3]);
		return new int[] {x0, y0, x1 - x0, y1 - y0};
	}

	private void card(Gfx g, Theme t, int accent, int sw, int sh, int[] box, int mx, int my) {
		int surface = t != null ? t.surface : 0xFF1A1A1A, text = t != null ? t.text : 0xFFFFFFFF;
		int muted = Colors.mix(text, surface, 0.4f);
		int w = Math.min(200, sw - 8), padX = 7, btnH = 14;
		String[] rows = HudEditor.wrap(Lang.tr(steps.get(step).key), w - padX * 2, 7.5f);
		int h = 8 + 10 + rows.length * 10 + 6 + btnH + 7;
		int x, y;
		if (box == null) {
			x = (sw - w) / 2;
			y = (sh - h) / 2;
		} else {
			// Under the target when it fits, else above it, else beside it in the middle.
			x = Math.max(4, Math.min(sw - w - 4, box[0] + box[2] / 2 - w / 2));
			int below = box[1] + box[3] + 8, above = box[1] - h - 8;
			if (below + h <= sh - 4) y = below;
			else if (above >= 4) y = above;
			else {
				y = Math.max(4, Math.min(sh - h - 4, box[1] + box[3] / 2 - h / 2));
				x = box[0] + box[2] / 2 > sw / 2 ? Math.max(4, box[0] - w - 8) : Math.min(sw - w - 4, box[0] + box[2] + 8);
			}
		}
		Draw.shadow(g, x, y, w, h, 4);
		Draw.rounded(g, x, y, w, h, 4, Colors.alpha(surface, 0xF8));
		Draw.outline(g, x, y, w, h, Colors.alpha(accent, 0x60));
		String count = Lang.tr("aerion.tour.step").replace("{n}", String.valueOf(step + 1)).replace("{all}", String.valueOf(steps.size()));
		Txt.draw(g, count, x + padX, y + 9, 6.5f, accent);
		for (int i = 0; i < rows.length; i++) Txt.draw(g, rows[i], x + padX, y + 21 + i * 10, 7.5f, text);
		// Dots for the steps, then Skip and Next on the right.
		int by = y + h - btnH - 6;
		for (int i = 0; i < steps.size(); i++) {
			Draw.rounded(g, x + padX + i * 7, by + btnH / 2 - 2, 4, 4, 2, i == step ? accent : Colors.alpha(text, 0x40));
		}
		boolean last = step == steps.size() - 1;
		String next = Lang.tr(last ? "aerion.tour.done" : "aerion.tour.next");
		int nw = Math.round(Txt.width(next, 7.5f)) + 16, nx = x + w - padX - nw;
		boolean overNext = mx >= nx && my >= by && mx < nx + nw && my < by + btnH;
		int ink = HudEditor.button(g, t, nx, by, nw, btnH, overNext, true);
		Txt.center(g, next, nx + nw / 2f, by + btnH / 2f, 7.5f, ink);
		hits.add(new Hit(nx, by, nw, btnH, this::next));
		if (!last) {
			String skip = Lang.tr("aerion.tour.skip");
			int kw = Math.round(Txt.width(skip, 7.5f)) + 10, kx = nx - kw - 4;
			boolean overSkip = mx >= kx && my >= by && mx < kx + kw && my < by + btnH;
			Txt.center(g, skip, kx + kw / 2f, by + btnH / 2f, 7.5f, overSkip ? text : muted);
			hits.add(new Hit(kx, by, kw, btnH, this::finish));
		}
	}

	private boolean done;

	boolean done() {
		return done;
	}

	private void next() {
		if (step < steps.size() - 1) {
			step++;
			stepAt = System.nanoTime();
		} else finish();
	}

	private void back() {
		if (step > 0) {
			step--;
			stepAt = System.nanoTime();
		}
	}

	private void finish() {
		done = true;
	}

	/** Every click goes to the tour while it shows; only its buttons do something. */
	void pressed(double x, double y) {
		for (Hit h : List.copyOf(hits)) {
			if (h.contains(x, y)) {
				MenuSounds.click();
				h.action.run();
				return;
			}
		}
	}

	/** Enter, Space or Right go on, Left goes back, Esc skips; other keys do nothing in the editor meanwhile. */
	boolean keyPressed(int k) {
		if (k == InputConstants.KEY_ESCAPE) finish();
		else if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_SPACE || k == InputConstants.KEY_RIGHT) next();
		else if (k == InputConstants.KEY_LEFT) back();
		else return false;
		return true;
	}
}
