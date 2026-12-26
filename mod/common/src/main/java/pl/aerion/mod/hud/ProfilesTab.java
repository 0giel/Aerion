package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuData.*;
import static pl.aerion.mod.hud.MenuBase.*;
import static pl.aerion.mod.hud.MenuControls.*;
import static pl.aerion.mod.hud.MenuNav.*;
import static pl.aerion.mod.hud.MenuLayouts.*;
import static pl.aerion.mod.hud.AerionMenu.*;

import java.util.List;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Txt;

/** A page of the in-game menu: HUD profiles (switching, adding, sharing, keys). */
final class ProfilesTab implements MenuPage {
	private final AerionMenu m;

	ProfilesTab(AerionMenu m) {
		this.m = m;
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
	@Override
	public void draw() {
		HudConfig cfg = AerionClient.hud();
		String active = Profiles.active(cfg);
		List<String> names = Profiles.names(cfg);
		SetsCard.draw(m, cfg);
		m.beginCard(Lang.tr("aerion.nav.profiles"));
		for (String name : names) {
			m.beginRow("profile:" + name);
			boolean on = name.equals(active);
			Icons.draw(m.g, "packs", m.x, m.y + 3, 10, on ? m.accent : m.muted);
			Txt.draw(m.g, ellipsize(name, m.colW - 90), m.x + 15, m.y + ROW / 2f, TEXT, m.text);
			String servers = Profiles.servers(cfg, name);
			int right = m.x + m.colW;
			if (on) {
				String inUse = Lang.tr("aerion.profile.inUse");
				Txt.draw(m.g, inUse, right - Txt.width(inUse, SMALL), m.y + ROW / 2f, SMALL, m.accent);
			} else {
				String use = Lang.tr("aerion.profile.use");
				int w = Math.round(Txt.width(use, SMALL)) + 14;
				m.smallButton(right - w, m.y + 2, w, ROW - 4, use, false, () -> {
					m.commitField();
					Profiles.switchTo(cfg, name);
				});
			}
			m.y += ROW;
			if (!servers.isEmpty()) {
				Txt.draw(m.g, ellipsize(servers, m.colW - 20), m.x + 15, m.y + 2, SMALL, m.muted);
				m.y += 8;
			}
			m.endRow();
		}
		String add = "+ " + Lang.tr("aerion.profile.addLong");
		m.button(m.x, m.y, Math.round(Txt.width(add, TEXT)) + 20, 15, add, false, () -> {
			m.commitField();
			Profiles.add(cfg);
		});
		m.y += 21;
		m.endCard();

		SetsCard.drawUsed(m, cfg);

		m.beginCard(Lang.tr("aerion.profile.settings").replace("{}", active));
		m.textRow("name", Lang.tr("aerion.profile.name"), active, "", v -> Profiles.rename(cfg, Profiles.active(cfg), v));
		// Its own key: pressed in game, this profile comes in.
		m.beginRow("profileKey");
		Txt.draw(m.g, Lang.tr("aerion.profile.key"), m.x, m.y + ROW / 2f, TEXT, m.text);
		boolean listening = active.equals(m.capturingProfile);
		String bound = Profiles.key(cfg, active);
		String keyLabel = listening ? Lang.tr("aerion.profile.keyPress") : bound.isEmpty() ? Lang.tr("aerion.profile.keyNone") : keyName(bound);
		int kw = Math.min(m.colW / 2, Math.round(Txt.width(keyLabel, SMALL)) + 16);
		m.button(m.x + m.colW - kw, m.y + 1, kw, ROW - 2, ellipsize(keyLabel, kw - 6, SMALL), listening, () -> m.capturingProfile = listening ? null : active);
		m.y += ROW;
		m.endRow();
		// Send it to a friend, keep it in a file, or start another from it.
		m.beginRow("profileShare");
		m.y += 2;
		int bx = m.x;
		String[][] acts = {{"copy", "aerion.profile.copyCode"}, {"folder", "aerion.profile.saveFile"}, {"packs", "aerion.profile.clone"}};
		for (String[] a : acts) {
			String label = Lang.tr(a[1]);
			int w = Math.round(Txt.width(label, SMALL)) + 16;
			m.smallButton(bx, m.y, w, 14, label, false, () -> profileAction(cfg, active, a[0]));
			bx += w + 4;
		}
		m.y += 18;
		m.endRow();
		if (!profileSayFriend && profileSay != null && System.currentTimeMillis() - profileSayAt < 6000) m.note(profileSay);
		m.endCard();
		// A friend's profile: a code from the clipboard, or a file put in the profiles folder.
		m.beginCard(Lang.tr("aerion.profile.fromFriend"));
		m.beginRow("profileFromFriend");
		m.y += 2;
		String paste = Lang.tr("aerion.profile.pasteCode"), open = Lang.tr("aerion.profile.openFolder");
		int pw = Math.round(Txt.width(paste, SMALL)) + 16;
		m.smallButton(m.x, m.y, pw, 14, paste, true, () -> {
			String clip;
			try {
				clip = Minecraft.getInstance().keyboardHandler.getClipboard();
			} catch (RuntimeException e) {
				clip = "";
			}
			profileAdd(cfg, clip, null);
		});
		m.smallButton(m.x + pw + 4, m.y, Math.round(Txt.width(open, SMALL)) + 16, 14, open, false, () -> {
			try {
				java.nio.file.Files.createDirectories(Profiles.folder());
			} catch (java.io.IOException ignored) {
				// Opening still shows where it would be.
			}
			pl.aerion.mod.platform.Game.openPath(Profiles.folder());
		});
		m.y += 18;
		m.endRow();
		for (java.nio.file.Path f : Profiles.files()) {
			String file = f.getFileName().toString();
			m.beginRow("profileFile:" + file);
			Icons.draw(m.g, "folder", m.x, m.y + 3, 10, m.muted);
			String load = Lang.tr("aerion.profile.load");
			int lw = Math.round(Txt.width(load, SMALL)) + 14;
			Txt.draw(m.g, ellipsize(file.substring(0, file.length() - ".aerionhud".length()), m.colW - lw - 22), m.x + 15, m.y + ROW / 2f, TEXT, m.text);
			m.smallButton(m.x + m.colW - lw, m.y + 2, lw, ROW - 4, load, false, () -> profileAdd(cfg, null, f));
			m.y += ROW;
			m.endRow();
		}
		if (profileSayFriend && profileSay != null && System.currentTimeMillis() - profileSayAt < 6000) m.note(profileSay);
		m.note(Lang.tr("aerion.profile.filesHint"));
		m.endCard();
		m.beginCard(Lang.tr("aerion.profile.serversLabel"));
		m.note(Lang.tr("aerion.profile.serversHint"));
		for (String srv : Profiles.serverList(cfg, active)) {
			m.beginRow("server:" + srv);
			Icons.draw(m.g, "play", m.x, m.y + 3, 10, m.muted);
			Txt.draw(m.g, ellipsize(srv, m.colW - 40), m.x + 15, m.y + ROW / 2f, TEXT, m.text);
			m.iconButton(m.x + m.colW - 15, m.y + 1, 14, "close", () -> Profiles.removeServer(cfg, active, srv));
			m.y += ROW;
			m.endRow();
		}
		m.textRow("addServer", "+ " + Lang.tr("aerion.profile.addServer"), "", "pvp.serwer.pl", v -> Profiles.addServers(cfg, Profiles.active(cfg), v));
		String server = Profiles.server();
		if (server != null) {
			m.toggle(Lang.tr("aerion.profile.thisServer").replace("{}", server), Profiles.onServer(cfg, active, server), v -> Profiles.toggleServer(cfg, active));
		}
		m.endCard();
		if (names.size() > 1) {
			String del = Lang.tr("aerion.profile.delete");
			int w = Math.round(Txt.width(del, SMALL)) + 16;
			boolean over = m.inside(m.x, m.y, w, 14);
			Draw.rounded(m.g, m.x, m.y, w, 14, 3, over ? 0xFFE5484D : Colors.mix(m.control, 0xFFE5484D, 0.35f));
			Txt.center(m.g, del, m.x + w / 2f, m.y + 7, SMALL, 0xFFFFFFFF);
			m.hit(m.x, m.y, w, 14, f -> {
				m.fieldKey = null;
				Profiles.delete(cfg, active);
			}, false);
			m.y += 20;
		}
		m.note(Lang.tr("aerion.profile.keyHint"));
	}
}
