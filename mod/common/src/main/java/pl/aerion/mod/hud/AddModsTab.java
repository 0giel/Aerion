package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuData.*;
import static pl.aerion.mod.hud.MenuBase.*;
import static pl.aerion.mod.hud.MenuControls.*;
import static pl.aerion.mod.hud.MenuNav.*;
import static pl.aerion.mod.hud.MenuLayouts.*;
import static pl.aerion.mod.hud.AerionMenu.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Logo;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.GameMods;

/** A page of the in-game menu: adding mods, resource packs and shaders from Modrinth, and a mod's own page. */
final class AddModsTab implements MenuPage {
	private final AerionMenu m;

	AddModsTab(AerionMenu m) {
		this.m = m;
	}

	/**
	 * Mods, resource packs and shaders from Modrinth, and what the instance has. Mod Menu, when it
	 * is there, stays the place for the list of loaded mods and their settings.
	 */
	@Override
	public void draw() {
		if (!m.addOpen) {
			m.addOpen = true;
			GameMods.opened();
		}
		if (!GameMods.shaders() && GameMods.kind.equals(GameMods.SHADER)) GameMods.kind = GameMods.MOD;
		List<Say> says = addSays();
		int bar = addBarHeight(says), bottom = m.viewBottom;
		if (bar > 0) {
			// The list ends above the bar, for the eye and for clicks.
			m.viewBottom = bottom - bar - 3;
			m.g.scissor(m.x - 10, m.viewTop, m.x + m.colW + 10, m.viewBottom);
		}
		List<String> kinds = addKinds();
		// From the title screen the sidebar has the kinds.
		if (!m.fromTitle) {
		m.rowKey = "add:kind";
		m.segments(m.x, m.colW, kinds.toArray(String[]::new), kinds.stream().map(k -> Lang.tr("aerion.add." + k)).toArray(String[]::new), GameMods.kind, v -> {
			GameMods.kind = v;
			closeInfo();
			GameMods.message = null;
			m.removing = null;
			m.scroll = 0;
		});
		m.y += ROW;
		}
		int have = GameMods.of(GameMods.kind).size();
		m.rowKey = "add:view";
		m.segments(m.x, m.colW, new String[] {"find", "have"}, new String[] {Lang.tr("aerion.add.find"), Lang.tr("aerion.add.have") + (have > 0 ? " · " + have : "")}, addInstalled ? "have" : "find", v -> {
			addInstalled = v.equals("have");
			closeInfo();
			GameMods.message = null;
			m.removing = null;
			m.query = "";
			m.scroll = 0;
		});
		m.y += ROW + 2;
		if (infoHit != null || infoItem != null) infoPage();
		else if (addInstalled) addHave();
		else addFind();
		if (bar == 0) return;
		m.g.endScissor();
		m.viewBottom = bottom;
		addBar(says, bottom - bar, bar);
		m.y += bar + 3;
	}

	/**
	 * The sidebar of the window the title screen's "Mods" button opens: only mods, packs and
	 * shaders, each with how many the instance has; the rest of Aerion's menu stays out of it.
	 */
	void modsSidebar(int left, int top, int h) {
		int side = Colors.alpha(m.sidebar, m.glass);
		m.g.scissor(left, top, left + 6, top + h);
		Draw.rounded(m.g, left, top, 12, h, 6, side);
		m.g.endScissor();
		m.g.fill(left + 6, top, left + SIDE, top + h, side);
		Logo.draw(m.g, AerionClient.theme(), left + 9, top + 8, 13);
		m.navCompact = false;
		int nx = left + 5, ny = top + 30;
		if (animationsOn() && m.navTargetY >= 0) {
			m.navY = m.navY < 0 ? m.navTargetY : m.navY + (m.navTargetY - m.navY) * Math.min(1f, m.dt * 14f);
			if (Math.abs(m.navTargetY - m.navY) < 0.3f) m.navY = m.navTargetY;
		}
		m.navTop.clear();
		ny = m.navHead(nx, ny, "aerion.navhead.mods");
		for (String k : addKinds()) {
			int n = GameMods.of(k).size();
			String icon = k.equals(GameMods.MOD) ? "addMods" : k.equals(GameMods.PACK) ? "packs" : "worldLook";
			ny = m.navEntry(nx, ny, "kind" + k, GameMods.kind.equals(k), icon, Lang.tr("aerion.add." + k), n > 0 ? String.valueOf(n) : "", () -> {
				GameMods.kind = k;
				closeInfo();
				GameMods.message = null;
				m.removing = null;
				m.query = "";
				m.scroll = 0;
			});
		}
		if (animationsOn() && m.navY >= 0) m.block(nx + 2, Math.round(m.navY) + 1, 14, 14, m.accent);
		for (Runnable r : m.navTop) r.run();
		m.navTop.clear();
		if (h < ny - top + FOOT_H) return;
		int py = top + h - 26;
		Draw.hline(m.g, left + 6, py - 4, SIDE - 12, m.line);
		m.g.playerFace(left + 9, py + 2, 16);
		Txt.draw(m.g, ellipsize(Minecraft.getInstance().getUser().getName(), SIDE - 36), left + 30, py + 6, TEXT, m.text);
		Txt.draw(m.g, "Aerion " + VERSION, left + 30, py + 15, 6f, m.muted);
	}

	List<Say> addSays() {
		List<Say> out = new ArrayList<>();
		if (GameMods.error != null) out.add(new Say("armorWarn", WARN, Lang.tr(GameMods.error)));
		if (GameMods.message != null) out.add(new Say("check", m.accent, GameMods.message));
		if (GameMods.changed) {
			for (GameMods.Problem p : GameMods.problems) {
				// The bar must leave room for the list; the rest shows as these get solved.
				if (out.size() >= 3) break;
				out.add(new Say("armorWarn", WARN, Lang.tr("aerion.add.problem." + p.kind()).replace("{}", p.name()).replace("{other}", p.other())));
			}
		}
		return out;
	}

	int addBarHeight(List<Say> says) {
		int h = 0;
		for (Say s : says) h += wrap(s.text, m.colW - 28).size() * 10 + 3;
		if (GameMods.changed || GameMods.error != null) h += 20;
		return h == 0 ? 0 : h + 9;
	}

	/**
	 * What went wrong or was done, and the restart that puts mod changes to work: a bar that stays
	 * under the list, so the list never moves under the pointer.
	 */
	void addBar(List<Say> says, int top, int h) {
		Draw.rounded(m.g, m.x, top, m.colW, h, 5, Colors.mix(m.surface, m.control, 0.6f) | 0xFF000000);
		int by = top + 5;
		for (Say s : says) {
			Icons.draw(m.g, s.icon, m.x + 7, by + 0.5f, 9, s.color);
			for (String row : wrap(s.text, m.colW - 28)) {
				Txt.draw(m.g, row, m.x + 20, by + 5, SMALL, m.text);
				by += 10;
			}
			by += 3;
		}
		if (GameMods.error != null) {
			String again = Lang.tr("aerion.add.retry");
			int w = Math.round(Txt.width(again, SMALL)) + 16;
			m.smallButton(m.x + m.colW - w - 6, by, w, 15, again, false, GameMods::retry);
		} else if (GameMods.changed) {
			String label = Lang.tr("aerion.hint.restartNow");
			int w = AerionClient.canRelaunch() ? Math.round(Txt.width(label, TEXT)) + 20 : 0;
			Txt.draw(m.g, ellipsize(Lang.tr("aerion.add.restart"), m.colW - w - 20, SMALL), m.x + 8, by + 7, SMALL, m.muted);
			if (w > 0) m.button(m.x + m.colW - w - 6, by - 1, w, 16, label, true, () -> {
				m.close();
				AerionClient.restartAndReturn();
			});
		}
	}

	void addFind() {
		// Typing goes straight into the search, as on the sounds page.
		Draw.control(m.g, m.x, m.y, m.colW, 16, 3, m.query.isEmpty() ? m.line : m.accent, m.tile);
		Icons.draw(m.g, "search", m.x + 5, m.y + 4, 8, m.muted);
		if (m.query.isEmpty()) Txt.draw(m.g, ellipsize(Lang.tr("aerion.add.search"), m.colW - 24, SMALL), m.x + 17, m.y + 8, SMALL, m.muted);
		else Txt.draw(m.g, tail(m.query + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), m.colW - 36, SMALL), m.x + 17, m.y + 8, SMALL, m.text);
		if (!m.query.isEmpty()) m.iconButton(m.x + m.colW - 14, m.y + 2, 12, "close", () -> m.query = "");
		m.hit(m.x, m.y, m.colW, 16, f -> m.finding = false, false);
		m.y += 21;
		GameMods.search(m.query);
		if (GameMods.hits.isEmpty()) {
			if (GameMods.error == null) m.note(Lang.tr(GameMods.searching ? "aerion.add.searching" : "aerion.add.nothing"));
			return;
		}
		int top = m.y;
		for (GameMods.Hit h : GameMods.hits) {
			if (m.y + ADD_ROW > m.viewTop && m.y < m.viewBottom) hitRow(h);
			m.y += ADD_ROW + 3;
		}
		if (GameMods.hits.size() < GameMods.total && m.y > top) {
			String more = Lang.tr(GameMods.searching ? "aerion.add.searching" : "aerion.add.more");
			m.smallButton(m.x, m.y, m.colW, 15, more, false, GameMods::more);
			m.y += 20;
		}
	}

	void addRowFrame(String key, String icon, String title) {
		boolean over = m.inside(m.x, m.y, m.colW, ADD_ROW);
		Draw.rounded(m.g, m.x, m.y, m.colW, ADD_ROW, 4, Colors.mix(m.tile, m.control, m.ease("add" + key, over ? 1 : 0)));
		var picture = GameMods.icon(icon);
		if (picture != null) {
			m.g.texture(picture, m.x + 5, m.y + 5, 20, 20, 20, 20, 0xFFFFFFFF);
		} else {
			// Its first letter until the picture comes (or when it has none).
			Draw.rounded(m.g, m.x + 5, m.y + 5, 20, 20, 3, m.track);
			Txt.Display.center(m.g, title.isEmpty() ? "?" : title.substring(0, title.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT), m.x + 15, m.y + 15, HEADING, m.muted);
		}
	}

	void hitRow(GameMods.Hit h) {
		addRowFrame(h.project, h.icon, h.title);
		boolean busy = GameMods.busy(h.project);
		String label = Lang.tr(busy ? "aerion.add.adding" : "aerion.add.add");
		int w = Math.round(Txt.width(label, SMALL)) + 16, bx = m.x + m.colW - w - 6;
		if (h.installed && !busy) {
			bx = m.x + m.colW - 20;
			Icons.draw(m.g, "check", bx + 2, m.y + 10, 10, m.accent);
		} else if (busy) {
			Txt.draw(m.g, label, bx + 8, m.y + ADD_ROW / 2f, SMALL, m.muted);
		} else {
			m.smallButton(bx, m.y + 8, w, 14, label, false, () -> {
				m.removing = null;
				GameMods.install(h);
			});
		}
		int room = bx - m.x - 36;
		String count = downloads(h.downloads);
		float cw = Txt.width(count, SMALL);
		String title = ellipsize(h.title, Math.round(room - cw - 14), TEXT);
		Txt.draw(m.g, title, m.x + 31, m.y + 9, TEXT, m.text);
		float tw = Txt.width(title, TEXT);
		Icons.draw(m.g, "addMods", m.x + 31 + tw + 5, m.y + 5.5f, 6, m.muted);
		Txt.draw(m.g, count, m.x + 31 + tw + 12, m.y + 9.5f, SMALL, m.muted);
		Txt.draw(m.g, ellipsize(h.description, room, SMALL), m.x + 31, m.y + 20, SMALL, m.muted);
		// The rest of the row opens its page (the buttons above come first).
		m.hit(m.x, m.y, m.colW, ADD_ROW, f -> openInfo(h, null), false);
	}

	void addHave() {
		boolean mods = GameMods.kind.equals(GameMods.MOD);
		if (mods) {
			int n = GameMods.updates(), bx = m.x;
			if (n > 0) {
				String all = Lang.tr("aerion.add.updateAll").replace("{}", String.valueOf(n));
				int w = Math.round(Txt.width(all, TEXT)) + 20;
				m.button(bx, m.y, w, 16, all, false, () -> GameMods.update(null));
				bx += w + 4;
			}
			if (GameMods.modMenu()) {
				String open = Lang.tr("aerion.add.modMenu");
				m.smallButton(bx, m.y, Math.round(Txt.width(open, SMALL)) + 16, 15, open, false, () -> {
					m.close();
					GameMods.openModMenu();
				});
				bx += 1;
			}
			if (bx > m.x) m.y += 21;
			if (GameMods.checking()) m.note(Lang.tr("aerion.add.checking"));
		}
		List<GameMods.Item> list = GameMods.of(GameMods.kind);
		if (!m.query.isBlank()) {
			String q = plain(m.query.trim());
			list.removeIf(i -> !plain(i.title).contains(q));
			Txt.draw(m.g, m.query + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), m.x + 13, m.y + 6, SMALL, m.text);
			Icons.draw(m.g, "search", m.x, m.y + 2, 8, m.muted);
			m.y += 15;
		}
		if (list.isEmpty()) {
			if (GameMods.error == null) m.note(Lang.tr(GameMods.listed ? "aerion.add.none" : "aerion.add.searching"));
			return;
		}
		// Always by name: a row must not jump away from the pointer when it is switched.
		for (GameMods.Item i : list) {
			GameMods.Confirm c = GameMods.confirm;
			boolean ask = c != null && c.item().file.equals(i.file);
			if (ask || (m.y + ADD_ROW > m.viewTop && m.y < m.viewBottom)) haveRow(i, mods);
			m.y += ADD_ROW + 3;
			if (ask) m.confirmRow(c);
		}
	}

	void haveRow(GameMods.Item i, boolean mod) {
		String key = i.kind + i.file;
		addRowFrame(key, i.icon, i.title);
		boolean busy = GameMods.busy(i.file), pack = i.kind.equals(GameMods.PACK);
		int bx = m.x + m.colW - 20;
		if (key.equals(m.removing)) {
			String sure = Lang.tr("aerion.add.sure");
			int w = Math.round(Txt.width(sure, SMALL)) + 14;
			bx = m.x + m.colW - w - 6;
			boolean over = m.inside(bx, m.y + 8, w, 14);
			Draw.rounded(m.g, bx, m.y + 8, w, 14, 3, over ? 0xFFE5484D : Colors.mix(m.control, 0xFFE5484D, 0.6f));
			Txt.center(m.g, sure, bx + w / 2f, m.y + 15, SMALL, 0xFFFFFFFF);
			m.hit(bx, m.y + 8, w, 14, f -> {
				m.removing = null;
				GameMods.remove(i, false);
			}, false);
			// A click anywhere else on the row keeps it.
			m.hit(m.x, m.y, m.colW, ADD_ROW, f -> m.removing = null, false);
		} else if (busy) {
			Txt.draw(m.g, "…", bx + 4, m.y + ADD_ROW / 2f, TEXT, m.muted);
		} else if ("remove".equals(i.pending) || "update".equals(i.pending)) {
			m.iconButton(bx, m.y + 8, 14, "undo", () -> GameMods.undo(i));
		} else {
			m.iconButton(bx, m.y + 8, 14, "trash", () -> m.removing = key);
			if (mod || pack) {
				boolean on = mod ? i.on() : GameMods.packInUse(i.file);
				bx -= 25;
				m.switchAt("add" + key, bx, m.y + 10, on);
				m.hit(bx - 3, m.y + 4, 26, 22, f -> {
					m.removing = null;
					GameMods.message = null;
					if (mod) GameMods.switchMod(i, !on, false);
					else GameMods.usePack(i.file, !on);
				}, false);
			}
			if (i.update != null && i.pending == null) {
				String up = Lang.tr("aerion.add.update");
				int w = Math.round(Txt.width(up, SMALL)) + 12;
				bx -= w + 6;
				m.smallButton(bx, m.y + 8, w, 14, up, false, () -> GameMods.update(i));
			}
		}
		int room = bx - m.x - 36;
		Txt.draw(m.g, ellipsize(i.title, room), m.x + 31, m.y + 9, TEXT, i.on() ? m.text : m.muted);
		String state = null;
		if (i.waits()) {
			state = "update".equals(i.pending) && i.update != null ? Lang.tr("aerion.add.waits.update").replace("{}", i.update)
					: Lang.tr("aerion.add.waits." + ("remove".equals(i.pending) ? "remove" : i.on() ? "on" : "off"));
		}
		String under = state != null ? state : i.update != null ? (i.version == null ? "" : i.version + " ") + "→ " + i.update : i.version != null ? i.version : i.file;
		Txt.draw(m.g, ellipsize(under, room, SMALL), m.x + 31, m.y + 20, SMALL, state != null ? m.accent : m.muted);
		m.hit(m.x, m.y, m.colW, ADD_ROW, f -> openInfo(null, i), false);
	}

	void openInfo(GameMods.Hit h, GameMods.Item i) {
		m.removing = null;
		infoHit = h;
		infoItem = i;
		infoTab = "about";
		m.infoBack = m.scroll;
		m.scroll = 0;
	}

	void closeInfo() {
		if (infoHit == null && infoItem == null) return;
		infoHit = null;
		infoItem = null;
		m.pageLines = null;
		GameMods.dropPictures();
		m.scroll = m.infoBack;
	}

	/**
	 * A project's page, as the launcher shows it: the head (picture, name, author, downloads, what
	 * it is, the buttons), then Description with the details beside it, Gallery and Versions.
	 */
	void infoPage() {
		GameMods.Hit h = infoHit;
		GameMods.Item it = infoItem;
		String project = h != null ? h.project : it.project;
		GameMods.Info in = GameMods.info(project, it);
		String title = !in.title.isEmpty() ? in.title : h != null ? h.title : it.title;
		int top = m.y;
		m.iconButton(m.x, m.y + 9, 14, "back", this::closeInfo);
		int px = m.x + 19, ps = 34;
		var picture = GameMods.icon(in.icon != null ? in.icon : h != null ? h.icon : it.icon);
		if (picture != null) m.g.texture(picture, px, m.y, ps, ps, ps, ps, 0xFFFFFFFF);
		else {
			Draw.rounded(m.g, px, m.y, ps, ps, 4, m.track);
			Txt.Display.center(m.g, title.isEmpty() ? "?" : title.substring(0, title.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT), px + ps / 2f, m.y + ps / 2f, HEADING, m.muted);
		}
		int tx = px + ps + 8, room = m.x + m.colW - tx;
		Txt.Display.draw(m.g, heading(title, room), tx, m.y + 7, HEADING, m.text);
		List<String> about = new ArrayList<>();
		String author = !in.author.isEmpty() ? in.author : h != null && h.author != null ? h.author : "";
		if (!author.isEmpty()) about.add(Lang.tr("aerion.add.by").replace("{}", author));
		long dl = in.downloads >= 0 ? in.downloads : h != null ? h.downloads : -1;
		if (dl >= 0) about.add(Lang.tr("aerion.add.downloads").replace("{}", downloads(dl)));
		if (it != null && it.version != null) about.add(it.version);
		Txt.draw(m.g, ellipsize(String.join(" · ", about), room, SMALL), tx, m.y + 19, SMALL, m.muted);
		m.y += ps + 6;
		String summary = !in.description.isEmpty() ? in.description : h != null && h.description != null ? h.description : "";
		for (String row : wrap(summary, m.colW - 6, TEXT)) {
			Txt.draw(m.g, row, m.x, m.y + 5, TEXT, Colors.mix(m.muted, m.text, 0.6f));
			m.y += 11;
		}
		m.y += 5;
		infoButtons(in, h, it);
		m.y += 24;
		// The tabs: Gallery only with pictures, Versions only for Modrinth projects.
		List<String> tabs = new ArrayList<>(List.of("about"));
		List<String> names = new ArrayList<>(List.of(Lang.tr("aerion.add.tab.about")));
		if (!in.gallery.isEmpty()) {
			tabs.add("gallery");
			names.add(Lang.tr("aerion.add.tab.gallery") + " · " + in.gallery.size());
		}
		if (project != null && GameMods.available()) {
			tabs.add("versions");
			names.add(Lang.tr("aerion.add.tab.versions"));
		}
		if (!tabs.contains(infoTab)) infoTab = "about";
		if (tabs.size() > 1) {
			m.rowKey = "add:infoTab";
			m.segments(m.x, m.colW, tabs.toArray(String[]::new), names.toArray(String[]::new), infoTab, v -> {
				infoTab = v;
				m.scroll = Math.min(m.scroll, m.y - top);
			});
			m.y += ROW + 4;
		}
		switch (infoTab) {
			case "gallery" -> galleryTab(in);
			case "versions" -> versionsTab(in);
			default -> {
				boolean side = m.colW >= 330;
				int bodyW = side ? m.colW - INFO_SIDE - INFO_GAP : m.colW, start = m.y;
				if (side) {
					int keep = m.y;
					infoSide(in, m.x + bodyW + INFO_GAP, INFO_SIDE);
					int sideEnd = m.y;
					m.y = keep;
					m.pageBody(in, bodyW);
					m.y = Math.max(m.y, sideEnd);
				} else {
					m.pageBody(in, bodyW);
					m.y += 8;
					infoSide(in, m.x, m.colW);
				}
				if (m.y == start) m.note(Lang.tr(in.loading ? "aerion.add.loadingInfo" : "aerion.add.noInfo"));
			}
		}
	}

	/** Installed (or Add), Update, and the page on Modrinth. */
	void infoButtons(GameMods.Info in, GameMods.Hit h, GameMods.Item it) {
		int bx = m.x;
		boolean installed = it != null || h != null && h.installed;
		String busyKey = h != null ? h.project : it.file;
		if (GameMods.busy(busyKey)) {
			Txt.draw(m.g, Lang.tr("aerion.add.adding"), bx, m.y + 8, SMALL, m.muted);
			bx += Math.round(Txt.width(Lang.tr("aerion.add.adding"), SMALL)) + 10;
		} else if (installed) {
			String label = Lang.tr("aerion.add.installed");
			int w = Math.round(Txt.width(label, SMALL)) + 20;
			Draw.rounded(m.g, bx, m.y + 1, w, 15, 3, Colors.alpha(m.accent, 0x30));
			Icons.draw(m.g, "check", bx + 4, m.y + 4.5f, 8, m.accent);
			Txt.draw(m.g, label, bx + 15, m.y + 8.5f, SMALL, m.accent);
			bx += w + 6;
		} else if (h != null) {
			String label = Lang.tr("aerion.add.add");
			int w = Math.round(Txt.width(label, TEXT)) + 22;
			m.button(bx, m.y, w, 17, label, true, () -> GameMods.install(h));
			bx += w + 6;
		}
		if (it != null && it.update != null && it.pending == null && !GameMods.busy(it.file)) {
			String label = Lang.tr("aerion.add.update");
			int w = Math.round(Txt.width(label, TEXT)) + 20;
			m.button(bx, m.y, w, 17, label, false, () -> GameMods.update(it));
			bx += w + 6;
		}
		String url = in.url;
		if (url != null && url.startsWith("https://modrinth.com/")) {
			String open = Lang.tr("aerion.add.page");
			int w = Math.round(Txt.width(open, TEXT)) + 20;
			m.button(bx, m.y, w, 17, open, false, () -> openLink(url));
		}
	}

	/** Beside the description: licence, loaders, game versions, where it runs, links. */
	void infoSide(GameMods.Info in, int sx, int sw) {
		int keepX = m.x;
		m.x = sx;
		if (in.license != null && !in.license.isBlank()) sideItem("license", in.license, sw);
		if (!in.loaders.isEmpty()) {
			List<String> names = in.loaders.stream().map(l -> l.isEmpty() ? l : Character.toUpperCase(l.charAt(0)) + l.substring(1)).toList();
			sideItem("loaders", String.join(", ", names), sw);
		}
		if (in.gameVersions != null) sideItem("game", in.gameVersions, sw);
		if (in.client != null || in.server != null) {
			sideItem("sides", Lang.tr("aerion.add.side." + (in.client == null ? "unknown" : in.client)) + " / " + Lang.tr("aerion.add.side." + (in.server == null ? "unknown" : in.server)), sw);
		}
		if (!in.links.isEmpty()) {
			Txt.draw(m.g, Lang.tr("aerion.add.side.links").toUpperCase(Locale.ROOT), m.x, m.y + 4, 6f, m.muted);
			m.y += 10;
			for (String[] l : in.links) {
				String key = "aerion.add.link." + l[0];
				String label = Lang.get(key) != null ? Lang.tr(key) : l[0];
				boolean over = m.inside(m.x, m.y, sw, 11);
				Txt.draw(m.g, ellipsize(label, sw, SMALL), m.x, m.y + 5, SMALL, over ? Colors.mix(m.accent, 0xFFFFFFFF, 0.3f) : m.accent);
				if (over) Draw.hline(m.g, m.x, m.y + 9, Math.round(Math.min(sw, Txt.width(label, SMALL))), m.accent);
				String url = l[1];
				m.hit(m.x, m.y, sw, 11, f -> openLink(url), false);
				m.y += 11;
			}
			m.y += 6;
		}
		m.x = keepX;
	}

	void sideItem(String key, String value, int sw) {
		Txt.draw(m.g, Lang.tr("aerion.add.side." + key).toUpperCase(Locale.ROOT), m.x, m.y + 4, 6f, m.muted);
		m.y += 10;
		for (String row : wrap(value, sw, SMALL)) {
			Txt.draw(m.g, row, m.x, m.y + 5, SMALL, m.text);
			m.y += 10;
		}
		m.y += 6;
	}

	void galleryTab(GameMods.Info in) {
		for (GameMods.Picture p : in.gallery) {
			int w = m.colW, h = p.w() > 0 ? Math.round((float) p.h() * w / p.w()) : w / 2;
			drawPicture(p.file(), m.x, m.y, w, h, null);
			m.y += h + 4;
			if (!p.title().isEmpty()) {
				Txt.draw(m.g, ellipsize(p.title(), m.colW, SMALL), m.x, m.y + 5, SMALL, m.muted);
				m.y += 12;
			}
			m.y += 8;
		}
	}

	void versionsTab(GameMods.Info in) {
		GameMods.versions(in);
		if (in.versions == null) {
			m.note(Lang.tr("aerion.add.searching"));
			return;
		}
		if (!in.versionsFor.isEmpty()) m.note(Lang.tr("aerion.add.versionsFor").replace("{}", in.versionsFor));
		if (in.versions.isEmpty()) {
			m.note(Lang.tr("aerion.add.noVersions"));
			return;
		}
		String have = infoItem != null ? infoItem.version : null;
		for (GameMods.Version v : in.versions) {
			if (m.y + 24 > m.viewTop && m.y < m.viewBottom) {
				boolean mine = have != null && have.equals(v.number());
				Draw.rounded(m.g, m.x, m.y, m.colW, 24, 4, mine ? Colors.mix(m.tile, m.accent, 0.18f) : m.tile);
				Txt.draw(m.g, ellipsize(v.name() != null && !v.name().isEmpty() ? v.name() : v.number(), m.colW / 2), m.x + 7, m.y + 8, TEXT, m.text);
				String date = v.published() != null && v.published().length() >= 10 ? v.published().substring(0, 10) : "";
				Txt.draw(m.g, ellipsize(v.number() + (date.isEmpty() ? "" : " · " + date), m.colW / 2, SMALL), m.x + 7, m.y + 18, SMALL, m.muted);
				String kind = v.kind() == null ? "release" : v.kind();
				String label = Lang.tr("aerion.add.kind." + kind);
				int kw = Math.round(Txt.width(label, SMALL)) + 10, kx = m.x + m.colW - kw - 6;
				int kc = kind.equals("release") ? m.accent : kind.equals("beta") ? WARN : 0xFFE5484D;
				Draw.rounded(m.g, kx, m.y + 5, kw, 14, 3, Colors.alpha(kc, 0x30));
				Txt.center(m.g, label, kx + kw / 2f, m.y + 12, SMALL, kc);
				String count = downloads(v.downloads());
				Txt.draw(m.g, count, kx - 8 - Txt.width(count, SMALL), m.y + 12, SMALL, m.muted);
				if (mine) Icons.draw(m.g, "check", kx - 22 - Txt.width(count, SMALL), m.y + 8, 8, m.accent);
			}
			m.y += 27;
		}
	}

	/** A picture of the page, or a tile while it loads; a click follows its link. */
	void drawPicture(String file, int px, int py, int w, int h, String link) {
		if (py + h <= m.viewTop || py >= m.viewBottom) return;
		var tex = GameMods.picture(file);
		if (tex != null) m.g.texture(tex, px, py, w, h, w, h, 0xFFFFFFFF);
		else Draw.rounded(m.g, px, py, w, h, 3, m.track);
		if (link != null) {
			if (m.inside(px, py, w, h)) Draw.outline(m.g, px, py, w, h, Colors.alpha(m.accent, 0xA0));
			m.hit(px, py, w, h, f -> openLink(link), false);
		}
	}
}
