package pl.aerion.mod.hud;

import java.util.Locale;
import pl.aerion.mod.features.Features;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.GameMods;

/** Part of {@link AerionMenu}: The controls every page is built from (rows, switches, sliders, choices) and laid-out descriptions. */
abstract class MenuControls extends MenuBase {
	// --- the description: laid out once per page and width ---------------------------------------

	void pageBody(GameMods.Info in, int w) {
		if (pageLines == null || pageOf != in || pageW != w || pageBlocks != in.blocks.size()) {
			pageOf = in;
			pageW = w;
			pageBlocks = in.blocks.size();
			pageLines = layoutPage(in.blocks, w);
		}
		int top = y, body = Colors.mix(muted, text, 0.55f);
		for (PageLine l : pageLines) {
			int ly = top + l.y();
			if (ly + l.h() <= viewTop || ly >= viewBottom) continue;
			if (l.rule()) {
				Draw.hline(g, x, ly + l.h() / 2, w, line);
				continue;
			}
			if (l.quote() > 0) g.fill(x, ly, x + 2, ly + l.h(), Colors.alpha(accent, 0x90));
			for (Piece p : l.pieces()) {
				int px = x + p.x();
				if (p.picture() != null) {
					addModsTab.drawPicture(p.picture(), px, ly + (l.h() - p.h()) / 2, p.w(), p.h(), p.link());
					continue;
				}
				int color = switch (p.style()) {
					case BOLD, HEAD -> text;
					case LINK -> accent;
					case CODE -> Colors.mix(muted, text, 0.8f);
					default -> body;
				};
				float cy = ly + l.h() / 2f;
				if (p.style() == HEAD && p.size() > TEXT) Txt.Display.draw(g, p.text(), px, cy, p.size(), color);
				else Txt.draw(g, p.text(), px, cy, p.size(), color);
				if (p.link() != null) {
					boolean over = inside(px, ly, p.w(), l.h());
					if (over) Draw.hline(g, px, Math.round(cy + p.size() / 2f + 1), p.w(), accent);
					String link = p.link();
					hit(px, ly, p.w(), l.h(), f -> openLink(link), false);
				}
			}
		}
		y = top + pageHeight;
	}

	/**
	 * Lines of words and pictures for a column `w` wide. A picture's pixels count as half a menu
	 * unit (as the launcher shows them), never wider than the column.
	 */
	List<PageLine> layoutPage(List<GameMods.Block> blocks, int w) {
		List<PageLine> out = new ArrayList<>();
		int[] at = {0};
		for (GameMods.Block b : blocks) {
			switch (b.kind()) {
				case "hr" -> {
					out.add(new PageLine(at[0], 10, List.of(), true, 0));
					at[0] += 10;
					continue;
				}
				case "h" -> at[0] += out.isEmpty() ? 0 : 6;
				default -> {}
			}
			boolean head = b.kind().equals("h");
			float size = head ? (b.n() <= 1 ? 11f : b.n() == 2 ? 10f : TEXT) : b.kind().equals("code") ? SMALL : TEXT;
			int lineH = head ? Math.round(size) + 6 : 11;
			int indent = b.kind().equals("li") ? 10 * Math.max(1, b.n()) : b.kind().equals("q") ? 8 : 0;
			int quote = b.kind().equals("q") ? 1 : 0;
			List<Piece> row = new ArrayList<>();
			int[] cx = {indent};
			int[] rowH = {lineH};
			Runnable flush = () -> {
				if (row.isEmpty()) return;
				int used = row.get(row.size() - 1).x() + row.get(row.size() - 1).w();
				List<Piece> placed = new ArrayList<>(row);
				if (b.center()) {
					int shift = Math.max(0, (w - used) / 2);
					placed.replaceAll(p -> new Piece(p.x() + shift, p.w(), p.text(), p.size(), p.style(), p.link(), p.picture(), p.h()));
				}
				out.add(new PageLine(at[0], rowH[0], placed, false, quote));
				at[0] += rowH[0] + (rowH[0] > lineH ? 3 : 0);
				row.clear();
				cx[0] = indent;
				rowH[0] = lineH;
			};
			if (b.kind().equals("li")) {
				String mark = b.mark().isEmpty() ? "•" : b.mark();
				float mw = Txt.width(mark, size);
				row.add(new Piece(indent - 3 - Math.round(mw), Math.round(mw), mark, size, BODY, null, null, 0));
			}
			for (GameMods.Run r : b.runs()) {
				if (r.picture() != null) {
					int pw = Math.max(1, r.w() / 2), ph = Math.max(1, r.h() / 2);
					if (pw > w - indent) {
						ph = Math.max(1, ph * (w - indent) / pw);
						pw = w - indent;
					}
					if (cx[0] > indent && cx[0] + pw > w) flush.run();
					row.add(new Piece(cx[0], pw, null, size, BODY, r.link(), r.picture(), ph));
					cx[0] += pw + 3;
					rowH[0] = Math.max(rowH[0], ph);
					continue;
				}
				int style = head ? HEAD : b.kind().equals("code") ? CODE : r.link() != null ? LINK : r.bold() ? BOLD : BODY;
				String[] parts = r.text().split("\n", -1);
				for (int k = 0; k < parts.length; k++) {
					if (k > 0) flush.run();
					String part = parts[k];
					int from = 0;
					// Words with the space after them, so a run may end in the middle of one.
					while (from < part.length()) {
						int sp = part.indexOf(' ', from);
						int to = sp < 0 ? part.length() : sp + 1;
						String word = part.substring(from, to);
						from = to;
						float ww = head && size > TEXT ? Txt.Display.width(word, size) : Txt.width(word, size);
						String bare = word.stripTrailing();
						float bw = head && size > TEXT ? Txt.Display.width(bare, size) : Txt.width(bare, size);
						if (bare.isEmpty()) {
							if (cx[0] > indent) cx[0] += Math.round(ww);
							continue;
						}
						if (cx[0] > indent && cx[0] + bw > w) flush.run();
						// A word wider than the column is cut where it fits.
						while (bw > w - indent && bare.length() > 1) {
							int cut = bare.length() - 1;
							while (cut > 1 && Txt.width(bare.substring(0, cut), size) > w - indent) cut--;
							row.add(new Piece(cx[0], Math.round(Txt.width(bare.substring(0, cut), size)), bare.substring(0, cut), size, style, r.link(), null, 0));
							flush.run();
							bare = bare.substring(cut);
							bw = Txt.width(bare, size);
						}
						row.add(new Piece(cx[0], Math.round(bw), bare, size, style, r.link(), null, 0));
						cx[0] += Math.round(ww);
					}
				}
			}
			flush.run();
			at[0] += head ? 2 : 5;
		}
		pageHeight = at[0];
		return out;
	}

	/** Other mods need the one being switched off: they go off with it, or nothing happens. */
	void confirmRow(GameMods.Confirm c) {
		beginCard(null);
		note(Lang.tr("aerion.add.needed").replace("{}", String.join(", ", c.names())));
		String yes = Lang.tr("aerion.add.offTogether"), no = Lang.tr("aerion.add.cancel");
		int w = Math.round(Txt.width(yes, SMALL)) + 16;
		smallButton(x, y, w, 14, yes, true, () -> {
			if (c.remove()) GameMods.remove(c.item(), true);
			else GameMods.switchMod(c.item(), false, true);
		});
		smallButton(x + w + 4, y, Math.round(Txt.width(no, SMALL)) + 16, 14, no, false, () -> GameMods.confirm = null);
		y += 18;
		endCard();
	}

	void tiles(int left, int w, List<String> all) {
		filters(left);
		HudConfig cfg = AerionClient.hud();
		List<String> items = new ArrayList<>();
		for (String id : all) {
			boolean on = enabled(cfg, id);
			if (listFilter.equals("all") || listFilter.equals("on") == on) items.add(id);
		}
		if (items.isEmpty()) {
			note(Lang.tr("aerion.sound.empty"));
			return;
		}
		// As many columns as fit tiles of at least 76 units (2 to 4); live previews need some height.
		int cols = Math.max(2, Math.min(4, (w + GAP) / (76 + GAP)));
		int cw = (w - (cols - 1) * GAP) / cols, ch = newLayout() ? 54 : 50;
		for (int i = 0; i < items.size(); i++) {
			int ty = y + (i / cols) * (ch + GAP);
			// Out of view: not drawn at all (each tile draws its module live).
			if (clipping && (ty + ch < viewTop || ty > viewBottom)) continue;
			tileAt(cfg, items.get(i), left + (i % cols) * (cw + GAP), ty, cw, ch);
		}
		y += ((items.size() + cols - 1) / cols) * (ch + GAP);
	}

	/**
	 * A big icon over a band with the name. A tile that is on shows it with its switch and an icon in
	 * the accent; the band stays quiet, so a page of switched-on tiles isn't a wall of colour.
	 */
	void tileAt(HudConfig cfg, String id, int cx, int cy, int w, int h) {
		boolean on = enabled(cfg, id), over = inside(cx, cy, w, h);
		float lift = ease("tile" + id, over ? 1 : 0);
		if (animationsOn()) cy -= Math.round(lift * 2f);
		// A long name takes two lines in a taller band instead of being cut off.
		// New layout: the switch sits in the band beside the name, so it never covers the preview.
		boolean fresh = newLayout();
		String[] lines = twoLines(name(id), fresh ? w - 34 : w - 8, SMALL);
		int band = lines.length == 1 ? 15 : 23;
		Draw.rounded(g, cx, cy, w, h, 4, Colors.mix(tile, control, lift));
		int bandColor = Colors.mix(control, track, lift);
		Draw.rounded(g, cx, cy + h - band, w, band, 4, bandColor);
		g.fill(cx, cy + h - band, cx + w, cy + h - band + 4, bandColor);
		// An icon, in the accent when on (the owner preferred icons to live previews, 2026-12-07).
		int icon = fresh ? 18 : 16;
		Icons.draw(g, id, cx + (w - icon) / 2f, cy + (h - band - icon) / 2f, icon, on ? accent : muted);
		if (id.equals(detail)) Draw.control(g, cx, cy, w, h, 4, accent, 0);
		int nameColor = on || over ? text : muted;
		float mid = cy + h - band / 2f;
		if (fresh) {
			for (int i = 0; i < lines.length; i++) Txt.draw(g, lines[i], cx + 6, mid + (lines.length == 1 ? 0 : i == 0 ? -4 : 4), SMALL, nameColor);
		} else if (lines.length == 1) {
			Txt.center(g, lines[0], cx + w / 2f, mid, SMALL, nameColor);
		} else {
			Txt.center(g, lines[0], cx + w / 2f, mid - 4, SMALL, nameColor);
			Txt.center(g, lines[1], cx + w / 2f, mid + 4, SMALL, nameColor);
		}
		int sx = cx + w - 24, sy = fresh ? Math.round(mid - 4.5f) : cy + 5;
		switchAt("tile" + id, sx, sy, on);
		hit(sx - 3, fresh ? cy + h - band : cy, 27, fresh ? band : 16, f -> {
			setEnabled(cfg, id, !on);
			touch();
		}, false);
		hit(cx, cy, w, h, f -> {
			// Beside the list, the open one closes again; another one takes its place.
			boolean again = id.equals(detail) && splitX >= 0;
			detail = again ? null : id;
			sub = Sub.GENERAL;
			scroll = 0;
		}, false);
	}

	// --- controls ----------------------------------------------------------------------------

	int controlX() {
		if (indented >= 0) return indented;
		return x + Math.min(112, colW * 45 / 100);
	}

	int controlW() {
		return x + colW - controlX() - reserve;
	}

	void hit(int hx, int hy, int w, int h, DoubleConsumer action, boolean slider) {
		hits.add(new Hit(hx, hy, w, h, action, slider, clipping, viewTop, viewBottom));
	}

	boolean inside(int cx, int cy, int w, int h) {
		if (clipping && (mouseY < viewTop || mouseY >= viewBottom)) return false;
		return mouseX >= cx && mouseY >= cy && mouseX < cx + w && mouseY < cy + h;
	}

	/** A control's fill: the accent when chosen (as in the sidebar), lighter under the pointer. */
	int body(boolean on, boolean over) {
		return on ? (over ? Colors.mix(accent, 0xFFFFFFFF, 0.08f) : accent) : over ? track : control;
	}

	void button(int bx, int by, int w, int h, String label, boolean on, Runnable action) {
		boolean over = inside(bx, by, w, h);
		if (on) block(bx, by, w, h, body(true, over));
		else Draw.rounded(g, bx, by, w, h, 3, body(false, over));
		Txt.center(g, label, bx + w / 2f, by + h / 2f, TEXT, on ? accentText : text);
		hit(bx, by, w, h, f -> action.run(), false);
	}

	/**
	 * The launcher's own shape: a solid block with a darker lower edge (main buttons, the open
	 * section's icon tile).
	 */
	void block(int bx, int by, int w, int h, int color) {
		Draw.rounded(g, bx, by, w, h, 3, Colors.mix(color, 0xFF000000, 0.22f));
		Draw.rounded(g, bx, by, w, h - 2, 3, color);
	}

	void smallButton(int bx, int by, int w, int h, String label, boolean on, Runnable action) {
		boolean over = inside(bx, by, w, h);
		Draw.rounded(g, bx, by, w, h, 3, body(on, over));
		Txt.center(g, label, bx + w / 2f, by + h / 2f, SMALL, on ? accentText : over ? text : muted);
		hit(bx, by, w, h, f -> action.run(), false);
	}

	void iconButton(int bx, int by, int size, String icon, Runnable action) {
		boolean over = inside(bx, by, size, size);
		if (over) Draw.rounded(g, bx, by, size, size, 3, control);
		Icons.draw(g, icon, bx + 2, by + 2, size - 4, over ? text : muted);
		hit(bx, by, size, size, f -> action.run(), false);
	}

	float ease(String key, float target) {
		float v = eased.getOrDefault(key, target);
		v += (target - v) * Math.min(1f, dt * 16f);
		if (Math.abs(target - v) < 0.01f) v = target;
		eased.put(key, v);
		return v;
	}

	/** Like {@link #ease}, but jumps straight to the target when animations are off. */
	float glide(String key, float target) {
		if (!animationsOn()) {
			eased.put(key, target);
			return target;
		}
		return ease(key, target);
	}

	/** How far an opening (a section, a drop-down) has unfolded, 0..1; closed, it starts again from 0. */
	float unfold(String key, boolean open) {
		if (!open) {
			eased.put("unfold" + key, 0f);
			return 0f;
		}
		return glide("unfold" + key, 1f);
	}

	void switchAt(String key, int sx, int sy, boolean on) {
		float t = ease("sw" + key, on ? 1 : 0);
		// Even sizes, so both round ends and the knob's margin come out alike at any scale.
		Draw.rounded(g, sx, sy, 20, 10, 5, Colors.mix(track, accent, t));
		Draw.rounded(g, sx + 1 + Math.round(10 * t), sy + 1, 8, 8, 4, Colors.mix(muted, accentText, t));
	}

	/**
	 * A group of settings: a quiet heading, then one surface that holds the group's rows (inside an
	 * open section, the section's heading stands for it).
	 */
	void beginCard(String title) {
		// Inside an open section the section's card holds every group: no card of its own.
		if (foldCard) return;
		if (inCard) closeCard();
		openCard(title);
		if (title != null && !inFold) {
			// The group's name at the top of its card, as a section's, a hairline under it.
			Txt.Display.draw(g, title, x, y + 9, 6.5f, text);
			y += 18;
			Draw.hline(g, x - ROW_IN, y, colW + 2 * ROW_IN, Colors.mix(tile, text, 0.07f));
			y += 1;
			cardTop = y;
		}
	}

	/** How far a card's rows are in from its edge: a flat one has no edge, its rows line up with the page. */
	private int cardIn() {
		return flatCards ? 0 : ROW_IN;
	}

	void openCard(String title) {
		cardKey = section + ":" + detail + ":" + liveTab + ":" + title + ":" + cardSeq++;
		cardStart = y;
		Integer h = cards.get(cardKey);
		// Its first frame has no height yet: the rows show without the surface for one frame.
		if (h != null && y + h >= viewTop - 40 && !flatCards) Draw.rounded(g, x, y, colW, h, 5, tile);
		x += cardIn();
		colW -= 2 * cardIn();
		y += CARD_PAD;
		cardTop = y;
		cardRows = 0;
		inCard = true;
	}

	void endCard() {
		if (foldCard) return;
		if (!inCard) {
			y += 6;
			return;
		}
		closeCard();
	}

	void closeCard() {
		inCard = false;
		x -= cardIn();
		colW += 2 * cardIn();
		if (y == cardTop && !foldCard) {
			// Nothing in it: no surface.
			y = cardStart;
			cards.remove(cardKey);
			return;
		}
		y += CARD_PAD;
		cards.put(cardKey, y - cardStart);
		y += 9;
	}

	/**
	 * One setting. In a group: flush on the group's surface, a hairline above all but the first,
	 * lighter under the pointer. On its own: on a panel of its own.
	 */
	void beginRow(String key) {
		rowKey = section + ":" + detail + ":" + sub + ":" + key;
		// Two rows may read the same ("Size" of each hand): each has its own height and motion.
		String name = rowKey;
		for (int n = 2; !rowsDrawn.add(rowKey); n++) rowKey = name + "#" + n;
		rowTop = y;
		int h = rows.getOrDefault(rowKey, ROW + 2 * ROW_PAD);
		if (flashRow != null && (key.equals(flashRow) || key.endsWith(":" + flashRow))) {
			if (flashScroll) {
				scroll = Math.max(0, y - (viewTop + 2 - scroll) - 30);
				flashScroll = false;
			}
			float age = (System.nanoTime() - flashAt) / 1e9f, a = age < 1.4f ? 1f : Math.max(0f, 1f - (age - 1.4f) / 0.8f);
			int fx = inCard ? x - ROW_IN + 1 : x, fw = inCard ? colW + 2 * ROW_IN - 2 : colW;
			if (a > 0) Draw.control(g, fx, y, fw, h, 3, Colors.alpha(accent, Math.round(0xFF * a)), 0);
		}
		if (inCard) {
			if (cardRows++ > 0) Draw.hline(g, x, y, colW, Colors.mix(tile, text, 0.07f));
			float glow = ease("row" + rowKey, inside(x - ROW_IN, y, colW + 2 * ROW_IN, h) ? 1 : 0);
			if (glow > 0.02f) Draw.rounded(g, x - ROW_IN + 2, y + 1, colW + 2 * ROW_IN - 4, h - 1, 3, Colors.alpha(control, Math.round(0xFF * glow)));
		} else {
			boolean over = inside(x, y, colW, h);
			Draw.rounded(g, x, y, colW, h, 4, Colors.mix(tile, control, ease("row" + rowKey, over ? 1 : 0)));
			x += ROW_IN;
			colW -= 2 * ROW_IN;
		}
		y += ROW_PAD;
	}

	void endRow() {
		y += ROW_PAD;
		rows.put(rowKey, y - rowTop);
		if (inCard) return;
		x -= ROW_IN;
		colW += 2 * ROW_IN;
		y += 3;
	}

	/** How far a setting that depends on the one above is set in. */
	private static final int INDENT = 9;
	/** Where the controls start while rows are set in: in line with the others; -1 when they aren't. */
	private int indented = -1;

	/** Sets the rows that follow in under the one above, or back out. */
	void indent(boolean in) {
		if (in) {
			indented = controlX();
			x += INDENT;
			colW -= INDENT;
		} else {
			indented = -1;
			x -= INDENT;
			colW += INDENT;
		}
	}

	/** The heading of a part of the settings; in a section's card its rows go on in that card. */
	void part(String title) {
		if (!foldCard) beginCard(null);
		else if (cardRows > 0) y += 8;
		Txt.Display.draw(g, title.toUpperCase(Locale.ROOT), x + 1, y + 5, 5.5f, muted);
		y += 13;
		cardRows = 0;
	}

	/** What is picked among choices: lifted, not coloured (the accent is for actions). */
	int picked() {
		return Colors.mix(control, text, 0.16f);
	}

	/** The small accent mark at the left of the open row in a list. */
	void openMark(int mx, int my, int h) {
		Draw.rounded(g, mx, my + 4, 2, h - 8, 1, accent);
	}

	/**
	 * "Starts working after a restart", with a button that restarts the game straight back into
	 * this world or server when the launcher can bring it back.
	 */
	void restartHint(boolean small) {
		if (small) note(Lang.tr("aerion.hint.restart"));
		else description(Lang.tr("aerion.hint.restart"));
		if (!AerionClient.canRelaunch()) return;
		String label = Lang.tr("aerion.hint.restartNow");
		int w = Math.min(colW, (int) Txt.width(label, TEXT) + 20);
		button(x, y, w, 16, label, true, () -> {
			close();
			AerionClient.restartAndReturn();
		});
		y += 22;
	}

	/** A module's description: readable text, a little apart from the settings under it. */
	void description(String s) {
		y += 1;
		// Wrapped by the small size's widths, with room for the slightly larger letters.
		for (String row : wrap(s, colW - 16)) {
			Txt.draw(g, row, x + 2, y + 5, 7.5f, Colors.mix(muted, text, 0.45f));
			y += 11;
		}
		y += 6;
	}

	void note(String s) {
		if (inCard) y += 2;
		for (String row : wrap(s, colW)) {
			Txt.draw(g, row, x, y + 5, SMALL, muted);
			y += 10;
		}
		y += 3;
	}

	void toggle(String label, boolean on, Consumer<Boolean> set) {
		beginRow(label);
		int w = colW - reserve;
		// A label too long for a narrow column takes two lines instead of running under the switch.
		String[] lines = twoLines(label, w - 28, TEXT);
		int extra = lines.length > 1 ? 9 : 0;
		if (lines.length > 1) {
			Txt.draw(g, lines[0], x, y + ROW / 2f - 4, TEXT, text);
			Txt.draw(g, lines[1], x, y + ROW / 2f + 6, TEXT, text);
		} else {
			Txt.draw(g, lines[0], x, y + ROW / 2f, TEXT, text);
		}
		int mid = y + extra / 2;
		switchAt(rowKey, x + w - 20, mid + 3, on);
		hit(x - ROW_IN, y - ROW_PAD, w + 2 * ROW_IN, ROW + extra + 2 * ROW_PAD, f -> {
			set.accept(!on);
			touch();
		}, false);
		y += ROW + extra;
		endRow();
	}

	/**
	 * A small arrow that puts a slider back to its default value; faint and inactive while the value
	 * already is the default.
	 */
	void resetButton(int px, int py, boolean changed, Runnable reset) {
		boolean over = changed && inside(px, py, 12, 12);
		if (over) Draw.rounded(g, px, py, 12, 12, 2, control);
		Icons.draw(g, "undo", px + 2, py + 2, 8, over ? text : changed ? muted : Colors.alpha(muted, 0x40));
		if (changed) hit(px, py, 12, 12, f -> {
			reset.run();
			touch();
		}, false);
	}

	/** Value slider; the number sits on the bar, the reset arrow after it. */
	void slider(String label, int value, int def, int min, int max, int step, String unit, Consumer<Integer> set) {
		beginRow(label);
		int bx = controlX(), w = controlW() - 44, ty = y + ROW / 2 - 1;
		Txt.draw(g, ellipsize(label, bx - x - 6), x, y + ROW / 2f, TEXT, text);
		// The fill and knob glide to a new value (but follow the pointer while dragged); the knob
		// grows a little under the pointer.
		float f = (float) (Math.max(min, Math.min(max, value)) - min) / Math.max(1, max - min);
		boolean held = sliding != null && sliding.x == bx && sliding.y == y, over = held || inside(bx, y, w, ROW);
		if (held) eased.put("slide" + rowKey, f);
		else f = glide("slide" + rowKey, f);
		float grow = glide("knob" + rowKey, over ? 1 : 0);
		Draw.slider(g, bx, ty, w, 3, f, 7 + 2 * grow, track, accent, Colors.mix(accent, 0xFFFFFFFF, grow));
		// The number can be typed: a click on it opens a small field, Enter keeps it (within the
		// slider's range), Esc drops it.
		String numKey = "num:" + rowKey;
		boolean typing = numKey.equals(fieldKey);
		int nx = bx + w + 3, nw = 28;
		if (typing) {
			Draw.control(g, nx, y + 2, nw, ROW - 4, 3, accent, tile);
			String typed = tail(fieldText + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), nw - 4, SMALL);
			Txt.draw(g, typed, nx + nw - 2 - Txt.width(typed, SMALL), y + ROW / 2f, SMALL, text);
		} else {
			String shown = value + unit;
			boolean overNum = inside(nx, y + 2, nw, ROW - 4);
			if (overNum) Draw.rounded(g, nx, y + 2, nw, ROW - 4, 3, control);
			Txt.draw(g, shown, bx + w + 30 - Txt.width(shown, SMALL), y + ROW / 2f, SMALL, overNum ? text : muted);
		}
		hit(nx, y + 2, nw, ROW - 4, fr -> {
			fieldKey = numKey;
			fieldText = String.valueOf(value);
			fieldDone = typed -> {
				String digits = typed.replaceAll("[^0-9-]", "");
				try {
					int v = Integer.parseInt(digits);
					set.accept(Math.max(min, Math.min(max, v)));
					touch();
				} catch (NumberFormatException ignored) {
					// Nothing usable typed: the value stays.
				}
			};
		}, false);
		hit(bx, y, w, ROW, fr -> {
			int v = min + Math.round((float) (fr * (max - min)) / step) * step;
			set.accept(Math.max(min, Math.min(max, v)));
			touch();
		}, true);
		resetButton(bx + w + 32, y + (ROW - 12) / 2, value != def, () -> set.accept(def));
		y += ROW;
		endRow();
	}

	/** Mutually exclusive buttons on the label's row, or under it when they don't fit. */
	void choice(String label, String[] values, String[] labels, String current, Consumer<String> set) {
		choice(label, values, labels, current, false, set);
	}

	/** `stacked`: the name on its own line and the choices across the whole row, even when they would fit beside it. */
	void choice(String label, String[] values, String[] labels, String current, boolean stacked, Consumer<String> set) {
		float widest = 0;
		for (String l : labels) widest = Math.max(widest, Txt.width(l, SMALL));
		if (widest + 8 > (float) (colW - reserve) / values.length) {
			dropdown(label, values, labels, current, set);
		} else if (stacked || widest + 8 > (float) controlW() / values.length) {
			beginRow(label);
			Txt.draw(g, label, x, y + 6, TEXT, text);
			y += 13;
			segments(x, colW - reserve, values, labels, current, set);
			y += ROW - 4;
			endRow();
		} else {
			choiceRow(label, values, labels, current, set);
		}
	}

	/**
	 * Too many choices for one strip (e.g. a quick wheel slot): a drop-down showing the chosen one;
	 * a click opens the list under it, picking closes it.
	 */
	void dropdown(String label, String[] values, String[] labels, String current, Consumer<String> set) {
		String id = "drop:" + label;
		boolean open = id.equals(expanded);
		beginRow(id);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		int bx = controlX(), bw = controlW(), bh = ROW - 4, by = y + 2;
		String shown = current;
		for (int i = 0; i < values.length; i++) if (values[i].equals(current)) shown = labels[i];
		boolean over = inside(bx, by, bw, bh);
		Draw.rounded(g, bx, by, bw, bh, 3, open || over ? Colors.mix(control, text, 0.08f) : control);
		Txt.draw(g, ellipsize(shown, bw - 22, SMALL), bx + 7, by + bh / 2f, SMALL, text);
		// A small arrow: down when closed, up when open.
		int ax = bx + bw - 12, ay = by + bh / 2;
		dropArrow(ax, ay, open);
		hit(bx, by, bw, bh, f -> expanded = open ? null : id, false);
		y += ROW;
		float unfolded = unfold(id, open);
		if (open) {
			int ih = ROW - 5, full = values.length * ih + 4, cut = Math.round(full * unfolded), top = y - 1;
			// It unfolds downwards: drawn whole, cut at what has opened so far.
			g.scissor(bx - 1, top, bx + bw + 1, top + cut);
			Draw.rounded(g, bx, y - 1, bw, full, 3, Colors.alpha(control, 0xF0));
			int iy = y + 1;
			for (int i = 0; i < values.length; i++) {
				String v = values[i];
				boolean on = v.equals(current), hover = inside(bx + 2, iy, bw - 4, ih);
				if (on || hover) Draw.rounded(g, bx + 2, iy, bw - 4, ih, 2, on ? picked() : Colors.mix(control, text, 0.08f));
				Txt.draw(g, labels[i], bx + 7, iy + ih / 2f, SMALL, on || hover ? text : muted);
				hit(bx + 2, iy, bw - 4, ih, f -> {
					set.accept(v);
					touch();
					expanded = null;
				}, false);
				iy += ih;
			}
			g.endScissor();
			y = top + cut + 4;
		}
		endRow();
	}

	/**
	 * Several choices at once from one drop-down, kept as "a|b" (in the order offered): a click
	 * ticks or unticks one and the list stays open; the last one can't be unticked.
	 */
	void multiDropdown(String label, String[] values, String[] labels, String current, Consumer<String> set) {
		String id = "drop:" + label;
		boolean open = id.equals(expanded);
		List<String> on = new ArrayList<>(List.of(current.split("\\|")));
		beginRow(id);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		int bx = controlX(), bw = controlW(), bh = ROW - 4, by = y + 2;
		StringBuilder shown = new StringBuilder();
		for (int i = 0; i < values.length; i++) if (on.contains(values[i])) shown.append(shown.isEmpty() ? "" : "  ").append(labels[i]);
		if (shown.isEmpty()) shown.append(current);
		boolean over = inside(bx, by, bw, bh);
		Draw.rounded(g, bx, by, bw, bh, 3, open || over ? Colors.mix(control, text, 0.08f) : control);
		Txt.draw(g, ellipsize(shown.toString(), bw - 22, SMALL), bx + 7, by + bh / 2f, SMALL, text);
		dropArrow(bx + bw - 12, by + bh / 2, open);
		hit(bx, by, bw, bh, f -> expanded = open ? null : id, false);
		y += ROW;
		float unfolded = unfold(id, open);
		if (open) {
			int ih = ROW - 5, full = values.length * ih + 4, cut = Math.round(full * unfolded), top = y - 1;
			g.scissor(bx - 1, top, bx + bw + 1, top + cut);
			Draw.rounded(g, bx, y - 1, bw, full, 3, Colors.alpha(control, 0xF0));
			int iy = y + 1;
			for (int i = 0; i < values.length; i++) {
				String v = values[i];
				boolean ticked = on.contains(v), hover = inside(bx + 2, iy, bw - 4, ih);
				if (hover) Draw.rounded(g, bx + 2, iy, bw - 4, ih, 2, Colors.mix(control, text, 0.08f));
				Draw.rounded(g, bx + 6, iy + ih / 2 - 3, 7, 7, 2, ticked ? accent : track);
				if (ticked) Icons.draw(g, "check", bx + 6.5f, iy + ih / 2f - 2.5f, 6, accentText);
				Txt.draw(g, labels[i], bx + 18, iy + ih / 2f, SMALL, ticked || hover ? text : muted);
				hit(bx + 2, iy, bw - 4, ih, f -> {
					List<String> next = new ArrayList<>();
					for (String w : values) if (w.equals(v) ? !ticked : on.contains(w)) next.add(w);
					if (!next.isEmpty()) set.accept(String.join("|", next));
					touch();
				}, false);
				iy += ih;
			}
			g.endScissor();
			y = top + cut + 4;
		}
		endRow();
	}

	/**
	 * Several situations picked from one drop-down (stored as "combat,lowHealth"): a click on one
	 * ticks or unticks it and the list stays open; the first row (`none`: "always" or "never")
	 * clears them.
	 */
	void situations(String label, String none, String[] values, String current, Consumer<String> set) {
		String id = "drop:" + label;
		boolean open = id.equals(expanded);
		List<String> on = Situations.picked(current);
		beginRow(id);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		int bx = controlX(), bw = controlW(), bh = ROW - 4, by = y + 2;
		String shown = on.isEmpty() ? Lang.tr("aerion.choice." + none) : Lang.tr("aerion.choice." + on.get(0)) + (on.size() > 1 ? " +" + (on.size() - 1) : "");
		boolean over = inside(bx, by, bw, bh);
		Draw.rounded(g, bx, by, bw, bh, 3, open || over ? Colors.mix(control, text, 0.08f) : control);
		Txt.draw(g, ellipsize(shown, bw - 22, SMALL), bx + 7, by + bh / 2f, SMALL, text);
		int ax = bx + bw - 12, ay = by + bh / 2;
		dropArrow(ax, ay, open);
		hit(bx, by, bw, bh, f -> expanded = open ? null : id, false);
		y += ROW;
		float unfolded = unfold(id, open);
		if (open) {
			int ih = ROW - 5, count = values.length + 1, full = count * ih + 4, cut = Math.round(full * unfolded), top = y - 1;
			g.scissor(bx - 1, top, bx + bw + 1, top + cut);
			Draw.rounded(g, bx, y - 1, bw, full, 3, Colors.alpha(control, 0xF0));
			int iy = y + 1;
			for (int i = 0; i < count; i++) {
				String v = i == 0 ? none : values[i - 1];
				boolean ticked = i == 0 ? on.isEmpty() : on.contains(v), hover = inside(bx + 2, iy, bw - 4, ih);
				if (hover) Draw.rounded(g, bx + 2, iy, bw - 4, ih, 2, Colors.mix(control, text, 0.08f));
				// A tick box: filled with the accent when picked.
				int cb = ih - 5, cx = bx + 6, cy = iy + (ih - cb) / 2;
				Draw.rounded(g, cx, cy, cb, cb, 2, ticked ? accent : Colors.mix(control, text, 0.18f));
				if (ticked) Icons.draw(g, "check", cx + 0.5f, cy + 0.5f, cb - 1, accentText);
				Txt.draw(g, Lang.tr("aerion.choice." + v), cx + cb + 6, iy + ih / 2f, SMALL, ticked || hover ? text : muted);
				hit(bx + 2, iy, bw - 4, ih, f -> {
					List<String> next = new ArrayList<>(on);
					if (v.equals(none)) next.clear();
					else if (!next.remove(v)) next.add(v);
					set.accept(next.isEmpty() ? none : String.join(",", next));
					touch();
				}, false);
				iy += ih;
			}
			g.endScissor();
			y = top + cut + 4;
		}
		endRow();
	}

	void choiceRow(String label, String[] values, String[] labels, String current, Consumer<String> set) {
		beginRow(label);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		y += 2;
		segments(controlX(), controlW(), values, labels, current, set);
		y += ROW - 2;
		endRow();
	}

	void segments(int sx, int width, String[] values, String[] labels, String current, Consumer<String> set) {
		int n = values.length, h = ROW - 4;
		Draw.rounded(g, sx, y, width, h, 3, control);
		// The picked part's lift slides over to a newly picked one.
		int pick = -1;
		for (int i = 0; i < n; i++) if (values[i].equals(current)) pick = i;
		if (pick >= 0) {
			float at = glide("seg" + rowKey + "@" + sx, pick);
			int l = Math.round(sx + at * width / n), r = Math.round(sx + (at + 1) * width / n);
			Draw.rounded(g, l + 1, y + 1, r - l - 2, h - 2, 2, picked());
		}
		for (int i = 0; i < n; i++) {
			String v = values[i];
			// Edges from the whole width, so strips of 3 and 4 parts end at the same place.
			int cx = sx + i * width / n, w = sx + (i + 1) * width / n - cx;
			boolean on = v.equals(current), over = inside(cx, y, w, h);
			// The chosen part is lifted, not filled with the accent: it is a choice, not an action.
			if (!on && over) Draw.rounded(g, cx + 1, y + 1, w - 2, h - 2, 2, Colors.mix(control, text, 0.06f));
			Txt.center(g, labels[i], cx + w / 2f, y + h / 2f, SMALL, on || over ? text : muted);
			hit(cx, y, w, h, f -> {
				set.accept(v);
				touch();
			}, false);
		}
	}

	/** Named choices, chroma, and a custom colour whose picker opens on demand. */
	void color(String id, String label, String[] words, String[] wordLabels, String current, Consumer<String> set) {
		color(id, label, words, wordLabels, current, true, set);
	}

	void color(String id, String label, String[] words, String[] wordLabels, String current, boolean withChroma, Consumer<String> set) {
		beginRow("color:" + id);
		boolean open = id.equals(expanded);
		boolean custom = current != null && current.startsWith("#");
		boolean chroma = Chroma.VALUE.equals(current);
		// On the row: a swatch of what is set and its name; a click opens the choices under it.
		String shown = custom ? colorName(Theme.color(current, 0xFFFFFFFF)) : chroma ? Lang.tr("aerion.style.chroma") : current;
		for (int i = 0; i < words.length; i++) if (words[i].equals(current)) shown = wordLabels[i];
		int bx = controlX(), bw = controlW(), bh = ROW - 4, by = y + 2;
		Txt.draw(g, ellipsize(label, bx - x - 6), x, y + ROW / 2f, TEXT, text);
		boolean over = inside(bx, by, bw, bh);
		Draw.rounded(g, bx, by, bw, bh, 3, open || over ? Colors.mix(control, text, 0.08f) : control);
		swatch(bx + 3, by + 2, bh - 4, bh - 4, current, chroma, custom);
		Txt.draw(g, ellipsize(shown, bw - bh - 16, SMALL), bx + bh + 3, by + bh / 2f, SMALL, text);
		int ax = bx + bw - 9, ay = by + bh / 2;
		dropArrow(ax, ay, open);
		hit(bx, by, bw, bh, f -> expanded = open ? null : id, false);
		y += ROW;
		if (open) {
			// The choices: named ones, chroma, and the custom colour with its picker.
			int cx = controlX(), cy = y + 1, ch = ROW - 5, right = x + colW - reserve;
			for (int i = 0; i < words.length; i++) {
				String v = words[i];
				int w = Math.round(Txt.width(wordLabels[i], SMALL)) + 10;
				if (cx + w > right && cx > controlX()) {
					cx = controlX();
					cy += ch + 2;
				}
				smallButton(cx, cy, w, ch, wordLabels[i], v.equals(current), () -> {
					set.accept(v);
					touch();
					expanded = null;
				});
				cx += w + 2;
			}
			if (withChroma) {
				String chromaLabel = Lang.tr("aerion.style.chroma");
				int cw = Math.round(Txt.width(chromaLabel, SMALL)) + 10;
				if (cx + cw > right && cx > controlX()) {
					cx = controlX();
					cy += ch + 2;
				}
				smallButton(cx, cy, cw, ch, "", chroma, () -> {
					set.accept(Chroma.VALUE);
					touch();
					expanded = null;
				});
				// The word itself shows what chroma does.
				float pen = cx + 5;
				for (int cp : chromaLabel.codePoints().toArray()) {
					String c = new String(Character.toChars(cp));
					Txt.draw(g, c, pen, cy + ch / 2f, SMALL, Chroma.color(-pen / 60f + 8f, Chroma.DEFAULT_SPEED));
					pen += Txt.width(c, SMALL);
				}
				cx += cw + 2;
			}
			String word = Lang.tr("aerion.style.custom");
			int w = Math.round(Txt.width(custom ? word + " " + current : word, SMALL)) + 10;
			if (cx + w > right && cx > controlX()) {
				cx = controlX();
				cy += ch + 2;
			}
			smallButton(cx, cy, w, ch, custom ? word + " " + current : word, custom, () -> {
				if (!custom) {
					set.accept("#ffffff");
					touch();
				}
			});
			y = cy + ch + 4;
			if (custom) picker(id, current, set);
		}
		endRow();
	}

	/** A small square of a colour value: the colour, chroma's rainbow, the theme's two colours, or empty for none. */
	/** A drop-down's arrow: down when closed, up when open (the launcher's chevron icons). */
	void dropArrow(int ax, int ay, boolean open) {
		Icons.draw(g, open ? "chevronUp" : "chevronDown", ax - 3.5f, ay - 4f, 8, muted);
	}

	void swatch(int sx, int sy, int w, int h, String value, boolean chroma, boolean custom) {
		if (custom) {
			Draw.control(g, sx, sy, w, h, 2, 0x60000000, Theme.color(value, 0xFFFFFFFF));
		} else if (chroma) {
			for (int i = 0; i < w; i++) g.fill(sx + i, sy, sx + i + 1, sy + h, Chroma.color(-i / 6f, Chroma.DEFAULT_SPEED));
		} else if ("accent".equals(value)) {
			Draw.rounded(g, sx, sy, w, h, 2, accent);
		} else if ("vanilla".equals(value)) {
			Draw.vanillaBox(g, sx, sy, w, h, 1f);
		} else if ("theme".equals(value)) {
			// Follows the launcher's theme: its palette mark in the theme's accent.
			Icons.draw(g, "look", sx - 0.5f, sy - 0.5f, Math.max(w, h) + 1, accent);
		} else {
			// None: an empty frame with a slash.
			Draw.outline(g, sx, sy, w, h, muted);
			for (int i = 1; i < Math.min(w, h) - 1; i++) g.fill(sx + w - 1 - i, sy + i, sx + w - i, sy + i + 1, muted);
		}
	}

	/** Saturation and brightness square, hue bar, preview, colour code and ready colours. */
	void picker(String id, String current, Consumer<String> set) {
		int color = Theme.color(current, 0xFFFFFFFF);
		float[] kept = pickers.get(id);
		if (kept == null || (Colors.hsv(kept[0], kept[1], kept[2]) & 0xFFFFFF) != (color & 0xFFFFFF)) {
			kept = Colors.toHsv(color);
			pickers.put(id, kept);
		}
		float[] hsv = kept;
		Runnable apply = () -> {
			set.accept(hex(Colors.hsv(hsv[0], hsv[1], hsv[2])));
			touch();
		};
		int sx = controlX(), total = x + colW - sx - reserve, side = 54, w = total - side - 5, h = 56;
		for (int i = 0; i < w; i++) {
			g.gradient(sx + i, y, sx + i + 1, y + h, Colors.hsv(hsv[0], (float) i / Math.max(1, w - 1), 1f), 0xFF000000);
		}
		int mx = sx + Math.round(hsv[1] * (w - 1)), my = y + Math.round((1 - hsv[2]) * (h - 1));
		Draw.outline(g, mx - 1, my - 1, 3, 3, 0xFF000000);
		Draw.rounded(g, mx - 1, my - 1, 3, 3, 1, 0xFFFFFFFF);
		hit(sx, y, w, h, f -> {
			hsv[1] = (float) f;
			hsv[2] = 1f - (float) hitY;
			apply.run();
		}, true);
		// Preview and code on the right.
		int rx = sx + w + 5;
		Draw.rounded(g, rx, y, side, 26, 3, 0xFF000000 | color);
		boolean editing = id.equals(hexRow);
		Draw.control(g, rx, y + 30, side, 14, 2, editing ? accent : line, control);
		String shown = editing ? "#" + hexText + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : current;
		Txt.center(g, shown, rx + side / 2f, y + 37, SMALL, text);
		hit(rx, y + 30, side, 14, f -> {
			hexRow = id;
			hexText = "";
			hexSet = set;
		}, false);
		y += h + 3;
		// Hue.
		for (int i = 0; i < total; i++) g.fill(sx + i, y, sx + i + 1, y + 6, Colors.hsv((float) i / total, 1f, 1f));
		int hx = sx + Math.round(hsv[0] * (total - 1));
		Draw.outline(g, hx - 1, y, 2, 6, 0xFF000000);
		g.fill(hx - 1, y, hx + 1, y + 6, 0xFFFFFFFF);
		hit(sx, y - 1, total, 8, f -> {
			hsv[0] = Math.min(0.999f, (float) f);
			apply.run();
		}, true);
		y += 9;
		int cx = sx;
		for (int c : SWATCHES) {
			String code = hex(c);
			Draw.control(g, cx, y, 11, 11, 2, code.equalsIgnoreCase(current) ? accent : line, c);
			hit(cx, y, 11, 11, f -> {
				set.accept(code);
				touch();
			}, false);
			cx += 13;
		}
		y += 15;
	}

	static String size(long bytes) {
		if (bytes < 1024) return bytes + " B";
		if (bytes < 1024 * 1024) return Math.round(bytes / 1024.0) + " KB";
		return String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1048576.0);
	}

	// --- tiles -------------------------------------------------------------------------------



	/** The section's tiles; a search looks through modules and features together. */
	List<String> found(List<String> section) {
		if (query.isEmpty()) return section;
		String q = query.toLowerCase(Locale.ROOT);
		List<String> out = new ArrayList<>();
		List<String> all = new ArrayList<>(List.of(Features.MODULE_IDS));
		all.addAll(List.of(FEATURES));
		for (String id : all) {
			if (id.toLowerCase(Locale.ROOT).contains(q) || name(id).toLowerCase(Locale.ROOT).contains(q)) out.add(id);
		}
		return out;
	}

	boolean searchable() {
		return detail == null && capturing == null && section != Section.KEYS && section != Section.LOOK && section != Section.GAME && section != Section.SETTINGS && section != Section.INVENTORY && section != Section.WAYPOINTS && section != Section.MIRRORS && section != Section.PROFILES;
	}

	/** Typing goes straight here, so there is nothing to click first. */
	void searchBox(int bx, int by, int w) {
		Draw.rounded(g, bx, by, w, 14, 3, tile);
		Icons.draw(g, "search", bx + 4, by + 3, 8, muted);
		if (query.isEmpty()) Txt.draw(g, Lang.tr("aerion.search"), bx + 15, by + 7, SMALL, muted);
		else Txt.draw(g, query + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), bx + 15, by + 7, SMALL, text);
	}

	void filters(int left) {
		int bx = left;
		for (String f : new String[] {"all", "on", "off"}) {
			String label = Lang.tr("aerion.filter." + f);
			int w = Math.round(Txt.width(label, SMALL)) + 14;
			boolean on = f.equals(listFilter), over = inside(bx, y, w, 14);
			// The chosen filter is marked softly; the accent is kept for what switches things on.
			Draw.rounded(g, bx, y, w, 14, 3, on ? picked() : over ? control : tile);
			Txt.center(g, label, bx + w / 2f, y + 7, SMALL, on || over ? text : muted);
			hit(bx, y, w, 14, fr -> {
				listFilter = f;
				scroll = 0;
			}, false);
			bx += w + 3;
		}
		y += 20;
	}

	void commitField() {
		if (fieldKey == null) return;
		fieldKey = null;
		fieldEnter = null;
		fieldDone.accept(fieldText);
	}

	/** A text setting: click to type, Enter (or a click elsewhere) keeps it, Esc drops it. */
	void textRow(String key, String label, String value, String placeholder, Consumer<String> done) {
		beginRow("field:" + key);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		int bx = controlX(), w = x + colW - bx;
		boolean typing = key.equals(fieldKey), over = inside(bx, y + 1, w, ROW - 3);
		Draw.control(g, bx, y + 1, w, ROW - 3, 3, typing ? accent : over ? track : line, typing ? tile : control);
		String shown = typing ? fieldText + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : value;
		boolean empty = !typing && value.isEmpty();
		// While typing, the end (where the letters go) stays in view.
		String fit = typing ? tail(shown, w - 10, SMALL) : ellipsize(empty ? placeholder : shown, w - 10);
		Txt.draw(g, fit, bx + 5, y + 1 + (ROW - 3) / 2f, SMALL, empty ? muted : text);
		hit(bx, y + 1, w, ROW - 3, f -> {
			fieldKey = key;
			fieldText = value;
			fieldDone = done;
		}, false);
		y += ROW;
		endRow();
	}
}
