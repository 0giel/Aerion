package pl.aerion.mod.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;

/**
 * The control panel: held on the menu key it drops from the top of the screen with the switches
 * used most (the player's own choice), the HUD profiles and three of the game's sliders. Letting
 * the key go hides it again; a click keeps it open. The game goes on behind it.
 */
public final class ControlPanel implements Page {
	private static final float TEXT = 8f, SMALL = 7f, HEADING = 9f;
	private static final int W = 400, PAD = 10, GAP = 5, COLS = 4, TILE_H = 32, MAX_TILES = 12, TRAY_H = 96;
	private static final List<String> DEFAULT = List.of("fullbright", "hitboxes", "zoom", "streamer", "backgroundFps", "chunkBorders", "freelook", "screens");

	/** Whether holding the menu key opens the panel (a setting under "Aerion menus"). */
	public static boolean wanted() {
		HudConfig cfg = AerionClient.hud();
		return cfg == null || !"0".equals(HudConfig.opt(cfg.feature("menus"), "panel", "1"));
	}

	// --- the player's switches, in aerion-mod/panel.json (shared by the game versions) ---------
	private static List<String> tiles;
	private static boolean tilesChanged;

	private static Path file() {
		String hud = System.getProperty("aerion.hud");
		Path dir = hud != null && !hud.isBlank() ? Path.of(hud).getParent() : Minecraft.getInstance().gameDirectory.toPath().resolve("aerion-mod");
		return dir.resolve("panel.json");
	}

	private static boolean known(String id) {
		return AerionMenu.isFeature(id) || List.of(Features.MODULE_IDS).contains(id);
	}

	static List<String> tiles() {
		if (tiles == null) {
			tiles = new ArrayList<>();
			boolean read = false;
			try {
				Path f = file();
				if (Files.exists(f) && JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)) instanceof JsonObject o && o.get("tiles") instanceof JsonArray a) {
					read = true;
					for (var e : a) {
						String id = e.isJsonPrimitive() ? e.getAsString() : null;
						if (id != null && known(id) && !tiles.contains(id) && tiles.size() < MAX_TILES) tiles.add(id);
					}
				}
			} catch (Exception e) {
				AerionClient.warnOnce("panel", e);
			}
			if (!read) tiles.addAll(DEFAULT);
		}
		return tiles;
	}

	private static void saveTiles() {
		if (!tilesChanged) return;
		tilesChanged = false;
		try {
			JsonArray a = new JsonArray();
			for (String id : tiles()) a.add(id);
			JsonObject o = new JsonObject();
			o.add("tiles", a);
			Path f = file();
			Files.createDirectories(f.getParent());
			Path tmp = f.resolveSibling("panel.json.tmp");
			Files.writeString(tmp, o.toString(), StandardCharsets.UTF_8);
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (Exception e) {
			AerionClient.warnOnce("panel", e);
		}
	}

	// --- state -----------------------------------------------------------------------------------
	private record Hit(int x, int y, int w, int h, int button, DoubleConsumer action, boolean slider) {
		boolean contains(double px, double py) {
			return px >= x && py >= y && px < x + w && py < y + h;
		}

		void fire(double px) {
			action.accept(Math.max(0, Math.min(1, (px - x) / Math.max(1, w - 1))));
		}
	}

	/** The game's own button numbers (they differ between versions). */
	private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;

	private final List<Hit> hits = new ArrayList<>();
	private Hit sliding;
	/** Opened by holding the key: letting it go hides the panel, until something is clicked. */
	private boolean pinned, held;
	private boolean editing, changed, optionsChanged, closed;
	/** The switch being moved while editing (its place in the list), and where each was drawn. */
	private int dragging = -1;
	private final List<int[]> tileRects = new ArrayList<>();
	private int trayScroll, trayHeight, trayTop = -1;
	private int panelH = 220;
	private final long openedAt = System.nanoTime();

	private Gfx g;
	private float toUnits = 1f;
	private int unitsW, unitsH, mouseX, mouseY;
	private int text, muted, accent, accentText, surface, tile, line, control, track;

	/** `held`: opened by holding the menu key, so letting it go closes the panel. */
	public ControlPanel(boolean held) {
		this.held = held;
		this.pinned = !held;
	}

	@Override
	public boolean veil() {
		return false;
	}

	@Override
	public boolean pauses() {
		return false;
	}

	// --- input -----------------------------------------------------------------------------------
	@Override
	public boolean pressed(double gx, double gy, int button) {
		pinned = true;
		double px = gx * toUnits, py = gy * toUnits;
		for (Hit h : List.copyOf(hits)) {
			if (h.button != button || !h.contains(px, py)) continue;
			if (h.slider) sliding = h;
			h.fire(px);
			return false;
		}
		return false;
	}

	@Override
	public void dragged(double gx, double gy, int screenW, int screenH) {
		double px = gx * toUnits, py = gy * toUnits;
		if (sliding != null) {
			sliding.fire(px);
			return;
		}
		if (dragging < 0) return;
		// Over another switch: the one held takes its place.
		for (int i = 0; i < tileRects.size() && i < tiles().size(); i++) {
			int[] r = tileRects.get(i);
			if (i != dragging && px >= r[0] && py >= r[1] && px < r[0] + r[2] && py < r[1] + r[3]) {
				tiles().add(i, tiles().remove(dragging));
				dragging = i;
				tilesChanged = true;
				break;
			}
		}
	}

	@Override
	public void released() {
		sliding = null;
		dragging = -1;
	}

	@Override
	public void scrolled(double gx, double gy, double amount) {
		if (editing && trayTop >= 0 && gy * toUnits >= trayTop) trayScroll -= (int) Math.signum(amount) * 20;
	}

	@Override
	public boolean keyPressed(InputConstants.Key key) {
		if (editing && key.getValue() == InputConstants.KEY_ESCAPE) {
			editing = false;
			return true;
		}
		return false;
	}

	@Override
	public boolean keyReleased(InputConstants.Key key) {
		if (!held || !Features.isMenuKey(key)) return false;
		held = false;
		if (!pinned) dismiss();
		return true;
	}

	@Override
	public boolean charTyped(int codepoint) {
		// Typing goes straight to the search over all settings.
		if (editing || Character.isISOControl(codepoint) || Character.isWhitespace(codepoint)) return false;
		Page.go(AerionMenu.search(new String(Character.toChars(codepoint))));
		return true;
	}

	private void dismiss() {
		close();
		Game.setScreen(null);
	}

	@Override
	public void close() {
		if (closed) return;
		closed = true;
		if (changed) AerionClient.saveHud();
		if (optionsChanged) Features.saveOptions();
		saveTiles();
	}

	// --- drawing ---------------------------------------------------------------------------------
	@Override
	public void render(Gfx gfx, int mx, int my) {
		hits.clear();
		tileRects.clear();
		g = gfx;
		Theme t = AerionClient.theme();
		text = t != null ? t.text : 0xFFFFFFFF;
		muted = t != null ? t.textMuted : 0xFFAAAAAA;
		accent = t != null ? t.accent : 0xFF7AA2FF;
		accentText = t != null ? t.accentText : 0xFF111111;
		surface = Colors.alpha(t != null ? t.surface : 0xFF1A1A1A, 0xFF);
		tile = Colors.mix(surface, text, 0.06f);
		line = Colors.mix(surface, text, 0.14f);
		control = Colors.mix(surface, text, 0.11f);
		track = Colors.mix(surface, text, 0.2f);
		// The same size as the menu: whole screen pixels per unit, about 60% of the window's height.
		int k = Gfx.realGuiScale(), realH = g.height() * k, realW = g.width() * k;
		int p = Math.max(2, (int) (realH * 0.62f / 280));
		toUnits = (float) k / p;
		unitsW = realW / p;
		unitsH = realH / p;
		mouseX = (int) (mx * toUnits);
		mouseY = (int) (my * toUnits);
		g.push();
		g.scale(1f / toUnits);
		Gfx.pixels(p);
		// Drops in from the top with a small overshoot.
		float open = AerionMenu.animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - openedAt) / 2.6e8f)) : 1f;
		g.translate(0, -(1f - open) * 24f);
		try {
			panel();
		} finally {
			Gfx.pixels(0);
			g.pop();
		}
	}

	private void panel() {
		int w = Math.min(unitsW - 12, W), left = (unitsW - w) / 2, top = 6;
		// The height is last frame's (the content decides it): one frame late at most.
		int glassAlpha = glass();
		Draw.shadow(g, left, top, w, panelH, 8);
		Draw.roundedGradient(g, left, top, w, panelH, 8, Colors.alpha(Colors.mix(surface, text, 0.03f), Math.max(0, glassAlpha - 0x10)), Colors.alpha(surface, Math.min(0xFF, glassAlpha + 0x10)));
		if (glassAlpha < 0xFF) Draw.hline(g, left + 8, top + 1, w - 16, Colors.alpha(text, 0x18));
		Draw.control(g, left, top, w, panelH, 8, line, 0);
		int x = left + PAD, cw = w - 2 * PAD, y = top + PAD;
		y = editing ? editHead(x, y, cw) : search(x, y, cw);
		if (!editing) y = profiles(x, y, cw);
		y = switches(x, y, cw);
		if (editing) y = tray(x, y, cw);
		else y = sliders(x, y, cw);
		if (!editing) y = footer(x, y, cw);
		panelH = y - top + PAD - 2;
	}

	private static int glass() {
		HudConfig cfg = AerionClient.hud();
		int pct = 85;
		try {
			if (cfg != null) pct = Integer.parseInt(HudConfig.opt(cfg.feature("menus"), "opacity", "85"));
		} catch (NumberFormatException e) {
			// a hand-edited value: the default
		}
		return Math.round(Math.max(50, Math.min(100, pct)) * 2.55f);
	}

	private int search(int x, int y, int cw) {
		int h = 20, bw = cw - h - GAP;
		boolean over = inside(x, y, bw, h);
		Draw.rounded(g, x, y, bw, h, 5, over ? control : tile);
		Icons.draw(g, "search", x + 7, y + 5, 10, accent);
		Txt.draw(g, ellipsize(Lang.tr("aerion.cc.search"), bw - 30, TEXT), x + 23, y + h / 2f, TEXT, muted);
		hit(x, y, bw, h, LEFT, f -> Page.go(AerionMenu.search("")));
		iconButton(x + bw + GAP, y, h, "settings", () -> Page.go(new AerionMenu()));
		return y + h + 9;
	}

	private int editHead(int x, int y, int cw) {
		String done = Lang.tr("aerion.cc.done");
		int bw = Math.round(Txt.width(done, TEXT)) + 20, bh = 18;
		Txt.Display.draw(g, Lang.tr("aerion.cc.editing"), x, y + 6, HEADING, text);
		Txt.draw(g, ellipsize(Lang.tr("aerion.cc.editHint"), cw - bw - 8, SMALL), x, y + 17, SMALL, muted);
		boolean over = inside(x + cw - bw, y, bw, bh);
		block(x + cw - bw, y, bw, bh, over ? Colors.mix(accent, 0xFFFFFFFF, 0.12f) : accent);
		Txt.center(g, done, x + cw - bw / 2f, y + bh / 2f - 1, TEXT, accentText);
		hit(x + cw - bw, y, bw, bh, LEFT, f -> editing = false);
		return y + 28;
	}

	private int head(String label, int x, int y) {
		Txt.Display.draw(g, label.toUpperCase(Locale.ROOT), x + 1, y + 4, 5.5f, Colors.mix(muted, text, 0.2f));
		return y + 11;
	}

	/** The HUD profiles as chips: one click switches the whole layout. */
	private int profiles(int x, int y, int cw) {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return y;
		y = head(Lang.tr("aerion.start.profiles"), x, y);
		String active = Profiles.active(cfg);
		List<String> names = Profiles.names(cfg);
		int cx = x, h = 18;
		for (int i = 0; i <= names.size(); i++) {
			boolean add = i == names.size();
			if (add && names.size() >= 16) break;
			String label = add ? "+ " + Lang.tr("aerion.profile.add") : names.get(i);
			int bw = Math.min(cw, Math.round(Txt.width(label, TEXT)) + 18);
			if (cx + bw > x + cw) {
				cx = x;
				y += h + GAP;
			}
			boolean over = inside(cx, y, bw, h);
			if (add) {
				Draw.control(g, cx, y, bw, h, 5, over ? accent : line, 0);
				Txt.center(g, label, cx + bw / 2f, y + h / 2f, TEXT, over ? text : muted);
				hit(cx, y, bw, h, LEFT, f -> Profiles.add(cfg));
			} else {
				String name = names.get(i);
				boolean on = name.equals(active);
				if (on) block(cx, y, bw, h, accent);
				else Draw.rounded(g, cx, y, bw, h, 5, over ? control : tile);
				Txt.center(g, ellipsize(label, bw - 10, TEXT), cx + bw / 2f, y + h / 2f - (on ? 1 : 0), TEXT, on ? accentText : text);
				if (!on) hit(cx, y, bw, h, LEFT, f -> Profiles.switchTo(cfg, name));
			}
			cx += bw + GAP;
		}
		return y + h + 9;
	}

	/** The player's switches: a click turns one on or off, the right button opens its settings. */
	private int switches(int x, int y, int cw) {
		HudConfig cfg = AerionClient.hud();
		List<String> ids = tiles();
		if (ids.isEmpty() && !editing) {
			Txt.draw(g, Lang.tr("aerion.cc.empty"), x, y + 6, SMALL, muted);
			return y + 18;
		}
		int tw = (cw - (COLS - 1) * GAP) / COLS;
		for (int i = 0; i < ids.size(); i++) {
			String id = ids.get(i);
			int tx = x + (i % COLS) * (tw + GAP), ty = y + (i / COLS) * (TILE_H + GAP);
			tileRects.add(new int[] {tx, ty, tw, TILE_H});
			boolean on = cfg != null && AerionMenu.enabled(cfg, id), over = inside(tx, ty, tw, TILE_H);
			if (editing && i == dragging) {
				Draw.control(g, tx, ty, tw, TILE_H, 6, accent, Colors.alpha(accent, 0x22));
				continue;
			}
			if (editing) Draw.rounded(g, tx, ty, tw, TILE_H, 6, over ? control : tile);
			else if (on) block(tx, ty, tw, TILE_H, over ? Colors.mix(accent, 0xFFFFFFFF, 0.12f) : accent);
			else Draw.rounded(g, tx, ty, tw, TILE_H, 6, over ? control : tile);
			int fg = on && !editing ? accentText : text;
			Icons.draw(g, id, tx + 7, ty + 10, 11, on && !editing ? accentText : on ? accent : muted);
			Txt.draw(g, ellipsize(AerionMenu.name(id), tw - 28, TEXT), tx + 23, ty + 11, TEXT, fg);
			Txt.draw(g, Lang.tr(on ? "aerion.state.on" : "aerion.state.off"), tx + 23, ty + 22, SMALL, on && !editing ? Colors.alpha(accentText, 0xB0) : muted);
			if (editing) {
				// The minus in the corner takes it off the panel; the rest of the tile moves it.
				int bx = tx + tw - 9, by = ty - 3;
				boolean overMinus = inside(bx - 1, by - 1, 12, 12);
				Draw.rounded(g, bx, by, 10, 10, 5, overMinus ? 0xFFFF6B6F : 0xFFE5484D);
				g.fill(bx + 3, by + 4, bx + 7, by + 5, 0xFFFFFFFF);
				int at = i;
				hit(bx - 1, by - 1, 12, 12, LEFT, f -> {
					tiles().remove(id);
					tilesChanged = true;
				});
				hit(tx, ty, tw, TILE_H, LEFT, f -> dragging = at);
			} else if (cfg != null) {
				hit(tx, ty, tw, TILE_H, LEFT, f -> {
					AerionMenu.setEnabled(cfg, id, !AerionMenu.enabled(cfg, id));
					changed = true;
					Recent.note(id);
				});
				hit(tx, ty, tw, TILE_H, InputConstants.MOUSE_BUTTON_RIGHT, f -> Page.go(AerionMenu.settings(id)));
			}
		}
		// The one being moved follows the pointer.
		if (editing && dragging >= 0 && dragging < ids.size()) {
			String id = ids.get(dragging);
			int tx = mouseX - tw / 2, ty = mouseY - TILE_H / 2;
			Draw.shadow(g, tx, ty, tw, TILE_H, 6);
			Draw.rounded(g, tx, ty, tw, TILE_H, 6, control);
			Icons.draw(g, id, tx + 7, ty + 10, 11, accent);
			Txt.draw(g, ellipsize(AerionMenu.name(id), tw - 28, TEXT), tx + 23, ty + 16, TEXT, text);
		}
		int rows = Math.max(1, (ids.size() + COLS - 1) / COLS);
		return y + rows * (TILE_H + GAP) + 4;
	}

	/** While editing: everything that can go on the panel, game features first, then HUD modules. */
	private int tray(int x, int y, int cw) {
		boolean full = tiles().size() >= MAX_TILES;
		y = head(Lang.tr("aerion.cc.add"), x, y);
		if (full) {
			Txt.draw(g, Lang.tr("aerion.cc.full").replace("{}", String.valueOf(MAX_TILES)), x, y + 5, SMALL, muted);
			return y + 14;
		}
		List<String> free = new ArrayList<>();
		for (String id : AerionMenu.features()) if (!tiles().contains(id)) free.add(id);
		for (String id : Features.MODULE_IDS) if (!tiles().contains(id)) free.add(id);
		int view = TRAY_H;
		trayScroll = Math.max(0, Math.min(Math.max(0, trayHeight - view), trayScroll));
		trayTop = y;
		g.scissor(x - 2, y, x + cw + 2, y + view);
		int cx = x, cy = y - trayScroll, h = 16;
		for (String id : free) {
			String label = AerionMenu.name(id);
			int bw = Math.min(cw, Math.round(Txt.width(label, SMALL)) + 26);
			if (cx + bw > x + cw) {
				cx = x;
				cy += h + 4;
			}
			boolean over = mouseY >= y && mouseY < y + view && inside(cx, cy, bw, h);
			Draw.rounded(g, cx, cy, bw, h, 5, over ? control : tile);
			Txt.draw(g, "+", cx + 6, cy + h / 2f, TEXT, accent);
			Icons.draw(g, id, cx + 12, cy + 4, 8, muted);
			Txt.draw(g, label, cx + 22, cy + h / 2f, SMALL, text);
			if (cy + h > y && cy < y + view) {
				int hy = Math.max(cy, y), hh = Math.min(cy + h, y + view) - hy;
				hit(cx, hy, bw, hh, LEFT, f -> {
					if (tiles().size() < MAX_TILES && !tiles().contains(id)) tiles().add(id);
					tilesChanged = true;
				});
			}
			cx += bw + 4;
		}
		trayHeight = cy + h - (y - trayScroll);
		g.endScissor();
		int shown = Math.min(view, trayHeight);
		if (trayHeight > view) {
			int barH = Math.max(10, view * view / trayHeight);
			int barY = y + (view - barH) * trayScroll / Math.max(1, trayHeight - view);
			Draw.rounded(g, x + cw + 3, barY, 2, barH, 1, track);
		}
		return y + shown + 4;
	}

	/** Three of the game's own sliders: brightness (the fullbright level while it's on), field of view, volume. */
	private int sliders(int x, int y, int cw) {
		var options = Minecraft.getInstance().options;
		int sw = (cw - 2 * 12) / 3;
		if (Features.fullbrightOn()) {
			slider(x, y, sw, Lang.tr("aerion.feature.fullbright"), Features.fullbrightLevel(), 100, 1500, 50, "%", v -> {
				Features.setFullbrightLevel(v);
				changed = true;
			});
		} else {
			slider(x, y, sw, Lang.tr("aerion.cc.brightness"), (int) Math.round(options.gamma().get() * 100), 0, 100, 5, "%", v -> {
				options.gamma().set(v / 100.0);
				optionsChanged = true;
			});
		}
		slider(x + sw + 12, y, sw, Lang.tr("aerion.cc.fov"), options.fov().get(), 30, 110, 1, "", v -> {
			options.fov().set(v);
			optionsChanged = true;
		});
		var master = options.getSoundSourceOptionInstance(SoundSource.MASTER);
		slider(x + 2 * (sw + 12), y, sw, Lang.tr("aerion.cc.volume"), (int) Math.round(master.get() * 100), 0, 100, 5, "%", v -> {
			master.set(v / 100.0);
			optionsChanged = true;
		});
		return y + 28;
	}

	private void slider(int sx, int sy, int sw, String label, int value, int min, int max, int step, String unit, IntConsumer set) {
		String shown = value + unit;
		float vw = Txt.width(shown, SMALL);
		Txt.draw(g, ellipsize(label, Math.round(sw - vw - 6), SMALL), sx, sy + 5, SMALL, muted);
		Txt.draw(g, shown, sx + sw - vw, sy + 5, SMALL, accent);
		int ty = sy + 15;
		Draw.rounded(g, sx, ty, sw, 4, 2, track);
		float f = (float) (Math.max(min, Math.min(max, value)) - min) / Math.max(1, max - min);
		int fill = Math.round(sw * f);
		if (fill > 0) Draw.rounded(g, sx, ty, fill, 4, 2, accent);
		boolean over = inside(sx, sy + 8, sw, 16);
		Draw.rounded(g, sx + Math.max(0, Math.min(sw - 9, fill - 4)), ty - 3, 9, 9, 4, over || (sliding != null && sliding.x == sx && sliding.y == sy + 8) ? 0xFFFFFFFF : accent);
		hits.add(new Hit(sx, sy + 8, sw, 16, LEFT, fr -> {
			int v = min + Math.round((float) (fr * (max - min)) / step) * step;
			set.accept(Math.max(min, Math.min(max, v)));
		}, true));
	}

	private int footer(int x, int y, int cw) {
		Draw.hline(g, x, y, cw, line);
		y += 6;
		int h = 16, bx = x + cw;
		bx = footButton(bx, y, h, Lang.tr("aerion.cc.all"), () -> Page.go(new AerionMenu()));
		bx = footButton(bx, y, h, Lang.tr("aerion.cc.editHud"), () -> Page.go(new HudEditor()));
		bx = footButton(bx, y, h, Lang.tr("aerion.cc.edit"), () -> editing = true);
		String hint = Lang.tr(held && !pinned ? "aerion.cc.holdHint" : "aerion.cc.pinnedHint");
		Txt.draw(g, ellipsize(hint, bx - x - 6, SMALL), x, y + h / 2f, SMALL, muted);
		return y + h;
	}

	/** A footer button ending at `right`; returns where the next one ends. */
	private int footButton(int right, int y, int h, String label, Runnable action) {
		int bw = Math.round(Txt.width(label, SMALL)) + 14, bx = right - bw;
		boolean over = inside(bx, y, bw, h);
		Draw.rounded(g, bx, y, bw, h, 4, over ? control : tile);
		Txt.center(g, label, bx + bw / 2f, y + h / 2f, SMALL, over ? text : Colors.mix(muted, text, 0.4f));
		hit(bx, y, bw, h, LEFT, f -> action.run());
		return bx - 4;
	}

	private void iconButton(int bx, int by, int size, String icon, Runnable action) {
		boolean over = inside(bx, by, size, size);
		Draw.rounded(g, bx, by, size, size, 5, over ? control : tile);
		Icons.draw(g, icon, bx + 4, by + 4, size - 8, over ? text : muted);
		hit(bx, by, size, size, LEFT, f -> action.run());
	}

	private void block(int bx, int by, int w, int h, int color) {
		Draw.rounded(g, bx, by, w, h, 6, Colors.mix(color, 0xFF000000, 0.22f));
		Draw.rounded(g, bx, by, w, h - 2, 6, color);
	}

	private void hit(int hx, int hy, int w, int h, int button, DoubleConsumer action) {
		hits.add(new Hit(hx, hy, w, h, button, action, false));
	}

	private boolean inside(int cx, int cy, int w, int h) {
		return mouseX >= cx && mouseY >= cy && mouseX < cx + w && mouseY < cy + h;
	}

	private static String ellipsize(String s, int width, float size) {
		if (Txt.width(s, size) <= width) return s;
		while (s.length() > 1 && Txt.width(s + "…", size) > width) s = s.substring(0, s.length() - 1);
		return s + "…";
	}
}
