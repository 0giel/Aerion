package pl.aerion.mod.hud;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.MixinGate;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.features.Sounds;
import pl.aerion.mod.features.Waypoints;

/** Part of {@link AerionMenu}: The pages of their own: look, sounds, hitboxes, particles, waypoints and keys. */
abstract class MenuPages extends MenuModulePages {
	// --- look --------------------------------------------------------------------------------

	/** A picture for the menu, taken now or with a key. */
	void shotRows() {
		if (Minecraft.getInstance().level != null) {
			beginRow("menuShotNow");
			int w = (colW - 4) / 2;
			button(x, y, w, ROW, Lang.tr("aerion.menuShot.take"), false, () -> pl.aerion.mod.MenuShots.ask(false));
			button(x + w + 4, y, colW - w - 4, ROW, Lang.tr("aerion.menuShot.takePanorama"), false, () -> pl.aerion.mod.MenuShots.ask(true));
			y += ROW + 2;
			endRow();
		}
		keyRow(Lang.tr("key.aerion.menuShot"), Features.key("menuShot"));
		note(Lang.tr("aerion.hint.picture"));
	}

	/** What the game's own screens look like: themed buttons, background and player, and the inventory. */
	void gamePage() {
		HudConfig cfg = AerionClient.hud();
		themePicker();
		JsonObject menus = cfg.feature("menus");
		// Three cards, each about one thing: Aerion's own menu, the title screen, the game's parts.
		String card = null;
		for (Option o : OPTIONS.get("menus")) {
			String group = menusCard(o.key);
			if (!group.equals(card)) {
				card = group;
				// Only the menu's look is left of its card here: the rest is on the Settings page.
				beginCard(Lang.tr("aerion.sec." + (group.equals("aerionMenu") ? "menuStyle" : group)));
			}
			if (!backgroundUses(menus, o.key) || menuSetting(o.key)) continue;
			option(menus, o, "menus");
			if (o.key.equals("scene")) shotRows();
		}
		note(Lang.tr("aerion.hint.menus"));
		endCard();
	}

	/**
	 * Aerion's own settings in one place: how the menu opens and sounds, then the first setup
	 * again and the keys. The looks stay on the game look page.
	 */
	/** Which card of the Settings page a menu option is on. */
	static String settingsCard(String key) {
		return switch (key) {
			case "layout", "scale", "panel" -> "menuWindow";
			case "openAnim", "animSpeed" -> "menuOpen";
			case "sounds", "soundVolume" -> "menuSounds";
			case "onlyUsed" -> "performance";
			default -> "behavior";
		};
	}

	void settingsPage() {
		JsonObject menus = AerionClient.hud().feature("menus");
		// One small card per thing: the window, how it opens, its sounds, what it does, loading.
		for (String card : new String[] {"menuWindow", "menuOpen", "menuSounds", "behavior", "performance"}) {
			beginCard(Lang.tr("aerion.sec." + card));
			for (Option o : OPTIONS.get("menus")) {
				if (menuSetting(o.key) && settingsCard(o.key).equals(card) && backgroundUses(menus, o.key)) option(menus, o, "menus");
			}
			endCard();
		}
		beginCard(Lang.tr("aerion.sec.general"));
		beginRow("settingsMore");
		int w = (colW - 4) / 2;
		button(x, y, w, ROW, Lang.tr("aerion.setup.again"), false, GuidePage::open);
		button(x + w + 4, y, colW - w - 4, ROW, Lang.tr("aerion.nav.keys"), false, () -> {
			go(Section.KEYS, null);
			// In the live panel the keys open beside the list, where these settings were.
			if (liveSection != null) liveSection = Section.KEYS;
		});
		y += ROW + 2;
		endRow();
		note(Lang.tr("aerion.hint.settingsMore"));
		endCard();
	}

	/** The inventory's colours, with a preview of an inventory in them on top. */
	void inventoryPage() {
		HudConfig cfg = AerionClient.hud();
		JsonObject inv = cfg.feature("inventory");
		beginCard(Lang.tr("aerion.sec.preview"));
		inventoryPreview();
		endCard();
		beginCard(Lang.tr("aerion.feature.inventory"));
		toggle(Lang.tr("aerion.panel.enabled"), HudConfig.bool(inv, "enabled", true), v -> inv.addProperty("enabled", v));
		for (Option o : OPTIONS.get("inventory")) option(inv, o, "inventory");
		note(Lang.tr("aerion.desc.inventory"));
		endCard();
	}

	/**
	 * A small inventory in the colours set below, drawn like the game's: the panel with its light
	 * and dark edges, a title, three rows of slots and the hotbar, a few items in them.
	 */
	void inventoryPreview() {
		beginRow("inventoryPreview");
		int[] r = pl.aerion.mod.Containers.previewRamp();
		int out = r[0], d2 = r[1], d1 = r[2], slot = r[3], panel = r[4], hi = r[5];
		int cell = 18, pw = 9 * cell + 14, ph = 17 + 3 * cell + 4 + cell + 7;
		int px = x + Math.max(0, (colW - pw) / 2), py = y + 2;
		// The edge: black outside, light at the top and left, dark at the bottom and right.
		g.fill(px + 1, py, px + pw - 1, py + 1, out);
		g.fill(px + 1, py + ph - 1, px + pw - 1, py + ph, out);
		g.fill(px, py + 1, px + 1, py + ph - 1, out);
		g.fill(px + pw - 1, py + 1, px + pw, py + ph - 1, out);
		g.fill(px + 1, py + 1, px + pw - 2, py + 3, hi);
		g.fill(px + 1, py + 3, px + 3, py + ph - 2, hi);
		g.fill(px + 3, py + ph - 3, px + pw - 1, py + ph - 1, d1);
		g.fill(px + pw - 3, py + 2, px + pw - 1, py + ph - 3, d1);
		g.fill(px + 3, py + 3, px + pw - 3, py + ph - 3, panel);
		Txt.draw(g, Lang.tr("aerion.nav.inventory"), px + 8, py + 10, SMALL, 0xFF000000 | pl.aerion.mod.Containers.previewText());
		int sx = px + 7, sy = py + 17, k = 0;
		for (int row = 0; row < 4; row++) {
			int ry = sy + row * cell + (row == 3 ? 4 : 0);
			for (int c = 0; c < 9; c++) {
				int cx = sx + c * cell;
				g.fill(cx, ry, cx + 17, ry + 1, d2);
				g.fill(cx, ry + 1, cx + 1, ry + 17, d2);
				g.fill(cx + 1, ry + 17, cx + 18, ry + 18, hi);
				g.fill(cx + 17, ry + 1, cx + 18, ry + 17, hi);
				g.fill(cx + 1, ry + 1, cx + 17, ry + 17, slot);
				// A few items: the hotbar's first ones, two in the rows above.
				net.minecraft.world.item.ItemStack[] items = previewItems();
				net.minecraft.world.item.ItemStack item = row == 3 && c < 5 ? items[c] : row == 0 && c == 2 ? items[5] : row == 1 && c == 6 ? items[6] : null;
				if (item != null) g.item(item, cx + 1, ry + 1);
			}
		}
		y += ph + 6;
		endRow();
	}

	/** The player's themes as tiles; a click asks the launcher to switch to that one. */
	void themePicker() {
		Theme t = AerionClient.theme();
		if (t == null || t.choices.isEmpty()) return;
		beginCard(Lang.tr("aerion.sec.theme"));
		beginRow("themes");
		int tw = 62, th = 30, gap = 4;
		int perRow = Math.max(1, (colW + gap) / (tw + gap));
		int startY = y;
		for (int i = 0; i < t.choices.size(); i++) {
			Theme.Choice c = t.choices.get(i);
			int tx = x + (i % perRow) * (tw + gap), ty = startY + (i / perRow) * (th + gap);
			boolean on = c.id().equals(t.id) || (t.id.isEmpty() && c.name().equals(t.name));
			boolean over = inside(tx, ty, tw, th);
			if (on) Draw.rounded(g, tx - 1, ty - 1, tw + 2, th + 2, 5, accent);
			Draw.rounded(g, tx, ty, tw, th, 4, c.bg());
			Draw.rounded(g, tx + 5, ty + 5, 9, 9, 2, c.surface());
			Draw.rounded(g, tx + 16, ty + 5, 9, 9, 2, c.accent());
			if (over && !on) Draw.outline(g, tx, ty, tw, th, Colors.alpha(text, 0x80));
			Txt.draw(g, ellipsize(c.name(), tw - 10), tx + 5, ty + th - 8, SMALL, Colors.luminance(c.bg()) > 0.55f ? 0xFF1A1A1A : 0xFFF2F2F2);
			if (!on) hit(tx, ty, tw, th, f -> AerionClient.requestTheme(c.id()), false);
		}
		y = startY + ((t.choices.size() + perRow - 1) / perRow) * (th + gap) - gap;
		endRow();
		note(Lang.tr("aerion.hint.theme"));
		themeCodes();
		endCard();
	}

	/** What the theme codes last said (copied, not a code…) and when. */
	String themeSay;
	long themeSayAt;

	void themeSay(String s) {
		themeSay = s;
		themeSayAt = System.currentTimeMillis();
	}

	/** "Copy code" and "Paste code" (codes as the launcher's), and a pasted theme waiting for a yes. */
	void themeCodes() {
		if (!pl.aerion.mod.features.ThemeCodes.available()) return;
		beginRow("themeCodes");
		String copy = Lang.tr("aerion.themeCode.copy"), paste = Lang.tr("aerion.themeCode.paste");
		int w1 = Math.round(Txt.width(copy, SMALL)) + 16, w2 = Math.round(Txt.width(paste, SMALL)) + 16;
		y += 2;
		smallButton(x, y, w1, 14, copy, false, () -> themeSay(Lang.tr(pl.aerion.mod.features.ThemeCodes.copy() ? "aerion.themeCode.copied" : "aerion.themeCode.none")));
		smallButton(x + w1 + 4, y, w2, 14, paste, false, () -> {
			String error = pl.aerion.mod.features.ThemeCodes.paste();
			themeSay(error == null ? null : Lang.tr(error));
		});
		y += 18;
		endRow();
		pl.aerion.mod.features.ThemeCodes.Preview p = pl.aerion.mod.features.ThemeCodes.pending;
		if (p != null) {
			beginRow("themeCodeAdd");
			int tw = 62, th = 30;
			Draw.rounded(g, x, y, tw, th, 4, p.bg());
			Draw.rounded(g, x + 5, y + 5, 9, 9, 2, p.surface());
			Draw.rounded(g, x + 16, y + 5, 9, 9, 2, p.accent());
			Txt.draw(g, ellipsize(p.name(), tw - 10), x + 5, y + th - 8, SMALL, Colors.luminance(p.bg()) > 0.55f ? 0xFF1A1A1A : 0xFFF2F2F2);
			int lx = x + tw + 8;
			Txt.draw(g, ellipsize(Lang.tr("aerion.themeCode.ask").replace("{}", p.name()), colW - tw - 8), lx, y + 2, SMALL, text);
			String yes = Lang.tr("aerion.themeCode.add"), no = Lang.tr("aerion.add.cancel");
			int wy = Math.round(Txt.width(yes, SMALL)) + 16;
			smallButton(lx, y + 14, wy, 14, yes, true, () -> {
				pl.aerion.mod.features.ThemeCodes.add(p);
				themeSay(Lang.tr("aerion.themeCode.added").replace("{}", p.name()));
			});
			smallButton(lx + wy + 4, y + 14, Math.round(Txt.width(no, SMALL)) + 16, 14, no, false, () -> pl.aerion.mod.features.ThemeCodes.pending = null);
			y += th + 4;
			endRow();
		}
		if (themeSay != null && System.currentTimeMillis() - themeSayAt < 5000) note(themeSay);
	}

	void lookPage() {
		HudConfig cfg = AerionClient.hud();
		beginCard(null);
		toggle(Lang.tr("aerion.panel.hud"), cfg.enabled(), v -> cfg.root.addProperty("enabled", v));
		toggle(Lang.tr("aerion.style.animations"), animationsOn(), v -> cfg.root.addProperty("animations", v));
		endCard();
		beginCard(Lang.tr("aerion.sec.presets"));
		beginRow("presets");
		int bx = x, by = y + 2;
		String active = activePreset(cfg.style());
		for (String id : PRESETS) {
			String label = Lang.tr("aerion.preset." + id);
			int w = Math.round(Txt.width(label, SMALL)) + 14;
			smallButton(bx, by, w, ROW - 4, label, id.equals(active), () -> {
				// Picking the active look again takes it off: back to the default one.
				applyPreset(cfg.style(), id.equals(active) && !id.equals("default") ? "default" : id);
				touch();
			});
			bx += w + 3;
		}
		if (active == null) Txt.draw(g, Lang.tr("aerion.preset.custom"), bx + 4, by + (ROW - 4) / 2f, SMALL, muted);
		y += ROW;
		endRow();
		note(Lang.tr("aerion.hint.presets"));
		endCard();
		lookFields(new Look(cfg.style(), null));
	}

	void moduleLook(HudConfig cfg, JsonObject m) {
		note(Lang.tr("aerion.look.ownHint"));
		Look look = new Look(cfg.style(), m);
		lookFields(look);
		if (look.own() != null) {
			y += 2;
			String label = Lang.tr("aerion.look.useShared");
			int w = Math.round(Txt.width(label, SMALL)) + 14;
			smallButton(x, y, w, 13, label, false, () -> {
				m.remove("style");
				touch();
			});
			y += 16;
		}
	}

	void lookFields(Look l) {
		String theme = Lang.tr("aerion.style.theme"), none = Lang.tr("aerion.style.none"), acc = Lang.tr("aerion.style.accent");
		reserve = l.module != null ? 14 : 0;

		beginCard(Lang.tr("aerion.sec.text"));
		int top = y;
		color("text", Lang.tr("aerion.style.text"), new String[] {"theme"}, new String[] {theme}, HudConfig.str(l.read("text"), "text", "theme"), v -> l.write().addProperty("text", v));
		l.mark("text", top);
		if (Chroma.VALUE.equals(HudConfig.str(l.read("text"), "text", "theme"))) {
			top = y;
			toggle(Lang.tr("aerion.style.chromaWave"), HudConfig.bool(l.read("chromaWave"), "chromaWave", false), v -> l.write().addProperty("chromaWave", v));
			l.mark("chromaWave", top);
		}
		top = y;
		choiceRow(Lang.tr("aerion.style.font"), new String[] {"game", "smooth"}, new String[] {Lang.tr("aerion.style.game"), Lang.tr("aerion.style.smooth")}, HudConfig.str(l.read("font"), "font", "smooth"), v -> l.write().addProperty("font", v));
		l.mark("font", top);
		top = y;
		toggle(Lang.tr("aerion.style.shadow"), HudConfig.bool(l.read("shadow"), "shadow", true), v -> l.write().addProperty("shadow", v));
		l.mark("shadow", top);
		top = y;
		toggle(Lang.tr("aerion.style.outline"), HudConfig.bool(l.read("outline"), "outline", false), v -> l.write().addProperty("outline", v));
		l.mark("outline", top);
		if (HudConfig.bool(l.read("outline"), "outline", false)) {
			top = y;
			color("outlineColor", Lang.tr("aerion.style.outlineColor"), new String[] {"accent"}, new String[] {Lang.tr("aerion.style.accent")},
					HudConfig.str(l.read("outlineColor"), "outlineColor", "#000000"), v -> l.write().addProperty("outlineColor", v));
			l.mark("outlineColor", top);
		}
		top = y;
		choiceRow(Lang.tr("aerion.style.align"), new String[] {"left", "center", "right"}, new String[] {Lang.tr("aerion.style.left"), Lang.tr("aerion.style.center"), Lang.tr("aerion.style.right")}, HudConfig.str(l.read("align"), "align", "left"), v -> l.write().addProperty("align", v));
		l.mark("align", top);

		endCard();
		beginCard(Lang.tr("aerion.sec.background"));
		top = y;
		color("background", Lang.tr("aerion.style.background"), new String[] {"theme", "none", "vanilla"}, new String[] {theme, none, Lang.tr("aerion.preset.vanilla")}, HudConfig.str(l.read("background"), "background", "theme"), v -> l.write().addProperty("background", v));
		l.mark("background", top);
		if (usesChroma(l)) {
			top = y;
			slider(Lang.tr("aerion.style.chromaSpeed"), HudConfig.num(l.read("chromaSpeed"), "chromaSpeed", Chroma.DEFAULT_SPEED), Chroma.DEFAULT_SPEED, 1, 10, 1, "", v -> l.write().addProperty("chromaSpeed", v));
			l.mark("chromaSpeed", top);
		}
		top = y;
		slider(Lang.tr("aerion.style.opacity"), HudConfig.num(l.read("opacity"), "opacity", 55), 55, 0, 100, 5, "%", v -> l.write().addProperty("opacity", v));
		l.mark("opacity", top);
		top = y;
		color("gradient", Lang.tr("aerion.style.gradient"), new String[] {"none", "accent"}, new String[] {none, acc}, HudConfig.str(l.read("gradient"), "gradient", "none"), v -> l.write().addProperty("gradient", v));
		l.mark("gradient", top);
		top = y;
		slider(Lang.tr("aerion.style.padding"), HudConfig.num(l.read("padding"), "padding", 3), 3, 0, 10, 1, "", v -> l.write().addProperty("padding", v));
		l.mark("padding", top);
		top = y;
		slider(Lang.tr("aerion.style.radius"), HudConfig.num(l.read("radius"), "radius", 0), 0, 0, 8, 1, "", v -> l.write().addProperty("radius", v));
		l.mark("radius", top);

		endCard();
		beginCard(Lang.tr("aerion.sec.border"));
		top = y;
		String border = HudConfig.str(l.read("border"), "border", "none");
		color("border", Lang.tr("aerion.style.border"), new String[] {"none", "accent"}, new String[] {none, acc}, border, v -> l.write().addProperty("border", v));
		l.mark("border", top);
		top = y;
		String[] bars = {"none", "left", "top", "right", "bottom"};
		choice(Lang.tr("aerion.style.bar"), bars, choiceLabels(bars), HudConfig.str(l.read("bar"), "bar", "none"), v -> l.write().addProperty("bar", v));
		l.mark("bar", top);
		if (!"none".equals(border)) {
			top = y;
			slider(Lang.tr("aerion.style.borderWidth"), HudConfig.num(l.read("borderWidth"), "borderWidth", 1), 1, 1, 4, 1, "", v -> l.write().addProperty("borderWidth", v));
			l.mark("borderWidth", top);
		}
		endCard();
		reserve = 0;
	}

	// --- sounds ------------------------------------------------------------------------------

	/** The sound groups that are open (kept between openings of the menu): the game's categories at first. */
	static final java.util.Set<String> SOUND_OPEN = new java.util.HashSet<>(java.util.Set.of("categories"));

	/** The sounds of one group that match what is typed (spaces match the ids' underscores and dots). */
	List<String> groupSounds(String group, String q) {
		List<String> out = new ArrayList<>();
		for (String id : group.equals("recent") ? Sounds.recent() : allSounds()) {
			if ((group.equals("recent") || groupOf(id).equals(group)) && (q.isEmpty() || id.replace('.', '_').contains(q))) out.add(id);
		}
		return out;
	}

	/**
	 * A fold's heading: a click opens or shuts it. `count` is how many sounds it has, in the accent
	 * when some of them are set to their own volume.
	 */
	void soundFold(String group, boolean open, String count, boolean changed) {
		int hy = y, hh = 16;
		boolean over = inside(x - 3, hy, colW + 6, hh);
		Draw.rounded(g, x - 4, hy, colW + 8, hh, 3, over ? Colors.alpha(control, 0xB0) : Colors.alpha(tile, 0x90));
		Txt.draw(g, Lang.tr("aerion.sound." + group), x + 2, hy + hh / 2f, TEXT, over || open ? text : Colors.mix(muted, text, 0.4f));
		int ax = x + colW - 4;
		dropArrow(ax, hy + 8, open);
		if (count != null) Txt.draw(g, count, ax - 10 - Txt.width(count, SMALL), hy + hh / 2f, SMALL, changed ? Colors.mix(muted, accent, 0.7f) : muted);
		hit(x - 4, hy, colW + 8, hh, f -> {
			if (!SOUND_OPEN.remove(group)) SOUND_OPEN.add(group);
		}, false);
		y += hh + 3;
	}

	void soundsPage() {
		HudConfig cfg = AerionClient.hud();
		JsonObject f = cfg.feature("sounds");
		// The game's categories: whole kinds of sounds at once (shut while searching, so the results show).
		boolean catsOpen = SOUND_OPEN.contains("categories") && query.isEmpty();
		soundFold("categories", catsOpen, null, false);
		if (catsOpen) {
			soundCategories();
			y += 4;
		}
		// Single sounds, each kind in a fold of its own.
		toggle(Lang.tr("aerion.sound.enable"), HudConfig.bool(f, "enabled", true), v -> f.addProperty("enabled", v));
		if (HudConfig.bool(f, "enabled", true) && MixinGate.skipped().contains("sounds")) restartHint(true);
		// Typing goes straight into the search box.
		String reset = Lang.tr("aerion.sound.resetAll");
		int resetW = Math.round(Txt.width(reset, SMALL)) + 10, boxW = colW - resetW - 4;
		Draw.control(g, x, y, boxW, 13, 2, line, tile);
		Icons.draw(g, "search", x + 3, y + 2.5f, 8, muted);
		boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
		if (query.isEmpty()) Txt.draw(g, Lang.tr("aerion.sound.search"), x + 14, y + 6.5f, SMALL, muted);
		else Txt.draw(g, query + (blink ? "|" : ""), x + 14, y + 6.5f, SMALL, text);
		smallButton(x + boxW + 4, y, resetW, 13, reset, false, () -> {
			f.remove("options");
			touch();
		});
		y += 19;
		String q = query.toLowerCase(java.util.Locale.ROOT).trim().replaceAll("[\\s·]+", "_");
		JsonObject own = f.get("options") instanceof JsonObject o ? o : new JsonObject();
		boolean any = false;
		for (String group : SOUND_GROUPS) {
			List<String> list = groupSounds(group, q);
			// While searching, only the groups with something found, open.
			if (!q.isEmpty() && list.isEmpty()) continue;
			any = true;
			boolean open = !q.isEmpty() || SOUND_OPEN.contains(group), changed = false;
			for (String id : list) changed |= own.has(id);
			soundFold(group, open, String.valueOf(list.size()), changed);
			if (!open) continue;
			if (list.isEmpty()) {
				note(Lang.tr(group.equals("recent") ? "aerion.sound.recentEmpty" : "aerion.sound.empty"));
				continue;
			}
			// There are well over a thousand sounds: only the rows on screen are drawn.
			for (String id : list) {
				if (y + 14 > viewTop && y < viewBottom) soundRow(f, id);
				y += 14;
			}
			y += 4;
		}
		if (!any) note(Lang.tr("aerion.sound.empty"));
	}

	/**
	 * The game's own volume for each kind of sound (the same as in its Music and Sounds options, in
	 * its words): the quick way to turn down all mobs or all blocks at once. Typing still searches
	 * single sounds.
	 */
	void soundCategories() {
		var options = net.minecraft.client.Minecraft.getInstance().options;
		beginCard(null);
		for (net.minecraft.sounds.SoundSource source : net.minecraft.sounds.SoundSource.values()) {
			String label = net.minecraft.network.chat.Component.translatable("soundCategory." + source.getName()).getString();
			slider(label, (int) Math.round(options.getSoundSourceVolume(source) * 100), 100, 0, 100, 5, "%", v -> {
				options.getSoundSourceOptionInstance(source).set(v / 100.0);
				gameOptionsChanged = true;
			});
		}
		endCard();
	}

	void soundRow(JsonObject f, String id) {
		String shown = id.startsWith("minecraft:") ? id.substring(10) : id;
		int value;
		try {
			value = Integer.parseInt(HudConfig.opt(f, id, "100"));
		} catch (NumberFormatException e) {
			value = 100;
		}
		int bx = x + colW - 124, w = 92;
		// "ambient.basalt_deltas.additions" reads as a faint "ambient" and "Basalt deltas · additions".
		int dot = shown.indexOf('.');
		String kind = dot > 0 ? shown.substring(0, dot) : "";
		String label = soundName(dot > 0 ? shown.substring(dot + 1) : shown);
		float kindW = kind.isEmpty() ? 0 : Txt.width(kind, SMALL) + 5;
		float room = bx - x - 6 - kindW;
		if (Txt.width(label, SMALL) > room) {
			while (label.length() > 1 && Txt.width(label + "…", SMALL) > room) label = label.substring(0, label.length() - 1);
			label = label + "…";
		}
		if (!kind.isEmpty()) Txt.draw(g, kind, x, y + 7, SMALL, Colors.mix(surface, muted, 0.6f));
		Txt.draw(g, label, x + kindW, y + 7, SMALL, value == 100 ? muted : text);
		int trackW = w - 26, ty = y + 6;
		Draw.rounded(g, bx, ty, trackW, 3, 1, track);
		int fill = Math.round(trackW * value / 100f);
		if (fill > 0) Draw.rounded(g, bx, ty, fill, 3, 1, value == 100 ? muted : accent);
		Draw.rounded(g, bx + Math.max(0, Math.min(trackW - 6, fill - 3)), ty - 2, 6, 7, 3, value == 100 ? text : accent);
		String pct = value + "%";
		Txt.draw(g, pct, bx + w - Txt.width(pct, SMALL), y + 7.5f, SMALL, value == 100 ? muted : text);
		hit(bx, y, trackW, 14, fr -> {
			int v = (int) Math.round(fr * 20) * 5;
			if (v == 100) {
				if (f.get("options") instanceof JsonObject o) o.remove(id);
			} else {
				setOption(f, id, String.valueOf(v));
			}
			touch();
		}, true);
		resetButton(bx + w + 2, y + 1, value != 100, () -> {
			if (f.get("options") instanceof JsonObject o) o.remove(id);
		});
		int px = bx + w + 16;
		boolean over = inside(px, y + 1, 14, 12);
		if (over) Draw.rounded(g, px, y + 1, 14, 12, 2, control);
		Icons.draw(g, "play", px + 3, y + 3, 8, over ? text : muted);
		hit(px, y + 1, 14, 12, fr -> preview(id), false);
	}

	// --- hitboxes of each kind of entity --------------------------------------------------------

	/** Every kind of entity with its own switch and colour, on top of the groups above. */
	void entityList(JsonObject f) {
		y += 4;
		Txt.Display.draw(g, Lang.tr("aerion.hitboxes.each").toUpperCase(Locale.ROOT), x + 1, y + 4, 5.5f, muted);
		y += 12;
		int bx = x;
		for (String group : ENTITY_GROUPS) {
			String label = Lang.tr("aerion.hitboxes." + group);
			int w = Math.round(Txt.width(label, SMALL)) + 10;
			smallButton(bx, y, w, 12, label, group.equals(entityGroup), () -> entityGroup = group);
			bx += w + 2;
		}
		y += 16;
		boolean typing = "entityFind".equals(fieldKey);
		String find = typing ? fieldText : entityFind;
		Draw.control(g, x, y, colW, 13, 2, typing ? accent : inside(x, y, colW, 13) ? track : line, tile);
		Icons.draw(g, "search", x + 3, y + 2.5f, 8, muted);
		if (find.isEmpty() && !typing) Txt.draw(g, Lang.tr("aerion.hitboxes.search"), x + 14, y + 6.5f, SMALL, muted);
		else Txt.draw(g, ellipsize(find, colW - 22) + (typing && System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), x + 14, y + 6.5f, SMALL, text);
		hit(x, y, colW, 13, fr -> {
			fieldKey = "entityFind";
			fieldText = entityFind;
			fieldDone = v -> entityFind = v.trim();
		}, false);
		y += 17;
		String q = plain(find.trim());
		List<String> list = new ArrayList<>();
		for (String id : entityGroup.equals("near") ? pl.aerion.mod.features.Hitboxes.near() : pl.aerion.mod.features.Hitboxes.all()) {
			if (entityGroup.equals("changed") && !entityChanged(f, id)) continue;
			if (!q.isEmpty() && !plain(pl.aerion.mod.features.Hitboxes.name(id)).contains(q) && !id.contains(q)) continue;
			list.add(id);
		}
		if (!entityGroup.equals("near")) list.sort((a, b) -> BY_NAME.compare(pl.aerion.mod.features.Hitboxes.name(a), pl.aerion.mod.features.Hitboxes.name(b)));
		if (list.isEmpty()) note(Lang.tr(entityGroup.equals("near") && find.isEmpty() ? "aerion.hitboxes.nearEmpty" : "aerion.hitboxes.none"));
		for (String id : list) {
			boolean open = id.equals(entityOpen);
			if (open || y + 15 > viewTop && y < viewBottom) entityRow(f, id, open);
			else y += 15;
		}
	}

	/** A kind of entity: its name, its colour (a click opens the picker) and its switch. */
	void entityRow(JsonObject f, String id, boolean open) {
		String showKey = pl.aerion.mod.features.Hitboxes.SHOW + id, colorKey = pl.aerion.mod.features.Hitboxes.COLOR + id;
		boolean group = pl.aerion.mod.features.Hitboxes.groupShown(f, id), shown = HudConfig.flag(f, showKey, group);
		String color = HudConfig.opt(f, colorKey, null), used = color != null ? color : HudConfig.opt(f, "color", "#ffffff");
		boolean changed = entityChanged(f, id);
		int right = x + colW;
		if (open && wheelReveal) {
			// Just opened: the row goes near the top, so its picker is in view.
			scroll = Math.max(0, y - (viewTop + 2 - scroll) - 4);
			wheelReveal = false;
		}
		Txt.draw(g, ellipsize(pl.aerion.mod.features.Hitboxes.name(id), colW - 62, SMALL), x, y + 7.5f, SMALL, shown ? text : muted);
		resetButton(right - 56, y + 1, changed, () -> {
			if (f.get("options") instanceof JsonObject o) {
				o.remove(showKey);
				o.remove(colorKey);
			}
			entityOpen = null;
		});
		int sx = right - 38;
		if (open || inside(sx - 1, y + 2, 12, 12)) Draw.outline(g, sx, y + 3, 10, 10, text);
		swatch(sx, y + 3, 10, 10, used, Chroma.VALUE.equals(used), used.startsWith("#"));
		hit(sx - 2, y, 14, 15, fr -> {
			entityOpen = open ? null : id;
			wheelReveal = !open;
		}, false);
		switchAt("entity" + id, right - 20, y + 3, shown);
		hit(right - 22, y, 22, 15, fr -> {
			if (shown != group) ((JsonObject) f.get("options")).remove(showKey);
			else setOption(f, showKey, shown ? "0" : "1");
			touch();
		}, false);
		y += 15;
		if (!open) return;
		String now = used.startsWith("#") ? used : hex(Chroma.parse(used, 0xFFFFFFFF));
		picker("entity:" + id, now, v -> setOption(f, colorKey, v));
		y += 4;
	}

	// --- particle editor -----------------------------------------------------------------------

	/** Every particle with a slider: 0 % hides it, 2000 % makes twenty times as many. */
	void particlesBody(JsonObject f) {
		choice(Lang.tr("aerion.particles.change"), new String[] {"amount", "size"}, new String[] {Lang.tr("aerion.particles.amount"), Lang.tr("aerion.particles.size")},
				particleSizes ? "size" : "amount", v -> particleSizes = v.equals("size"));
		int bx = x;
		for (String group : PARTICLE_GROUPS) {
			String label = Lang.tr("aerion.particles." + group);
			int w = Math.round(Txt.width(label, SMALL)) + 10;
			smallButton(bx, y, w, 12, label, group.equals(particleGroup), () -> {
				particleGroup = group;
				scroll = 0;
			});
			bx += w + 2;
		}
		y += 16;
		String reset = Lang.tr("aerion.sound.resetAll");
		int resetW = Math.round(Txt.width(reset, SMALL)) + 10, boxW = colW - resetW - 4;
		boolean typing = "particleFind".equals(fieldKey);
		String find = typing ? fieldText : particleFind;
		Draw.control(g, x, y, boxW, 13, 2, typing ? accent : inside(x, y, boxW, 13) ? track : line, tile);
		Icons.draw(g, "search", x + 3, y + 2.5f, 8, muted);
		if (find.isEmpty() && !typing) Txt.draw(g, Lang.tr("aerion.particles.search"), x + 14, y + 6.5f, SMALL, muted);
		else Txt.draw(g, ellipsize(find, boxW - 22) + (typing && System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), x + 14, y + 6.5f, SMALL, text);
		hit(x, y, boxW, 13, fr -> {
			fieldKey = "particleFind";
			fieldText = particleFind;
			fieldDone = v -> {
				particleFind = v.trim();
				scroll = 0;
			};
		}, false);
		smallButton(x + boxW + 4, y, resetW, 13, reset, false, () -> {
			f.remove("options");
			touch();
		});
		y += 17;
		List<String> list = shownParticles(f, find);
		if (list.isEmpty()) {
			note(Lang.tr(particleGroup.equals("recent") && find.isEmpty() ? "aerion.particles.recentEmpty" : "aerion.particles.empty"));
			return;
		}
		// Only the rows on screen are drawn.
		for (String id : list) {
			if (y + 14 > viewTop && y < viewBottom) particleRow(f, id);
			y += 14;
		}
	}

	List<String> shownParticles(JsonObject f, String find) {
		List<String> source = particleGroup.equals("recent") ? pl.aerion.mod.features.ParticleEditor.recent() : pl.aerion.mod.features.ParticleEditor.all();
		String q = find.toLowerCase(Locale.ROOT).trim();
		List<String> out = new ArrayList<>();
		for (String id : source) {
			if (particleGroup.equals("changed") && !particleChanged(f, id)) continue;
			if (!q.isEmpty() && !id.replace('_', ' ').contains(q) && !particleName(id).toLowerCase(Locale.ROOT).contains(q)) continue;
			out.add(id);
		}
		// By the name shown (the language's own order); the two block entries stay first.
		if (!particleGroup.equals("recent")) {
			out.sort((p1, p2) -> {
				boolean b1 = p1.startsWith("aerion:"), b2 = p2.startsWith("aerion:");
				if (b1 != b2) return b1 ? -1 : 1;
				return BY_NAME.compare(particleName(p1), particleName(p2));
			});
		}
		return out;
	}

	void particleRow(JsonObject f, String id) {
		boolean size = particleSizes;
		String key = size ? pl.aerion.mod.features.ParticleEditor.SIZE + id : id;
		int max = size ? pl.aerion.mod.features.ParticleEditor.MAX_SIZE : pl.aerion.mod.features.ParticleEditor.MAX;
		int value = particleValue(f, key, max);
		int bx = x + colW - 120, w = 104;
		Txt.draw(g, ellipsize(particleName(id), bx - x - 6, SMALL), x, y + 7, SMALL, value == 100 ? muted : text);
		int trackW = w - 36, ty = y + 6;
		// The game's own amount (100 %) is marked on the track.
		int mark = Math.round(trackW * particleAt(100, max));
		g.fill(bx + mark, ty - 2, bx + mark + 1, ty + 5, muted);
		Draw.slider(g, bx, ty, trackW, 3, particleAt(value, max), 7, track, value == 100 ? muted : accent, value == 100 ? text : accent);
		String pct = value == 0 ? Lang.tr("aerion.particles.off") : value + "%";
		Txt.draw(g, pct, bx + w - Txt.width(pct, SMALL), y + 7.5f, SMALL, value == 100 ? muted : value == 0 ? 0xFFE5484D : text);
		hit(bx, y, trackW, 14, fr -> {
			int v = particleFrom((float) fr, max);
			if (size) v = Math.max(10, v);
			if (v == 100) {
				if (f.get("options") instanceof JsonObject o) o.remove(key);
			} else {
				setOption(f, key, String.valueOf(v));
			}
			touch();
		}, true);
		resetButton(bx + w + 2, y + 1, value != 100, () -> {
			if (f.get("options") instanceof JsonObject o) o.remove(key);
		});
	}

	// --- waypoints ---------------------------------------------------------------------------

	/** Windows of the computer in the world: hanging them, laying them out, settings and keys. */
	void mirrorsPage() {
		HudConfig cfg = AerionClient.hud();
		JsonObject f = cfg.feature("mirrors");
		beginCard(null);
		toggle(Lang.tr("aerion.mirrors.enable"), HudConfig.bool(f, "enabled", false), v -> f.addProperty("enabled", v));
		// Others' windows can be turned off whether or not this player hangs any.
		toggle(Lang.tr("aerion.opt.mirrors.others"), !"0".equals(HudConfig.opt(f, "others", "1")), v -> setOption(f, "others", v ? "1" : "0"));
		endCard();
		var player = Minecraft.getInstance().player;
		if (player != null) {
			String hang = Lang.tr("aerion.mirrors.hangButton"), arrange = Lang.tr("aerion.mirrors.arrange");
			String hide = Lang.tr(pl.aerion.screens.client.Mirrors.hidden() ? "aerion.mirrors.show" : "aerion.mirrors.hide");
			int bx = x, hw = Math.round(Txt.width(hang, TEXT)) + 20, aw = Math.round(Txt.width(arrange, TEXT)) + 20;
			button(bx, y, hw, 15, hang, true, () -> {
				f.addProperty("enabled", true);
				touch();
				Page.go(new pl.aerion.mod.mirror.MirrorsPage());
			});
			button(bx + hw + 6, y, aw, 15, arrange, false, pl.aerion.screens.client.Mirrors::arrange);
			button(bx + hw + aw + 12, y, Math.round(Txt.width(hide, TEXT)) + 20, 15, hide, false, pl.aerion.screens.client.Mirrors::toggleHidden);
			y += 19;
			List<pl.aerion.screens.client.Mirrors.Panel> panels = pl.aerion.screens.client.Mirrors.all();
			if (panels.isEmpty()) {
				note(Lang.tr("aerion.mirrors.empty"));
			} else {
				beginCard(Lang.tr("aerion.mirrors.panels"));
				for (pl.aerion.screens.client.Mirrors.Panel p : new ArrayList<>(panels)) mirrorRow(p);
				endCard();
				if (panels.stream().anyMatch(p -> p.shared)) note(Lang.tr(pl.aerion.screens.client.ScreenShare.supported() ? "aerion.share.ok" : "aerion.share.unsupported"));
				if (panels.stream().anyMatch(p -> p.shared)) whoWatches(player.getName().getString());
			}
		}
		beginCard(Lang.tr("aerion.sec.settings"));
		for (Option o : OPTIONS.get("mirrors")) option(f, o, "mirrors");
		endCard();
		beginCard(Lang.tr("aerion.nav.keys"));
		keyRow(Lang.tr("key.aerion.mirrors"), Features.key("mirrors"));
		keyRow(Lang.tr("key.aerion.mirrorGrab"), Features.key("mirrorGrab"));
		keyRow(Lang.tr("key.aerion.mirrorType"), Features.key("mirrorType"));
		keyRow(Lang.tr("key.aerion.mirrorArrange"), Features.key("mirrorArrange"));
		keyRow(Lang.tr("key.aerion.mirrorHide"), Features.key("mirrorHide"));
		endCard();
		note(Lang.tr("aerion.mirrors.keys"));
	}

	/** Who may see the shared windows on this server: everyone, or the players ticked. */
	void whoWatches(String self) {
		var allow = pl.aerion.screens.client.Mirrors.allow();
		beginCard(Lang.tr("aerion.share.who"));
		choiceRow(Lang.tr("aerion.share.whoLabel"), new String[] {"all", "list"}, new String[] {Lang.tr("aerion.share.everyone"), Lang.tr("aerion.share.chosen")},
				allow.everyone() ? "all" : "list", v -> pl.aerion.screens.client.Mirrors.setAllow("all".equals(v), allow.names()));
		if (!allow.everyone()) {
			java.util.Set<String> names = new java.util.LinkedHashSet<>(allow.names());
			var conn = Minecraft.getInstance().getConnection();
			if (conn != null) {
				for (var info : conn.getOnlinePlayers()) {
					String n = info.getProfile().name();
					if (!n.equalsIgnoreCase(self) && names.size() < 40) names.add(n);
				}
			}
			if (names.isEmpty()) note(Lang.tr("aerion.share.nobody"));
			for (String n : names) {
				boolean on = allow.names().stream().anyMatch(a -> a.equalsIgnoreCase(n));
				beginRow("allow:" + n);
				Txt.draw(g, ellipsize(n, colW - 140), x, y + ROW / 2f, TEXT, text);
				String label = Lang.tr(on ? "aerion.share.may" : "aerion.share.mayNot");
				int w = Math.round(Txt.width(label, SMALL)) + 14;
				smallButton(x + colW - w, y + 2, w, ROW - 4, label, on, () -> {
					List<String> next = new ArrayList<>(allow.names());
					if (on) next.removeIf(a -> a.equalsIgnoreCase(n));
					else next.add(n);
					pl.aerion.screens.client.Mirrors.setAllow(false, next);
				});
				y += ROW;
				endRow();
			}
			// Anyone by name, also players not here now.
			textRow("allowAdd", Lang.tr("aerion.share.add"), "", Lang.tr("aerion.share.addHint"), typed -> {
				String n = typed.trim();
				if (n.matches("[A-Za-z0-9_]{1,16}") && allow.names().stream().noneMatch(a -> a.equalsIgnoreCase(n))) {
					List<String> next = new ArrayList<>(allow.names());
					next.add(n);
					pl.aerion.screens.client.Mirrors.setAllow(false, next);
				}
			});
			// The server checks names only: on servers without account checks a name proves nothing.
			note(Lang.tr("aerion.share.offline"));
		}
		endCard();
	}

	void mirrorRow(pl.aerion.screens.client.Mirrors.Panel p) {
		beginRow("mirror" + System.identityHashCode(p));
		String remove = Lang.tr("aerion.mirrors.remove"), shape = Lang.tr(p.curved ? "aerion.choice.curve" : "aerion.choice.straight");
		String pin = Lang.tr("aerion.mirrors.pin");
		int rw = Math.round(Txt.width(remove, SMALL)) + 12, sw = Math.round(Txt.width(shape, SMALL)) + 12, pw = Math.round(Txt.width(pin, SMALL)) + 12;
		int bx = x + colW - rw;
		smallButton(bx, y + 2, rw, ROW - 4, remove, false, () -> pl.aerion.screens.client.Mirrors.remove(p));
		bx -= sw + 3;
		smallButton(bx, y + 2, sw, ROW - 4, shape, false, () -> {
			p.curved = !p.curved;
			pl.aerion.screens.client.Mirrors.save();
		});
		bx -= pw + 3;
		smallButton(bx, y + 2, pw, ROW - 4, pin, p.pinned, () -> pl.aerion.screens.client.Mirrors.togglePin(p));
		// Shared with the players nearby (on a server with the Aerion Screens mod).
		String share = Lang.tr(p.shared ? "aerion.share.on" : "aerion.share.off");
		int shw = Math.round(Txt.width(share, SMALL)) + 12;
		bx -= shw + 3;
		smallButton(bx, y + 2, shw, ROW - 4, share, p.shared, () -> pl.aerion.screens.client.Mirrors.toggleShare(p));
		bx -= 19;
		smallButton(bx, y + 2, 16, ROW - 4, "+", false, () -> pl.aerion.screens.client.Mirrors.resize(p, 1.15f));
		bx -= 19;
		smallButton(bx, y + 2, 16, ROW - 4, "-", false, () -> pl.aerion.screens.client.Mirrors.resize(p, 1 / 1.15f));
		Txt.draw(g, ellipsize(p.title, bx - x - 8), x, y + ROW / 2f, TEXT, text);
		y += ROW;
		endRow();
	}

	void waypointsPage() {
		HudConfig cfg = AerionClient.hud();
		JsonObject f = cfg.feature("waypoints");
		beginCard(null);
		toggle(Lang.tr("aerion.waypoint.show"), HudConfig.bool(f, "enabled", false), v -> f.addProperty("enabled", v));
		if (HudConfig.bool(f, "enabled", false) && MixinGate.skipped().contains("waypoints")) restartHint(true);
		for (Option o : List.of(Option.select("labels", "aim", "aim", "always"), Option.toggle("beam", true), Option.toggle("distance", true), Option.toggle("minimap", true), Option.toggle("death", true), Option.toggle("nether", true), Option.number("scale", 100, 40, 300))) {
			option(f, o, "waypoints");
		}
		endCard();
		var player = Minecraft.getInstance().player;
		if (player == null) return;
		String add = Lang.tr("aerion.waypoint.add"), open = Lang.tr("aerion.map.open");
		int addW = Math.round(Txt.width(add, TEXT)) + 20;
		button(x, y, addW, 15, add, true, () -> {
			f.addProperty("enabled", true);
			touch();
			naming = Waypoints.addHere(Lang.tr("aerion.waypoint.default"));
			namingFresh = true;
		});
		button(x + addW + 6, y, Math.round(Txt.width(open, TEXT)) + 20, 15, open, false, () -> Page.go(new MapPage()));
		y += 19;
		List<Waypoints.Point> points = Waypoints.all();
		if (points.isEmpty()) {
			note(Lang.tr("aerion.waypoint.empty"));
			return;
		}
		// Nearest first; points in other dimensions after them.
		String here = Waypoints.dimension(player);
		List<Waypoints.Point> sorted = new ArrayList<>(points);
		sorted.sort(java.util.Comparator.comparingDouble(w -> {
			double[] at = Waypoints.position(w, here);
			return at == null ? Double.MAX_VALUE : player.distanceToSqr(at[0] + 0.5, at[1], at[2] + 0.5);
		}));
		beginCard(null);
		for (Waypoints.Point w : sorted) waypointRow(w, player);
		endCard();
	}

	void waypointRow(Waypoints.Point w, net.minecraft.client.player.LocalPlayer player) {
		String id = "wp" + System.identityHashCode(w);
		beginRow(id);
		int rowY = y, right = x + colW;
		Draw.control(g, x, rowY + 3, 10, 10, 2, line, Waypoints.color(w));
		hit(x, rowY + 2, 10, 12, f -> expanded = id.equals(expanded) ? null : id, false);
		boolean editing = naming == w;
		String shown = editing ? w.name + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : w.name;
		Txt.draw(g, ellipsize(shown, colW - 156), x + 15, rowY + ROW / 2f, TEXT, w.enabled ? text : muted);
		hit(x + 15, rowY, colW - 156, ROW, f -> naming = w, false);
		double[] at = Waypoints.position(w, Waypoints.dimension(player));
		String where = at != null
				? Math.round(Math.sqrt(player.distanceToSqr(at[0] + 0.5, at[1], at[2] + 0.5))) + " m"
				: Lang.tr("aerion.waypoint.otherDim");
		Txt.draw(g, where, right - 52 - Txt.width(where, SMALL), rowY + ROW / 2f, SMALL, muted);
		iconButton(right - 47, rowY + 1, 14, "settings", () -> expanded = id.equals(expanded) ? null : id);
		iconButton(right - 31, rowY + 1, 14, w.enabled ? "freelook" : "hide", () -> {
			w.enabled = !w.enabled;
			Waypoints.save();
		});
		iconButton(right - 15, rowY + 1, 14, "close", () -> Waypoints.remove(w));
		y += ROW;
		endRow();
		if (!id.equals(expanded)) return;
		color(id, Lang.tr("aerion.waypoint.color"), new String[] {}, new String[] {}, w.color, v -> w.color = v);
		textRow(id + "x", "X", String.valueOf(w.x), "0", v -> setCoord(w, 0, v));
		textRow(id + "y", "Y", String.valueOf(w.y), "64", v -> setCoord(w, 1, v));
		textRow(id + "z", "Z", String.valueOf(w.z), "0", v -> setCoord(w, 2, v));
		String share = Lang.tr("aerion.waypoint.share"), map = Lang.tr("aerion.waypoint.onMap"), here = Lang.tr("aerion.waypoint.moveHere");
		int bx = x;
		for (String[] b : new String[][] {{"share", share}, {"map", map}, {"here", here}}) {
			int bw = Math.round(Txt.width(b[1], SMALL)) + 14;
			smallButton(bx, y, bw, 13, b[1], false, () -> {
				switch (b[0]) {
					case "share" -> Waypoints.share(w);
					case "map" -> Page.go(new MapPage(w.x, w.z));
					default -> {
						w.x = player.getBlockX();
						w.y = player.getBlockY();
						w.z = player.getBlockZ();
						w.dimension = Waypoints.dimension(player);
						Waypoints.save();
					}
				}
			});
			bx += bw + 4;
		}
		y += 19;
	}

	// --- keys --------------------------------------------------------------------------------

	void keyTab() {
		KeyMapping k = Features.key(detail);
		if (k == null) {
			note(Lang.tr("aerion.key.none.feature"));
			return;
		}
		String label = switch (detail) {
			case "zoom", "freelook", "perspective", "fovKey" -> Lang.tr("aerion.key.hold");
			case "toggleSprint" -> Lang.tr("aerion.key.sprint");
			case "toggleSneak" -> Lang.tr("aerion.key.sneak");
			default -> Lang.tr("aerion.key.toggle");
		};
		beginCard(null);
		// The stopwatch's start key first: it is the one used while playing.
		if (detail.equals("stopwatch")) {
			keyRow(Lang.tr("key.aerion.stopwatch"), Features.key("stopwatchStart"));
			keyRow(Lang.tr("key.aerion.stopwatchMode"), Features.key("stopwatchMode"));
		}
		keyRow(label, k);
		if (detail.equals("fullbright")) {
			keyRow(Lang.tr("aerion.key.brighter"), Features.key("fullbrightUp"));
			keyRow(Lang.tr("aerion.key.darker"), Features.key("fullbrightDown"));
		}
		endCard();
		note(Lang.tr("aerion.hint.keys"));
	}

	void keysPage() {
		keyboard();
		if (pickedKey != null) {
			List<KeyMapping> on = KeyBoard.byKey().getOrDefault(pickedKey, List.of());
			beginCard(Lang.tr("aerion.key.onKey").replace("{}", keyName(pickedKey)));
			if (on.isEmpty()) note(Lang.tr("aerion.key.free"));
			for (KeyMapping k : on) keyRow(Component.translatable(k.getName()).getString(), k);
			endCard();
			return;
		}
		beginCard(null);
		keyRow(Lang.tr("aerion.key.menu"), Features.key("menu"));
		keyRow(Lang.tr("key.aerion.quickSearch"), Features.key("quickSearch"));
		endCard();
		beginCard(Lang.tr("aerion.key.features"));
		keyRow(Lang.tr("aerion.feature.zoom"), Features.key("zoom"));
		keyRow(Lang.tr("aerion.feature.freelook"), Features.key("freelook"));
		keyRow(Lang.tr("aerion.feature.fullbright"), Features.key("fullbright"));
		keyRow(Lang.tr("aerion.feature.fullbright") + ": " + Lang.tr("aerion.key.brighter"), Features.key("fullbrightUp"));
		keyRow(Lang.tr("aerion.feature.fullbright") + ": " + Lang.tr("aerion.key.darker"), Features.key("fullbrightDown"));
		keyRow(Lang.tr("aerion.feature.fovLock"), Features.key("fovLock"));
		keyRow(Lang.tr("aerion.feature.hitboxes"), Features.key("hitboxes"));
		keyRow(Lang.tr("aerion.feature.overlays"), Features.key("overlays"));
		keyRow(Lang.tr("aerion.nav.sounds"), Features.key("sounds"));
		keyRow(Lang.tr("aerion.feature.crosshair"), Features.key("crosshair"));
		keyRow(Lang.tr("aerion.feature.hurtCam"), Features.key("hurtCam"));
		keyRow(Lang.tr("aerion.feature.lightLevels"), Features.key("lightLevels"));
		keyRow(Lang.tr("aerion.feature.blockOutline"), Features.key("blockOutline"));
		keyRow(Lang.tr("aerion.feature.chat"), Features.key("chat"));
		keyRow(Lang.tr("aerion.feature.perspective"), Features.key("perspective"));
		keyRow(Lang.tr("aerion.feature.fovKey"), Features.key("fovKey"));
		keyRow(Lang.tr("aerion.feature.worldLook"), Features.key("worldLook"));
		keyRow(Lang.tr("aerion.feature.hitColor"), Features.key("hitColor"));
		keyRow(Lang.tr("aerion.feature.screens"), Features.key("screens"));
		keyRow(Lang.tr("aerion.feature.packSets"), Features.key("packSets"));
		keyRow(Lang.tr("aerion.feature.chunkBorders"), Features.key("chunkBorders"));
		keyRow(Lang.tr("aerion.feature.ownName"), Features.key("ownName"));
		keyRow(Lang.tr("aerion.feature.tntTimer"), Features.key("tntTimer"));
		keyRow(Lang.tr("aerion.feature.streamer"), Features.key("streamer"));
		keyRow(Lang.tr("aerion.feature.wheel"), Features.key("wheel"));
		keyRow(Lang.tr("aerion.feature.shulkerPreview"), Features.key("shulkerPreview"));
		keyRow(Lang.tr("key.aerion.stopwatch"), Features.key("stopwatchStart"));
		keyRow(Lang.tr("key.aerion.mirrors"), Features.key("mirrors"));
		keyRow(Lang.tr("key.aerion.mirrorGrab"), Features.key("mirrorGrab"));
		keyRow(Lang.tr("key.aerion.mirrorType"), Features.key("mirrorType"));
		keyRow(Lang.tr("aerion.waypoint.add"), Features.key("waypointAdd"));
		keyRow(Lang.tr("aerion.map.title"), Features.key("map"));
		keyRow(Lang.tr("key.aerion.profile"), Features.key("profile"));
		keyRow(Lang.tr("aerion.key.sprint"), Features.key("toggleSprint"));
		keyRow(Lang.tr("aerion.key.sneak"), Features.key("toggleSneak"));
		endCard();
		beginCard(Lang.tr("aerion.key.modules"));
		for (String id : Features.MODULE_IDS) keyRow(Lang.tr("aerion.module." + id), Features.key(id));
		endCard();
	}

	/** Hotkeys: each a key, a command or message, sent at once or put into the chat, and remove. */
	void hotkeysBody() {
		beginCard(null);
		List<pl.aerion.mod.features.CommandKeys.Bind> list = pl.aerion.mod.features.CommandKeys.binds();
		for (int i = 0; i < list.size(); i++) {
			pl.aerion.mod.features.CommandKeys.Bind b = list.get(i);
			String field = "cmd:" + i;
			beginRow(field);
			int keyW = Math.min(86, colW / 4), bh = ROW - 3;
			boolean listening = capturingCmd == b;
			String keyLabel = listening ? Lang.tr("aerion.key.press") : b.key.isEmpty() ? Lang.tr("aerion.cmd.setKey") : keyName(b.key);
			button(x, y + 1, keyW, bh, ellipsize(keyLabel, keyW - 6, SMALL), listening, () -> {
				commitField();
				capturing = null;
				capturingCmd = b;
			});
			String mode = Lang.tr(b.send ? "aerion.cmd.send" : "aerion.cmd.toChat");
			int modeW = Math.round(Math.max(Txt.width(Lang.tr("aerion.cmd.send"), SMALL), Txt.width(Lang.tr("aerion.cmd.toChat"), SMALL))) + 12;
			int right = x + colW, closeX = right - bh, modeX = closeX - 3 - modeW;
			int fx = x + keyW + 4, fw = modeX - 4 - fx;
			boolean typing = field.equals(fieldKey), over = inside(fx, y + 1, fw, bh);
			Draw.control(g, fx, y + 1, fw, bh, 3, typing ? accent : over ? track : line, typing ? tile : control);
			String shown = typing ? fieldText + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : b.text;
			boolean empty = !typing && b.text.isEmpty();
			Txt.draw(g, ellipsize(empty ? "/spawn" : shown, fw - 10), fx + 5, y + 1 + bh / 2f, SMALL, empty ? muted : text);
			hit(fx, y + 1, fw, bh, f -> {
				capturingCmd = null;
				fieldKey = field;
				fieldText = b.text;
				fieldDone = v -> {
					b.text = pl.aerion.mod.features.CommandKeys.clean(v);
					pl.aerion.mod.features.CommandKeys.save();
				};
			}, false);
			smallButton(modeX, y + 2, modeW, bh - 2, mode, b.send, () -> {
				b.send = !b.send;
				pl.aerion.mod.features.CommandKeys.save();
			});
			iconButton(closeX, y + 1, bh, "close", () -> {
				if (field.equals(fieldKey)) fieldKey = null;
				if (capturingCmd == b) capturingCmd = null;
				pl.aerion.mod.features.CommandKeys.remove(b);
			});
			y += ROW;
			// Where it works: everywhere, or only on one server (switched with the server joined now).
			String here = Profiles.server();
			boolean limited = b.server != null && !b.server.isEmpty();
			String where = limited ? Lang.tr("aerion.cmd.onlyOn").replace("{}", b.server) : Lang.tr("aerion.cmd.everywhere");
			int ww = Math.round(Txt.width(ellipsize(where, colW - keyW - 10, SMALL), SMALL)) + 12;
			boolean canChange = limited || here != null;
			smallButton(x + keyW + 4, y, ww, 11, ellipsize(where, colW - keyW - 10, SMALL), limited, () -> {
				if (b.server != null && !b.server.isEmpty()) b.server = "";
				else if (here != null) b.server = here;
				pl.aerion.mod.features.CommandKeys.save();
			});
			if (!canChange) Txt.draw(g, Lang.tr("aerion.cmd.joinToLimit"), x + keyW + 10 + ww, y + 6, SMALL, muted);
			y += 14;
			// The key's other actions run too.
			if (!b.key.isEmpty()) {
				for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
					// F3 combinations and spectator keys don't fire on their own: no clash.
					if (!other.isUnbound() && other.saveString().equals(b.key) && KeyBoard.context(other).equals("game")) {
						Txt.draw(g, Lang.tr("aerion.key.taken").replace("{}", Component.translatable(other.getName()).getString()), x + keyW + 4, y + 3, SMALL, 0xFFFFAA33);
						y += 9;
						break;
					}
				}
			}
			endRow();
		}
		if (list.size() < pl.aerion.mod.features.CommandKeys.MAX) {
			String add = "+ " + Lang.tr("aerion.cmd.add");
			button(x, y, Math.round(Txt.width(add, TEXT)) + 20, 15, add, false, () -> {
				commitField();
				capturingCmd = pl.aerion.mod.features.CommandKeys.add();
			});
			y += 21;
		}
		if (capturingCmd != null) {
			Txt.draw(g, Lang.tr("aerion.cmd.pressKey"), x + 2, y + 2, SMALL, accent);
			y += 11;
		}
		note(Lang.tr("aerion.cmd.hint"));
		endCard();
	}

	/** Saved sets of resource packs: the packs in use now, then each set with Use, Save here, Delete. */
	void packSetsBody() {
		beginCard(null);
		List<String> now = new ArrayList<>();
		for (String id : pl.aerion.mod.features.PackSets.current()) {
			if (!pl.aerion.mod.features.PackSets.builtIn(id)) now.add(pl.aerion.mod.features.PackSets.title(id));
		}
		java.util.Collections.reverse(now);
		String nowText = now.isEmpty() ? Lang.tr("aerion.packSets.onlyGame") : String.join(", ", now);
		Txt.draw(g, ellipsize(Lang.tr("aerion.packSets.now").replace("{}", nowText), colW - 4, SMALL), x + 2, y + 6, SMALL, muted);
		y += 16;
		List<pl.aerion.mod.features.PackSets.Set> list = pl.aerion.mod.features.PackSets.sets();
		for (int i = 0; i < list.size(); i++) {
			pl.aerion.mod.features.PackSets.Set set = list.get(i);
			String field = "packSet:" + i;
			beginRow(field);
			int bh = ROW - 3, right = x + colW, closeX = right - bh, saveX = closeX - 2 - bh;
			boolean active = pl.aerion.mod.features.PackSets.isCurrent(set);
			String use = Lang.tr(active ? "aerion.packSets.active" : "aerion.packSets.apply");
			int useW = Math.round(Math.max(Txt.width(Lang.tr("aerion.packSets.apply"), SMALL), Txt.width(Lang.tr("aerion.packSets.active"), SMALL))) + 14;
			int useX = saveX - 4 - useW, fw = useX - 4 - x;
			boolean typing = field.equals(fieldKey), over = inside(x, y + 1, fw, bh);
			Draw.control(g, x, y + 1, fw, bh, 3, typing ? accent : over ? track : line, typing ? tile : control);
			String shown = typing ? fieldText + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : set.name;
			Txt.draw(g, ellipsize(shown, fw - 10), x + 5, y + 1 + bh / 2f, SMALL, text);
			hit(x, y + 1, fw, bh, f -> {
				fieldKey = field;
				fieldText = set.name;
				fieldDone = v -> {
					String name = v.strip();
					if (!name.isEmpty()) set.name = name.length() > 32 ? name.substring(0, 32) : name;
					pl.aerion.mod.features.PackSets.save();
				};
			}, false);
			button(useX, y + 1, useW, bh, use, active, () -> {
				commitField();
				if (!pl.aerion.mod.features.PackSets.isCurrent(set)) pl.aerion.mod.features.PackSets.apply(set);
			});
			iconButton(saveX, y + 1, bh, "check", () -> {
				commitField();
				pl.aerion.mod.features.PackSets.update(set);
			});
			iconButton(closeX, y + 1, bh, "close", () -> {
				if (field.equals(fieldKey)) fieldKey = null;
				pl.aerion.mod.features.PackSets.remove(set);
			});
			y += ROW;
			// Which packs the set holds, newest on top as in the game's list.
			List<String> names = new ArrayList<>();
			for (String id : set.packs) if (!pl.aerion.mod.features.PackSets.builtIn(id)) names.add(pl.aerion.mod.features.PackSets.title(id));
			java.util.Collections.reverse(names);
			int missing = pl.aerion.mod.features.PackSets.missing(set);
			String holds = (names.isEmpty() ? Lang.tr("aerion.packSets.onlyGame") : String.join(", ", names))
					+ (missing > 0 ? "  \u00b7  " + Lang.tr("aerion.packSets.missing").replace("{}", String.valueOf(missing)) : "");
			Txt.draw(g, ellipsize(holds, colW - 8, SMALL), x + 4, y + 3, SMALL, missing > 0 ? 0xFFFFAA33 : muted);
			y += 12;
			endRow();
		}
		if (list.isEmpty()) {
			note(Lang.tr("aerion.packSets.empty"));
		}
		if (list.size() < pl.aerion.mod.features.PackSets.MAX) {
			String add = "+ " + Lang.tr("aerion.packSets.save");
			button(x, y, Math.round(Txt.width(add, TEXT)) + 20, 15, add, false, () -> {
				commitField();
				pl.aerion.mod.features.PackSets.saveCurrent();
			});
			y += 21;
		}
		String packsButton = Lang.tr("aerion.packSets.open");
		button(x, y, Math.round(Txt.width(packsButton, TEXT)) + 20, 15, packsButton, false, () -> {
			commitField();
			Minecraft mc = Minecraft.getInstance();
			// The game's own packs screen; closing it comes back here.
			pl.aerion.mod.platform.Game.setScreen(new net.minecraft.client.gui.screens.packs.PackSelectionScreen(mc.getResourcePackRepository(), repo -> {
				mc.options.updateResourcePacks(repo);
				pl.aerion.mod.platform.Game.setScreen(new pl.aerion.mod.platform.EditorScreen((Page) this, null));
			}, mc.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
		});
		y += 21;
		keyRow(Lang.tr("aerion.packSets.key"), Features.key("packSets"));
		note(Lang.tr("aerion.packSets.hint"));
		endCard();
	}

	/**
	 * The keyboard and mouse as in the launcher: bound keys in the accent, keys whose actions clash
	 * in red. Clicking a key lists its actions; while a binding waits, clicking a key binds it.
	 */
	void keyboard() {
		Map<String, List<KeyMapping>> byKey = KeyBoard.byKey();
		int u = Math.max(10, (int) ((colW - 2) / KeyBoard.WIDTH));
		int top = y + 2, left = x + Math.max(0, (colW - Math.round(u * KeyBoard.WIDTH)) / 2);
		int conflicts = 0;
		for (List<KeyMapping> l : byKey.values()) if (KeyBoard.clashes(l)) conflicts++;
		keyBlock(KeyBoard.MAIN, left, top, u, byKey);
		keyBlock(KeyBoard.NAV, left + Math.round(15.5f * u), top, u, byKey);
		y = top + 6 * u + u / 4 + 4;
		String mouse = Lang.tr("aerion.key.mouse");
		Txt.draw(g, mouse, left, y + u / 2f, SMALL, muted);
		float mx = left + Txt.width(mouse, SMALL) + 6;
		for (KeyBoard.Cap c : KeyBoard.MOUSE) {
			keyCap(c, Math.round(mx), y, Math.round(c.w() * u) - 1, u - 1, byKey);
			mx += c.w() * u;
		}
		String status = conflicts > 0 ? Lang.tr("aerion.key.conflicts").replace("{}", String.valueOf(conflicts)) : Lang.tr("aerion.key.noConflicts");
		Txt.draw(g, status, mx + 8, y + u / 2f, SMALL, conflicts > 0 ? 0xFFFF6B6B : muted);
		if (pickedKey != null) {
			String all = Lang.tr("aerion.key.showAll");
			int w = Math.round(Txt.width(all, SMALL)) + 12;
			smallButton(x + colW - w, y, w, u - 1, all, false, () -> pickedKey = null);
		}
		y += u + 6;
		if (capturing != null) {
			Txt.draw(g, Lang.tr("aerion.key.pressFor").replace("{}", Component.translatable(capturing.getName()).getString()), x + 2, y + 4, SMALL, accent);
			y += 11;
		}
	}

	void keyBlock(List<List<KeyBoard.Cap>> rows, int left, int top, int u, Map<String, List<KeyMapping>> byKey) {
		for (int r = 0; r < rows.size(); r++) {
			float cx = left;
			int cy = top + r * u + (r > 0 ? u / 4 : 0);
			for (KeyBoard.Cap c : rows.get(r)) {
				if (c.name() != null) keyCap(c, Math.round(cx), cy, Math.round(c.w() * u) - 1, u - 1, byKey);
				cx += c.w() * u;
			}
		}
	}

	void keyCap(KeyBoard.Cap c, int cx, int cy, int w, int h, Map<String, List<KeyMapping>> byKey) {
		List<KeyMapping> on = byKey.get(c.name());
		boolean clash = KeyBoard.clashes(on), bound = on != null && !on.isEmpty(), over = inside(cx, cy, w, h);
		int red = 0xFFE5484D;
		int fill = clash ? Colors.mix(control, red, 0.45f) : bound ? Colors.mix(control, accent, 0.45f) : over ? track : control;
		int edge = clash ? red : bound || over ? accent : line;
		Draw.control(g, cx, cy, w, h, 2, edge, fill);
		if (c.name().equals(pickedKey)) Draw.outline(g, cx - 1, cy - 1, w + 2, h + 2, text);
		float size = Math.min(SMALL, h * 0.42f);
		String label = c.label();
		if (Txt.width(label, size) > w - 2) label = label.substring(0, Math.min(2, label.length()));
		Txt.center(g, label, cx + w / 2f, cy + h / 2f, size, bound || clash ? text : muted);
		if (clash && on != null) Txt.draw(g, String.valueOf(on.size()), cx + w - 5, cy + 3, 5f, text);
		hit(cx, cy, w, h, f -> {
			if (capturingCmd != null) {
				bindCommand(InputConstants.getKey(c.name()));
				capturingCmd = null;
			} else if (capturing != null) {
				bind(InputConstants.getKey(c.name()));
				capturing = null;
			} else {
				pickedKey = c.name().equals(pickedKey) ? null : c.name();
				scroll = 0;
			}
		}, false);
	}

	void keyRow(String label, KeyMapping k) {
		if (k == null) return;
		beginRow("key:" + label);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		int bx = controlX(), w = x + colW - bx - 15;
		boolean listening = capturing == k;
		if (k.isUnbound() && !listening) {
			// An empty slot stays quiet, so the bound keys stand out in the list.
			boolean over = inside(bx, y + 1, w, ROW - 3);
			Draw.control(g, bx, y + 1, w, ROW - 3, 3, over ? track : control, over ? control : tile);
			Txt.center(g, Lang.tr("aerion.key.none"), bx + w / 2f, y + 1 + (ROW - 3) / 2f, SMALL, muted);
			hit(bx, y + 1, w, ROW - 3, f -> capturing = k, false);
		} else {
			String shown = listening ? Lang.tr("aerion.key.press") : k.getTranslatedKeyMessage().getString();
			button(bx, y + 1, w, ROW - 3, shown, listening, () -> capturing = k);
			iconButton(bx + w + 2, y + 1, ROW - 3, "close", () -> {
				capturing = k;
				bind(InputConstants.UNKNOWN);
				capturing = null;
			});
		}
		y += ROW;
		if (!k.isUnbound()) {
			for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
				if (other != k && other.same(k) && KeyBoard.context(other).equals(KeyBoard.context(k))) {
					String who = Component.translatable(other.getName()).getString();
					Txt.draw(g, ellipsize(Lang.tr("aerion.key.taken").replace("{}", who), x + colW - bx, SMALL), bx, y + 3, SMALL, 0xFFFFAA33);
					y += 9;
					break;
				}
			}
		}
		endRow();
	}

	// --- schematics --------------------------------------------------------------------------

	/** What the schematics page last said (added, deleted, Litematica didn't open) and when. */
	String schematicsSay;
	long schematicsSayAt;

	void schematicsSay(String s) {
		schematicsSay = s;
		schematicsSayAt = System.currentTimeMillis();
	}

	void schematicsPage() {
		List<pl.aerion.mod.features.Schematics.Item> all = pl.aerion.mod.features.Schematics.list();
		beginCard(null);
		if (pl.aerion.mod.features.Schematics.litematica()) {
			description(Lang.tr("aerion.schematics.howTo"));
			String load = Lang.tr("aerion.schematics.load");
			button(x, y, Math.round(Txt.width(load, TEXT)) + 20, 15, load, true, () -> {
				if (!pl.aerion.mod.features.Schematics.openLitematica()) schematicsSay(Lang.tr("aerion.schematics.loadFailed"));
			});
			y += 19;
		} else {
			description(Lang.tr("aerion.schematics.needMod"));
			if (pl.aerion.mod.features.GameMods.available()) {
				String find = Lang.tr("aerion.schematics.findMod");
				button(x, y, Math.round(Txt.width(find, TEXT)) + 20, 15, find, true, () -> {
					boolean panel = liveSection != null;
					go(Section.ADD, null);
					if (panel) liveSection = Section.ADD;
					pl.aerion.mod.features.GameMods.kind = pl.aerion.mod.features.GameMods.MOD;
					addInstalled = false;
					query = "Litematica";
				});
				y += 19;
			}
		}
		endCard();
		String open = Lang.tr("aerion.schematics.openFolder");
		int openW = Math.round(Txt.width(open, SMALL)) + 12;
		smallButton(x, y, openW, 13, open, false, () -> pl.aerion.mod.features.Schematics.open(null));
		Txt.draw(g, ellipsize(Lang.tr("aerion.schematics.drop"), colW - openW - 8, SMALL), x + openW + 6, y + 6.5f, SMALL, muted);
		y += 17;
		if (schematicsSay != null && System.currentTimeMillis() - schematicsSayAt < 5000) note(schematicsSay);
		if (all.isEmpty()) {
			note(Lang.tr("aerion.schematics.empty"));
			return;
		}
		// Typing goes straight into the search box.
		boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
		Draw.control(g, x, y, colW, 13, 2, line, tile);
		Icons.draw(g, "search", x + 3, y + 2.5f, 8, muted);
		String count = Lang.tr("aerion.schematics.count").replace("{}", String.valueOf(all.size()));
		if (query.isEmpty()) Txt.draw(g, Lang.tr("aerion.schematics.search"), x + 14, y + 6.5f, SMALL, muted);
		else Txt.draw(g, query + (blink ? "|" : ""), x + 14, y + 6.5f, SMALL, text);
		Txt.draw(g, count, x + colW - 4 - Txt.width(count, SMALL), y + 6.5f, SMALL, muted);
		y += 17;
		String q = query.trim().toLowerCase(Locale.ROOT);
		List<pl.aerion.mod.features.Schematics.Item> shown = new ArrayList<>();
		for (var i : all) if (q.isEmpty() || i.path.toLowerCase(Locale.ROOT).contains(q)) shown.add(i);
		if (shown.isEmpty()) {
			note(Lang.tr("aerion.schematics.noMatch"));
			return;
		}
		beginCard(null);
		for (var i : shown) schematicRow(i);
		endCard();
	}

	void schematicRow(pl.aerion.mod.features.Schematics.Item i) {
		String key = "schem:" + i.path;
		beginRow(key);
		int rowY = y, right = x + colW, rh = ROW + 8;
		Icons.draw(g, "schematics", x, rowY + 7, 10, muted);
		String meta = (i.folder().isEmpty() ? "" : i.folder() + "  \u00b7  ") + size(i.size) + "  \u00b7  " + ago(i.modified);
		if (key.equals(removing)) {
			String sure = Lang.tr("aerion.add.sure");
			int w = Math.round(Txt.width(sure, SMALL)) + 14, bx = right - w;
			Txt.draw(g, ellipsize(i.name(), bx - x - 20, TEXT), x + 15, rowY + 7, TEXT, text);
			boolean over = inside(bx, rowY + 5, w, 14);
			Draw.rounded(g, bx, rowY + 5, w, 14, 3, over ? 0xFFE5484D : Colors.mix(control, 0xFFE5484D, 0.6f));
			Txt.center(g, sure, bx + w / 2f, rowY + 12, SMALL, 0xFFFFFFFF);
			hit(bx, rowY + 5, w, 14, f -> {
				removing = null;
				if (pl.aerion.mod.features.Schematics.delete(i)) schematicsSay(Lang.tr("aerion.schematics.deleted").replace("{}", i.name()));
			}, false);
			// A click anywhere else on the row keeps it.
			hit(x, rowY, colW, rh, f -> removing = null, false);
		} else {
			String ext = "." + i.extension();
			float extW = Txt.width(ext, SMALL);
			int textW = Math.round(colW - 56 - extW);
			Txt.draw(g, ellipsize(i.name(), textW, TEXT), x + 15, rowY + 7, TEXT, text);
			Txt.draw(g, ellipsize(meta, textW, SMALL), x + 15, rowY + 17, SMALL, muted);
			Txt.draw(g, ext, right - 38 - extW, rowY + rh / 2f, SMALL, muted);
			iconButton(right - 33, rowY + 5, 14, "folder", () -> pl.aerion.mod.features.Schematics.open(i));
			iconButton(right - 15, rowY + 5, 14, "trash", () -> removing = key);
		}
		y += rh;
		endRow();
	}

	static String size(long bytes) {
		if (bytes < 1024) return bytes + " B";
		if (bytes < 1024 * 1024) return Math.round(bytes / 1024.0) + " KB";
		return String.format(Locale.ROOT, "%.1f MB", bytes / 1048576.0);
	}
}
