package pl.aerion.mod.hud;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.MixinGate;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Crosshair;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.platform.Gfx;

/** Part of {@link AerionMenu}: One module's or feature's settings, the tile lists and the quick wheel's slots. */
abstract class MenuModulePages extends MenuControls {
	private static final net.minecraft.resources.Identifier CROSSHAIR = net.minecraft.resources.Identifier.withDefaultNamespace("hud/crosshair");
	private static final net.minecraft.resources.Identifier HOTBAR = net.minecraft.resources.Identifier.withDefaultNamespace("hud/hotbar");
	private static final net.minecraft.resources.Identifier HOTBAR_PICK = net.minecraft.resources.Identifier.withDefaultNamespace("hud/hotbar_selection");
	private static final net.minecraft.resources.Identifier HEART_BOX = net.minecraft.resources.Identifier.withDefaultNamespace("hud/heart/container");
	private static final net.minecraft.resources.Identifier FIRE = net.minecraft.resources.Identifier.withDefaultNamespace("textures/block/fire_1.png");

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

	/** What the last profile button did, shown under the buttons for a few seconds. */
	static String profileSay;
	static long profileSayAt;
	/** Which card said it: true under "A friend's profile", false under the share buttons. */
	static boolean profileSayFriend;

	static void profileSay(String s) {
		profileSay = s;
		profileSayAt = System.currentTimeMillis();
	}

	static void profileAction(HudConfig cfg, String name, String action) {
		profileSayFriend = false;
		switch (action) {
			case "copy" -> {
				Minecraft.getInstance().keyboardHandler.setClipboard(Profiles.code(cfg, name));
				profileSay(Lang.tr("aerion.profile.codeCopied"));
			}
			case "folder" -> {
				java.nio.file.Path f = Profiles.saveFile(cfg, name);
				profileSay(f == null ? Lang.tr("aerion.profile.fileFailed") : Lang.tr("aerion.profile.fileSaved").replace("{}", f.getFileName().toString()));
			}
			default -> profileSay(Lang.tr(Profiles.duplicate(cfg, name) ? "aerion.profile.cloned" : "aerion.profile.err.full"));
		}
	}

	/** Adds a friend's profile from a code or a file and says how it went. */
	static void profileAdd(HudConfig cfg, String code, java.nio.file.Path file) {
		profileSayFriend = true;
		try {
			String name = file != null ? Profiles.addFromFile(cfg, file) : Profiles.addFromCode(cfg, code);
			profileSay(Lang.tr("aerion.profile.added").replace("{}", name));
		} catch (IllegalArgumentException e) {
			profileSay(Lang.tr("aerion.profile.err." + e.getMessage()));
		}
	}

	/** HUD profiles: which one is in use, and the active one's name, servers and removal. */
	void profilesPage() {
		HudConfig cfg = AerionClient.hud();
		String active = Profiles.active(cfg);
		List<String> names = Profiles.names(cfg);
		beginCard(null);
		for (String name : names) {
			beginRow("profile:" + name);
			boolean on = name.equals(active);
			Icons.draw(g, "packs", x, y + 3, 10, on ? accent : muted);
			Txt.draw(g, ellipsize(name, colW - 90), x + 15, y + ROW / 2f, TEXT, text);
			String servers = Profiles.servers(cfg, name);
			int right = x + colW;
			if (on) {
				String inUse = Lang.tr("aerion.profile.inUse");
				Txt.draw(g, inUse, right - Txt.width(inUse, SMALL), y + ROW / 2f, SMALL, accent);
			} else {
				String use = Lang.tr("aerion.profile.use");
				int w = Math.round(Txt.width(use, SMALL)) + 14;
				smallButton(right - w, y + 2, w, ROW - 4, use, false, () -> {
					commitField();
					Profiles.switchTo(cfg, name);
				});
			}
			y += ROW;
			if (!servers.isEmpty()) {
				Txt.draw(g, ellipsize(servers, colW - 20), x + 15, y + 2, SMALL, muted);
				y += 8;
			}
			endRow();
		}
		String add = "+ " + Lang.tr("aerion.profile.addLong");
		button(x, y, Math.round(Txt.width(add, TEXT)) + 20, 15, add, false, () -> {
			commitField();
			Profiles.add(cfg);
		});
		y += 21;
		endCard();

		beginCard(Lang.tr("aerion.profile.settings").replace("{}", active));
		textRow("name", Lang.tr("aerion.profile.name"), active, "", v -> Profiles.rename(cfg, Profiles.active(cfg), v));
		// Its own key: pressed in game, this profile comes in.
		beginRow("profileKey");
		Txt.draw(g, Lang.tr("aerion.profile.key"), x, y + ROW / 2f, TEXT, text);
		boolean listening = active.equals(capturingProfile);
		String bound = Profiles.key(cfg, active);
		String keyLabel = listening ? Lang.tr("aerion.profile.keyPress") : bound.isEmpty() ? Lang.tr("aerion.profile.keyNone") : keyName(bound);
		int kw = Math.min(colW / 2, Math.round(Txt.width(keyLabel, SMALL)) + 16);
		button(x + colW - kw, y + 1, kw, ROW - 2, ellipsize(keyLabel, kw - 6, SMALL), listening, () -> capturingProfile = listening ? null : active);
		y += ROW;
		endRow();
		// Send it to a friend, keep it in a file, or start another from it.
		beginRow("profileShare");
		y += 2;
		int bx = x;
		String[][] acts = {{"copy", "aerion.profile.copyCode"}, {"folder", "aerion.profile.saveFile"}, {"packs", "aerion.profile.clone"}};
		for (String[] a : acts) {
			String label = Lang.tr(a[1]);
			int w = Math.round(Txt.width(label, SMALL)) + 16;
			smallButton(bx, y, w, 14, label, false, () -> profileAction(cfg, active, a[0]));
			bx += w + 4;
		}
		y += 18;
		endRow();
		if (!profileSayFriend && profileSay != null && System.currentTimeMillis() - profileSayAt < 6000) note(profileSay);
		endCard();
		// A friend's profile: a code from the clipboard, or a file put in the profiles folder.
		beginCard(Lang.tr("aerion.profile.fromFriend"));
		beginRow("profileFromFriend");
		y += 2;
		String paste = Lang.tr("aerion.profile.pasteCode"), open = Lang.tr("aerion.profile.openFolder");
		int pw = Math.round(Txt.width(paste, SMALL)) + 16;
		smallButton(x, y, pw, 14, paste, true, () -> {
			String clip;
			try {
				clip = Minecraft.getInstance().keyboardHandler.getClipboard();
			} catch (RuntimeException e) {
				clip = "";
			}
			profileAdd(cfg, clip, null);
		});
		smallButton(x + pw + 4, y, Math.round(Txt.width(open, SMALL)) + 16, 14, open, false, () -> {
			try {
				java.nio.file.Files.createDirectories(Profiles.folder());
			} catch (java.io.IOException ignored) {
				// Opening still shows where it would be.
			}
			pl.aerion.mod.platform.Game.openPath(Profiles.folder());
		});
		y += 18;
		endRow();
		for (java.nio.file.Path f : Profiles.files()) {
			String file = f.getFileName().toString();
			beginRow("profileFile:" + file);
			Icons.draw(g, "folder", x, y + 3, 10, muted);
			String load = Lang.tr("aerion.profile.load");
			int lw = Math.round(Txt.width(load, SMALL)) + 14;
			Txt.draw(g, ellipsize(file.substring(0, file.length() - ".aerionhud".length()), colW - lw - 22), x + 15, y + ROW / 2f, TEXT, text);
			smallButton(x + colW - lw, y + 2, lw, ROW - 4, load, false, () -> profileAdd(cfg, null, f));
			y += ROW;
			endRow();
		}
		if (profileSayFriend && profileSay != null && System.currentTimeMillis() - profileSayAt < 6000) note(profileSay);
		note(Lang.tr("aerion.profile.filesHint"));
		endCard();
		beginCard(Lang.tr("aerion.profile.serversLabel"));
		note(Lang.tr("aerion.profile.serversHint"));
		for (String srv : Profiles.serverList(cfg, active)) {
			beginRow("server:" + srv);
			Icons.draw(g, "play", x, y + 3, 10, muted);
			Txt.draw(g, ellipsize(srv, colW - 40), x + 15, y + ROW / 2f, TEXT, text);
			iconButton(x + colW - 15, y + 1, 14, "close", () -> Profiles.removeServer(cfg, active, srv));
			y += ROW;
			endRow();
		}
		textRow("addServer", "+ " + Lang.tr("aerion.profile.addServer"), "", "pvp.serwer.pl", v -> Profiles.addServers(cfg, Profiles.active(cfg), v));
		String server = Profiles.server();
		if (server != null) {
			toggle(Lang.tr("aerion.profile.thisServer").replace("{}", server), Profiles.onServer(cfg, active, server), v -> Profiles.toggleServer(cfg, active));
		}
		endCard();
		if (names.size() > 1) {
			String del = Lang.tr("aerion.profile.delete");
			int w = Math.round(Txt.width(del, SMALL)) + 16;
			boolean over = inside(x, y, w, 14);
			Draw.rounded(g, x, y, w, 14, 3, over ? 0xFFE5484D : Colors.mix(control, 0xFFE5484D, 0.35f));
			Txt.center(g, del, x + w / 2f, y + 7, SMALL, 0xFFFFFFFF);
			hit(x, y, w, 14, f -> {
				fieldKey = null;
				Profiles.delete(cfg, active);
			}, false);
			y += 20;
		}
		note(Lang.tr("aerion.profile.keyHint"));
	}

	// --- settings of one tile ----------------------------------------------------------------

	void detailBody() {
		HudConfig cfg = AerionClient.hud();
		// What the module or feature does, before its settings.
		String about = sub == Sub.GENERAL ? Lang.get("aerion.desc." + detail) : null;
		if (about != null) description(about);
		if (sub == Sub.GENERAL && isFeature(detail) && enabled(cfg, detail) && MixinGate.skipped().contains(detail)) restartHint(false);
		if (sub == Sub.KEY) {
			keysTab.keyTab();
		} else if (isFeature(detail)) {
			featureGeneral(cfg);
		} else if (sub == Sub.LOOK) {
			lookTab.moduleLook(cfg, cfg.module(detail));
		} else {
			moduleGeneral(cfg.module(detail));
		}
	}

	void moduleGeneral(JsonObject m) {
		moduleOptions(m);
		moduleBehavior(m);
		modulePlace(m);
	}

	/** The module's own options (none for some). */
	void moduleOptions(JsonObject m) {
		List<Option> options = OPTIONS.getOrDefault(detail, List.of());
		if (!options.isEmpty() || detail.equals("text")) {
			beginCard(Lang.tr("aerion.sec.options"));
			for (Option o : options) {
				// The countdown's time and bell only when it counts down.
				if (detail.equals("stopwatch") && !o.key.equals("mode") && !"down".equals(HudConfig.opt(m, "mode", "up"))) continue;
				option(m, o);
			}
			if (detail.equals("totemWarn")) {
				// Empty: the default text (shown greyed in the field).
				textRow("totemWarn.text", Lang.tr("aerion.opt.totemWarn.text"), HudConfig.opt(m, "text", ""), "! " + Lang.tr("aerion.hud.noTotem"), v -> setOption(m, "text", v.trim()));
				note(Lang.tr("aerion.hint.totemText"));
			}
			if (detail.equals("text")) {
				textRow("text.text", Lang.tr("aerion.opt.text.text"), HudConfig.opt(m, "text", Hud.DEFAULT_TEXT), Hud.DEFAULT_TEXT, v -> setOption(m, "text", v));
				note(Lang.tr("aerion.hint.text") + " " + Hud.PLACEHOLDERS);
			}
			if (List.of("bossbar", "scoreboard", "chatbox", "title", "actionbar").contains(detail)) note(Lang.tr("aerion.hint.element"));
			endCard();
		}
	}


	/** Shown only in some situations, and how it comes and goes. */
	void moduleBehavior(JsonObject m) {
		if (!gameElement(detail)) {
			beginCard(Lang.tr("aerion.sec.behavior"));
			String[] ids = Situations.IDS.toArray(new String[0]);
			// Several situations each: shown in any of them (or all at once), hidden in any.
			situations(Lang.tr("aerion.opt.showWhen"), "always", ids, HudConfig.opt(m, "showWhen", "always"), v -> setOption(m, "showWhen", v));
			if (Situations.picked(HudConfig.opt(m, "showWhen", "always")).size() > 1) {
				toggle(Lang.tr("aerion.opt.showAll"), "1".equals(HudConfig.opt(m, "showAll", "0")), v -> setOption(m, "showAll", v ? "1" : "0"));
			}
			situations(Lang.tr("aerion.opt.hideWhen"), "never", ids, HudConfig.opt(m, "hideWhen", "never"), v -> setOption(m, "hideWhen", v));
			slider(Lang.tr("aerion.opt.showFor"), HudConfig.num(optionsOf(m), "showFor", 0), 0, 0, 60, 1, " s", v -> setOption(m, "showFor", String.valueOf(v)));
			slider(Lang.tr("aerion.opt.delay"), HudConfig.num(optionsOf(m), "delay", 0), 0, 0, 10, 1, " s", v -> setOption(m, "delay", String.valueOf(v)));
			slider(Lang.tr("aerion.opt.linger"), HudConfig.num(optionsOf(m), "linger", 0), 0, 0, 30, 1, " s", v -> setOption(m, "linger", String.valueOf(v)));
			toggle(Lang.tr("aerion.opt.animate"), "1".equals(HudConfig.opt(m, "animate", "1")), v -> setOption(m, "animate", v ? "1" : "0"));
			slider(Lang.tr("aerion.opt.fade"), HudConfig.num(optionsOf(m), "fade", 170), 170, 50, 1500, 50, " ms", v -> setOption(m, "fade", String.valueOf(v)));
			// Only modules coloured green/yellow/red can turn worse.
			if (List.of("fps", "ping", "memory", "light", "armorWarn").contains(detail)) toggle(Lang.tr("aerion.opt.pulse"), "1".equals(HudConfig.opt(m, "pulse", "1")), v -> setOption(m, "pulse", v ? "1" : "0"));
			note(Lang.tr("aerion.hint.behavior"));
			endCard();
		}
	}

	/**
	 * What the module costs while playing: its time per frame over the last second, green when
	 * light, yellow from 0.1 ms, red from 0.5 ms.
	 */
	void costRow(String id) {
		beginRow("cost:" + id);
		Txt.draw(g, Lang.tr("aerion.place.cost"), x, y + ROW / 2f, TEXT, text);
		double ms = pl.aerion.mod.Cost.lastMs(id);
		String value = ms <= 0 ? Lang.tr("aerion.place.costIdle") : Lang.tr("aerion.place.costValue").replace("{ms}", String.format(java.util.Locale.ROOT, ms < 0.01 ? "%.3f" : "%.2f", ms));
		int color = ms <= 0 ? muted : ms < 0.1 ? 0xFF55DD77 : ms < 0.5 ? 0xFFFFE25A : 0xFFFF5555;
		Txt.draw(g, ellipsize(value, x + colW - controlX(), SMALL), controlX(), y + ROW / 2f, SMALL, color);
		y += ROW;
		endRow();
	}

	/** Size and where it sits on the screen. */
	void modulePlace(JsonObject m) {
		beginCard(Lang.tr("aerion.sec.place"));
		slider(Lang.tr("aerion.panel.scale"), HudConfig.num(m, "scale", 100), defaultOf(m, "scale", 100), 25, 400, 5, "%", v -> m.addProperty("scale", v));
		toggle(Lang.tr("aerion.opt.lock"), "1".equals(HudConfig.opt(m, "lock", "0")), v -> setOption(m, "lock", v ? "1" : "0"));
		if (!gameElement(detail)) costRow(detail);
		if (!gameElement(detail)) {
			attachRow(m);
			if (Hud.leader(AerionClient.hud(), detail) != null) {
				// In a column the place comes from the module above; corner, anchor and x/y don't apply.
				slider(Lang.tr("aerion.place.gap"), HudConfig.num(optionsOf(m), "gap", 2), 2, 0, 20, 1, "", v -> setOption(m, "gap", String.valueOf(v)));
				note(Lang.tr("aerion.hint.attached"));
				endCard();
				return;
			}
		}
		grid(m);
		String[] anchors = {"free", "tl", "t", "tr", "l", "c", "r", "bl", "b", "br"};
		cycle(Lang.tr("aerion.place.anchor"), anchors, choiceLabels(anchors), HudConfig.opt(m, "anchor", "free"), v -> setOption(m, "anchor", v));
		if (!"free".equals(HudConfig.opt(m, "anchor", "free"))) {
			slider(Lang.tr("aerion.place.margin"), HudConfig.num(optionsOf(m), "margin", 4), 4, 0, 40, 1, "", v -> setOption(m, "margin", String.valueOf(v)));
		} else {
			slider(Lang.tr("aerion.place.x"), HudConfig.num(m, "x", 0) / 10, defaultOf(m, "x", 0) / 10, 0, 100, 1, "%", v -> m.addProperty("x", v * 10));
			slider(Lang.tr("aerion.place.y"), HudConfig.num(m, "y", 0) / 10, defaultOf(m, "y", 0) / 10, 0, 100, 1, "%", v -> m.addProperty("y", v * 10));
		}
		endCard();
	}

	/** "Attach to": the switched-on modules this one can sit under (none that are below it already). */
	void attachRow(JsonObject m) {
		HudConfig cfg = AerionClient.hud();
		List<String> values = new ArrayList<>(List.of("none"));
		List<String> labels = new ArrayList<>(List.of(Lang.tr("aerion.choice.none")));
		for (String id : Hud.MODULES.keySet()) {
			if (id.equals(detail) || gameElement(id) || !HudConfig.bool(cfg.module(id), "enabled", false) || Hud.inColumnOf(cfg, id, detail)) continue;
			values.add(id);
			labels.add(Lang.tr("aerion.module." + id));
		}
		String current = Hud.leader(cfg, detail);
		if (current != null && !values.contains(current)) {
			values.add(current);
			labels.add(Lang.tr("aerion.module." + current));
		}
		cycle(Lang.tr("aerion.place.attach"), values.toArray(String[]::new), labels.toArray(String[]::new), current == null ? "none" : current, v -> {
			if (!(m.get("options") instanceof JsonObject)) m.add("options", new JsonObject());
			if ("none".equals(v)) m.getAsJsonObject("options").remove("attach");
			else m.getAsJsonObject("options").addProperty("attach", v);
		});
	}

	/** One button that steps through the values (for lists too long to show side by side). */
	/** One of many (situations, anchor, badge): a drop-down list. */
	void cycle(String label, String[] values, String[] labels, String current, Consumer<String> set) {
		dropdown(label, values, labels, current, set);
	}

	/** Nine spots for the corners, edges and centre, drawn on a little screen. */
	void grid(JsonObject m) {
		beginRow("grid");
		int cw = 11, ch = 6, gap = 2, pad = 3;
		int frameW = 3 * cw + 2 * gap + 2 * pad, frameH = 3 * ch + 2 * gap + 2 * pad;
		Txt.draw(g, Lang.tr("aerion.place.corner"), x, y + 2 + frameH / 2f, TEXT, text);
		int cx = controlX(), top = y + 2;
		Draw.control(g, cx, top, frameW, frameH, 2, line, Colors.mix(tile, 0xFF000000, 0.25f));
		int[] xs = {8, 500, 992}, ys = {10, 500, 990};
		int mx = HudConfig.num(m, "x", 0), my = HudConfig.num(m, "y", 0);
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				int tx = cx + pad + col * (cw + gap), ty = top + pad + row * (ch + gap);
				int vx = xs[col], vy = ys[row];
				String here = HudConfig.opt(m, "anchor", "free");
				boolean on = here.equals("free") ? Math.abs(mx - vx) < 15 && Math.abs(my - vy) < 15 : here.equals(new String[][] {{"tl", "t", "tr"}, {"l", "c", "r"}, {"bl", "b", "br"}}[row][col]);
				boolean over = inside(tx, ty, cw, ch);
				Draw.rounded(g, tx, ty, cw, ch, 1, on ? accent : over ? Colors.mix(surface, text, 0.35f) : Colors.mix(surface, text, 0.16f));
				String code = new String[][] {{"tl", "t", "tr"}, {"l", "c", "r"}, {"bl", "b", "br"}}[row][col];
				hit(tx, ty, cw, ch, f -> {
					m.addProperty("x", vx);
					m.addProperty("y", vy);
					setOption(m, "anchor", code);
					touch();
				}, false);
			}
		}
		y += frameH + 4;
		endRow();
	}

	/** Options that only mean something with another one set are left out until then. */
	boolean relevant(JsonObject f, String key) {
		return switch (detail + "." + key) {
			case "hitColor.color" -> !HudConfig.flag(f, "split", false);
			case "hitColor.playerColor", "hitColor.monsterColor", "hitColor.otherColor" -> HudConfig.flag(f, "split", false);
			case "hitboxes.aimColor" -> HudConfig.flag(f, "aim", false);
			case "hitboxes.reachColor" -> HudConfig.flag(f, "reach", true);
			case "tntTimer.midColor", "tntTimer.endColor" -> HudConfig.flag(f, "fade", true);
			case "chunkBorders.gridWidth" -> HudConfig.flag(f, "grid", true);
			case "clearGlass.join" -> HudConfig.flag(f, "frame", true);
			case "tooltips.bookLines", "tooltips.bookPages" -> HudConfig.flag(f, "books", true);
			default -> true;
		};
	}

	void featureGeneral(HudConfig cfg) {
		if (detail.equals("hotkeys")) {
			keysTab.hotkeysBody();
			return;
		}
		if (detail.equals("particles")) {
			soundsTab.particlesBody(cfg.feature("particles"));
			return;
		}
		if (detail.equals("packSets")) {
			keysTab.packSetsBody();
			return;
		}
		JsonObject f = cfg.feature(detail);
		if (detail.equals("crosshair")) crosshairPreview(f);
		if (detail.equals("overlays")) firePreview(f);
		beginCard(null);
		if (detail.equals("zoom")) {
			slider(Lang.tr("aerion.feature.zoomFactor"), HudConfig.num(f, "factor", 4), 4, 2, 10, 1, "x", v -> f.addProperty("factor", v));
			toggle(Lang.tr("aerion.feature.zoomSmooth"), HudConfig.bool(f, "smooth", true), v -> f.addProperty("smooth", v));
			toggle(Lang.tr("aerion.feature.zoomScroll"), HudConfig.bool(f, "scroll", true), v -> f.addProperty("scroll", v));
		} else if (detail.equals("freelook")) {
			toggle(Lang.tr("aerion.feature.freelookHold"), HudConfig.bool(f, "hold", true), v -> f.addProperty("hold", v));
		}
		for (Option o : OPTIONS.getOrDefault(detail, List.of())) {
			// The glint's own colour only once "Custom" is picked.
			if (detail.equals("effects") && o.key().equals("glintColor") && !HudConfig.opt(f, "glint", "default").equals("custom")) continue;
			if (!relevant(f, o.key())) continue;
			// The other hand's own numbers only once "Each hand on its own" is on.
			if (detail.equals("heldItem")) {
				boolean split = pl.aerion.mod.features.HeldItem.split();
				if (o.key().equals("split")) {
					toggle(Lang.tr("aerion.opt.heldItem.split"), split, v -> setOption(f, "split", v ? "1" : "0"));
					continue;
				}
				if (o.key().startsWith("off") && !split) continue;
				String hand = o.key().equals("offScale") ? "offHand" : o.key().equals("scale") && split ? "mainHand" : null;
				if (hand != null) {
					beginCard(null);
					Txt.Display.draw(g, Lang.tr("aerion.opt.heldItem." + hand).toUpperCase(Locale.ROOT), x + 1, y + 4, 5.5f, muted);
					y += 12;
				}
			}
			option(f, o);
		}
		if (detail.equals("badges")) badgePick(f);
		if (detail.equals("clearGlass") && !pl.aerion.mod.features.ClearGlass.canJoin() && HudConfig.flag(f, "join", false)) note(Lang.tr("aerion.hint.joinNeeds"));
		if (detail.equals("hurtCam")) note(Lang.tr("aerion.hint.hurtCam"));
		if (detail.equals("chat")) {
			chatOpacity();
			// Words: comma separated, kept short (hud.json values are at most 64 characters).
			textRow("chatWords", Lang.tr("aerion.opt.chat.words"), HudConfig.opt(f, "words", ""), Lang.tr("aerion.chat.wordsHint"), v -> setOption(f, "words", v.length() > 64 ? v.substring(0, 64) : v.trim()));
			textRow("chatHide", Lang.tr("aerion.opt.chat.hide"), HudConfig.opt(f, "hide", ""), Lang.tr("aerion.chat.hideHint"), v -> setOption(f, "hide", v.length() > 64 ? v.substring(0, 64) : v.trim()));
		}
		if (y == cardTop) note(Lang.tr(Features.key(detail) != null ? "aerion.hint.noOptions" : "aerion.hint.noOptionsSwitch"));
		endCard();
		if (List.of("freelook", "fullbright", "hitboxes", "overlays").contains(detail)) note(Lang.tr("aerion.panel.serverWarning"));
		if (detail.equals("fog")) note(Lang.tr("aerion.fog.serverWarning"));
		if (detail.equals("hitboxes")) soundsTab.entityList(f);
	}

	/** Which of your badges shows next to your own name (others see the first one on the list). */
	void badgePick(JsonObject f) {
		List<String> owned = pl.aerion.mod.Badges.mine();
		if (owned.isEmpty()) {
			note(Lang.tr("aerion.badge.none"));
			return;
		}
		List<String> values = new ArrayList<>(List.of("auto", "none"));
		values.addAll(owned);
		String[] ids = values.toArray(new String[0]);
		cycle(Lang.tr("aerion.badge.mine"), ids, choiceLabels(ids), HudConfig.opt(f, "mine", "auto"), v -> setOption(f, "mine", v));
		note(Lang.tr("aerion.badge.hint"));
	}

	/** The game's own chat options, here because they belong with the rest. */
	void chatOpacity() {
		var options = Minecraft.getInstance().options;
		slider(Lang.tr("aerion.chat.background"), (int) Math.round(options.textBackgroundOpacity().get() * 100), 50, 0, 100, 5, "%", v -> {
			options.textBackgroundOpacity().set(v / 100.0);
			gameOptionsChanged = true;
		});
		slider(Lang.tr("aerion.chat.text"), (int) Math.round(options.chatOpacity().get() * 100), 100, 10, 100, 5, "%", v -> {
			options.chatOpacity().set(v / 100.0);
			gameOptionsChanged = true;
		});
	}

	/**
	 * A small game screen on fire: sky, ground, the crosshair, hearts and hotbar, with the game's
	 * two flames placed as the game puts them (the right one mirrored), lowered and see-through as
	 * the two sliders say. The HUD stays on top, as in the game, where the fire is drawn with the
	 * world.
	 */
	void firePreview(JsonObject f) {
		int w = colW, h = Math.max(70, Math.min(120, w * 9 / 32));
		g.scissor(x, y, x + w, y + h);
		g.gradient(x, y, x + w, y + h * 11 / 20, 0xFF5E8FE6, 0xFFA9CBFF);
		g.gradient(x, y + h * 11 / 20, x + w, y + h, 0xFF5F9440, 0xFF3F6B27);
		g.fill(x, y + h * 11 / 20, x + w, y + h * 11 / 20 + 1, 0xFF7DB356);
		float drop = HudConfig.number(f, "fireDrop", 0, 0, 100) / 100f;
		int alpha = HudConfig.number(f, "fireOpacity", 90, 0, 100) * 255 / 100;
		if (drop < 1f && alpha > 0) {
			// Placed as in the game (measured on a 16:9 screen): flame tips at two fifths, the bright
			// bottoms of the flames on the screen's edge, each a bit over half the width.
			int frame = (int) (System.currentTimeMillis() / 50 % 32), fw = w * 62 / 100, fh = h * 90 / 100, base = y + h * 12 / 100;
			int top = base + Math.round(drop * (y + h - base)), tint = alpha << 24 | 0xFFFFFF;
			g.stretch(FIRE, x - w * 6 / 100, top, fw, fh, 0, frame * 16, 16, 16, 16, 512, tint);
			g.stretch(FIRE, x + w - fw + w * 6 / 100, top, fw, fh, 16, (frame + 13) % 32 * 16, -16, 16, 16, 512, tint);
		}
		// The HUD, at half the game's size.
		g.sprite(CROSSHAIR, x + w / 2 - 4, y + h / 2 - 4, 8, 8);
		int hx = x + w / 2 - 46, hy = y + h - 13;
		g.push();
		g.translate(hx, hy);
		g.scale(0.5f);
		g.sprite(HOTBAR, 0, 0, 182, 22);
		g.sprite(HOTBAR_PICK, -1, -1, 24, 23);
		for (int i = 0; i < 10; i++) {
			g.sprite(HEART_BOX, 1 + i * 8, -11, 9, 9);
			g.sprite(pl.aerion.mod.features.MountStats.HEART, 1 + i * 8, -11, 9, 9);
		}
		g.pop();
		g.endScissor();
		Draw.outline(g, x, y, w, h, Colors.alpha(line, 0xC0));
		y += h + 6;
	}

	/** The crosshair on a sample of sky and ground. */
	void crosshairPreview(JsonObject f) {
		// Drawn in screen pixels at the game's size: the strip grows for a big one.
		int k = Gfx.guiScale(), reach = (HudConfig.number(f, "size", 8, 1, 30) + HudConfig.number(f, "gap", 3, 0, 20)) * Gfx.realGuiScale();
		int h = Math.max(34, (reach + 12) / k + 1);
		g.gradient(x, y, x + colW, y + h / 2, 0xFF6F9BE8, 0xFFA8C8FF);
		g.gradient(x, y + h / 2, x + colW, y + h, 0xFF6A9A45, 0xFF4B7D2E);
		g.push();
		g.scale(1f / k);
		Crosshair.paint(g, f, (x + colW / 2) * k, (y + h / 2) * k, 0xFF000000 | Chroma.parse(HudConfig.opt(f, "color", "#ffffff"), 0xFFFFFFFF));
		// The level mark sits on the horizon; shown a little above, as when looking slightly down.
		if (HudConfig.flag(f, "level", false)) Crosshair.levelDot(g, f, (x + colW / 2) * k, (y + h / 2) * k - Math.max(6, reach / 2));
		g.pop();
		y += h + 5;
	}

	void option(JsonObject m, Option o) {
		option(m, o, detail);
	}

	void option(JsonObject m, Option o, String owner) {
		// A module's own wording when it has one, else the shared one ("Text format", "Color by value").
		String own = Lang.get("aerion.opt." + owner + "." + o.key);
		String label = own != null ? own : Lang.tr("aerion.opt." + o.key);
		if (owner.equals("wheel") && o.key.startsWith("slot")) {
			wheelSlot(m, o, label);
			return;
		}
		String value = HudConfig.opt(m, o.key, o.def);
		if (owner.equals("menus") && o.key.equals("layout") && value.equals("new")) value = "live";
		if (o.isToggle()) {
			toggle(label, "1".equals(value), v -> setOption(m, o.key, v ? "1" : "0"));
		} else if (o.color) {
			if (o.def.equals("theme")) {
				color(owner + "." + o.key, label, new String[] {"theme", "accent"}, new String[] {Lang.tr("aerion.choice.theme"), Lang.tr("aerion.style.accent")}, value, v -> setOption(m, o.key, v));
			} else {
				// The glint is a texture written into a pack: a colour that keeps moving can't be one.
				color(owner + "." + o.key, label, new String[] {"accent"}, new String[] {Lang.tr("aerion.style.accent")}, value, !o.key.equals("glintColor"), v -> setOption(m, o.key, v));
			}
		} else if (o.choices != null && owner.equals("memory") && o.key.equals("format")) {
			multiDropdown(label, o.choices, o.labels, value, v -> setOption(m, o.key, v));
		} else if (o.choices != null) {
			String[] labels = o.labels;
			if (labels == null) {
				labels = new String[o.choices.length];
				for (int i = 0; i < labels.length; i++) labels[i] = Lang.tr("aerion.choice." + o.choices[i]);
			}
			// The menu's look sits under its layout and is drawn the same way: name above, choices across.
			boolean stacked = owner.equals("menus") && (o.key.equals("look") || o.key.equals("layout"));
			choice(label, o.choices, labels, value, stacked, v -> setOption(m, o.key, v));
		} else {
			int n;
			try {
				n = Integer.parseInt(value);
			} catch (NumberFormatException e) {
				n = Integer.parseInt(o.def);
			}
			slider(label, n, defaultNumber(o), o.min, o.max, o.step, o.unit, v -> setOption(m, o.key, String.valueOf(v)));
		}
	}

	// --- quick wheel slots ----------------------------------------------------------------------

	/** A slot: what is in it; a click opens the picker under it. */
	void wheelSlot(JsonObject m, Option o, String label) {
		String cur = HudConfig.opt(m, o.key, o.def);
		boolean open = o.key.equals(wheelPicking), none = "none".equals(cur) || !Features.wheelValid(cur);
		if (open && wheelReveal) {
			// Just opened: the slot goes near the top, so its picker is in view.
			scroll = Math.max(0, y - (viewTop + 2 - scroll) - 4);
			wheelReveal = false;
		}
		beginRow("wheel:" + o.key);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		int bx = controlX(), bw = controlW(), bh = ROW - 4, by = y + 2;
		boolean over = inside(bx, by, bw, bh);
		Draw.rounded(g, bx, by, bw, bh, 3, open || over ? Colors.mix(control, text, 0.08f) : control);
		if (!none) Icons.draw(g, Features.wheelIcon(cur), bx + 4, by + 2, bh - 4, accent);
		Txt.draw(g, ellipsize(none ? Lang.tr("aerion.choice.none") : wheelName(cur), bw - bh - 10, SMALL), bx + (none ? 7 : bh + 3), by + bh / 2f, SMALL, none ? muted : text);
		hit(bx, by, bw, bh, f -> {
			wheelPicking = open ? null : o.key;
			wheelFind = "";
			wheelReveal = !open;
		}, false);
		y += ROW;
		endRow();
		if (open) wheelPicker(m, o.key, cur);
	}

	/**
	 * Everything a slot can hold, in groups (actions, game features, HUD modules, the hotkeys'
	 * commands), narrowed by typing; and a field for a command of the player's own.
	 */
	void wheelPicker(JsonObject m, String key, String cur) {
		int sh = 14;
		Draw.rounded(g, x, y, colW, sh, 3, Colors.mix(tile, accent, 0.12f));
		Draw.outline(g, x, y, colW, sh, Colors.alpha(accent, 0x90));
		Icons.draw(g, "search", x + 4, y + 3, 8, muted);
		boolean empty = wheelFind.isEmpty();
		String shown = empty ? Lang.tr("aerion.wheel.find") : wheelFind + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "");
		Txt.draw(g, ellipsize(shown, colW - 20, SMALL), x + 15, y + sh / 2f, SMALL, empty ? muted : text);
		y += sh + 5;
		List<String> commands = new ArrayList<>();
		for (var b : pl.aerion.mod.features.CommandKeys.binds()) {
			String t = b.text == null ? "" : b.text.strip();
			if (!t.isEmpty() && !commands.contains("cmd:" + t)) commands.add("cmd:" + t);
		}
		List<String> feats = new ArrayList<>(), mods = new ArrayList<>();
		for (String f : FEATURES) if (!f.equals("wheel")) feats.add("f:" + f);
		for (String id : Features.MODULE_IDS) mods.add("m:" + id);
		String q = plain(wheelFind.trim());
		boolean any = false;
		any |= wheelGroup(m, key, cur, "aerion.wheel.actions", Features.WHEEL_ACTIONS, q);
		any |= wheelGroup(m, key, cur, "aerion.nav.features", feats, q);
		any |= wheelGroup(m, key, cur, "aerion.nav.hud", mods, q);
		any |= wheelGroup(m, key, cur, "aerion.wheel.commands", commands, q);
		if (!any) note(Lang.tr("aerion.find.none"));
		textRow("wheelcmd:" + key, Lang.tr("aerion.wheel.custom"), cur.startsWith("cmd:") ? cur.substring(4) : "", "/home", v -> {
			if (v.isBlank()) return;
			setOption(m, key, "cmd:" + v.strip());
			touch();
			wheelPicking = null;
		});
		y += 4;
	}

	boolean wheelGroup(JsonObject m, String key, String cur, String title, List<String> values, String q) {
		List<String> shown = new ArrayList<>();
		for (String v : values) if (q.isEmpty() || plain(wheelName(v)).contains(q)) shown.add(v);
		if (shown.isEmpty()) return false;
		Txt.Display.draw(g, Lang.tr(title).toUpperCase(Locale.ROOT), x + 1, y + 4, 5.5f, muted);
		y += 11;
		int cw = (colW - 3) / 2, ch = 14;
		for (int i = 0; i < shown.size(); i++) {
			String v = shown.get(i);
			int cx = x + (i % 2) * (cw + 3), cy = y + (i / 2) * (ch + 2);
			if (clipping && (cy + ch < viewTop || cy > viewBottom)) continue;
			boolean on = v.equals(cur), over = inside(cx, cy, cw, ch);
			Draw.rounded(g, cx, cy, cw, ch, 3, on ? picked() : over ? control : tile);
			boolean none = "none".equals(v);
			if (!none) Icons.draw(g, Features.wheelIcon(v), cx + 3, cy + 3, 8, on ? accent : muted);
			Txt.draw(g, ellipsize(wheelName(v), cw - (none ? 8 : 16), SMALL), cx + (none ? 5 : 14), cy + ch / 2f, SMALL, on || over ? text : Colors.mix(muted, text, 0.4f));
			hit(cx, cy, cw, ch, f -> {
				setOption(m, key, v);
				touch();
				wheelPicking = null;
			}, false);
		}
		y += ((shown.size() + 1) / 2) * (ch + 2) + 5;
		return true;
	}
}
