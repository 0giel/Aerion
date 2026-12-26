package pl.aerion.mod.hud;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.MixinGate;
import pl.aerion.mod.Logo;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.features.GameMods;

/** Part of {@link AerionMenu}: Start page, module preview and settings beside the list, sidebar, search and going between pages. */
abstract class MenuNav extends MenuControls {
	// --- start page (new layout) ---------------------------------------------------------------

	/** Search, the HUD profiles with their layouts, quick switches and what was changed lately. */
	void startPage() {
		HudConfig cfg = AerionClient.hud();
		// No search bar of its own: the sidebar's is right beside it (two read as two searches).
		startHead("aerion.start.profiles");
		List<String> names = Profiles.names(cfg);
		String active = Profiles.active(cfg);
		int cols = Math.max(2, Math.min(4, (colW + GAP) / (100 + GAP)));
		int cw = (colW - (cols - 1) * GAP) / cols, thumbH = 40, chH = thumbH + 18;
		int count = names.size() + (names.size() < 16 ? 1 : 0);
		for (int i = 0; i < count; i++) {
			int cx = x + (i % cols) * (cw + GAP), cy = y + (i / cols) * (chH + GAP);
			boolean over = inside(cx, cy, cw, chH);
			if (i < names.size()) {
				String name = names.get(i);
				boolean on = name.equals(active);
				Draw.rounded(g, cx, cy, cw, chH, 4, over ? control : tile);
				thumb(cfg, name, on, cx + 4, cy + 4, cw - 8, thumbH - 4);
				Txt.draw(g, ellipsize(name, on ? cw - 56 : cw - 12), cx + 6, cy + thumbH + 8, TEXT, text);
				if (on) {
					String inUse = Lang.tr("aerion.profile.inUse");
					Txt.draw(g, inUse, cx + cw - 6 - Txt.width(inUse, SMALL), cy + thumbH + 8, SMALL, accent);
					Draw.control(g, cx, cy, cw, chH, 4, accent, 0);
				}
				hit(cx, cy, cw, chH, f -> {
					commitField();
					if (!name.equals(Profiles.active(cfg))) Profiles.switchTo(cfg, name);
				}, false);
			} else {
				Draw.control(g, cx, cy, cw, chH, 4, over ? accent : line, 0);
				Txt.center(g, "+ " + Lang.tr("aerion.profile.addLong"), cx + cw / 2f, cy + chH / 2f, TEXT, over ? text : muted);
				hit(cx, cy, cw, chH, f -> {
					commitField();
					Profiles.add(cfg);
				}, false);
			}
		}
		y += ((count + cols - 1) / cols) * (chH + GAP) + 6;

		startHead("aerion.start.quick");
		int qc = colW >= 420 ? 6 : 3, qw = (colW - (qc - 1) * GAP) / qc, qh = 30;
		for (int i = 0; i < QUICK.length; i++) {
			String id = QUICK[i];
			boolean on = enabled(cfg, id);
			int cx = x + (i % qc) * (qw + GAP), cy = y + (i / qc) * (qh + GAP);
			boolean over = inside(cx, cy, qw, qh);
			// On: an accent tint and edge, as on the control panel (not a solid block each).
			if (on) Draw.control(g, cx, cy, qw, qh, 3, Colors.alpha(accent, 0x90), Colors.mix(over ? control : tile, accent, 0.16f));
			else Draw.rounded(g, cx, cy, qw, qh, 3, over ? control : tile);
			Txt.draw(g, ellipsize(shortName(id), qw - 12), cx + 7, cy + 10, TEXT, text);
			Txt.draw(g, Lang.tr(on ? "aerion.state.on" : "aerion.state.off"), cx + 7, cy + 21, SMALL, on ? accent : muted);
			hit(cx, cy, qw, qh, f -> {
				setEnabled(cfg, id, !on);
				changed = true;
				Recent.note(id);
			}, false);
		}
		y += ((QUICK.length + qc - 1) / qc) * (qh + GAP) + 6;

		startHead("aerion.start.recent");
		List<Recent.Entry> recent = new ArrayList<>();
		for (Recent.Entry e : Recent.list()) if (isFeature(e.id()) || List.of(Features.MODULE_IDS).contains(e.id())) recent.add(e);
		if (recent.isEmpty()) {
			note(Lang.tr("aerion.start.recentEmpty"));
			return;
		}
		int rw = (colW - GAP) / 2, rh = 18;
		for (int i = 0; i < recent.size(); i++) {
			Recent.Entry e = recent.get(i);
			int cx = x + (i % 2) * (rw + GAP), cy = y + (i / 2) * (rh + 3);
			boolean over = inside(cx, cy, rw, rh);
			Draw.rounded(g, cx, cy, rw, rh, 3, over ? control : tile);
			boolean feature = isFeature(e.id());
			Icons.draw(g, e.id(), cx + 5, cy + 4, 10, muted);
			String when = ago(e.at());
			float ww = Txt.width(when, SMALL);
			Txt.draw(g, ellipsize(name(e.id()), Math.round(rw - 30 - ww)), cx + 19, cy + rh / 2f, TEXT, text);
			Txt.draw(g, when, cx + rw - 6 - ww, cy + rh / 2f, SMALL, muted);
			hit(cx, cy, rw, rh, f -> go(feature ? Section.FEATURES : Section.HUD, e.id()), false);
		}
		y += ((recent.size() + 1) / 2) * (rh + 3) + 4;
	}

	void startHead(String key) {
		Txt.Display.draw(g, Lang.tr(key).toUpperCase(Locale.ROOT), x + 1, y + 4, 5.5f, Colors.mix(muted, text, 0.2f));
		y += 12;
	}

	/** A profile's layout in small: where its modules are on the screen. */
	void thumb(HudConfig cfg, String name, boolean active, int tx, int ty, int tw, int th) {
		thumb(active ? cfg.modules() : Profiles.modules(cfg, name), active, tx, ty, tw, th);
	}

	/** Rough sizes of the bigger modules, for a layout drawn before they were ever on the screen. */
	private static final java.util.Map<String, int[]> ROUGH = java.util.Map.of("minimap", new int[] {84, 84}, "keystrokes", new int[] {62, 80}, "armor", new int[] {46, 86},
			"potions", new int[] {92, 26}, "coords", new int[] {96, 14}, "armorWarn", new int[] {110, 14}, "totemWarn", new int[] {110, 14});

	/** A layout (hud.json "modules") in small; `live`: the one in use, drawn just as it stands on the screen now. */
	void thumb(JsonObject mods, boolean live, int tx, int ty, int tw, int th) {
		Draw.rounded(g, tx, ty, tw, th, 3, 0xFF2D5A20);
		if (mods == null) return;
		var win = Minecraft.getInstance().getWindow();
		int sw = Math.max(1, win.getGuiScaledWidth()), sh = Math.max(1, win.getGuiScaledHeight());
		float k = Math.min(tw / (float) sw, th / (float) sh);
		float ox = tx + (tw - sw * k) / 2f, oy = ty + (th - sh * k) / 2f;
		for (var e : mods.entrySet()) {
			if (!(e.getValue() instanceof JsonObject m) || !HudConfig.bool(m, "enabled", false)) continue;
			int[] now = live ? Hud.BOUNDS.get(e.getKey()) : null;
			int[] b = now != null ? now : roughPlace(mods, e.getKey(), sw, sh, 0);
			Draw.rounded(g, Math.round(ox + b[0] * k), Math.round(oy + b[1] * k), Math.max(2, Math.round(b[2] * k)), Math.max(2, Math.round(b[3] * k)), 1, 0xA6ECECEC);
		}
	}

	/** About where a module of a layout not in use would stand (x, y, w, h), columns included; the real rules are `Hud.place`. */
	private static int[] roughPlace(JsonObject mods, String id, int sw, int sh, int depth) {
		JsonObject m = mods.getAsJsonObject(id);
		int[] size = ROUGH.getOrDefault(id, new int[] {48, 14}), seen = Hud.BOUNDS.get(id);
		int w = seen != null ? seen[2] : size[0], h = seen != null ? seen[3] : size[1];
		String lead = HudConfig.opt(m, "attach", "");
		if (depth < 12 && mods.get(lead) instanceof JsonObject) {
			int[] b = roughPlace(mods, lead, sw, sh, depth + 1);
			int mid = b[0] + b[2] / 2;
			int x = mid > sw * 0.6f ? b[0] + b[2] - w : mid > sw * 0.4f ? mid - w / 2 : b[0];
			return new int[] {x, b[1] + b[3] / 2 > sh * 2 / 3 ? b[1] - 2 - h : b[1] + b[3] + 2, w, h};
		}
		return new int[] {Math.round(HudConfig.num(m, "x", 0) / 1000f * Math.max(0, sw - w)), Math.round(HudConfig.num(m, "y", 0) / 1000f * Math.max(0, sh - h)), w, h};
	}

	/**
	 * A little piece of a sunny world behind a module's preview: sky shading down to the horizon,
	 * a strip of grass with a lighter edge and the dirt under it, like the HUD over the game.
	 */
	void scene(int sx, int sy, int sw, int sh, int r) {
		Draw.roundedGradient(g, sx, sy, sw, sh, r, 0xFF6E9FDD, 0xFFB9D6F2);
		int grass = Math.max(4, sh / 5), dirt = Math.max(2, grass / 2), gy = sy + sh - grass;
		Draw.rounded(g, sx, gy, sw, grass, r, 0xFF6B4A2F);
		g.fill(sx, gy, sx + sw, gy + Math.min(r, grass), 0xFF6B4A2F);
		g.fill(sx, gy, sx + sw, gy + grass - dirt, 0xFF5D9A34);
		g.fill(sx, gy, sx + sw, gy + 1, 0xFF86C653);
		// Two soft clouds (a flat base with a bump, so they read as clouds and not as lines), right of
		// the "Preview" tag in the top-left corner.
		if (sw > 60) {
			cloud(sx + sw * 9 / 20, sy + sh / 7, sw / 7, 0x80FFFFFF);
			cloud(sx + sw * 3 / 4, sy + sh / 4, sw / 6, 0x66FFFFFF);
		}
	}

	void cloud(int x, int y, int w, int color) {
		Draw.rounded(g, x, y + 2, w, 4, 2, color);
		Draw.rounded(g, x + w / 4, y, w / 3, 2, 1, color);
	}

	/** Something was changed: saved on leaving, and the module or feature open goes to the start page's "Recently changed". */
	void touch() {
		changed = true;
		if (detail != null && !docked) Recent.note(detail);
	}

	void bar(int bx, int at, int max, int height) {
		if (max <= 0) return;
		int view = viewBottom - viewTop;
		int barH = Math.max(12, view * view / Math.max(1, height));
		int barY = viewTop + (view - barH) * at / max;
		Draw.rounded(g, bx, barY + 1, 2, barH - 2, 1, Colors.mix(surface, text, 0.3f));
	}

	/**
	 * The preview's height: enough for the module at the preview's size, between the usual height
	 * and a cap (a taller one is drawn smaller to fit); it grows and shrinks smoothly.
	 */
	int previewHeight() {
		int base = panelMode() ? 44 : 56, cap = panelMode() ? 110 : 130;
		int[] s = detail == null ? null : Hud.previewSize(detail);
		float want = s == null ? base : Math.max(base, Math.min(cap, s[1] * toUnits * 1.4f + 10));
		return Math.round(glide("previewH", want));
	}

	/** The module as it looks now, on a little piece of the world; it follows every change. */
	int preview(int px, int py, int pw) {
		int ph = previewHeight();
		scene(px, py, pw, ph, 5);
		if (!Hud.drawPreview(g, detail, px + 6, py + 5, pw - 12, ph - 10, toUnits * 1.4f, toUnits * 0.4f)) {
			Icons.draw(g, detail, px + pw / 2f - 8, py + ph / 2f - 8, 16, 0xFFFFFFFF);
		}
		String tag = Lang.tr("aerion.live.preview");
		int tw = Math.round(Txt.width(tag, SMALL)) + 8;
		Draw.rounded(g, px + 4, py + 4, tw, 10, 2, 0x8CFFFFFF);
		Txt.draw(g, tag, px + 8, py + 9, SMALL, 0xFF1F2A3D);
		return ph;
	}

	/**
	 * Pins an open module's preview at the top of its settings: drawn at `top`, outside the scroll,
	 * and the settings scroll under it. Returns where the scrolling part starts.
	 */
	int pinPreview(int px, int top, int pw) {
		if (detail == null) return top;
		int at = top;
		if (!isFeature(detail)) {
			at += preview(px, at, pw) + 6;
		}
		List<String> tabs = sectionTabs(detail);
		if (tabs.size() > 1) {
			sectionStrip(px, at, pw, tabs);
			at += TAB_H + 6;
		}
		if (at == top) return top;
		pinned = true;
		return at;
	}

	/** The sections one module or feature has, in order. */
	List<String> sectionTabs(String id) {
		List<String> tabs = new ArrayList<>();
		if (isFeature(id)) {
			if (Features.key(id) != null) {
				tabs.add("options");
				tabs.add("key");
			}
			return tabs;
		}
		if (!OPTIONS.getOrDefault(id, List.of()).isEmpty() || id.equals("text")) tabs.add("options");
		tabs.add("look");
		if (!gameElement(id)) tabs.add("behavior");
		tabs.add("place");
		if (Features.key(id) != null) tabs.add("key");
		return tabs;
	}

	/** The section shown: the chosen one if this module has it, else its first. */
	String openTab(List<String> tabs) {
		// No tabs (a feature without a key): its settings, whatever tab was picked elsewhere.
		if (tabs.isEmpty()) return "options";
		return tabs.contains(tab) ? tab : tabs.get(0);
	}

	/** The sections as tabs along the top. */
	void sectionStrip(int px, int py, int pw, List<String> tabs) {
		String open = openTab(tabs);
		List<String> labels = tabs.stream().map(k -> Lang.tr("aerion.tabs." + k)).toList();
		tabStrip("secTab:" + tabs.size(), px, py, pw, labels, tabs.indexOf(open), i -> {
			if (tabs.get(i).equals(openTab(tabs))) return;
			tab = tabs.get(i);
			tabAt = System.nanoTime();
			expanded = null;
			scroll = 0;
		});
	}

	/** Tabs side by side; the picked one's lift slides over to a new pick (`key` names the strip). */
	void tabStrip(String key, int px, int py, int pw, List<String> labels, int open, java.util.function.IntConsumer pick) {
		int n = labels.size(), h = TAB_H;
		Draw.rounded(g, px, py, pw, h, 4, tile);
		float at = glide(key, open);
		int l = Math.round(px + 2 + at * (pw - 4) / n), r = Math.round(px + 2 + (at + 1) * (pw - 4) / n);
		Draw.rounded(g, l, py + 2, r - l, h - 4, 3, picked());
		Draw.rounded(g, (l + r) / 2 - 5, py + h - 3, 10, 1, 0, accent);
		for (int i = 0; i < n; i++) {
			int cx = px + 2 + i * (pw - 4) / n, w = px + 2 + (i + 1) * (pw - 4) / n - cx, picked = i;
			boolean on = i == open, over = inside(cx, py, w, h);
			if (over && !on) Draw.rounded(g, cx, py + 2, w, h - 4, 3, Colors.alpha(control, 0xC0));
			Txt.center(g, ellipsize(labels.get(i), w - 4, SMALL), cx + w / 2f, py + h / 2f, SMALL, on || over ? text : muted);
			hit(cx, py, w, h, f -> pick.accept(picked), false);
		}
	}

	/**
	 * One module's or feature's settings in the new layout: how it looks in game, what it does,
	 * then its settings in sections; the less used ones closed, each with one line of what is set.
	 * A page opened on a tab (search results, the layout editor) opens that section.
	 */
	void inspector() {
		HudConfig cfg = AerionClient.hud();
		if (sub == Sub.LOOK) tab = "look";
		if (sub == Sub.KEY) tab = "key";
		sub = Sub.GENERAL;
		List<String> tabs = sectionTabs(detail);
		if (!pinned) {
			if (!isFeature(detail)) {
				y += preview(x, y, colW) + 6;
			}
			if (tabs.size() > 1) {
				sectionStrip(x, y, colW, tabs);
				y += TAB_H + 6;
			}
		}
		pinned = false;
		String open = openTab(tabs);
		String about = headDesc ? null : Lang.get("aerion.desc." + detail);
		if (about != null) description(about);
		if (isFeature(detail) && enabled(cfg, detail) && MixinGate.skipped().contains(detail)) restartHint(false);
		// A newly picked tab's settings slide in a little.
		float in = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - tabAt) / 2.4e8f)) : 1f;
		g.push();
		g.translate((1f - in) * 8f, 0);
		inFold = true;
		try {
			if (isFeature(detail)) {
				if (open.equals("key")) {
					sectionCard("key");
					keysTab.keyTab();
					endSectionCard();
				} else {
					moduleTab.featureGeneral(cfg);
				}
			} else {
				JsonObject m = cfg.module(detail);
				sectionCard(open);
				switch (open) {
					case "options" -> moduleTab.moduleOptions(m);
					case "behavior" -> moduleTab.moduleBehavior(m);
					case "place" -> moduleTab.modulePlace(m);
					case "key" -> keysTab.keyTab();
					default -> lookTab.moduleLook(cfg, m);
				}
				endSectionCard();
			}
		} finally {
			inFold = false;
			g.pop();
		}
	}

	/** One section's settings on one surface (its groups share it, split by hairlines). */
	void sectionCard(String key) {
		if (inCard) closeCard();
		openCard("tab:" + key);
		foldCard = true;
	}

	void endSectionCard() {
		foldCard = false;
		if (inCard) closeCard();
		y -= 4;
	}

	void sidebar(int left, int top, int h) {
		// Rounded on the left only, drawn once everywhere, so a see-through colour stays even.
		int side = Colors.alpha(sidebar, glass);
		g.scissor(left, top, left + 6, top + h);
		Draw.rounded(g, left, top, 12, h, 6, side);
		g.endScissor();
		g.fill(left + 6, top, left + SIDE, top + h, side);
		Logo.draw(g, AerionClient.theme(), left + 9, top + 8, 13);
		// The list in five groups, as the side panel's tabs: modules, looks, you, the world, extras.
		List<Object[]> rows = new ArrayList<>();
		navGroupRow(rows, "aerion.navhead.mods");
		if (newLayout() && !live()) rows.add(new Object[] {Section.START, "layout", "aerion.nav.start"});
		rows.add(new Object[] {Section.HUD, "fps", "aerion.nav.hud"});
		rows.add(new Object[] {Section.PROFILES, "packs", "aerion.nav.profiles"});
		rows.add(new Object[] {Section.FEATURES, "features", "aerion.nav.features"});
		navGroupRow(rows, "aerion.navhead.look");
		rows.add(new Object[] {Section.GAME, "brush", "aerion.nav.game"});
		rows.add(new Object[] {Section.INVENTORY, "inventory", "aerion.nav.inventory"});
		rows.add(new Object[] {Section.LOOK, "look", "aerion.nav.look"});
		navGroupRow(rows, "aerion.live.group.you");
		if (GameMods.available()) rows.add(new Object[] {Section.SKINS, "skinLayers", "aerion.nav.skins"});
		if (pl.aerion.mod.features.GameChat.shown()) rows.add(new Object[] {Section.FRIENDS, "friends", "aerion.nav.friends"});
		rows.add(new Object[] {Section.KEYS, "keys", "aerion.nav.keys"});
		rows.add(new Object[] {Section.SETTINGS, "settings", "aerion.nav.settings"});
		navGroupRow(rows, "aerion.live.group.world");
		rows.add(new Object[] {Section.SOUNDS, "sounds", "aerion.nav.sounds"});
		rows.add(new Object[] {Section.WAYPOINTS, "waypoints", "aerion.nav.waypoints"});
		rows.add(new Object[] {Section.SCHEMATICS, "schematics", "aerion.nav.schematics"});
		navGroupRow(rows, "aerion.live.group.extras");
		if (GameMods.available()) rows.add(new Object[] {Section.ADD, "addMods", "aerion.nav.addMods"});
		if (pl.aerion.mod.features.GameCloud.usable()) rows.add(new Object[] {Section.CLOUD, "cloud", "aerion.nav.cloud"});
		rows.add(new Object[] {Section.MIRRORS, "mirrors", "aerion.nav.mirrors"});
		int items = 0, heads = 0;
		for (Object[] r : rows) if (r.length == 1) heads++; else items++;
		// A low window can't hold everything: first the player at the foot goes, then the headings,
		// then the rows get lower (never under 12), so the last one still shows.
		int full = 30 + 18 + 5 + heads * 10 + (heads - 1) * 5 + items * 18;
		boolean foot = h >= full + FOOT_H;
		navCompact = h < full;
		// Without headings the groups are still apart: a thin line in a small gap.
		int gap = navCompact ? 4 : 5;
		int nx = left + 5, ny = top + (navCompact ? 26 : 30);
		int room = top + h - (foot ? FOOT_H : 4) - (ny + 18) - (heads - 1) * gap;
		navRowH = navCompact ? Math.max(12, Math.min(16, room / Math.max(1, items) - 2)) : 16;
		if (animationsOn() && navTargetY >= 0) {
			navY = navY < 0 ? navTargetY : navY + (navTargetY - navY) * Math.min(1f, dt * 14f);
			if (Math.abs(navTargetY - navY) < 0.3f) navY = navTargetY;
		}
		// Layers, bottom to top: the rows lit under the pointer, the accent block, icons and names.
		navTop.clear();
		ny = navSearch(nx, ny) + gap;
		boolean firstHead = true;
		for (Object[] r : rows) {
			if (r.length == 1) {
				if (!firstHead) {
					if (navCompact) g.fill(nx + 4, ny + 1, nx + SIDE - 14, ny + 2, Colors.alpha(muted, 0x40));
					ny += gap;
				}
				firstHead = false;
				ny = navHead(nx, ny, (String) r[0]);
			} else {
				ny = navItem(nx, ny, (Section) r[0], (String) r[1], (String) r[2]);
			}
		}
		if (animationsOn() && navY >= 0) block(nx + 2, Math.round(navY) + 1, 14, navRowH - 2, accent);
		for (Runnable r : navTop) r.run();
		navTop.clear();
		navRowH = 16;
		if (!foot) return;
		if (live()) {
			// As on the panel: the one loud button, to the HUD layout.
			int bx = left + 6, bw = SIDE - 12, by = top + h - 26, bh = 19;
			boolean over = inside(bx, by, bw, bh);
			block(bx, by, bw, bh, over ? Colors.mix(accent, 0xFFFFFFFF, 0.12f) : accent);
			Txt.center(g, ellipsize(Lang.tr("aerion.live.editHudShort"), bw - 8), bx + bw / 2f, by + (bh - 2) / 2f, TEXT, accentText);
			hit(bx, by, bw, bh, f -> toLayout(), false);
			return;
		}
		// The player at the foot, as in the launcher's sidebar: a click opens skins and capes.
		int py = top + h - 26;
		if (pl.aerion.mod.features.GameSkins.available()) {
			boolean over = inside(left + 5, py - 2, SIDE - 10, 22);
			if (over) Draw.rounded(g, left + 5, py - 2, SIDE - 10, 22, 3, control);
			hit(left + 5, py - 2, SIDE - 10, 22, f -> {
				section = Section.SKINS;
				detail = null;
				scroll = 0;
			}, false);
		}
		Draw.hline(g, left + 6, py - 4, SIDE - 12, line);
		g.playerFace(left + 9, py + 2, 16);
		String name = Minecraft.getInstance().getUser().getName();
		Txt.draw(g, ellipsize(name, SIDE - 36), left + 30, py + 6, TEXT, text);
		Txt.draw(g, "Aerion " + VERSION, left + 30, py + 15, 6f, muted);
	}

	/** A group's heading in the sidebar's list (a row with only its name key). */
	static void navGroupRow(List<Object[]> rows, String key) {
		rows.add(new Object[] {key});
	}

	int navHead(int nx, int ny, String key) {
		if (navCompact) return ny;
		Txt.Display.draw(g, Lang.tr(key).toUpperCase(Locale.ROOT), nx + 4, ny + 4, 5f, Colors.mix(sidebar, muted, 0.85f));
		return ny + 10;
	}

	/**
	 * The top of the sidebar: a search through all the settings (click, type; Enter opens the first
	 * hit, Esc clears it) and, beside it, the HUD layout.
	 */
	int navSearch(int nx, int ny) {
		int w = SIDE - 10 - 18, h = 16;
		boolean over = inside(nx, ny, w, h);
		Draw.rounded(g, nx, ny, w, h, 3, finding ? control : over ? control : tile);
		if (finding) Draw.outline(g, nx, ny, w, h, Colors.alpha(accent, 0xC0));
		Icons.draw(g, "search", nx + 4, ny + 4, 8, muted);
		String shown = finding ? find + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : find;
		boolean empty = shown.isEmpty();
		Txt.draw(g, ellipsize(empty ? Lang.tr("aerion.find") : shown, w - 20, SMALL), nx + 15, ny + h / 2f, SMALL, empty ? muted : text);
		hit(nx, ny, w, h, f -> {
			finding = true;
			query = "";
		}, false);
		int lx = nx + w + 2;
		// The HUD layout needs a world (from the title screen there is none to lay out over).
		if (Minecraft.getInstance().level == null) return ny + h + 2;
		boolean overLayout = inside(lx, ny, 16, h);
		if (overLayout) Draw.rounded(g, lx, ny, 16, h, 3, control);
		Icons.draw(g, "layout", lx + 3, ny + 3, 10, overLayout ? text : muted);
		hit(lx, ny, 16, h, f -> toLayout(), false);
		return ny + h + 2;
	}

	List<Result> results() {
		String key = (quick ? "quick:" : "") + find;
		if (!key.equals(resultsFor)) {
			resultsMemo = quick && find.isBlank() ? suggestions() : searchAll();
			resultsFor = key;
		}
		return resultsMemo;
	}

	/** What the empty quick search offers: the last changed modules and features, else popular ones. */
	List<Result> suggestions() {
		List<Result> out = new ArrayList<>();
		for (Recent.Entry e : Recent.list()) {
			String id = e.id();
			boolean feature = isFeature(id);
			if (!feature && !List.of(Features.MODULE_IDS).contains(id)) continue;
			out.add(new Result(name(id), ago(e.at()), () -> go(feature ? Section.FEATURES : Section.HUD, id), id));
			if (out.size() == 6) break;
		}
		suggestingRecent = !out.isEmpty();
		if (out.isEmpty()) {
			for (String id : QUICK) out.add(new Result(name(id), Lang.tr("aerion.nav.features"), () -> go(Section.FEATURES, id), id));
		}
		return out;
	}

	List<Result> searchAll() {
		String q = plain(find.trim());
		List<Result> out = new ArrayList<>();
		if (q.isEmpty()) return out;
		java.util.function.Predicate<String> hit = s -> s != null && plain(s).contains(q);
		if (hit.test(Lang.tr("aerion.nav.layout"))) out.add(new Result(Lang.tr("aerion.nav.layout"), "", this::toLayout, null));
		for (Section s : Section.values()) {
			if ((s == Section.ADD || s == Section.SKINS) && !GameMods.available()) continue;
			if (s == Section.FRIENDS && !pl.aerion.mod.features.GameChat.shown()) continue;
			String label = Lang.tr("aerion.nav." + navKey(s));
			if (hit.test(label)) out.add(new Result(label, Lang.tr("aerion.find.section"), () -> go(s, null), null));
		}
		String sets = Lang.tr("aerion.sets.title");
		if (hit.test(sets)) out.add(new Result(sets, Lang.tr("aerion.nav.profiles"), () -> go(Section.PROFILES, null), null));
		for (HudSets.HudSet set : HudSets.ALL) if (hit.test(set.name())) out.add(new Result(set.name(), sets, () -> go(Section.PROFILES, null), null));
		for (String id : Features.MODULE_IDS) if (hit.test(name(id)) || inEnglish(id, q)) out.add(new Result(name(id), Lang.tr("aerion.nav.hud"), () -> go(Section.HUD, id), id));
		for (String id : FEATURES) if (hit.test(name(id)) || inEnglish(id, q)) out.add(new Result(name(id), Lang.tr("aerion.nav.features"), () -> go(Section.FEATURES, id), id));
		for (var e : OPTIONS.entrySet()) {
			String owner = e.getKey();
			for (Option o : e.getValue()) {
				String label = optionLabel(owner, o);
				// One left out for now can't be shown: the setting that brings it back is, instead.
				Option shown = o.reachable(e.getValue(), other -> ModuleTab.valueOf(savedOf(owner), other, owner));
				if (hit.test(label)) out.add(new Result(label, where(owner), () -> openOwner(owner), null, optionLabel(owner, shown)));
			}
		}
		// Settings every HUD module has (when it shows, how it comes and goes).
		for (String k : new String[] {"showWhen", "showAll", "hideWhen", "showFor", "delay", "linger", "animate", "fade", "pulse"}) {
			String label = Lang.tr("aerion.opt." + k);
			if (hit.test(label)) out.add(new Result(label, Lang.tr("aerion.find.everyModule"), () -> go(Section.HUD, null), null));
		}
		return out.size() > 60 ? out.subList(0, 60) : out;
	}

	/** An option's name: the module's own wording when it has one, else the shared one ("Text format"). */
	static String optionLabel(String owner, Option o) {
		String own = Lang.get("aerion.opt." + owner + "." + o.key);
		return own != null ? own : Lang.tr("aerion.opt." + o.key);
	}

	/** Where a module's or a feature's options are kept. */
	private static JsonObject savedOf(String owner) {
		HudConfig cfg = AerionClient.hud();
		return List.of(Features.MODULE_IDS).contains(owner) ? cfg.module(owner) : cfg.feature(owner);
	}

	String where(String owner) {
		return switch (owner) {
			case "mirrors" -> Lang.tr("aerion.nav.mirrors");
			case "menus" -> Lang.tr("aerion.nav.game");
			case "inventory" -> Lang.tr("aerion.nav.inventory");
			default -> name(owner);
		};
	}

	void openOwner(String owner) {
		switch (owner) {
			case "mirrors" -> go(Section.MIRRORS, null);
			case "menus" -> go(Section.GAME, null);
			case "inventory" -> go(Section.INVENTORY, null);
			default -> go(List.of(Features.MODULE_IDS).contains(owner) ? Section.HUD : Section.FEATURES, owner);
		}
	}

	void go(Section s, String id) {
		section = s;
		detail = id;
		reveal = id != null;
		sub = Sub.GENERAL;
		expanded = null;
		capturing = null;
		query = "";
		scroll = 0;
		find = "";
		finding = false;
	}

	void open(Result r) {
		if (quick) {
			// The bar grows into the menu (the islands come in on their own).
			quick = false;
			if (lastRect != null && animationsOn() && !islandLayout()) {
				morphFrom = lastRect;
				morphAt = System.nanoTime();
			}
		}
		r.open().run();
		find = "";
		finding = false;
		findPick = 0;
		if (r.row() != null) {
			flashRow = r.row();
			flashAt = System.nanoTime();
			flashScroll = true;
		}
	}

	/** The quick search: a bar, and the hits under it as it is typed into. */
	void quickWindow() {
		clipping = false;
		List<Result> r = results();
		int w = Math.min(unitsW - 12, 250), barH = 22;
		int count = Math.min(8, r.size());
		boolean typed = !find.isBlank();
		// Empty, it suggests: a small heading over the last changed (or popular) settings.
		int head = typed || count == 0 ? 0 : 12;
		int listH = typed || count > 0 ? Math.max(1, count) * ROW + 8 + head : 0;
		int left = (unitsW - w) / 2, top = unitsH / 4;
		panelX = left;
		panelY = top;
		panelW = w;
		panelH = barH + listH;
		Draw.shadow(g, left, top, w, panelH, 6);
		Draw.rounded(g, left, top, w, panelH, 6, Colors.alpha(surface, Math.max(0xD0, glass())));
		Draw.control(g, left, top, w, panelH, 6, line, 0);
		Icons.draw(g, "search", left + 8, top + 7, 8, muted);
		String shown = find + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "");
		Txt.draw(g, ellipsize(find.isEmpty() ? Lang.tr("aerion.find") : shown, w - 30, TEXT), left + 21, top + barH / 2f, TEXT, find.isEmpty() ? muted : text);
		if (!typed && count == 0) return;
		Draw.hline(g, left + 6, top + barH, w - 12, line);
		if (head > 0) Txt.draw(g, Lang.tr(suggestingRecent ? "aerion.start.recent" : "aerion.find.popular"), left + 11, top + barH + 9, SMALL, muted);
		if (r.isEmpty()) {
			Txt.draw(g, Lang.tr("aerion.find.none"), left + 10, top + barH + 4 + ROW / 2f, SMALL, muted);
			return;
		}
		findPick = Math.min(findPick, count - 1);
		for (int i = 0; i < count; i++) {
			Result res = r.get(i);
			int ry = top + barH + 4 + head + i * ROW, rx = left + 4, rw = w - 8;
			boolean over = inside(rx, ry, rw, ROW);
			if (i == findPick || over) Draw.rounded(g, rx, ry, rw, ROW, 3, i == findPick ? control : Colors.alpha(control, 0x90));
			if (i == findPick) Draw.rounded(g, rx + 1, ry + 4, 2, ROW - 8, 1, accent);
			Txt.draw(g, ellipsize(res.title(), rw * 3 / 5), rx + 7, ry + ROW / 2f, TEXT, text);
			if (!res.where().isEmpty()) {
				String wh = ellipsize(res.where(), rw * 2 / 5 - 12, SMALL);
				Txt.draw(g, wh, rx + rw - 6 - Txt.width(wh, SMALL), ry + ROW / 2f, SMALL, muted);
			}
			hit(rx, ry, rw, ROW, f -> open(res), false);
		}
	}

	/** The hits, one row each: the setting and where it is; a click goes there. */
	void resultsPage() {
		List<Result> r = results();
		if (r.isEmpty()) {
			note(Lang.tr("aerion.find.none"));
			return;
		}
		beginCard(null);
		int index = 0;
		for (Result res : r) {
			boolean pickedHit = index++ == Math.min(findPick, r.size() - 1);
			beginRow("find:" + res.title() + res.where());
			boolean over = inside(x, y, colW, ROW);
			if (over || pickedHit) Draw.rounded(g, x - 4, y + 1, colW + 8, ROW - 2, 3, Colors.alpha(control, 0xC0));
			if (pickedHit) openMark(x - 4, y, ROW);
			Txt.draw(g, ellipsize(res.title(), colW / 2), x, y + ROW / 2f, TEXT, text);
			int right = x + colW;
			if (res.id() != null) {
				// A module or a feature is switched right here, without going to it.
				HudConfig cfg = AerionClient.hud();
				String id = res.id();
				boolean on = enabled(cfg, id);
				switchAt("find" + id, right - 20, y + 3, on);
				hit(right - 24, y - ROW_PAD, 24 + ROW_IN, ROW + 2 * ROW_PAD, f -> {
					setEnabled(cfg, id, !on);
					changed = true;
					Recent.note(id);
				}, false);
				right -= 26;
			}
			if (!res.where().isEmpty()) {
				String w = ellipsize(res.where(), colW / 2 - 20 - (x + colW - right), SMALL);
				Txt.draw(g, w, right - Txt.width(w, SMALL), y + ROW / 2f, SMALL, muted);
			}
			hit(x, y, colW, ROW, f -> open(res), false);
			y += ROW;
			endRow();
		}
		endCard();
	}

	int navItem(int nx, int ny, Section which, String icon, String label) {
		return navEntry(nx, ny, "nav" + which, section == which, icon, Lang.tr(label), "", () -> {
			section = which;
			detail = null;
			expanded = null;
			capturing = null;
			query = "";
			scroll = 0;
		});
	}

	/** One sidebar entry: `count` (may be empty) stands at its right end. */
	int navEntry(int nx, int ny, String key, boolean on, String icon, String label, String count, Runnable go) {
		int w = SIDE - 10, h = navRowH;
		boolean over = inside(nx, ny, w, h);
		float glow = ease(key, over ? 1 : 0);
		// As in the launcher: the open section's icon sits on an accent block (it slides there), its
		// name turns bright; the others light up under the pointer.
		boolean slide = animationsOn() && navY >= 0;
		if (on) navTargetY = ny;
		float cover = slide ? Math.max(0f, 1f - Math.abs(navY - ny) / (h + 2f)) : on ? 1f : 0f;
		if (glow > 0) Draw.rounded(g, nx, ny, w, h, 3, Colors.alpha(control, Math.round(255 * glow)));
		if (on && !slide) block(nx + 2, ny + 1, 14, h - 2, accent);
		int iconColor = Colors.mix(over ? text : muted, accentText, cover), nameColor = on || over ? text : muted;
		float cw = count.isEmpty() ? 0 : Txt.width(count, SMALL) + 6;
		navTop.add(() -> {
			Icons.draw(g, icon, nx + 5, ny + (h - 10) / 2f, 10, iconColor);
			Txt.draw(g, ellipsize(label, Math.round(w - 22 - cw)), nx + 19, ny + h / 2f, TEXT, nameColor);
			if (!count.isEmpty()) Txt.draw(g, count, nx + w - cw, ny + h / 2f, SMALL, muted);
		});
		hit(nx, ny, w, h, f -> go.run(), false);
		return ny + h + 2;
	}

	int listHead(int mx, int my) {
		if (titleSkins) {
			Txt.Display.draw(g, Lang.tr("aerion.skins." + skinTab), mx, my + 6, HEADING, text);
			Txt.draw(g, Lang.tr("aerion.skins.hint." + skinTab), mx, my + 18, SMALL, muted);
			return 34;
		}
		if (fromTitle) {
			Txt.Display.draw(g, Lang.tr("aerion.add." + GameMods.kind), mx, my + 6, HEADING, text);
			Txt.draw(g, Lang.tr("aerion.add.hint." + GameMods.kind), mx, my + 18, SMALL, muted);
			return 34;
		}
		String key = navKey(section);
		Txt.Display.draw(g, Lang.tr("aerion.nav." + key), mx, my + 6, HEADING, text);
		Txt.draw(g, Lang.tr("aerion.hint." + key), mx, my + 18, SMALL, muted);
		return 34;
	}

	int pageHead(int mx, int my, int w) {
		HudConfig cfg = AerionClient.hud();
		String id = detail;
		if (docked) {
			// No list to go back to: the layout behind is where another module is picked.
			Icons.draw(g, id, mx, my + 1, 12, accent);
			Txt.Display.draw(g, heading(name(id), w - 46), mx + 16, my + 7, HEADING, text);
		} else {
			iconButton(mx, my, 14, "back", () -> {
				detail = null;
				expanded = null;
				capturing = null;
				scroll = 0;
			});
			Icons.draw(g, id, mx + 19, my + 1, 12, text);
			Txt.Display.draw(g, name(id), mx + 35, my + 7, HEADING, text);
		}
		boolean on = enabled(cfg, id);
		switchAt("head" + id, mx + w - 22, my + 2, on);
		hit(mx + w - 24, my, 24, 14, f -> {
			setEnabled(cfg, id, !on);
			touch();
		}, false);
		int tx = mx;
		tx = subTab(tx, my + 19, "aerion.tab.general", Sub.GENERAL);
		if (!isFeature(id)) tx = subTab(tx, my + 19, "aerion.tab.look", Sub.LOOK);
		// Some items (badges) have no key of their own.
		if (Features.key(id) != null) subTab(tx, my + 19, "aerion.tab.key", Sub.KEY);
		else if (sub == Sub.KEY) sub = Sub.GENERAL;
		Draw.hline(g, mx, my + 33, w + 18, line);
		return 42;
	}

	int subTab(int tx, int ty, String label, Sub which) {
		String s = Lang.tr(label);
		int w = Math.round(Txt.width(s, TEXT)) + 12;
		boolean on = sub == which, over = inside(tx, ty, w, 14);
		Txt.center(g, s, tx + w / 2f, ty + 6, TEXT, on || over ? text : muted);
		if (on) g.fill(tx, ty + 13, tx + w, ty + 14, accent);
		hit(tx, ty, w, 14, f -> {
			sub = which;
			expanded = null;
			capturing = null;
			scroll = 0;
		}, false);
		return tx + w + 2;
	}
}
