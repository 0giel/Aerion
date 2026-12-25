package pl.aerion.mod.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Logo;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Crosshair;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.features.GameMods;

/** Part of {@link AerionMenu}: The cards and live layouts. */
abstract class MenuLayouts extends MenuNav {
	/** The see-through surface of a window, panel or island: lighter at the top, with a faint light along its edge like glass. */
	void surface(int left, int top, int w, int h) {
		Draw.shadow(g, left, top, w, h, 6);
		glass = glass();
		int lit = Colors.mix(surface, text, 0.03f);
		Draw.roundedGradient(g, left, top, w, h, 6, Colors.alpha(lit, Math.max(0, glass - 0x10)), Colors.alpha(surface, Math.min(0xFF, glass + 0x10)));
		if (glass < 0xFF) Draw.hline(g, left + 6, top + 1, w - 12, Colors.alpha(text, 0x18));
	}

	/** The one loud button of the menu: to the HUD layout. */
	void editHudButton(int bx, int by, int w) {
		int h = 19;
		boolean over = inside(bx, by, w, h);
		block(bx, by, w, h, over ? Colors.mix(accent, 0xFFFFFFFF, 0.12f) : accent);
		String edit = Lang.tr("aerion.live.editHud");
		float ew = Txt.width(edit, TEXT);
		Icons.draw(g, "layout", bx + w / 2f - ew / 2f - 8, by + 4, 10, accentText);
		Txt.draw(g, edit, bx + w / 2f - ew / 2f + 6, by + (h - 2) / 2f, TEXT, accentText);
		hit(bx, by, w, h, f -> toLayout(), false);
	}

	/**
	 * The head over a module's or feature's settings: its icon on a block, its name, what it does (at
	 * most two lines), star and hide, on/off and the switch, which starts `room` before the right end
	 * (the corner's own buttons go after it). Returns the head's height.
	 */
	int detailHead(HudConfig cfg, String id, int px, int top, int pw, int room) {
		int descW = pw - 21;
		descLines.clear();
		String about = Lang.get("aerion.desc." + id);
		if (about != null) {
			List<String> lines = wrap(about, descW);
			descLines.addAll(lines.subList(0, Math.min(2, lines.size())));
			if (lines.size() > 2) descLines.set(1, ellipsize(descLines.get(1) + " " + lines.get(2), descW, SMALL));
		}
		block(px - 2, top + 6, 16, 17, accent);
		Icons.draw(g, id, px + 1, top + 9, 10, accentText);
		boolean on = enabled(cfg, id);
		int sx = px + pw - room;
		String state = Lang.tr(on ? "aerion.state.on" : "aerion.state.off");
		// A long name takes the word's place: the switch says the same.
		if (Txt.Display.width(name(id), HEADING) > sx - px - 66 - Txt.width(state, SMALL)) state = "";
		float stw = Txt.width(state, SMALL);
		int marks = listMarks(Math.round(sx - 8 - stw), top + 8, id);
		Txt.Display.draw(g, heading(name(id), marks - px - 23), px + 19, top + (descLines.isEmpty() ? 14 : 12), HEADING, text);
		Txt.draw(g, state, sx - 5 - stw, top + 14, SMALL, on ? Colors.mix(muted, text, 0.5f) : muted);
		switchAt("head" + id, sx, top + 9, on);
		for (int i = 0; i < descLines.size(); i++) {
			Txt.draw(g, descLines.get(i), px + 19, top + 25 + i * 9, SMALL, Colors.mix(muted, text, 0.45f));
		}
		hit(sx - 3, top + 5, 26, 18, f -> {
			setEnabled(cfg, id, !on);
			touch();
		}, false);
		return descLines.isEmpty() ? 26 : 29 + 9 * descLines.size();
	}

	// --- cards layout --------------------------------------------------------------------------

	boolean cards() {
		return !docked && !fromTitle && cardsLayout();
	}

	void cardsWindow() {
		if (section == Section.START) section = Section.HUD;
		int winW = Math.min(unitsW - 12, WIN_W_NEW), winH = Math.min(unitsH - 12, WIN_H);
		int left = (unitsW - winW) / 2, top = (unitsH - winH) / 2;
		panelX = left;
		panelY = top;
		panelW = winW;
		panelH = winH;
		surface(left, top, winW, winH);
		boolean mods = section == Section.HUD || section == Section.FEATURES || section == Section.PROFILES;
		int side = mods ? SIDE : 0, bodyTop = top + TOP_BAR;
		cardsTabs(left, top, winW);
		Draw.hline(g, left + 1, bodyTop, winW - 2, line);
		splitX = -1;
		if (mods) {
			cardsSide(left, bodyTop, winH - TOP_BAR);
			Draw.vline(g, left + SIDE, bodyTop + 1, winH - TOP_BAR - 2, line);
		}
		Draw.control(g, left, top, winW, winH, 6, line, 0);

		int mainX = left + side + 10, mainW = winW - side - 20;
		boolean searching = !find.isEmpty();
		int head;
		if (searching) {
			Txt.Display.draw(g, Lang.tr("aerion.find.title"), mainX, bodyTop + 13, HEADING, text);
			Txt.draw(g, Lang.tr("aerion.find.hint"), mainX, bodyTop + 25, SMALL, muted);
			head = 34;
		} else if (detail != null) {
			head = pageHead(mainX, bodyTop + 6, mainW - 18);
		} else if (section == Section.HUD || section == Section.FEATURES) {
			head = cardsChips(mainX, bodyTop + 7, mainW);
		} else {
			head = listHead(mainX, bodyTop + 7);
		}
		pageBody(left + side, left + winW - 1, bodyTop + head, top + winH - 4, mainX, mainW, searching, left + winW - 5);
	}

	/** The top bar: the logo, the sections as tabs (just icons when the window is too narrow), and close. */
	void cardsTabs(int left, int top, int winW) {
		Theme t = AerionClient.theme();
		Logo.draw(g, t, left + 9, top + 6, 12);
		// In the sidebar's order: modules, looks, you, the world, extras.
		Section[] all = {Section.HUD, Section.GAME, Section.INVENTORY, Section.LOOK, Section.FRIENDS, Section.KEYS, Section.SETTINGS, Section.SOUNDS, Section.WAYPOINTS, Section.SCHEMATICS, Section.ADD, Section.CLOUD, Section.MIRRORS};
		List<Section> shown = new ArrayList<>();
		for (Section s : all) if (s == Section.FRIENDS ? pl.aerion.mod.features.GameChat.shown() : (s != Section.ADD && s != Section.CLOUD) || GameMods.available()) shown.add(s);
		Section[] tabs = shown.toArray(new Section[0]);
		String[] icons = new String[tabs.length];
		for (int i = 0; i < tabs.length; i++) icons[i] = tabs[i] == Section.HUD ? "features" : navIcon(tabs[i]);
		String[] labels = new String[tabs.length];
		int tx = left + 14 + Logo.width(12), room = left + winW - 26 - tx, full = 0;
		for (int i = 0; i < tabs.length; i++) {
			labels[i] = Lang.tr(tabs[i] == Section.HUD ? "aerion.editor.menu" : "aerion.nav." + navKey(tabs[i]));
			full += Math.round(Txt.width(labels[i], SMALL)) + 22;
		}
		boolean named = full <= room;
		for (int i = 0; i < tabs.length; i++) {
			Section s = tabs[i];
			boolean on = s == section || (s == Section.HUD && (section == Section.FEATURES || section == Section.PROFILES));
			boolean showName = named || on;
			int w = showName ? Math.round(Txt.width(labels[i], SMALL)) + 22 : 18, h = 15, ty = top + 5;
			boolean over = inside(tx, ty, w, h);
			if (on || over) Draw.rounded(g, tx, ty, w, h, 3, on ? picked() : control);
			Icons.draw(g, icons[i], tx + 5, ty + 3.5f, 8, on ? accent : over ? text : muted);
			if (showName) Txt.draw(g, labels[i], tx + 16, ty + h / 2f, SMALL, on || over ? text : muted);
			hit(tx, ty, w, h, f -> go(s, null), false);
			tx += w + 2;
		}
		iconButton(left + winW - 20, top + 5, 14, "close", this::leave);
	}

	/** The left column: the HUD profiles (a click switches, the cog opens its settings), a new one, and the HUD layout. */
	void cardsSide(int left, int top, int h) {
		HudConfig cfg = AerionClient.hud();
		int side = Colors.alpha(sidebar, glass);
		g.scissor(left, top, left + 6, top + h);
		Draw.rounded(g, left, top - 6, 12, h + 6, 6, side);
		g.endScissor();
		g.fill(left + 6, top + 1, left + SIDE, top + h, side);
		int nx = left + 5, w = SIDE - 10, rowH = 18;
		Txt.Display.draw(g, Lang.tr("aerion.nav.profiles").toUpperCase(Locale.ROOT), nx + 4, top + 10, 5f, Colors.mix(sidebar, muted, 0.85f));
		int listTop = top + 18, foot = top + h - 44;
		List<String> names = Profiles.names(cfg);
		String active = Profiles.active(cfg);
		// Only whole rows, so nothing half hidden can be clicked; the wheel over the column scrolls it.
		splitX = left + SIDE;
		int fit = Math.max(1, (foot - listTop) / rowH), first = Math.max(0, Math.min(names.size() - fit, listScroll / rowH));
		listScroll = first * rowH;
		for (int i = first; i < Math.min(names.size(), first + fit); i++) {
			String name = names.get(i);
			int ry = listTop + (i - first) * rowH;
			boolean on = name.equals(active), over = inside(nx, ry, w, rowH - 2);
			if (on || over) Draw.rounded(g, nx, ry, w, rowH - 2, 3, on ? picked() : control);
			Icons.draw(g, "packs", nx + 4, ry + 3, 10, on ? accent : muted);
			Txt.draw(g, ellipsize(name, w - 36), nx + 18, ry + (rowH - 2) / 2f, TEXT, on || over ? text : muted);
			iconButton(nx + w - 15, ry + 1, 14, "settings", () -> {
				commitField();
				if (!name.equals(Profiles.active(cfg))) Profiles.switchTo(cfg, name);
				go(Section.PROFILES, null);
			});
			if (!on) hit(nx, ry, w, rowH - 2, f -> {
				commitField();
				Profiles.switchTo(cfg, name);
			}, false);
		}
		// Below: a new profile (a copy of this one), then the one loud button, to the HUD layout.
		int by = foot + 4, bh = 15;
		String add = "+ " + Lang.tr("aerion.profile.addLong");
		smallButton(nx, by, w, bh, ellipsize(add, w - 8, SMALL), false, () -> {
			commitField();
			Profiles.add(cfg);
			go(Section.PROFILES, null);
		});
		by += bh + 4;
		boolean over = inside(nx, by, w, 19);
		block(nx, by, w, 19, over ? Colors.mix(accent, 0xFFFFFFFF, 0.12f) : accent);
		Txt.center(g, ellipsize(Lang.tr("aerion.live.editHudShort"), w - 8), nx + w / 2f, by + 17 / 2f, TEXT, accentText);
		hit(nx, by, w, 19, f -> toLayout(), false);
	}

	/** Over the grid: which cards (all, HUD, features) and the search, which typing goes straight to. */
	int cardsChips(int cx, int cy, int w) {
		int bx = cx;
		for (String k : new String[] {"all", "hud", "features"}) {
			String label = Lang.tr("aerion.menu." + k);
			int cw = Math.round(Txt.width(label, SMALL)) + 14;
			boolean on = k.equals(cardsKind) && query.isEmpty(), over = inside(bx, cy, cw, 14);
			Draw.rounded(g, bx, cy, cw, 14, 3, on ? picked() : over ? control : tile);
			Txt.center(g, label, bx + cw / 2f, cy + 7, SMALL, on || over ? text : muted);
			hit(bx, cy, cw, 14, f -> {
				cardsKind = k;
				query = "";
				scroll = 0;
			}, false);
			bx += cw + 3;
		}
		int sw = Math.min(130, cx + w - bx - 8);
		if (sw > 40) searchBox(cx + w - sw, cy, sw);
		return 26;
	}

	/** The cards for the chosen kind, or for the search, in name order. */
	List<String> cardIds() {
		String lang = name("fps") + name("zoom");
		if (!lang.equals(cardsLang)) {
			CARDS_SORTED.clear();
			cardsLang = lang;
		}
		List<String> sorted = CARDS_SORTED.computeIfAbsent(cardsKind, k -> {
			List<String> all = new ArrayList<>();
			if (!k.equals("features")) all.addAll(List.of(Features.MODULE_IDS));
			if (!k.equals("hud")) all.addAll(List.of(FEATURES));
			all.sort((a, b) -> BY_NAME.compare(name(a), name(b)));
			return List.copyOf(all);
		});
		if (query.isEmpty()) return sorted;
		List<String> found = found(List.of());
		found.sort((a, b) -> BY_NAME.compare(name(a), name(b)));
		return found;
	}

	void cardGrid(int left, int w) {
		HudConfig cfg = AerionClient.hud();
		List<String> items = cardIds();
		if (items.isEmpty()) {
			note(Lang.tr("aerion.sound.empty"));
			return;
		}
		int cols = Math.max(2, Math.min(5, (w + GAP) / (100 + GAP)));
		int cw = (w - (cols - 1) * GAP) / cols;
		for (int i = 0; i < items.size(); i++) {
			int ty = y + (i / cols) * (CARD_H + GAP);
			if (ty + CARD_H < viewTop || ty > viewBottom) continue;
			cardAt(cfg, items.get(i), left + (i % cols) * (cw + GAP), ty, cw, CARD_H);
		}
		y += ((items.size() + cols - 1) / cols) * (CARD_H + GAP);
	}

	/**
	 * One card: the icon and the name, an Options button (and beside it the HUD layout for a module,
	 * or the key for a feature that has one), and a bar that says whether it is on and switches it.
	 */
	void cardAt(HudConfig cfg, String id, int cx, int cy, int w, int h) {
		boolean on = enabled(cfg, id), over = inside(cx, cy, w, h);
		float lift = ease("card" + id, over ? 1 : 0);
		Draw.rounded(g, cx, cy, w, h, 4, Colors.mix(tile, control, lift));
		Icons.draw(g, id, cx + (w - 16) / 2f, cy + 7, 16, on ? accent : muted);
		Txt.center(g, ellipsize(name(id), w - 10, SMALL), cx + w / 2f, cy + 31, SMALL, on || over ? text : muted);
		int pad = 4, bw = w - 2 * pad;
		// The bar: green when on, red when off, as players know it from other clients; soft, so a
		// page of cards is not a wall of colour.
		int barY = cy + h - pad - 14;
		boolean overBar = inside(cx + pad, barY, bw, 14);
		int bar = on ? Colors.mix(control, ON_GREEN, overBar ? 0.85f : 0.7f) : Colors.mix(control, OFF_RED, overBar ? 0.6f : 0.4f);
		block(cx + pad, barY, bw, 14, bar);
		int barText = Colors.luminance(bar) > 0.55f ? 0xFF111111 : 0xFFFFFFFF;
		Txt.center(g, Lang.tr(on ? "aerion.menu.on" : "aerion.menu.off"), cx + w / 2f, barY + 6, SMALL, barText);
		hit(cx + pad, barY, bw, 14, f -> {
			setEnabled(cfg, id, !on);
			changed = true;
			Recent.note(id);
		}, false);
		// Options, and the second small button.
		int oy = barY - 15;
		boolean module = !isFeature(id), key = !module && Features.key(id) != null;
		int ow = module || key ? bw - 15 : bw;
		smallButton(cx + pad, oy, ow, 13, Lang.tr("aerion.menu.options").toUpperCase(Locale.ROOT), false, () -> openCard(id, Sub.GENERAL));
		if (module) iconButton(cx + pad + ow + 2, oy, 13, "layout", this::toLayout);
		else if (key) iconButton(cx + pad + ow + 2, oy, 13, "keys", () -> openCard(id, Sub.KEY));
		hit(cx, cy, w, h, f -> openCard(id, Sub.GENERAL), false);
	}

	void openCard(String id, Sub tab) {
		detail = id;
		section = isFeature(id) ? Section.FEATURES : Section.HUD;
		sub = tab;
		expanded = null;
		scroll = 0;
	}

	// --- live layout ---------------------------------------------------------------------------

	/** The open module can be resized on the HUD: shown there, not locked. */
	boolean resizable(String id) {
		return id != null && !isFeature(id) && dragHud() && Hud.BOUNDS.containsKey(id) && !HudEditor.locked(id);
	}

	/** Whether a point (menu units) is on the panel as last drawn. */
	boolean onPanel(double ux, double uy) {
		return ux >= panelX && uy >= panelY && ux < panelX + panelW && uy < panelY + panelH;
	}

	/**
	 * The live layout's full window for modules and features: the panel's own rows and groups on
	 * the left, the chosen one's settings on the right, so both sizes look and work alike.
	 */
	void liveSplit(int left, int top, int winW, int winH, int mainX, int mainW) {
		HudConfig cfg = AerionClient.hud();
		groups();
		liveTab = section == Section.HUD ? 0 : 1;
		int listW = Math.min(232, (mainW - 14) / 2), inspX = mainX + listW + 14, inspW = mainX + mainW - inspX;
		splitX = inspX - 7;
		viewTop = Math.max(top + 28, liveChips(cfg, mainX, top + 8));
		viewBottom = top + winH - 4;
		Draw.vline(g, splitX, top + 6, winH - 12, line);
		clipping = true;

		// The rows.
		int maxList = Math.max(0, listHeight - (viewBottom - viewTop));
		listScroll = Math.max(0, Math.min(maxList, listScroll));
		g.scissor(mainX - 5, viewTop, mainX + listW + 5, viewBottom);
		x = mainX;
		colW = listW;
		y = viewTop + 2 - listScroll;
		int start = y;
		liveHover = null;
		liveList(cfg, liveTab == 0 ? hudGroups : gameGroups);
		listHeight = y - start + 6;
		g.endScissor();
		bar(mainX + listW + 4, listScroll, maxList, listHeight);

		// The settings of the chosen one, or what to do.
		if (detail == null) {
			clipping = false;
			float mid = top + winH / 2f;
			Icons.draw(g, liveTab == 0 ? "fps" : "features", inspX + inspW / 2f - 9, mid - 24, 18, Colors.alpha(muted, 0x90));
			Txt.center(g, ellipsize(Lang.tr("aerion.hint." + navKey(section)), inspW - 10, SMALL), inspX + inspW / 2f, mid + 4, SMALL, muted);
			return;
		}
		Icons.draw(g, detail, inspX, top + 9, 11, accent);
		boolean on = enabled(cfg, detail);
		int sx = inspX + inspW - 62;
		int marks = listMarks(sx - 4, top + 8, detail);
		Txt.Display.draw(g, heading(name(detail), marks - inspX - 19), inspX + 15, top + 14, HEADING, text);
		switchAt("head" + detail, sx, top + 9, on);
		String id = detail;
		hit(sx - 2, top + 6, 24, 14, f -> {
			setEnabled(cfg, id, !on);
			touch();
		}, false);
		viewTop = pinPreview(inspX, viewTop, inspW - 6);
		int maxScroll = Math.max(0, contentHeight - (viewBottom - viewTop));
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		g.scissor(inspX - 2, viewTop, left + winW - 1, viewBottom);
		x = inspX;
		colW = inspW - 6;
		y = viewTop + 2 - scroll;
		start = y;
		String key = section + "/" + detail;
		if (!key.equals(pageKey)) {
			pageKey = key;
			pageAt = System.nanoTime();
		}
		float slideIn = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
		g.push();
		g.translate((1f - slideIn) * 10f, 0);
		inspector();
		g.pop();
		contentHeight = y - start + 6;
		g.endScissor();
		clipping = false;
		bar(left + winW - 5, scroll, maxScroll, contentHeight);
	}

	/** The panel goes to the other edge when the open module is under it (and not under the other side too). */
	void liveSide(String focusId, int[] focus) {
		if (detail == null || isFeature(detail)) return;
		int[] b = detail.equals(focusId) ? focus : Hud.BOUNDS.get(detail);
		if (b == null) return;
		int w = Math.min(unitsW - 12, liveW < 0 ? LIVE_W : Math.round(liveW));
		float x0 = b[0] * toUnits, x1 = (b[0] + b[2]) * toUnits;
		boolean underRight = x1 > unitsW - w - 6, underLeft = x0 < w + 6;
		if (underRight && !underLeft) liveLeft = true;
		else if (underLeft && !underRight) liveLeft = false;
	}

	/** A module marked on the HUD: an outline and a tag with its name and what is going on. */
	void mark(int[] b, String id, boolean on) {
		int bx = Math.round(b[0] * toUnits) - 2, by = Math.round(b[1] * toUnits) - 2;
		int bw = Math.round(b[2] * toUnits) + 4, bh = Math.round(b[3] * toUnits) + 4;
		int color = on ? accent : Colors.alpha(text, 0xA0);
		Draw.control(g, bx, by, bw, bh, 3, color, Colors.alpha(on ? accent : text, 0x16));
		String tag = name(id) + " · " + Lang.tr(id.equals(detail) && on ? "aerion.live.editing" : on ? "aerion.state.on" : "aerion.live.off");
		int tw = Math.round(Txt.width(tag, SMALL)) + 10, th = 11;
		int tx = Math.max(2, Math.min(unitsW - tw - 2, bx));
		int ty = by - th - 2 >= 2 ? by - th - 2 : by + bh + 2;
		Draw.rounded(g, tx, ty, tw, th, 3, on ? accent : Colors.alpha(surface, 0xE0));
		Txt.draw(g, tag, tx + 5, ty + th / 2f, SMALL, on ? accentText : text);
		if (on && resizable(id) && (hudDrag == null || hudCorner >= 0)) {
			handlesOn = id;
			// Squares on the corners: pulled, the module grows or shrinks (the wheel does it too).
			for (int c = 0; c < 4; c++) {
				int[] p = HudEditor.cornerPoint(b, c);
				boolean over = hudCorner == c || hudDrag == null && HudEditor.cornerAt(b, mouseX / toUnits, mouseY / toUnits) == c;
				// Small round dots with a soft shadow (owner: the square ones looked rough).
				int hx = Math.round(p[0] * toUnits), hy = Math.round(p[1] * toUnits), d = over ? 6 : 4;
				Draw.rounded(g, hx - d / 2 - 1, hy - d / 2 - 1, d + 2, d + 2, d / 2 + 1, 0x48000000);
				Draw.rounded(g, hx - d / 2, hy - d / 2, d, d, d / 2, over ? 0xFFFFFFFF : accent);
			}
		}
	}

	/**
	 * The live layout: one panel at the screen's edge over the game and its HUD. Tabs for the HUD's
	 * modules and the game's features, short rows with what each shows now and its switch; a row
	 * opens its settings in place. Typing searches everything; other sections open the full window.
	 */
	void liveWindow() {
		if (section == Section.HUD) liveTab = 0;
		else if (section == Section.FEATURES) liveTab = 1;
		// The start section stands for the look and more tabs; opened fresh on it, the panel shows the HUD.
		else if (liveTab < 2) section = Section.HUD;
		groups();
		HudConfig cfg = AerionClient.hud();
		boolean searching = !find.isEmpty();
		// A module or feature open: the panel grows and shows its settings beside the list (owner,
		// 2026-12-09); where the screen is too narrow for both, as a page over the list.
		boolean sectionOpen = !searching && panelSection();
		boolean open = !searching && detail != null && liveTab < 2;
		// Crosshair and hotkeys have wide settings (a preview, command rows): a wider column.
		boolean wide = open && FULL_PAGE.contains(detail);
		int inspW = sectionOpen ? sectionWidth(section) : wide ? 330 : LIVE_INSP_W;
		boolean split = (open || sectionOpen) && unitsW - 12 >= LIVE_W + inspW + 40;
		boolean page = open && !split;
		// Too narrow for a section or a wide page beside the list: the full window, as before.
		if ((sectionOpen || wide) && !split) {
			liveSection = null;
			liveWide = true;
			return;
		}
		int listW = Math.min(unitsW - 12, LIVE_W);
		float wantW = split ? LIVE_W + inspW : listW;
		liveW = liveW < 0 || !animationsOn() ? wantW : liveW + (wantW - liveW) * Math.min(1f, dt * 14f);
		if (Math.abs(wantW - liveW) < 0.5f) liveW = wantW;
		int w = Math.round(liveW), h = unitsH - 12;
		// Which edge: 1 left, 0 right; eased, so the panel slides across when it changes sides.
		float side = liveLeft ? 1 : 0;
		liveSlide = liveSlide < 0 || !animationsOn() ? side : liveSlide + (side - liveSlide) * Math.min(1f, dt * 12f);
		if (Math.abs(side - liveSlide) < 0.01f) liveSlide = side;
		int left = Math.round(6 * liveSlide + (unitsW - w - 6) * (1 - liveSlide)), top = 6;
		panelX = left;
		panelY = top;
		panelW = w;
		panelH = h;
		splitX = -1;
		surface(left, top, w, h);
		Draw.control(g, left, top, w, h, 6, line, 0);
		int px = left + 9, pw = listW - 18;
		// The list keeps its width; the settings take what the panel grew by.
		if (w > listW + 1) liveInspector(cfg, left + listW, top, w - listW, h, split, inspW);

		// Head: the logo, close; the search under it.
		Logo.draw(g, AerionClient.theme(), px, top + 9, 11);
		iconButton(left + w - 21, top + 7, 14, "close", this::leave);
		expandButton(left + w - 37, top + 7, 14);
		int yy = top + 26;
		liveSearch(px, yy, pw);
		yy += 24;
		if (page) {
			yy = livePageHead(cfg, px, yy, pw);
		} else {
			yy = liveTabs(cfg, px, yy, pw, searching);
			if (!searching && liveTab < 2) yy = liveChips(cfg, px, yy);
		}

		// Foot: the one loud button, to the HUD layout.
		int footTop = top + h - 40;
		Draw.hline(g, left + 6, footTop, listW - 12, line);
		editHudButton(px, footTop + 7, pw);
		Txt.center(g, ellipsize(Lang.tr(dragHud() ? "aerion.live.hintDrag" : "aerion.live.hint"), pw, SMALL), px + pw / 2f, footTop + 33, SMALL, muted);

		// The list (it keeps its own scroll, so it is where it was after a page), or the page.
		viewTop = page ? pinPreview(px, yy + 2, pw) : yy;
		viewBottom = footTop - 2;
		// Every tab's list keeps its own scroll: a section beside it scrolls on its own.
		boolean list = !page && !searching;
		// The wheel goes to the list's scroll left of `splitX`: all of the panel while it shows, the
		// list's column beside the settings.
		splitX = list ? (w > listW + 1 ? left + listW : left + w + 1) : -1;
		int height = list ? listHeight : contentHeight;
		int max = Math.max(0, height - (viewBottom - viewTop));
		int off = Math.max(0, Math.min(max, list ? listScroll : scroll));
		if (list) listScroll = off;
		else scroll = off;
		clipping = true;
		g.scissor(left + 1, viewTop, left + listW - 1, viewBottom);
		x = px;
		colW = pw;
		y = viewTop + 2 - off;
		int start = y;
		liveHover = null;
		if (page) {
			reveal = false;
			String key = "live/" + detail;
			if (!key.equals(pageKey)) {
				pageKey = key;
				pageAt = System.nanoTime();
			}
			float slideIn = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
			g.push();
			g.translate((1f - slideIn) * 18f, 0);
			inspector();
			g.pop();
		} else if (searching) {
			resultsPage();
		} else switch (liveTab) {
			case 0 -> liveList(cfg, hudGroups);
			case 1 -> liveList(cfg, gameGroups);
			// In three groups too: the colours, the menu's background (only in a world), starting over.
			case 2 -> {
				navGroup("styles", true);
				liveNav(Section.GAME, Section.INVENTORY, Section.LOOK);
				if (Minecraft.getInstance().level != null) {
					navGroup("menuBg", false);
					liveAction("screenshots", "aerion.menuShot.take", "aerion.hint.takePicture", () -> pl.aerion.mod.MenuShots.ask(false));
					liveAction("freelook", "aerion.menuShot.takePanorama", "aerion.hint.takePanorama", () -> pl.aerion.mod.MenuShots.ask(true));
				}
				navGroup("again", false);
				liveAction("features", "aerion.setup.again", "aerion.setup.againHint", GuidePage::open);
			}
			// In three groups, the account and the keys first: what players look for most.
			default -> {
				navGroup("you", true);
				liveNav(Section.SKINS, Section.FRIENDS, Section.KEYS, Section.PROFILES, Section.SETTINGS);
				navGroup("world", false);
				liveNav(Section.SOUNDS, Section.WAYPOINTS, Section.SCHEMATICS);
				navGroup("extras", false);
				liveNav(Section.ADD, Section.CLOUD, Section.MIRRORS);
			}
		}
		height = y - start + 6;
		if (list) listHeight = height;
		else contentHeight = height;
		g.endScissor();
		clipping = false;
		bar(left + listW - 5, off, max, height);
	}

	/**
	 * The settings beside the list in the grown panel: a line between, the name and switch at the
	 * top (close sits right of them), then the settings, scrolling on their own. While the panel
	 * shrinks back (`split` false) only the frame and the line are left to slide away.
	 */
	void liveInspector(HudConfig cfg, int ix, int top, int iw, int h, boolean split, int fullW) {
		Draw.vline(g, ix, top + 6, h - 12, line);
		boolean sectionOpen = panelSection();
		if (!split || (detail == null && !sectionOpen)) return;
		g.scissor(ix + 1, top + 1, ix + iw - 1, top + h - 1);
		try {
			int px = ix + 10, pw = fullW - 20;
			String id = sectionOpen ? "section/" + section : detail;
			int headH = 26;
			if (sectionOpen) {
				// A section's own menu: its name at the top.
				block(px - 2, top + 6, 16, 17, accent);
				Icons.draw(g, navIcon(section), px + 1, top + 9, 10, accentText);
				Txt.Display.draw(g, heading(Lang.tr("aerion.nav." + navKey(section)), pw - 54), px + 19, top + 14, HEADING, text);
			} else {
				headH = detailHead(cfg, id, px, top, pw, 58);
			}
			Draw.hline(g, ix + 6, top + headH, iw - 12, line);
			viewTop = sectionOpen ? top + headH + 4 : pinPreview(px, top + headH + 6, pw - 4);
			viewBottom = top + h - 4;
			int max = Math.max(0, contentHeight - (viewBottom - viewTop));
			scroll = Math.max(0, Math.min(max, scroll));
			clipping = true;
			g.scissor(ix + 1, viewTop, ix + iw - 1, viewBottom);
			x = px;
			colW = pw - 4;
			y = viewTop + 2 - scroll;
			int start = y;
			String key = "live/" + id;
			if (!key.equals(pageKey)) {
				pageKey = key;
				pageAt = System.nanoTime();
			}
			float slideIn = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
			g.push();
			g.translate((1f - slideIn) * 10f, 0);
			headDesc = !sectionOpen;
			try {
				if (sectionOpen) sectionBody();
				else inspector();
			} finally {
				headDesc = false;
			}
			g.pop();
			contentHeight = y - start + 6;
			g.endScissor();
			clipping = false;
			bar(ix + iw - 5, scroll, max, contentHeight);
		} finally {
			g.endScissor();
		}
	}

	void closePanelSection() {
		liveSection = null;
		section = Section.START;
		expanded = null;
		capturing = null;
		scroll = 0;
	}

	/** The page of a section, as in the full window. */
	void sectionBody() {
		MenuPage page = pages.get(section);
		if (page != null) page.draw();
	}

	/**
	 * Star (a favourite: first in the list) and hide (moved down under "Hidden"), two small buttons
	 * ending at `right`; returns where they start.
	 */
	int listMarks(int right, int by, String id) {
		int bx = right - 28;
		listMark(bx, by, "star", "fav", id);
		listMark(bx + 14, by, "hide", "hide", id);
		return bx;
	}

	private void listMark(int bx, int by, String icon, String kind, String id) {
		boolean on = listFlag(kind, id), over = inside(bx, by, 13, 13);
		if (over) {
			Draw.rounded(g, bx, by, 13, 13, 3, control);
			hoverTip = Lang.tr("aerion.list." + kind + (on ? "Off" : "On"));
			hoverTipX = bx + 6;
			hoverTipY = by + 16;
		}
		Icons.draw(g, icon, bx + 2, by + 2, 9, on ? accent : over ? text : Colors.alpha(muted, 0xC0));
		hit(bx, by, 13, 13, f -> setListFlag(kind, id, !on), false);
	}

	/** The open page's head: back to the list, what it is, its switch. */
	int livePageHead(HudConfig cfg, int px, int py, int pw) {
		iconButton(px - 3, py + 1, 16, "back", () -> {
			detail = null;
			expanded = null;
			capturing = null;
			scroll = 0;
		});
		String id = detail;
		Icons.draw(g, id, px + 17, py + 4, 11, accent);
		boolean on = enabled(cfg, id);
		int sx = px + pw - 20;
		int marks = listMarks(sx - 4, py + 3, id);
		Txt.Display.draw(g, heading(name(id), marks - px - 36), px + 32, py + 9, HEADING, text);
		switchAt("head" + id, sx, py + 4, on);
		hit(sx - 3, py, 26, 18, f -> {
			setEnabled(cfg, id, !on);
			touch();
		}, false);
		Draw.hline(g, px - 3, py + 22, pw + 6, line);
		return py + 26;
	}

	/** Widens the panel to the full window, on the same tab (the sidebar and Esc bring the panel back). */
	/** Four corners: pointing out (widen, as a full-screen button) or in (back to the panel). */
	void cornersIcon(int bx, int by, int size, boolean out, Runnable action) {
		boolean over = inside(bx, by, size, size);
		if (over) Draw.rounded(g, bx, by, size, size, 3, control);
		int c = over ? text : muted, l = 3, a = bx + 3, b = by + 3, e = size - 7;
		for (int cx = 0; cx < 2; cx++) {
			for (int cy = 0; cy < 2; cy++) {
				// The corner's point: on the edge when pointing out, l-1 inside when pointing in.
				int px = cx == 0 ? (out ? a : a + l - 1) : (out ? a + e : a + e - l + 1);
				int py = cy == 0 ? (out ? b : b + l - 1) : (out ? b + e : b + e - l + 1);
				// Arms run along the edges when out, towards the edges when in.
				boolean right = (cx == 0) == out, down = (cy == 0) == out;
				int hx = right ? px : px - l + 1, vy = down ? py : py - l + 1;
				g.fill(hx, py, hx + l, py + 1, c);
				g.fill(px, vy, px + 1, vy + l, c);
			}
		}
		hit(bx, by, size, size, f -> action.run(), false);
	}

	void expandButton(int bx, int by, int size) {
		cornersIcon(bx, by, size, true, () -> {
			liveWide = true;
			if (panelSection()) {
				detail = null;
			} else if (liveTab == 2) {
				section = Section.GAME;
				detail = null;
			} else if (liveTab == 3) {
				section = Section.START;
				detail = null;
			}
			find = "";
			finding = false;
			scroll = 0;
		});
	}

	/** The search over everything: click it, or just start typing anywhere on the panel. */
	void liveSearch(int bx, int by, int w) {
		int h = 18;
		boolean over = inside(bx, by, w, h);
		Draw.rounded(g, bx, by, w, h, 4, finding ? control : over ? control : tile);
		if (finding) Draw.outline(g, bx, by, w, h, Colors.alpha(accent, 0xC0));
		Icons.draw(g, "search", bx + 6, by + 5, 8, muted);
		String shown = finding ? find + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : find;
		boolean empty = shown.isEmpty();
		Txt.draw(g, ellipsize(empty ? Lang.tr("aerion.live.search") : shown, w - 40, TEXT), bx + 18, by + h / 2f, TEXT, empty ? muted : text);
		if (!find.isEmpty()) {
			iconButton(bx + w - 16, by + 2, 14, "close", () -> {
				find = "";
				finding = false;
				scroll = 0;
			});
		}
		hit(bx, by, w, h, f -> {
			finding = true;
			query = "";
		}, false);
	}

	int liveTabs(HudConfig cfg, int tx, int ty, int w, boolean searching) {
		String[] keys = {"hud", "game", "look", "more"};
		int gap = 2, tw = (w - 4 - 3 * gap) / 4, h = 18;
		Draw.rounded(g, tx, ty, w, h + 4, 5, tile);
		tx += 2;
		ty += 2;
		// The picked tab's lift and its mark slide over to a newly picked tab.
		if (!searching) {
			float at = glide("liveTabAt", liveTab);
			int px = Math.round(tx + at * (tw + gap));
			Draw.rounded(g, px, ty, tw, h, 4, picked());
			Draw.rounded(g, px + tw / 2 - 6, ty + h - 3, 12, 2, 1, accent);
		}
		for (int i = 0; i < keys.length; i++) {
			int cx = tx + i * (tw + gap), tab = i;
			boolean on = liveTab == i && !searching, over = inside(cx, ty, tw, h);
			if (over && !on) Draw.rounded(g, cx, ty, tw, h, 4, Colors.alpha(control, Math.round(0xFF * ease("liveTabOver" + i, 1))));
			else eased.put("liveTabOver" + i, 0f);
			String label = Lang.tr("aerion.live.tab." + keys[i]);
			String count = "";
			if (i < 2) {
				// How many are on of how many there are ("26" alone read as a count of something else).
				int n = 0, all = 0;
				for (String id : i == 0 ? Features.MODULE_IDS : FEATURES) {
					all++;
					if (enabled(cfg, id)) n++;
				}
				count = n + "/" + all;
			}
			float cw = count.isEmpty() ? 0 : Txt.width(count, SMALL) + 3;
			// The name matters more than the count: a long one ("Game" in English) drops the count.
			if (cw > 0 && Txt.width(label, TEXT) + cw > tw - 6) {
				count = "";
				cw = 0;
			}
			label = ellipsize(label, Math.round(tw - 6 - cw));
			float lw = Txt.width(label, TEXT), lx = cx + (tw - lw - cw) / 2f;
			Txt.draw(g, label, lx, ty + h / 2f, TEXT, on || over ? text : muted);
			if (!count.isEmpty()) Txt.draw(g, count, lx + lw + 3, ty + h / 2f, SMALL, on ? Colors.mix(muted, text, 0.5f) : muted);
			hit(cx, ty, tw, h, f -> {
				liveTab = tab;
				liveSection = null;
				section = tab == 0 ? Section.HUD : tab == 1 ? Section.FEATURES : Section.START;
				detail = null;
				expanded = null;
				capturing = null;
				find = "";
				finding = false;
				scroll = 0;
			}, false);
		}
		return ty + h + 8;
	}

	/**
	 * Under the HUD tab: the profile in use, whose click unfolds the other profiles under the chips
	 * (a click switches), "+ New" and "Manage…" (the profiles page); on both: only what is switched on.
	 */
	int liveChips(HudConfig cfg, int cx, int cy) {
		int h = 14, x0 = cx;
		if (liveTab != 0) liveProfilesOpen = false;
		if (liveTab == 0) {
			String prof = Lang.tr("aerion.live.profile").replace("{}", Profiles.active(cfg));
			int w = Math.min(120, Math.round(Txt.width(prof, SMALL)) + 30);
			boolean over = inside(cx, cy, w, h);
			Draw.rounded(g, cx, cy, w, h, 3, liveProfilesOpen ? picked() : over ? control : tile);
			Icons.draw(g, "packs", cx + 4, cy + 3, 8, muted);
			Txt.draw(g, ellipsize(prof, w - 26, SMALL), cx + 15, cy + h / 2f, SMALL, over || liveProfilesOpen ? text : Colors.mix(muted, text, 0.4f));
			dropArrow(cx + w - 8, Math.round(cy + h / 2f), liveProfilesOpen);
			hit(cx, cy, w, h, f -> liveProfilesOpen = !liveProfilesOpen, false);
			cx += w + 4;
		}
		boolean only = "on".equals(listFilter);
		String label = Lang.tr("aerion.live.onlyOn");
		int w = Math.round(Txt.width(label, SMALL)) + 14;
		boolean over = inside(cx, cy, w, h);
		Draw.rounded(g, cx, cy, w, h, 3, only ? picked() : over ? control : tile);
		Txt.center(g, label, cx + w / 2f, cy + h / 2f, SMALL, only || over ? text : muted);
		hit(cx, cy, w, h, f -> {
			listFilter = only ? "all" : "on";
			scroll = 0;
		}, false);
		// The order: as grouped, by name, switched on first (a click goes to the next).
		String sort = listSort();
		String sortLabel = Lang.tr("aerion.list.sort." + sort);
		int sx = cx + w + 4, sw = Math.round(Txt.width(sortLabel, SMALL)) + 22;
		boolean sover = inside(sx, cy, sw, h);
		Draw.rounded(g, sx, cy, sw, h, 3, !sort.equals("groups") ? picked() : sover ? control : tile);
		Icons.draw(g, "layout", sx + 4, cy + 3, 8, sover || !sort.equals("groups") ? text : muted);
		Txt.draw(g, sortLabel, sx + 15, cy + h / 2f, SMALL, sover || !sort.equals("groups") ? text : muted);
		if (sover) {
			hoverTip = Lang.tr("aerion.list.sortTip");
			hoverTipX = sx + sw / 2;
			hoverTipY = cy + h + 3;
		}
		hit(sx, cy, sw, h, f -> {
			String next = switch (sort) {
				case "groups" -> "az";
				case "az" -> "on";
				default -> "groups";
			};
			HudConfig c = AerionClient.hud();
			if (c != null) {
				setOption(c.feature("menus"), "listSort", next);
				AerionClient.saveHud();
			}
			listAt = System.nanoTime();
		}, false);
		int after = cy + h + 6;
		float open = unfold("liveProfiles", liveProfilesOpen);
		if (open <= 0f) return after;
		String active = Profiles.active(cfg);
		List<String[]> rows = new ArrayList<>();
		for (String name : Profiles.names(cfg)) if (!name.equals(active)) rows.add(new String[] {"p", name});
		rows.add(new String[] {"new", "+ " + Lang.tr("aerion.profile.add")});
		rows.add(new String[] {"manage", Lang.tr("aerion.profile.manage")});
		int rowH = 16, listW = Math.max(120, cx + w - x0), full = rows.size() * rowH + 4, shown = Math.round(full * open);
		int ly = after - 4;
		g.push();
		Draw.rounded(g, x0, ly, listW, shown, 4, tile);
		for (int i = 0; i < rows.size(); i++) {
			String[] r = rows.get(i);
			int ry = ly + 2 + i * rowH;
			if (ry + rowH > ly + shown) break;
			boolean on = inside(x0, ry, listW, rowH);
			if (on) Draw.rounded(g, x0 + 2, ry, listW - 4, rowH, 3, control);
			if (r[0].equals("manage")) Draw.hline(g, x0 + 6, ry, listW - 12, line);
			Txt.draw(g, ellipsize(r[1], listW - 16, SMALL), x0 + 8, ry + rowH / 2f, SMALL, r[0].equals("p") || on ? text : muted);
			hit(x0, ry, listW, rowH, f -> {
				liveProfilesOpen = false;
				switch (r[0]) {
					case "p" -> Profiles.switchTo(cfg, r[1]);
					case "new" -> Profiles.add(cfg);
					default -> go(Section.PROFILES, null);
				}
			}, false);
		}
		g.pop();
		return ly + shown + 6;
	}

	/** A group's heading: a click folds it shut or opens it; shut, it says how many are on. */
	void foldHead(String group, boolean folded, int on, int all) {
		int hy = y, hh = 14;
		boolean over = inside(x - 3, hy, colW + 6, hh);
		if (over) Draw.rounded(g, x - 4, hy, colW + 8, hh, 3, Colors.alpha(control, 0xB0));
		int color = over ? text : Colors.mix(muted, text, 0.2f);
		Txt.Display.draw(g, Lang.tr("aerion.live.group." + group).toUpperCase(Locale.ROOT), x + 1, hy + 6, 5.5f, color);
		int ax = x + colW - 4;
		dropArrow(ax, hy + 7, !folded);
		if (folded) {
			String count = on + "/" + all;
			Txt.draw(g, count, ax - 10 - Txt.width(count, SMALL), hy + 7, SMALL, on > 0 ? Colors.mix(muted, accent, 0.6f) : muted);
		}
		hit(x - 4, hy, colW + 8, hh, f -> {
			if (!FOLDED.remove(group)) FOLDED.add(group);
		}, false);
		y += hh + 1;
	}

	/** Where each group's heading was last drawn in the list, in list order. */
	final java.util.Map<String, Integer> groupTops = new java.util.LinkedHashMap<>();

	void liveList(HudConfig cfg, String[][] groups) {
		groupTops.clear();
		boolean only = "on".equals(listFilter);
		String key = liveTab + "/" + listFilter;
		if (!key.equals(listKey)) {
			listKey = key;
			listAt = System.nanoTime();
		}
		listRow = 0;
		boolean any = false;
		for (String[] grp : ordered(cfg, groups)) {
			List<String> ids = new ArrayList<>();
			for (int i = 1; i < grp.length; i++) if (!only || enabled(cfg, grp[i]) || grp[i].equals(detail)) ids.add(grp[i]);
			if (ids.isEmpty()) continue;
			any = true;
			boolean folded = FOLDED.contains(grp[0]);
			int on = 0;
			for (String id : ids) if (enabled(cfg, id)) on++;
			groupTops.put(grp[0], y);
			foldHead(grp[0], folded, on, ids.size());
			if (!folded) for (String id : ids) liveRow(cfg, id);
			y += folded ? 2 : 5;
		}
		if (!any) note(Lang.tr("aerion.live.noneOn"));
	}

	/**
	 * The groups as the list shows them: favourites first, then the menu's groups (or one list by
	 * name, or switched-on first), then the hidden ones in a group of their own, folded at first.
	 */
	static String[][] ordered(HudConfig cfg, String[][] groups) {
		List<String> favs = new ArrayList<>(), hidden = new ArrayList<>(), all = new ArrayList<>();
		List<String[]> out = new ArrayList<>();
		for (String[] grp : groups) {
			for (int i = 1; i < grp.length; i++) {
				String id = grp[i];
				if (all.contains(id)) continue;
				all.add(id);
				if (listFlag("fav", id)) favs.add(id);
				else if (listFlag("hide", id)) hidden.add(id);
			}
		}
		String sort = listSort();
		java.util.Comparator<String> byName = java.util.Comparator.comparing(id -> name(id).toLowerCase(Locale.ROOT));
		java.util.Comparator<String> order = sort.equals("on") ? java.util.Comparator.<String, Boolean>comparing(id -> !enabled(cfg, id)).thenComparing(byName) : byName;
		if (!favs.isEmpty()) {
			if (!sort.equals("groups")) favs.sort(order);
			out.add(group("favs", favs));
		}
		if (sort.equals("groups")) {
			for (String[] grp : groups) {
				List<String> ids = new ArrayList<>();
				for (int i = 1; i < grp.length; i++) if (!favs.contains(grp[i]) && !hidden.contains(grp[i])) ids.add(grp[i]);
				out.add(group(grp[0], ids));
			}
		} else {
			List<String> rest = new ArrayList<>();
			for (String id : all) if (!favs.contains(id) && !hidden.contains(id)) rest.add(id);
			rest.sort(order);
			out.add(group("all", rest));
		}
		if (!hidden.isEmpty()) {
			hidden.sort(byName);
			out.add(group("hidden", hidden));
		}
		return out.toArray(new String[0][]);
	}

	private static String[] group(String name, List<String> ids) {
		String[] g = new String[ids.size() + 1];
		g[0] = name;
		for (int i = 0; i < ids.size(); i++) g[i + 1] = ids.get(i);
		return g;
	}

	/** One module or feature: icon, name, what it shows now (or its key), switch; a click opens its settings (a page on the panel, the right side in the full window). */
	void liveRow(HudConfig cfg, String id) {
		boolean on = enabled(cfg, id), open = id.equals(detail);
		int rx = x, ry = y, rw = colW;
		boolean over = inside(rx - 3, ry, rw + 6, LIVE_ROW);
		if (over) liveHover = id;
		float glow = ease("live" + id, over ? 1 : 0);
		if (open) {
			Draw.rounded(g, rx - 4, ry, rw + 8, LIVE_ROW, 4, Colors.mix(tile, text, over ? 0.13f : 0.1f));
			openMark(rx - 4, ry, LIVE_ROW);
		}
		else if (glow > 0) Draw.rounded(g, rx - 4, ry, rw + 8, LIVE_ROW, 4, Colors.alpha(control, Math.round(0xE0 * glow)));
		int sx = rx + rw - 21;
		// Coming in: each row a little after the one above, sliding in from the side.
		float in = 1f;
		if (animationsOn()) {
			float ms = (System.nanoTime() - listAt) / 1e6f - Math.min(listRow, 14) * 16f;
			in = Hud.spring(Math.max(0f, Math.min(1f, ms / 260f)));
		}
		listRow++;
		boolean moving = in < 1f;
		if (moving) {
			g.push();
			g.translate((1f - in) * 14f, 0);
		}
		if (ry + LIVE_ROW >= viewTop && ry <= viewBottom) {
			Icons.draw(g, id, rx + 1, ry + 4, 10, on ? accent : muted);
			String value = rowValue(id);
			float vw = 0;
			if (value != null && !value.isBlank()) {
				value = ellipsize(value, rw * 2 / 5, SMALL);
				vw = Txt.width(value, SMALL);
				Txt.draw(g, value, sx - 6 - vw, ry + LIVE_ROW / 2f, SMALL, on ? Colors.mix(muted, text, 0.3f) : Colors.alpha(muted, 0xA0));
			}
			Txt.draw(g, ellipsize(name(id), Math.round(sx - 10 - vw - (rx + 16))), rx + 16, ry + LIVE_ROW / 2f, TEXT, on || over || open ? text : muted);
			switchAt("live" + id, sx, ry + 4, on);
		}
		if (moving) g.pop();
		hit(sx - 3, ry, rw - (sx - 3 - rx) + 4, LIVE_ROW, f -> {
			setEnabled(cfg, id, !on);
			changed = true;
			Recent.note(id);
		}, false);
		hit(rx - 4, ry, rw + 8, LIVE_ROW, f -> {
			detail = open ? null : id;
			sub = Sub.GENERAL;
			expanded = null;
			capturing = null;
			scroll = 0;
		}, false);
		y += LIVE_ROW;
		if (open && reveal) {
			listScroll = Math.max(0, ry - (viewTop + 2 - listScroll) - 30);
			reveal = false;
		}
		y += 1;
	}

	String rowValue(String id) {
		long now = System.currentTimeMillis();
		if (now - valuesAt > 250) {
			values.clear();
			valuesAt = now;
		}
		return values.computeIfAbsent(id, i -> {
			if (isFeature(i)) {
				KeyMapping k = Features.key(i);
				return k != null && !k.isUnbound() ? k.getTranslatedKeyMessage().getString() : "";
			}
			String v = Hud.valueText(i);
			return v == null ? "" : v;
		});
	}

	/** A plain heading over a few of the tabs' sections, in the list's group style. */
	void navGroup(String group, boolean first) {
		if (!first) y += 3;
		Txt.Display.draw(g, Lang.tr("aerion.live.group." + group).toUpperCase(Locale.ROOT), x + 1, y + 5, 5.5f, Colors.mix(muted, text, 0.2f));
		y += 12;
	}

	/** The look and more tabs: sections that open the full window (Esc comes back here). */
	void liveNav(Section... list) {
		for (Section s : list) {
			if ((s == Section.ADD || s == Section.SKINS || s == Section.CLOUD) && !GameMods.available()) continue;
			if (s == Section.FRIENDS && !pl.aerion.mod.features.GameChat.shown()) continue;
			int rh = 25;
			boolean over = inside(x - 4, y, colW + 8, rh), open = s == section && panelSection();
			float glow = ease("liveNav" + s, over ? 1 : 0);
			int bg = Colors.mix(Colors.alpha(tile, 0x90), control, glow);
			Draw.rounded(g, x - 4, y, colW + 8, rh, 4, open ? Colors.mix(tile, text, over ? 0.13f : 0.1f) : bg);
			if (open) openMark(x - 4, y, rh);
			Icons.draw(g, navIcon(s), x + 1, y + 7, 10, open ? accent : over ? text : muted);
			String key = navKey(s);
			Txt.draw(g, Lang.tr("aerion.nav." + key), x + 16, y + 8, TEXT, text);
			Txt.draw(g, ellipsize(Lang.tr("aerion.hint." + key), colW - 30, SMALL), x + 16, y + 17, SMALL, muted);
			Txt.draw(g, "→", x + colW - 6, y + rh / 2f, SMALL, open ? accent : over ? text : muted);
			// Its own menu beside the list, in the grown panel; clicked again, it closes.
			hit(x - 4, y, colW + 8, rh, f -> {
				if (open) {
					closePanelSection();
					return;
				}
				go(s, null);
				liveSection = s;
			}, false);
			y += rh + 2;
		}
	}

	/** A row like the places above it that does something at once instead of opening a page. */
	void liveAction(String icon, String name, String hint, Runnable run) {
		int rh = 25;
		boolean over = inside(x - 4, y, colW + 8, rh);
		float glow = ease("liveAction" + name, over ? 1 : 0);
		Draw.rounded(g, x - 4, y, colW + 8, rh, 4, Colors.mix(Colors.alpha(tile, 0x90), control, glow));
		Icons.draw(g, icon, x + 1, y + 7, 10, over ? text : muted);
		Txt.draw(g, Lang.tr(name), x + 16, y + 8, TEXT, text);
		Txt.draw(g, ellipsize(Lang.tr(hint), colW - 20, SMALL), x + 16, y + 17, SMALL, muted);
		hit(x - 4, y, colW + 8, rh, f -> run.run(), false);
		y += rh + 2;
	}
}
