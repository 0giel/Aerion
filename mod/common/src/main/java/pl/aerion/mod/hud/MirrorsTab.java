package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuData.*;
import static pl.aerion.mod.hud.MenuBase.*;
import static pl.aerion.mod.hud.MenuControls.*;
import static pl.aerion.mod.hud.MenuModulePages.*;
import static pl.aerion.mod.hud.MenuMods.*;
import static pl.aerion.mod.hud.MenuNav.*;
import static pl.aerion.mod.hud.MenuLayouts.*;
import static pl.aerion.mod.hud.AerionMenu.*;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Features;

/** A page of the in-game menu: the computer's windows in the world. */
final class MirrorsTab {
	private final AerionMenu m;

	MirrorsTab(AerionMenu m) {
		this.m = m;
	}

	/** Windows of the computer in the world: hanging them, laying them out, settings and keys. */
	void draw() {
		HudConfig cfg = AerionClient.hud();
		JsonObject f = cfg.feature("mirrors");
		m.beginCard(null);
		m.toggle(Lang.tr("aerion.mirrors.enable"), HudConfig.bool(f, "enabled", false), v -> f.addProperty("enabled", v));
		// Others' windows can be turned off whether or not this player hangs any.
		m.toggle(Lang.tr("aerion.opt.mirrors.others"), !"0".equals(HudConfig.opt(f, "others", "1")), v -> setOption(f, "others", v ? "1" : "0"));
		m.endCard();
		var player = Minecraft.getInstance().player;
		if (player != null) {
			String hang = Lang.tr("aerion.mirrors.hangButton"), arrange = Lang.tr("aerion.mirrors.arrange");
			String hide = Lang.tr(pl.aerion.screens.client.Mirrors.hidden() ? "aerion.mirrors.show" : "aerion.mirrors.hide");
			int bx = m.x, hw = Math.round(Txt.width(hang, TEXT)) + 20, aw = Math.round(Txt.width(arrange, TEXT)) + 20;
			m.button(bx, m.y, hw, 15, hang, true, () -> {
				f.addProperty("enabled", true);
				m.touch();
				Page.go(new pl.aerion.mod.mirror.MirrorsPage());
			});
			m.button(bx + hw + 6, m.y, aw, 15, arrange, false, pl.aerion.screens.client.Mirrors::arrange);
			m.button(bx + hw + aw + 12, m.y, Math.round(Txt.width(hide, TEXT)) + 20, 15, hide, false, pl.aerion.screens.client.Mirrors::toggleHidden);
			m.y += 19;
			List<pl.aerion.screens.client.Mirrors.Panel> panels = pl.aerion.screens.client.Mirrors.all();
			if (panels.isEmpty()) {
				m.note(Lang.tr("aerion.mirrors.empty"));
			} else {
				m.beginCard(Lang.tr("aerion.mirrors.panels"));
				for (pl.aerion.screens.client.Mirrors.Panel p : new ArrayList<>(panels)) mirrorRow(p);
				m.endCard();
				if (panels.stream().anyMatch(p -> p.shared)) m.note(Lang.tr(pl.aerion.screens.client.ScreenShare.supported() ? "aerion.share.ok" : "aerion.share.unsupported"));
				if (panels.stream().anyMatch(p -> p.shared)) whoWatches(player.getName().getString());
			}
		}
		m.beginCard(Lang.tr("aerion.sec.settings"));
		for (Option o : OPTIONS.get("mirrors")) m.option(f, o, "mirrors");
		m.endCard();
		m.beginCard(Lang.tr("aerion.nav.keys"));
		m.keysTab.keyRow(Lang.tr("key.aerion.mirrors"), Features.key("mirrors"));
		m.keysTab.keyRow(Lang.tr("key.aerion.mirrorGrab"), Features.key("mirrorGrab"));
		m.keysTab.keyRow(Lang.tr("key.aerion.mirrorType"), Features.key("mirrorType"));
		m.keysTab.keyRow(Lang.tr("key.aerion.mirrorArrange"), Features.key("mirrorArrange"));
		m.keysTab.keyRow(Lang.tr("key.aerion.mirrorHide"), Features.key("mirrorHide"));
		m.endCard();
		m.note(Lang.tr("aerion.mirrors.keys"));
	}

	/** Who may see the shared windows on this server: everyone, or the players ticked. */
	void whoWatches(String self) {
		var allow = pl.aerion.screens.client.Mirrors.allow();
		m.beginCard(Lang.tr("aerion.share.who"));
		m.choiceRow(Lang.tr("aerion.share.whoLabel"), new String[] {"all", "list"}, new String[] {Lang.tr("aerion.share.everyone"), Lang.tr("aerion.share.chosen")},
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
			if (names.isEmpty()) m.note(Lang.tr("aerion.share.nobody"));
			for (String n : names) {
				boolean on = allow.names().stream().anyMatch(a -> a.equalsIgnoreCase(n));
				m.beginRow("allow:" + n);
				Txt.draw(m.g, ellipsize(n, m.colW - 140), m.x, m.y + ROW / 2f, TEXT, m.text);
				String label = Lang.tr(on ? "aerion.share.may" : "aerion.share.mayNot");
				int w = Math.round(Txt.width(label, SMALL)) + 14;
				m.smallButton(m.x + m.colW - w, m.y + 2, w, ROW - 4, label, on, () -> {
					List<String> next = new ArrayList<>(allow.names());
					if (on) next.removeIf(a -> a.equalsIgnoreCase(n));
					else next.add(n);
					pl.aerion.screens.client.Mirrors.setAllow(false, next);
				});
				m.y += ROW;
				m.endRow();
			}
			// Anyone by name, also players not here now.
			m.textRow("allowAdd", Lang.tr("aerion.share.add"), "", Lang.tr("aerion.share.addHint"), typed -> {
				String n = typed.trim();
				if (n.matches("[A-Za-z0-9_]{1,16}") && allow.names().stream().noneMatch(a -> a.equalsIgnoreCase(n))) {
					List<String> next = new ArrayList<>(allow.names());
					next.add(n);
					pl.aerion.screens.client.Mirrors.setAllow(false, next);
				}
			});
			// The server checks names only: on servers without account checks a name proves nothing.
			m.note(Lang.tr("aerion.share.offline"));
		}
		m.endCard();
	}

	void mirrorRow(pl.aerion.screens.client.Mirrors.Panel p) {
		m.beginRow("mirror" + System.identityHashCode(p));
		String remove = Lang.tr("aerion.mirrors.remove"), shape = Lang.tr(p.curved ? "aerion.choice.curve" : "aerion.choice.straight");
		String pin = Lang.tr("aerion.mirrors.pin");
		int rw = Math.round(Txt.width(remove, SMALL)) + 12, sw = Math.round(Txt.width(shape, SMALL)) + 12, pw = Math.round(Txt.width(pin, SMALL)) + 12;
		int bx = m.x + m.colW - rw;
		m.smallButton(bx, m.y + 2, rw, ROW - 4, remove, false, () -> pl.aerion.screens.client.Mirrors.remove(p));
		bx -= sw + 3;
		m.smallButton(bx, m.y + 2, sw, ROW - 4, shape, false, () -> {
			p.curved = !p.curved;
			pl.aerion.screens.client.Mirrors.save();
		});
		bx -= pw + 3;
		m.smallButton(bx, m.y + 2, pw, ROW - 4, pin, p.pinned, () -> pl.aerion.screens.client.Mirrors.togglePin(p));
		// Shared with the players nearby (on a server with the Aerion Screens mod).
		String share = Lang.tr(p.shared ? "aerion.share.on" : "aerion.share.off");
		int shw = Math.round(Txt.width(share, SMALL)) + 12;
		bx -= shw + 3;
		m.smallButton(bx, m.y + 2, shw, ROW - 4, share, p.shared, () -> pl.aerion.screens.client.Mirrors.toggleShare(p));
		bx -= 19;
		m.smallButton(bx, m.y + 2, 16, ROW - 4, "+", false, () -> pl.aerion.screens.client.Mirrors.resize(p, 1.15f));
		bx -= 19;
		m.smallButton(bx, m.y + 2, 16, ROW - 4, "-", false, () -> pl.aerion.screens.client.Mirrors.resize(p, 1 / 1.15f));
		Txt.draw(m.g, ellipsize(p.title, bx - m.x - 8), m.x, m.y + ROW / 2f, TEXT, m.text);
		m.y += ROW;
		m.endRow();
	}
}
