package pl.aerion.mod.hud;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Logo;
import pl.aerion.mod.Particles;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;

/**
 * The HUD layout screen, the first thing Right Shift opens: modules are dragged into place with
 * snapping, resized by a square on any corner, and the Mods button in the middle opens the menu.
 * Shift + click or a frame drawn on empty space picks several modules, which then move, line up
 * and spread out together. A locked module stays where it is. The layout is saved to hud.json,
 * which the launcher reads too.
 */
public final class HudEditor implements Page {
	private static final int HANDLE = 5, SNAP = 3, EDGE = 2;

	private String selected, dragging;
	/** Corner being dragged: 0 top left, 1 top right, 2 bottom left, 3 bottom right; -1 none. */
	private int corner = -1;
	private double grabX, grabY;
	private int startW, startH, fixedX, fixedY;
	private float startScale;
	private boolean changed, gestureSaved, help, profilesOpen, profilesWasOpen;
	private long profilesAt;
	private int guideX = -1, guideY = -1;
	/** The module the dragged one would join a column with, if let go now (null: none). */
	private String attachTo;
	private int screenW, screenH;
	private final Deque<JsonObject> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
	/** Modules picked together (Shift + click, a frame): two or more act as a group. */
	private final Set<String> picked = new LinkedHashSet<>();
	/** A frame being drawn on empty space, from where the pointer went down. */
	private boolean banding;
	private int bandX, bandY, bandX2, bandY2;
	/** The group being dragged: where each box was when the pointer went down. */
	private Map<String, int[]> groupStart;
	private double pressX, pressY;
	/** A look copied from a module (`copiedLook` null: the shared look), to paste onto others. */
	private JsonObject copiedLook;
	private boolean lookCopied;
	/** What the icon under the pointer does, shown beside it. */
	private String tip;
	private int tipX, tipY;
	private final List<Button> buttons = new ArrayList<>();
	/** The selected module's settings beside the layout, so every change shows on the HUD at once. */
	private AerionMenu panel;
	/** The pointer went down on the panel: its drags and release are the panel's. */
	private boolean panelGesture;
	/** The first-time tour, while it shows (null: none), and where its targets were drawn this frame. */
	private EditorTour tour;
	private boolean tourChecked;
	private int[] menuBox, toolsBox, barBox;

	/** Open (or move to) the settings of `id` in the side panel. */
	private void openPanel(String id) {
		if (panel == null) panel = AerionMenu.docked(id, this::closePanel);
		else panel.show(id);
		selected = id;
		sidePanel(id);
	}

	/** The panel goes to the side away from the module, right when it opens (not only after a drag). */
	private void sidePanel(String id) {
		int[] b = Hud.BOUNDS.get(id);
		if (panel != null && b != null) panel.dockLeft(b[0] + b[2] / 2 > screenW / 2);
	}

	private void closePanel() {
		if (panel != null) panel.close();
		panel = null;
	}

	private record Button(int x, int y, int w, int h, Runnable action) {
		boolean contains(double px, double py) {
			return px >= x && py >= y && px < x + w && py < y + h;
		}
	}

	private static boolean inside(int[] b, double x, double y) {
		return x >= b[0] && y >= b[1] && x < b[0] + b[2] && y < b[1] + b[3];
	}

	/** True when the module is locked in place (no moving or resizing in the editors). */
	static boolean locked(String id) {
		return "1".equals(HudConfig.opt(AerionClient.hud().module(id), "lock", "0"));
	}

	/** Whether the module can be moved by itself: not locked, not in a column, not pinned to a corner. */
	private static boolean movable(String id) {
		HudConfig cfg = AerionClient.hud();
		return !locked(id) && Hud.leader(cfg, id) == null && "free".equals(HudConfig.opt(cfg.module(id), "anchor", "free"));
	}

	private static boolean shift() {
		return Game.keyDown(InputConstants.KEY_LSHIFT) || Game.keyDown(InputConstants.KEY_RSHIFT);
	}

	/** Alt held: a module moves freely, without snapping to lines. */
	private static boolean alt() {
		return Game.keyDown(InputConstants.KEY_LALT) || Game.keyDown(InputConstants.KEY_RALT);
	}

	/** The game's own HUD (hotbar, hearts, food, experience) drawn as outlines, so modules stay off it. */
	private static boolean showVanilla = true;

	private static void vanillaOutlines(Gfx g, int w, int h) {
		int c = 0x70FFD27A, cx = w / 2;
		int[][] boxes = {{cx - 91, h - 22, 182, 22}, {cx - 91, h - 29, 182, 5}, {cx - 91, h - 39, 81, 9}, {cx + 10, h - 39, 81, 9}};
		for (int[] b : boxes) {
			g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], 0x18FFD27A);
			Draw.outline(g, b[0], b[1], b[2], b[3], c);
		}
	}

	/** While a module is dragged: the gap in pixels to the nearest module on each side. */
	private void gaps(Gfx g, int accent, String id) {
		int[] b = Hud.BOUNDS.get(id);
		if (b == null) return;
		int left = -1, right = -1, up = -1, down = -1;
		int[] lo = null, ro = null, uo = null, dno = null;
		for (var e : Hud.BOUNDS.entrySet()) {
			if (e.getKey().equals(id)) continue;
			int[] o = e.getValue();
			boolean rows = o[1] < b[1] + b[3] && b[1] < o[1] + o[3], cols = o[0] < b[0] + b[2] && b[0] < o[0] + o[2];
			if (rows) {
				int dl = b[0] - (o[0] + o[2]), dr = o[0] - (b[0] + b[2]);
				if (dl >= 0 && (left < 0 || dl < left)) { left = dl; lo = o; }
				if (dr >= 0 && (right < 0 || dr < right)) { right = dr; ro = o; }
			}
			if (cols) {
				int du = b[1] - (o[1] + o[3]), dd = o[1] - (b[1] + b[3]);
				if (du >= 0 && (up < 0 || du < up)) { up = du; uo = o; }
				if (dd >= 0 && (down < 0 || dd < down)) { down = dd; dno = o; }
			}
		}
		int my = b[1] + b[3] / 2, mx = b[0] + b[2] / 2;
		if (lo != null && left > 0) gap(g, accent, b[0] - left, my, b[0], my, left);
		if (ro != null && right > 0) gap(g, accent, b[0] + b[2], my, b[0] + b[2] + right, my, right);
		if (uo != null && up > 0) gap(g, accent, mx, b[1] - up, mx, b[1], up);
		if (dno != null && down > 0) gap(g, accent, mx, b[1] + b[3], mx, b[1] + b[3] + down, down);
		// No module on that side: how far the screen's edge is, a little fainter.
		int edge = Colors.alpha(accent, 0x90);
		if (lo == null && b[0] > 0) gap(g, edge, 0, my, b[0], my, b[0]);
		if (ro == null && screenW - b[0] - b[2] > 0) gap(g, edge, b[0] + b[2], my, screenW, my, screenW - b[0] - b[2]);
		if (uo == null && b[1] > 0) gap(g, edge, mx, 0, mx, b[1], b[1]);
		if (dno == null && screenH - b[1] - b[3] > 0) gap(g, edge, mx, b[1] + b[3], mx, screenH, screenH - b[1] - b[3]);
	}

	private static void gap(Gfx g, int accent, int x0, int y0, int x1, int y1, int px) {
		if (y0 == y1) Draw.hline(g, x0, y0, x1 - x0, accent);
		else Draw.vline(g, x0, y0, y1 - y0, accent);
		String label = String.valueOf(px);
		float tw = Txt.width(label, 6f);
		int lx = Math.round((x0 + x1) / 2f - tw / 2f) - 2, ly = (y0 + y1) / 2 - 5;
		Draw.rounded(g, lx, ly, Math.round(tw) + 4, 9, 2, 0xE0101010);
		Txt.draw(g, label, lx + 2, ly + 4.5f, 6f, 0xFFFFFFFF);
	}

	private static boolean ctrl() {
		return Game.keyDown(InputConstants.KEY_LCONTROL) || Game.keyDown(InputConstants.KEY_RCONTROL);
	}

	private boolean group() {
		return picked.size() > 1;
	}

	static String at(double x, double y) {
		String hit = null;
		for (var e : Hud.BOUNDS.entrySet()) if (inside(e.getValue(), x, y)) hit = e.getKey();
		return hit;
	}

	static int[] cornerPoint(int[] b, int c) {
		return new int[] {(c & 1) == 0 ? b[0] : b[0] + b[2], (c & 2) == 0 ? b[1] : b[1] + b[3]};
	}

	static int cornerAt(int[] b, double x, double y) {
		for (int c = 0; c < 4; c++) {
			int[] p = cornerPoint(b, c);
			if (Math.abs(x - p[0]) <= HANDLE && Math.abs(y - p[1]) <= HANDLE) return c;
		}
		return -1;
	}

	// --- drawing -----------------------------------------------------------------------------
	/** The world stays as it looks in play, so the layout can be judged against it. */
	@Override
	public boolean veil() {
		return false;
	}

	@Override
	public void render(Gfx g, int mouseX, int mouseY) {
		buttons.clear();
		Theme t = AerionClient.theme();
		int accent = t != null ? t.accent : 0xFF7AA2FF;
		screenW = g.width();
		screenH = g.height();
		if (Minecraft.getInstance().level == null && t != null) {
			Draw.background(g, t, 0xFF);
			Particles.draw(g, t);
		}
		if (showVanilla && Minecraft.getInstance().level != null) vanillaOutlines(g, screenW, screenH);
		// The places measured last frame tell what is under the pointer before this frame's drawing.
		java.util.Set<String> named = new java.util.HashSet<>(picked);
		String under = dragging != null ? dragging : at(mouseX, mouseY);
		if (under != null) named.add(under);
		if (selected != null) named.add(selected);
		Hud.namedElements = named;
		try {
			Hud.render(g, true);
		} finally {
			Hud.namedElements = null;
		}
		tip = null;
		barBox = null;
		if (!tourChecked) {
			tourChecked = true;
			tour = EditorTour.first(tourModule());
		}
		if (tour != null) {
			// The tour picks its module for the step that shows the module's bar, and nothing else.
			help = false;
			profilesOpen = false;
			picked.clear();
			selected = tour.wantsBar() ? tour.module : null;
		}
		if (selected != null && !Hud.BOUNDS.containsKey(selected)) selected = null;
		picked.removeIf(id -> !Hud.BOUNDS.containsKey(id));
		boolean busy = dragging != null || corner >= 0 || banding || groupStart != null;
		String hover = busy ? dragging : at(mouseX, mouseY);
		for (var e : Hud.BOUNDS.entrySet()) {
			int[] b = e.getValue();
			String id = e.getKey();
			boolean inGroup = group() && picked.contains(id);
			boolean lit = id.equals(selected) || id.equals(hover) || inGroup;
			if (inGroup) g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], Colors.alpha(accent, 0x30));
			Draw.outline(g, b[0], b[1], b[2], b[3], lit ? accent : 0x50FFFFFF);
			if (lit && locked(id)) {
				// A lock on the corner: it stays where it is.
				int ls = 9, lx = b[0] + b[2] - ls - 1, ly = b[1] + 1;
				Draw.rounded(g, lx - 1, ly - 1, ls + 2, ls + 2, 2, 0xD0101010);
				Icons.draw(g, "fovLock", lx, ly, ls, 0xFFFFFFFF);
			}
			if (lit && !inGroup && !locked(id)) {
				for (int c = 0; c < 4; c++) {
					int[] p = cornerPoint(b, c);
					boolean over = !busy && Math.abs(mouseX - p[0]) <= HANDLE && Math.abs(mouseY - p[1]) <= HANDLE;
					int px = Gfx.guiScale() * 2 + 1;
					Draw.handle(g, p[0], p[1], over ? px + 2 : px, over ? 0xFFFFFFFF : accent);
				}
			}
		}
		if (dragging != null && corner < 0) gaps(g, accent, dragging);
		// Alt over a module (or with one picked): its distances, without moving it.
		else if (!busy && alt() && (hover != null || selected != null)) gaps(g, accent, hover != null ? hover : selected);
		if (guideX >= 0) Draw.vline(g, guideX, 0, screenH, accent);
		if (guideY >= 0) Draw.hline(g, 0, guideY, screenW, accent);
		if (attachTo != null && Hud.BOUNDS.get(attachTo) != null) attachHint(g, accent, Hud.BOUNDS.get(attachTo));
		if (banding) {
			int x0 = Math.min(bandX, bandX2), y0 = Math.min(bandY, bandY2), x1 = Math.max(bandX, bandX2), y1 = Math.max(bandY, bandY2);
			g.fill(x0, y0, x1, y1, Colors.alpha(accent, 0x28));
			Draw.outline(g, x0, y0, x1 - x0, y1 - y0, accent);
		}
		if (busy) {
			drawPanel(g, mouseX, mouseY);
			return;
		}

		if (panel == null) {
			center(g, t, accent, mouseX, mouseY);
			tools(g, t, accent, mouseX, mouseY);
		}
		if (group()) groupBar(g, t, accent, mouseX, mouseY);
		else if (selected != null) moduleBar(g, t, accent, Hud.BOUNDS.get(selected), mouseX, mouseY);
		drawPanel(g, mouseX, mouseY);
		if (tour != null) tour.render(g, t, accent, screenW, screenH, barBox, menuBox, toolsBox, mouseX, mouseY);
		else drawTip(g);
	}

	/**
	 * The module the tour points at: FPS or the coordinates when shown, else the biggest one that
	 * is still small (a box over much of the screen, like the chat's place, would hide the point).
	 */
	private String tourModule() {
		for (String id : new String[] {"fps", "coords"}) if (Hud.BOUNDS.containsKey(id)) return id;
		String best = null;
		long area = -1, most = (long) screenW * screenH / 12;
		for (var e : Hud.BOUNDS.entrySet()) {
			long a = (long) e.getValue()[2] * e.getValue()[3];
			if (a > area && a <= most) {
				area = a;
				best = e.getKey();
			}
		}
		return best;
	}

	private void endTour() {
		tour = null;
		selected = null;
	}

	/** The name of the icon under the pointer, in a small box under it. */
	private void drawTip(Gfx g) {
		if (tip == null) return;
		float tw = Txt.width(tip, 7f);
		int x = Math.max(2, Math.min(screenW - Math.round(tw) - 8, tipX - Math.round(tw / 2) - 3)), y = tipY;
		if (y + 11 > screenH) y = screenH - 12;
		Draw.rounded(g, x, y, Math.round(tw) + 6, 11, 3, 0xE0101010);
		Txt.draw(g, tip, x + 3, y + 5.5f, 7f, 0xFFFFFFFF);
	}

	private void drawPanel(Gfx g, int mouseX, int mouseY) {
		if (panel == null) return;
		int[] b = selected != null ? Hud.BOUNDS.get(selected) : null;
		// Pick the side away from the module, but not mid-drag: the panel would jump around.
		if (b != null && dragging == null) panel.dockLeft(b[0] + b[2] / 2 > screenW / 2);
		panel.render(g, mouseX, mouseY);
	}

	/** The logo and the Mods button in the middle of the screen. */
	private void center(Gfx g, Theme t, int accent, int mouseX, int mouseY) {
		int logoH = 24, logoW = Logo.width(logoH);
		int cy = screenH / 2;
		// Only decoration: left out where it would cover a module.
		int lx = (screenW - logoW) / 2, ly = cy - logoH - 6;
		boolean covers = false;
		for (int[] b : Hud.BOUNDS.values()) covers |= b[0] < lx + logoW && lx < b[0] + b[2] && b[1] < ly + logoH && ly < b[1] + b[3];
		if (!covers) Logo.draw(g, t, lx, ly, logoH);
		String label = Lang.tr("aerion.editor.menu");
		int w = Math.max(84, Math.round(Txt.width(label, 8.5f)) + 30), h = 18;
		int bx = (screenW - w) / 2, by = cy - 2;
		menuBox = new int[] {bx, by, w, h};
		boolean over = mouseX >= bx && mouseY >= by && mouseX < bx + w && mouseY < by + h;
		int ink = button(g, t, bx, by, w, h, over, false);
		Txt.center(g, label, screenW / 2f, by + h / 2f, 8.5f, ink);
		buttons.add(new Button(bx, by, w, h, () -> Page.go(AerionMenu.fromEditor())));
	}

	/**
	 * A button in the look picked under Look (theme, glass, solid, blocky, neon, and its colour),
	 * like the game's buttons and the Aerion menu; a switched-on one is filled with the buttons'
	 * colour. Returns the colour for its text and icon.
	 */
	static int button(Gfx g, Theme t, int x, int y, int w, int h, boolean over, boolean on) {
		if (t == null) {
			Draw.control(g, x, y, w, h, 3, over || on ? 0xFF7AA2FF : 0x40FFFFFF, on ? 0xFF7AA2FF : over ? 0xE6303A50 : 0xE61A1A1A);
			return 0xFFFFFFFF;
		}
		pl.aerion.mod.ButtonLook.Palette look = pl.aerion.mod.ButtonLook.of(t);
		if (on) {
			int acc = pl.aerion.mod.ButtonLook.accent(t);
			Draw.control(g, x, y, w, h, look.corners(), look.edge(1f, 0xFF), acc);
			return Colors.luminance(acc) > 0.55f ? 0xFF101010 : 0xFFFFFFFF;
		}
		float k = over ? 1f : 0f;
		Draw.control(g, x, y, w, h, look.corners(), look.edge(k, 0xFF), look.body(k, 0xFF));
		return 0xFFFFFFFF;
	}

	private int profileChipWidth() {
		return Math.round(Txt.width(Profiles.active(AerionClient.hud()), 7f)) + 20;
	}

	/**
	 * The HUD profile in use, a small chip next to the tools; a click unfolds the other profiles
	 * under it (a click on one switches to it), then "New" and "Manage…" (the profiles page).
	 */
	private void profiles(Gfx g, Theme t, int accent, int x, int y, int h, int w, int mx, int my) {
		int surface = t != null ? t.surface : 0xFF1A1A1A;
		boolean over = mx >= x && my >= y && mx < x + w && my < y + h;
		int ink = button(g, t, x, y, w, h, over, profilesOpen);
		Icons.draw(g, "packs", x + 2.5f, y + 2.5f, h - 5, ink);
		Txt.draw(g, Profiles.active(AerionClient.hud()), x + h + 1, y + h / 2f, 7f, ink);
		buttons.add(new Button(x, y, w, h, () -> {
			profilesOpen = !profilesWasOpen;
			profilesAt = System.nanoTime();
		}));
		if (!profilesOpen) return;
		HudConfig cfg = AerionClient.hud();
		String active = Profiles.active(cfg);
		List<String[]> rows = new ArrayList<>();
		for (String name : Profiles.names(cfg)) if (!name.equals(active)) rows.add(new String[] {"p", name});
		rows.add(new String[] {"new", "+ " + Lang.tr("aerion.profile.add")});
		rows.add(new String[] {"manage", Lang.tr("aerion.profile.manage")});
		int rowH = 12, listW = w;
		for (String[] r : rows) listW = Math.max(listW, Math.round(Txt.width(r[1], 7f)) + 12);
		int lx = Math.min(x, screenW - listW - 2), ly = y + h + 2, listH = rows.size() * rowH + 4;
		if (ly + listH > screenH) ly = y - listH - 2;
		float open = Hud.spring(Math.min(1f, (System.nanoTime() - profilesAt) / 1.8e8f));
		int shown = Math.max(1, Math.round(listH * open));
		g.scissor(lx, ly, lx + listW, ly + shown);
		Draw.rounded(g, lx, ly, listW, listH, 3, Colors.alpha(surface, 0xF0));
		int text = t != null ? t.text : 0xFFFFFFFF;
		for (int i = 0; i < rows.size(); i++) {
			String[] r = rows.get(i);
			int ry = ly + 2 + i * rowH;
			boolean on = mx >= lx && my >= ry && mx < lx + listW && my < ry + rowH;
			if (on) Draw.rounded(g, lx + 2, ry, listW - 4, rowH, 2, Colors.alpha(accent, 0x50));
			if (r[0].equals("manage")) Draw.hline(g, lx + 4, ry, listW - 8, Colors.alpha(text, 0x30));
			Txt.draw(g, r[1], lx + 6, ry + rowH / 2f, 7f, r[0].equals("p") || on ? text : Colors.mix(text, surface, 0.35f));
			Runnable act = switch (r[0]) {
				case "p" -> () -> switchProfile(() -> Profiles.switchTo(cfg, r[1]));
				case "new" -> () -> switchProfile(() -> Profiles.add(cfg));
				default -> () -> Page.go(AerionMenu.profiles());
			};
			buttons.add(new Button(lx, ry, listW, rowH, act));
		}
		g.endScissor();
	}

	/** Another profile's layout comes in: what was picked and the undo steps belong to the old one. */
	private void switchProfile(Runnable change) {
		if (changed) AerionClient.saveHud();
		change.run();
		changed = false;
		undo.clear();
		redo.clear();
		selected = null;
		picked.clear();
		closePanel();
	}

	/** Help, undo and reset under the Mods button, where they can't cover a module in a corner. */
	private void tools(Gfx g, Theme t, int accent, int mouseX, int mouseY) {
		int size = 14, count = 3 + (undo.isEmpty() ? 0 : 1) + (redo.isEmpty() ? 0 : 1);
		int chipW = profileChipWidth();
		int y = screenH / 2 + 20, x = (screenW - count * size - (count - 1) * 3 - 3 - chipW) / 2;
		toolsBox = new int[] {x, y, count * size + (count - 1) * 3 + 3 + chipW, size};
		x = tool(g, t, accent, x, y, size, "help", help, mouseX, mouseY, () -> help = !help);
		x = tool(g, t, accent, x, y, size, "items", showVanilla, mouseX, mouseY, () -> showVanilla = !showVanilla);
		if (!undo.isEmpty()) x = tool(g, t, accent, x, y, size, "undo", false, mouseX, mouseY, this::undo);
		if (!redo.isEmpty()) x = tool(g, t, accent, x, y, size, "redo", false, mouseX, mouseY, this::redo);
		x = tool(g, t, accent, x, y, size, "reset", false, mouseX, mouseY, this::resetLayout);
		profiles(g, t, accent, x, y, size, chipW, mouseX, mouseY);
		if (!help || profilesOpen) return;
		int boxW = Math.min(228, screenW - 8);
		String[] rows = wrap(Lang.tr(Hud.BOUNDS.isEmpty() ? "aerion.editor.empty" : "aerion.editor.hint"), boxW - 8, 7.5f);
		// Under the text: the first-time tour again.
		String again = Lang.tr("aerion.tour.again");
		int boxH = rows.length * 10 + 8 + 14, boxX = (screenW - boxW) / 2, boxY = y + size + 4;
		// No room under the tools (a big GUI scale): above the Modules button, else as low as it fits.
		if (boxY + boxH > screenH - 2) {
			int above = (menuBox != null ? menuBox[1] : y) - boxH - 4;
			boxY = above >= 2 ? above : Math.max(2, screenH - boxH - 2);
		}
		Draw.rounded(g, boxX, boxY, boxW, boxH, 3, 0xE6000000);
		for (int i = 0; i < rows.length; i++) Txt.draw(g, rows[i], boxX + 4, boxY + 9 + i * 10, 7.5f, 0xFFFFFFFF);
		int aw = Math.round(Txt.width(again, 7.5f)) + 12, ax = boxX + 4, ay = boxY + boxH - 16;
		boolean overAgain = mouseX >= ax && mouseY >= ay && mouseX < ax + aw && mouseY < ay + 12;
		int ink = button(g, t, ax, ay, aw, 12, overAgain, false);
		Txt.center(g, again, ax + aw / 2f, ay + 6, 7.5f, ink);
		buttons.add(new Button(ax, ay, aw, 12, () -> tour = EditorTour.again(tourModule())));
	}

	private int tool(Gfx g, Theme t, int accent, int x, int y, int size, String icon, boolean on, int mx, int my, Runnable action) {
		boolean over = mx >= x && my >= y && mx < x + size && my < y + size;
		Icons.draw(g, icon, x + 2.5f, y + 2.5f, size - 5, button(g, t, x, y, size, size, over, on));
		buttons.add(new Button(x, y, size, size, action));
		return x + size + 3;
	}

	/** Size, settings, look, lock and hide next to the selected module. */
	private void moduleBar(Gfx g, Theme t, int accent, int[] b, int mx, int my) {
		String id = selected;
		JsonObject m = AerionClient.hud().module(id);
		String size = Math.round(Hud.scaleOf(m) * 100) + "%";
		boolean paste = lookCopied;
		int icons = 4 + (paste ? 1 : 0);
		int textW = Math.round(Txt.width(size, 7.5f)) + 8, barW = textW + icons * 15, barH = 13;
		int x = Math.max(2, Math.min(screenW - barW - 2, b[0]));
		int y = b[1] - barH - 3 >= 0 ? b[1] - barH - 3 : b[1] + b[3] + 3;
		barBox = new int[] {x, y, barW, barH};
		int surface = t != null ? t.surface : 0xFF1A1A1A;
		Draw.rounded(g, x, y, barW, barH, 3, Colors.alpha(surface, 0xF0));
		Txt.center(g, size, x + textW / 2f, y + barH / 2f, 7.5f, t != null ? t.text : 0xFFFFFFFF);
		int ink = t != null ? t.text : 0xFFFFFF;
		int ix = x + textW;
		barIcon(g, ix, y, barH, "settings", Lang.tr("aerion.editor.settings"), ink, accent, mx, my, () -> openPanel(id));
		ix += 15;
		barIcon(g, ix, y, barH, "copy", Lang.tr("aerion.editor.copyLook"), ink, accent, mx, my, () -> copyLook(id));
		ix += 15;
		if (paste) {
			barIcon(g, ix, y, barH, "look", Lang.tr("aerion.editor.pasteLook"), ink, accent, mx, my, () -> pasteLook(List.of(id)));
			ix += 15;
		}
		boolean lock = locked(id);
		barIcon(g, ix, y, barH, "fovLock", Lang.tr(lock ? "aerion.editor.unlock" : "aerion.editor.lock"), lock ? accent : ink, accent, mx, my, () -> setLock(List.of(id), !lock));
		ix += 15;
		barIcon(g, ix, y, barH, "hide", Lang.tr("aerion.editor.hide"), ink, accent, mx, my, () -> {
			remember();
			m.addProperty("enabled", false);
			selected = null;
			closePanel();
			changed = true;
		});
	}

	/** Line up, spread out, lock, paste a look or hide: for the picked modules, above them. */
	private void groupBar(Gfx g, Theme t, int accent, int mx, int my) {
		int[] box = groupBox(picked);
		if (box == null) return;
		String[][] items = {
			{"left", "aerion.editor.alignLeft"}, {"centerX", "aerion.editor.alignCenter"}, {"right", "aerion.editor.alignRight"},
			{"top", "aerion.editor.alignTop"}, {"middle", "aerion.editor.alignMiddle"}, {"bottom", "aerion.editor.alignBottom"},
			{"spreadX", "aerion.editor.spreadX"}, {"spreadY", "aerion.editor.spreadY"}};
		boolean paste = lookCopied;
		boolean allLocked = picked.stream().allMatch(HudEditor::locked);
		int count = items.length + 2 + (paste ? 1 : 0);
		String label = Lang.tr("aerion.editor.picked").replace("{n}", String.valueOf(picked.size()));
		int textW = Math.round(Txt.width(label, 7.5f)) + 8, barH = 13, barW = textW + count * 15;
		int x = Math.max(2, Math.min(screenW - barW - 2, box[0]));
		int y = box[1] - barH - 3 >= 0 ? box[1] - barH - 3 : Math.min(screenH - barH - 2, box[1] + box[3] + 3);
		int surface = t != null ? t.surface : 0xFF1A1A1A;
		int ink = t != null ? t.text : 0xFFFFFFFF;
		Draw.rounded(g, x, y, barW, barH, 3, Colors.alpha(surface, 0xF0));
		Txt.center(g, label, x + textW / 2f, y + barH / 2f, 7.5f, ink);
		int ix = x + textW;
		for (String[] it : items) {
			String kind = it[0];
			boolean over = mx >= ix && my >= y && mx < ix + 15 && my < y + barH;
			glyph(g, kind, ix + 3, y + 2, over ? accent : ink);
			if (over) tipAt(Lang.tr(it[1]), ix + 7, y + barH + 2);
			buttons.add(new Button(ix, y, 15, barH, () -> arrange(kind)));
			ix += 15;
		}
		if (paste) {
			barIcon(g, ix, y, barH, "look", Lang.tr("aerion.editor.pasteLook"), ink, accent, mx, my, () -> pasteLook(List.copyOf(picked)));
			ix += 15;
		}
		barIcon(g, ix, y, barH, "fovLock", Lang.tr(allLocked ? "aerion.editor.unlock" : "aerion.editor.lock"), allLocked ? accent : ink, accent, mx, my,
				() -> setLock(List.copyOf(picked), !allLocked));
		ix += 15;
		barIcon(g, ix, y, barH, "hide", Lang.tr("aerion.editor.hide"), ink, accent, mx, my, () -> {
			remember();
			for (String id : picked) AerionClient.hud().module(id).addProperty("enabled", false);
			picked.clear();
			selected = null;
			closePanel();
			changed = true;
		});
	}

	/** A 9 px drawing of a line-up or spread: the line they meet on and two bars. */
	private static void glyph(Gfx g, String kind, int x, int y, int c) {
		switch (kind) {
			case "left" -> {
				g.fill(x, y, x + 1, y + 9, c);
				g.fill(x + 2, y + 1, x + 9, y + 4, c);
				g.fill(x + 2, y + 5, x + 6, y + 8, c);
			}
			case "centerX" -> {
				g.fill(x + 4, y, x + 5, y + 9, c);
				g.fill(x, y + 1, x + 9, y + 4, c);
				g.fill(x + 2, y + 5, x + 7, y + 8, c);
			}
			case "right" -> {
				g.fill(x + 8, y, x + 9, y + 9, c);
				g.fill(x, y + 1, x + 7, y + 4, c);
				g.fill(x + 3, y + 5, x + 7, y + 8, c);
			}
			case "top" -> {
				g.fill(x, y, x + 9, y + 1, c);
				g.fill(x + 1, y + 2, x + 4, y + 9, c);
				g.fill(x + 5, y + 2, x + 8, y + 6, c);
			}
			case "middle" -> {
				g.fill(x, y + 4, x + 9, y + 5, c);
				g.fill(x + 1, y, x + 4, y + 9, c);
				g.fill(x + 5, y + 2, x + 8, y + 7, c);
			}
			case "bottom" -> {
				g.fill(x, y + 8, x + 9, y + 9, c);
				g.fill(x + 1, y, x + 4, y + 7, c);
				g.fill(x + 5, y + 3, x + 8, y + 7, c);
			}
			case "spreadX" -> {
				g.fill(x, y, x + 1, y + 9, c);
				g.fill(x + 8, y, x + 9, y + 9, c);
				g.fill(x + 3, y + 2, x + 6, y + 7, c);
			}
			default -> {
				g.fill(x, y, x + 9, y + 1, c);
				g.fill(x, y + 8, x + 9, y + 9, c);
				g.fill(x + 2, y + 3, x + 7, y + 6, c);
			}
		}
	}

	private void barIcon(Gfx g, int x, int y, int h, String icon, String label, int ink, int accent, int mx, int my, Runnable action) {
		boolean over = mx >= x && my >= y && mx < x + 15 && my < y + h;
		Icons.draw(g, icon, x + 2.5f, y + 1.5f, 10, over ? accent : ink);
		if (over) tipAt(label, x + 7, y + h + 2);
		buttons.add(new Button(x, y, 15, h, action));
	}

	private void tipAt(String label, int x, int y) {
		tip = label;
		tipX = x;
		tipY = y;
	}

	/** The box around these modules' boxes (null when none is on screen). */
	private static int[] groupBox(Iterable<String> ids) {
		int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE;
		for (String id : ids) {
			int[] b = Hud.BOUNDS.get(id);
			if (b == null) continue;
			x0 = Math.min(x0, b[0]);
			y0 = Math.min(y0, b[1]);
			x1 = Math.max(x1, b[0] + b[2]);
			y1 = Math.max(y1, b[1] + b[3]);
		}
		return x0 == Integer.MAX_VALUE ? null : new int[] {x0, y0, x1 - x0, y1 - y0};
	}

	/**
	 * Lines the picked modules up on the group's edge or middle, or spreads them out with equal gaps.
	 * Locked ones and ones in a column (they follow the module above) stay; one pinned to a corner
	 * is set free to move.
	 */
	private void arrange(String kind) {
		int[] box = groupBox(picked);
		if (box == null) return;
		HudConfig cfg = AerionClient.hud();
		List<String> ids = new ArrayList<>();
		for (String id : picked) if (!locked(id) && Hud.leader(cfg, id) == null && Hud.BOUNDS.get(id) != null) ids.add(id);
		if (ids.isEmpty()) return;
		gestureSaved = false;
		remember();
		gestureSaved = false;
		if (kind.startsWith("spread")) {
			boolean across = kind.equals("spreadX");
			ids.sort((a, b) -> Integer.compare(Hud.BOUNDS.get(a)[across ? 0 : 1], Hud.BOUNDS.get(b)[across ? 0 : 1]));
			if (ids.size() < 3) return;
			int total = 0;
			for (String id : ids) total += Hud.BOUNDS.get(id)[across ? 2 : 3];
			int[] first = Hud.BOUNDS.get(ids.get(0)), last = Hud.BOUNDS.get(ids.get(ids.size() - 1));
			int from = across ? first[0] : first[1], to = across ? last[0] + last[2] : last[1] + last[3];
			double gap = (to - from - total) / (double) (ids.size() - 1), at = from;
			for (String id : ids) {
				int[] b = Hud.BOUNDS.get(id);
				free(id);
				if (across) place(id, at, b[1], b[2], b[3]);
				else place(id, b[0], at, b[2], b[3]);
				at += (across ? b[2] : b[3]) + gap;
			}
			return;
		}
		for (String id : ids) {
			int[] b = Hud.BOUNDS.get(id);
			double left = switch (kind) {
				case "left" -> box[0];
				case "centerX" -> box[0] + (box[2] - b[2]) / 2.0;
				case "right" -> box[0] + box[2] - b[2];
				default -> b[0];
			};
			double top = switch (kind) {
				case "top" -> box[1];
				case "middle" -> box[1] + (box[3] - b[3]) / 2.0;
				case "bottom" -> box[1] + box[3] - b[3];
				default -> b[1];
			};
			free(id);
			place(id, left, top, b[2], b[3]);
		}
	}

	/** A module pinned to a corner is set free (its place is then its x/y). */
	private static void free(String id) {
		JsonObject m = AerionClient.hud().module(id);
		if (m.get("options") instanceof JsonObject o && o.has("anchor")) o.addProperty("anchor", "free");
	}

	private void setLock(List<String> ids, boolean on) {
		gestureSaved = false;
		remember();
		gestureSaved = false;
		for (String id : ids) {
			JsonObject m = AerionClient.hud().module(id);
			if (!(m.get("options") instanceof JsonObject)) m.add("options", new JsonObject());
			if (on) m.getAsJsonObject("options").addProperty("lock", "1");
			else m.getAsJsonObject("options").remove("lock");
		}
		changed = true;
	}

	private void copyLook(String id) {
		JsonObject m = AerionClient.hud().module(id);
		copiedLook = m.get("style") instanceof JsonObject o ? o.deepCopy() : null;
		lookCopied = true;
	}

	private void pasteLook(List<String> ids) {
		if (!lookCopied) return;
		gestureSaved = false;
		remember();
		gestureSaved = false;
		for (String id : ids) {
			JsonObject m = AerionClient.hud().module(id);
			if (copiedLook == null) m.remove("style");
			else m.add("style", copiedLook.deepCopy());
		}
		changed = true;
	}

	static String[] wrap(String s, int width, float size) {
		List<String> rows = new ArrayList<>();
		StringBuilder row = new StringBuilder();
		for (String word : s.split(" ")) {
			String next = row.isEmpty() ? word : row + " " + word;
			if (Txt.width(next, size) > width && !row.isEmpty()) {
				rows.add(row.toString());
				row = new StringBuilder(word);
			} else {
				row = new StringBuilder(next);
			}
		}
		if (!row.isEmpty()) rows.add(row.toString());
		return rows.toArray(new String[0]);
	}

	// --- undo --------------------------------------------------------------------------------
	/** Keep the layout as it was before a change, once per gesture. */
	private void remember() {
		if (gestureSaved) return;
		gestureSaved = true;
		undo.addFirst(AerionClient.hud().modules().deepCopy());
		while (undo.size() > 30) undo.removeLast();
		redo.clear();
	}

	private void undo() {
		if (undo.isEmpty()) return;
		redo.addFirst(AerionClient.hud().modules().deepCopy());
		AerionClient.hud().root.add("modules", undo.removeFirst());
		changed = true;
	}

	/** Puts back what the last undo took away. */
	private void redo() {
		if (redo.isEmpty()) return;
		undo.addFirst(AerionClient.hud().modules().deepCopy());
		AerionClient.hud().root.add("modules", redo.removeFirst());
		changed = true;
	}

	private void resetLayout() {
		gestureSaved = false;
		remember();
		gestureSaved = false;
		HudConfig cfg = AerionClient.hud();
		JsonObject defaults = HudConfig.defaults().modules();
		for (var e : defaults.entrySet()) {
			JsonObject d = e.getValue().getAsJsonObject(), m = cfg.module(e.getKey());
			m.add("x", d.get("x"));
			m.add("y", d.get("y"));
			m.add("scale", d.get("scale"));
		}
		changed = true;
	}

	// --- input -------------------------------------------------------------------------------
	@Override
	public boolean pressed(double x, double y, int button) {
		if (tour != null) {
			if (button == InputConstants.MOUSE_BUTTON_LEFT) tour.pressed(x, y);
			if (tour.done()) endTour();
			return false;
		}
		if (panel != null && panel.contains(x, y)) {
			panelGesture = true;
			return panel.pressed(x, y, button);
		}
		panelGesture = false;
		if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
			String id = at(x, y);
			if (id != null) openPanel(id);
			return false;
		}
		if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;
		gestureSaved = false;
		// Any click folds the profile list away; the chip's own click opens it again only if it was shut.
		profilesWasOpen = profilesOpen;
		profilesOpen = false;
		for (Button b : List.copyOf(buttons)) {
			if (b.contains(x, y)) {
				MenuSounds.click();
				b.action.run();
				gestureSaved = false;
				return false;
			}
		}
		String hit = at(x, y);
		pressX = x;
		pressY = y;
		if (shift()) {
			// Shift: a module joins or leaves the group; on empty space a frame adds more.
			if (hit == null) {
				startBand(x, y);
				return false;
			}
			if (picked.isEmpty() && selected != null) picked.add(selected);
			if (!picked.remove(hit)) picked.add(hit);
			selected = picked.isEmpty() ? null : picked.iterator().next();
			if (group()) closePanel();
			startGroupDrag();
			return false;
		}
		if (hit != null && group() && picked.contains(hit)) {
			startGroupDrag();
			return false;
		}
		picked.clear();
		// Corners first: they stick out of the module, and win over a neighbour underneath.
		if (selected != null && Hud.BOUNDS.get(selected) != null && !locked(selected) && startCorner(selected, x, y)) return false;
		if (hit != null && !locked(hit) && startCorner(hit, x, y)) return false;
		selected = hit;
		// A locked module is picked (its settings open) but doesn't move.
		dragging = hit != null && locked(hit) ? null : hit;
		// Picking a module shows its settings; a click on empty space puts the panel away and starts a frame.
		if (hit != null) openPanel(hit);
		else {
			closePanel();
			startBand(x, y);
		}
		if (hit != null) {
			int[] b = Hud.BOUNDS.get(hit);
			grabX = x - b[0];
			grabY = y - b[1];
		}
		return false;
	}

	private void startBand(double x, double y) {
		banding = true;
		bandX = bandX2 = (int) x;
		bandY = bandY2 = (int) y;
	}

	/** The picked modules move together from here: their boxes now. */
	private void startGroupDrag() {
		if (!group()) {
			groupStart = null;
			return;
		}
		groupStart = new HashMap<>();
		for (String id : picked) {
			int[] b = Hud.BOUNDS.get(id);
			if (b != null && movable(id)) groupStart.put(id, b.clone());
		}
		if (groupStart.isEmpty()) groupStart = null;
	}

	private boolean startCorner(String id, double x, double y) {
		int[] b = Hud.BOUNDS.get(id);
		int c = cornerAt(b, x, y);
		if (c < 0) return false;
		if (panel != null) panel.show(id);
		selected = id;
		sidePanel(id);
		dragging = id;
		corner = c;
		int[] fixed = cornerPoint(b, 3 - c);
		fixedX = fixed[0];
		fixedY = fixed[1];
		startW = b[2];
		startH = b[3];
		startScale = Hud.scaleOf(AerionClient.hud().module(id));
		return true;
	}

	/** Stores a position as the per-mille of free space hud.json uses. */
	private void place(String id, double left, double top, int w, int h) {
		placeAt(id, left, top, w, h, screenW, screenH);
		changed = true;
	}

	static void placeAt(String id, double left, double top, int w, int h, int screenW, int screenH) {
		JsonObject m = AerionClient.hud().module(id);
		m.addProperty("x", Math.round(Math.max(0, Math.min(1, left / Math.max(1, screenW - w))) * 1000));
		m.addProperty("y", Math.round(Math.max(0, Math.min(1, top / Math.max(1, screenH - h))) * 1000));
	}

	@Override
	public void dragged(double x, double y, int w, int h) {
		if (panelGesture && panel != null) {
			panel.dragged(x, y, w, h);
			return;
		}
		if (banding) {
			bandX2 = (int) x;
			bandY2 = (int) y;
			return;
		}
		if (groupStart != null) {
			remember();
			moveGroup(x, y);
			return;
		}
		if (dragging == null) return;
		int[] b = Hud.BOUNDS.get(dragging);
		if (b == null) return;
		remember();
		if (corner >= 0) resize(x, y);
		else move(x, y, b);
	}

	/** The group follows the pointer, its outer box snapped to the screen and the other modules. */
	private void moveGroup(double x, double y) {
		int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE;
		for (int[] b : groupStart.values()) {
			x0 = Math.min(x0, b[0]);
			y0 = Math.min(y0, b[1]);
			x1 = Math.max(x1, b[0] + b[2]);
			y1 = Math.max(y1, b[1] + b[3]);
		}
		int w = x1 - x0, h = y1 - y0;
		double left = Math.max(0, Math.min(screenW - w, x0 + x - pressX)), top = Math.max(0, Math.min(screenH - h, y0 + y - pressY));
		List<Integer> xs = new ArrayList<>(List.of(0, screenW, EDGE, screenW / 2, screenW - EDGE));
		List<Integer> ys = new ArrayList<>(List.of(0, screenH, EDGE, screenH / 2, screenH - EDGE));
		for (var e : Hud.BOUNDS.entrySet()) {
			if (picked.contains(e.getKey())) continue;
			int[] o = e.getValue();
			xs.addAll(List.of(o[0], o[0] + o[2] / 2, o[0] + o[2]));
			ys.addAll(List.of(o[1], o[1] + o[3] / 2, o[1] + o[3]));
		}
		double[] sx = alt() ? new double[] {left, -1} : snap(left, w, xs), sy = alt() ? new double[] {top, -1} : snap(top, h, ys);
		guideX = (int) sx[1];
		guideY = (int) sy[1];
		double dx = sx[0] - x0, dy = sy[0] - y0;
		for (var e : groupStart.entrySet()) {
			int[] b = e.getValue();
			place(e.getKey(), b[0] + dx, b[1] + dy, b[2], b[3]);
		}
	}

	private void resize(double x, double y) {
		resizeAt(dragging, corner, fixedX, fixedY, startW, startH, startScale, x, y, screenW, screenH);
		changed = true;
	}

	/** Resizes by a corner handle pulled to x, y; the opposite corner (fixedX, fixedY) stays put. */
	static void resizeAt(String id, int corner, int fixedX, int fixedY, int startW, int startH, float startScale, double x, double y, int screenW, int screenH) {
		float ratio = Math.max((float) Math.abs(x - fixedX) / Math.max(1, startW), (float) Math.abs(y - fixedY) / Math.max(1, startH));
		int scale = Math.max(25, Math.min(400, Math.round(startScale * ratio * 100)));
		if (Math.abs(scale - 100) <= 3) scale = 100;
		AerionClient.hud().module(id).addProperty("scale", scale);
		int w = Math.round(startW * (scale / 100f) / startScale), h = Math.round(startH * (scale / 100f) / startScale);
		double left = (corner & 1) == 0 ? fixedX - w : fixedX;
		double top = (corner & 2) == 0 ? fixedY - h : fixedY;
		placeAt(id, left, top, w, h, screenW, screenH);
	}

	/** The mouse wheel over a module: 10 % bigger or smaller, around its middle. */
	static boolean wheelScale(String id, double amount, int screenW, int screenH) {
		int[] b = id == null || locked(id) ? null : Hud.BOUNDS.get(id);
		if (b == null || amount == 0) return false;
		JsonObject m = AerionClient.hud().module(id);
		float old = Hud.scaleOf(m);
		int now = Math.round(old * 100), next = Math.max(25, Math.min(400, now + (amount > 0 ? 10 : -10)));
		if (next == now) return true;
		m.addProperty("scale", next);
		int w = Math.round(b[2] * (next / 100f) / old), h = Math.round(b[3] * (next / 100f) / old);
		if (movable(id)) placeAt(id, b[0] + b[2] / 2.0 - w / 2.0, b[1] + b[3] / 2.0 - h / 2.0, w, h, screenW, screenH);
		return true;
	}

	private void move(double x, double y, int[] b) {
		int[] guides = moveTo(dragging, b, x - grabX, y - grabY, screenW, screenH);
		guideX = guides[0];
		guideY = guides[1];
		JsonObject m = AerionClient.hud().module(dragging);
		int[] at = Hud.position(m, screenW, screenH, b[2], b[3]);
		attachTo = attachCandidate(dragging, at[0], at[1], b[2], b[3]);
		changed = true;
	}

	/** How close (GUI pixels) a dragged module must come to another's edge to join its column. */
	private static final int JOIN = 4;

	/**
	 * The module whose column the dragged one would join at this place: its top edge on another's
	 * bottom (its bottom on another's top, for columns growing upwards), lined up by the left or
	 * right edge or the middle.
	 */
	private static String attachCandidate(String id, int left, int top, int w, int h) {
		HudConfig cfg = AerionClient.hud();
		if (Hud.MODULES.get(id) instanceof Hud.GameElement) return null;
		String best = null;
		int bestD = JOIN + 1;
		for (var e : Hud.BOUNDS.entrySet()) {
			String other = e.getKey();
			// Not with itself or a module already below it (that would close a loop).
			if (other.equals(id) || Hud.MODULES.get(other) instanceof Hud.GameElement || Hud.inColumnOf(cfg, other, id)) continue;
			int[] o = e.getValue();
			boolean lined = Math.abs(left - o[0]) <= JOIN || Math.abs(left + w - o[0] - o[2]) <= JOIN || Math.abs(left + w / 2 - o[0] - o[2] / 2) <= JOIN;
			if (!lined) continue;
			int d = Boolean.TRUE.equals(Hud.COLUMN_UP.get(other)) ? Math.abs(top + h - o[1]) : Math.abs(top - o[1] - o[3]);
			if (d < bestD) {
				bestD = d;
				best = other;
			}
		}
		return best;
	}

	/** A bar along the edge the dragged module would join, and what letting go does. */
	private void attachHint(Gfx g, int accent, int[] o) {
		boolean up = Boolean.TRUE.equals(Hud.COLUMN_UP.get(attachTo));
		int y = up ? o[1] - 2 : o[1] + o[3];
		g.fill(o[0], y, o[0] + o[2], y + 2, accent);
		String text = Lang.tr("aerion.editor.attach").replace("{name}", Lang.tr("aerion.module." + attachTo));
		float tw = Txt.width(text, 7f);
		float tx = Math.max(2, Math.min(screenW - tw - 6, o[0]));
		float ty = up ? o[1] - 14 : o[1] + o[3] + 4;
		if (!up && dragging != null && Hud.BOUNDS.get(dragging) != null) ty = Hud.BOUNDS.get(dragging)[1] + Hud.BOUNDS.get(dragging)[3] + 3;
		Draw.rounded(g, Math.round(tx) - 3, Math.round(ty) - 1, Math.round(tw) + 6, 11, 3, 0xD0101010);
		Txt.draw(g, text, tx, ty + 4.5f, 7f, 0xFFFFFFFF);
	}

	/**
	 * Moves a module with its top left corner wanted at `left`, `top`, kept on the screen and
	 * snapped to nearby lines; returns the guide lines it snapped to (x, y; -1 none). Also used by
	 * the menu's live panel, where modules are dragged with the menu open.
	 */
	static int[] moveTo(String dragging, int[] b, double wantLeft, double wantTop, int screenW, int screenH) {
		// Pulled away from its column: it stands on its own again, at the place it is dropped.
		JsonObject dm = AerionClient.hud().module(dragging);
		if (dm.get("options") instanceof JsonObject o && o.has("attach")) {
			o.remove("attach");
			if (o.has("anchor")) o.addProperty("anchor", "free");
		}
		double left = Math.max(0, Math.min(screenW - b[2], wantLeft));
		double top = Math.max(0, Math.min(screenH - b[3], wantTop));
		// Candidate lines: the screen's edges (first, so a module pushed against an edge stays
		// there), small margins, the middle, and the edges and middles of other modules.
		List<Integer> xs = new ArrayList<>(List.of(0, screenW, EDGE, screenW / 2, screenW - EDGE));
		List<Integer> ys = new ArrayList<>(List.of(0, screenH, EDGE, screenH / 2, screenH - EDGE));
		for (var e : Hud.BOUNDS.entrySet()) {
			if (e.getKey().equals(dragging)) continue;
			int[] o = e.getValue();
			xs.addAll(List.of(o[0], o[0] + o[2] / 2, o[0] + o[2]));
			ys.addAll(List.of(o[1], o[1] + o[3] / 2, o[1] + o[3]));
		}
		boolean free = alt();
		double[] sx = free ? new double[] {left, -1} : snap(left, b[2], xs);
		double[] sy = free ? new double[] {top, -1} : snap(top, b[3], ys);
		placeAt(dragging, sx[0], sy[0], b[2], b[3], screenW, screenH);
		return new int[] {(int) sx[1], (int) sy[1]};
	}

	/** The position snapped to the nearest line by the box's start, middle or end, and that line. */
	private static double[] snap(double pos, int size, List<Integer> lines) {
		double best = SNAP + 1, result = pos, guide = -1;
		for (int line : lines) {
			for (double offset : new double[] {0, size / 2.0, size}) {
				double d = Math.abs(pos + offset - line);
				if (d < best) {
					best = d;
					result = line - offset;
					guide = line;
				}
			}
		}
		return new double[] {result, guide};
	}

	@Override
	public void released() {
		if (banding) {
			banding = false;
			int x0 = Math.min(bandX, bandX2), y0 = Math.min(bandY, bandY2), x1 = Math.max(bandX, bandX2), y1 = Math.max(bandY, bandY2);
			// A frame picks every module it touches (a click without dragging picks nothing).
			if (x1 - x0 > 2 || y1 - y0 > 2) {
				if (!shift()) picked.clear();
				if (picked.isEmpty() && selected != null && shift()) picked.add(selected);
				for (var e : Hud.BOUNDS.entrySet()) {
					int[] b = e.getValue();
					if (b[0] < x1 && x0 < b[0] + b[2] && b[1] < y1 && y0 < b[1] + b[3]) picked.add(e.getKey());
				}
				selected = picked.isEmpty() ? null : picked.iterator().next();
				if (picked.size() == 1) {
					openPanel(selected);
					picked.clear();
				}
			}
		}
		groupStart = null;
		if (dragging != null && corner < 0 && attachTo != null) {
			JsonObject m = AerionClient.hud().module(dragging);
			if (!(m.get("options") instanceof JsonObject)) m.add("options", new JsonObject());
			m.getAsJsonObject("options").addProperty("attach", attachTo);
			changed = true;
		}
		attachTo = null;
		if (panel != null) panel.released();
		panelGesture = false;
		dragging = null;
		corner = -1;
		guideX = -1;
		guideY = -1;
		gestureSaved = false;
	}

	@Override
	public void scrolled(double x, double y, double amount) {
		if (tour != null) return;
		if (panel != null && panel.contains(x, y)) panel.scrolled(x, y, amount);
		else if (dragging == null) {
			String id = at(x, y);
			if (id == null || locked(id)) return;
			remember();
			gestureSaved = false;
			if (wheelScale(id, amount, screenW, screenH)) changed = true;
		}
	}

	@Override
	public boolean keyPressed(InputConstants.Key key) {
		// The panel first: typing in it, and Esc puts it away before leaving the layout.
		if (panel != null && panel.keyPressed(key)) return true;
		int k = key.getValue();
		if (tour != null) {
			boolean used = tour.keyPressed(k);
			if (tour.done()) endTour();
			return used;
		}
		if (ctrl()) {
			// Ctrl+Z undo, Ctrl+Y or Ctrl+Shift+Z redo, Ctrl+A pick all, Ctrl+C / Ctrl+V copy and paste a look.
			if (k == InputConstants.KEY_Z && shift() || k == InputConstants.KEY_Y) {
				redo();
				return true;
			}
			if (k == InputConstants.KEY_Z) {
				undo();
				return true;
			}
			if (k == InputConstants.KEY_A) {
				picked.clear();
				picked.addAll(Hud.BOUNDS.keySet());
				selected = picked.isEmpty() ? null : picked.iterator().next();
				if (group()) closePanel();
				return true;
			}
			if (k == InputConstants.KEY_C && selected != null && !group()) {
				copyLook(selected);
				return true;
			}
			if (k == InputConstants.KEY_V && lookCopied) {
				if (group()) pasteLook(List.copyOf(picked));
				else if (selected != null) pasteLook(List.of(selected));
				return true;
			}
		}
		if (!ctrl() && k == InputConstants.KEY_H) {
			help = !help;
			return true;
		}
		if (!ctrl() && k == InputConstants.KEY_V) {
			showVanilla = !showVanilla;
			return true;
		}
		// Arrows: one pixel, with Shift ten.
		int step = shift() ? 10 : 1;
		int dx = (k == InputConstants.KEY_LEFT ? -1 : k == InputConstants.KEY_RIGHT ? 1 : 0) * step;
		int dy = (k == InputConstants.KEY_UP ? -1 : k == InputConstants.KEY_DOWN ? 1 : 0) * step;
		if (dx == 0 && dy == 0) return false;
		List<String> ids = group() ? List.copyOf(picked) : selected == null ? List.of() : List.of(selected);
		boolean any = false;
		for (String id : ids) {
			int[] b = Hud.BOUNDS.get(id);
			if (b == null || locked(id) || group() && !movable(id)) continue;
			if (!any) {
				gestureSaved = false;
				remember();
				gestureSaved = false;
				any = true;
			}
			place(id, b[0] + dx, b[1] + dy, b[2], b[3]);
		}
		return any;
	}

	@Override
	public boolean charTyped(int codepoint) {
		return panel != null && panel.charTyped(codepoint);
	}

	@Override
	public void close() {
		closePanel();
		if (changed) AerionClient.saveHud();
		changed = false;
	}
}
