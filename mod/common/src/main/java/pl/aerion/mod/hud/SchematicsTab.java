package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuData.*;
import static pl.aerion.mod.hud.MenuBase.*;
import static pl.aerion.mod.hud.MenuControls.*;
import static pl.aerion.mod.hud.MenuModulePages.*;
import static pl.aerion.mod.hud.MenuMods.*;
import static pl.aerion.mod.hud.MenuNav.*;
import static pl.aerion.mod.hud.MenuLayouts.*;
import static pl.aerion.mod.hud.AerionMenu.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Txt;

/** A page of the in-game menu: schematics. */
final class SchematicsTab {
	private final AerionMenu m;

	SchematicsTab(AerionMenu m) {
		this.m = m;
	}

	/** What the schematics page last said (added, deleted, Litematica didn't open) and when. */
	String schematicsSay;
	long schematicsSayAt;

	void schematicsSay(String s) {
		schematicsSay = s;
		schematicsSayAt = System.currentTimeMillis();
	}

	void draw() {
		List<pl.aerion.mod.features.Schematics.Item> all = pl.aerion.mod.features.Schematics.list();
		m.beginCard(null);
		if (pl.aerion.mod.features.Schematics.litematica()) {
			m.description(Lang.tr("aerion.schematics.howTo"));
			String load = Lang.tr("aerion.schematics.load");
			m.button(m.x, m.y, Math.round(Txt.width(load, TEXT)) + 20, 15, load, true, () -> {
				if (!pl.aerion.mod.features.Schematics.openLitematica()) schematicsSay(Lang.tr("aerion.schematics.loadFailed"));
			});
			m.y += 19;
		} else {
			m.description(Lang.tr("aerion.schematics.needMod"));
			if (pl.aerion.mod.features.GameMods.available()) {
				String find = Lang.tr("aerion.schematics.findMod");
				m.button(m.x, m.y, Math.round(Txt.width(find, TEXT)) + 20, 15, find, true, () -> {
					boolean panel = liveSection != null;
					m.go(Section.ADD, null);
					if (panel) liveSection = Section.ADD;
					pl.aerion.mod.features.GameMods.kind = pl.aerion.mod.features.GameMods.MOD;
					addInstalled = false;
					m.query = "Litematica";
				});
				m.y += 19;
			}
		}
		m.endCard();
		String open = Lang.tr("aerion.schematics.openFolder");
		int openW = Math.round(Txt.width(open, SMALL)) + 12;
		m.smallButton(m.x, m.y, openW, 13, open, false, () -> pl.aerion.mod.features.Schematics.open(null));
		Txt.draw(m.g, ellipsize(Lang.tr("aerion.schematics.drop"), m.colW - openW - 8, SMALL), m.x + openW + 6, m.y + 6.5f, SMALL, m.muted);
		m.y += 17;
		if (schematicsSay != null && System.currentTimeMillis() - schematicsSayAt < 5000) m.note(schematicsSay);
		if (all.isEmpty()) {
			m.note(Lang.tr("aerion.schematics.empty"));
			return;
		}
		// Typing goes straight into the search box.
		boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
		Draw.control(m.g, m.x, m.y, m.colW, 13, 2, m.line, m.tile);
		Icons.draw(m.g, "search", m.x + 3, m.y + 2.5f, 8, m.muted);
		String count = Lang.tr("aerion.schematics.count").replace("{}", String.valueOf(all.size()));
		if (m.query.isEmpty()) Txt.draw(m.g, Lang.tr("aerion.schematics.search"), m.x + 14, m.y + 6.5f, SMALL, m.muted);
		else Txt.draw(m.g, m.query + (blink ? "|" : ""), m.x + 14, m.y + 6.5f, SMALL, m.text);
		Txt.draw(m.g, count, m.x + m.colW - 4 - Txt.width(count, SMALL), m.y + 6.5f, SMALL, m.muted);
		m.y += 17;
		String q = m.query.trim().toLowerCase(Locale.ROOT);
		List<pl.aerion.mod.features.Schematics.Item> shown = new ArrayList<>();
		for (var i : all) if (q.isEmpty() || i.path.toLowerCase(Locale.ROOT).contains(q)) shown.add(i);
		if (shown.isEmpty()) {
			m.note(Lang.tr("aerion.schematics.noMatch"));
			return;
		}
		m.beginCard(null);
		for (var i : shown) schematicRow(i);
		m.endCard();
	}

	void schematicRow(pl.aerion.mod.features.Schematics.Item i) {
		String key = "schem:" + i.path;
		m.beginRow(key);
		int rowY = m.y, right = m.x + m.colW, rh = ROW + 8;
		Icons.draw(m.g, "schematics", m.x, rowY + 7, 10, m.muted);
		String meta = (i.folder().isEmpty() ? "" : i.folder() + "  \u00b7  ") + size(i.size) + "  \u00b7  " + ago(i.modified);
		if (key.equals(m.removing)) {
			String sure = Lang.tr("aerion.add.sure");
			int w = Math.round(Txt.width(sure, SMALL)) + 14, bx = right - w;
			Txt.draw(m.g, ellipsize(i.name(), bx - m.x - 20, TEXT), m.x + 15, rowY + 7, TEXT, m.text);
			boolean over = m.inside(bx, rowY + 5, w, 14);
			Draw.rounded(m.g, bx, rowY + 5, w, 14, 3, over ? 0xFFE5484D : Colors.mix(m.control, 0xFFE5484D, 0.6f));
			Txt.center(m.g, sure, bx + w / 2f, rowY + 12, SMALL, 0xFFFFFFFF);
			m.hit(bx, rowY + 5, w, 14, f -> {
				m.removing = null;
				if (pl.aerion.mod.features.Schematics.delete(i)) schematicsSay(Lang.tr("aerion.schematics.deleted").replace("{}", i.name()));
			}, false);
			// A click anywhere else on the row keeps it.
			m.hit(m.x, rowY, m.colW, rh, f -> m.removing = null, false);
		} else {
			String ext = "." + i.extension();
			float extW = Txt.width(ext, SMALL);
			int textW = Math.round(m.colW - 56 - extW);
			Txt.draw(m.g, ellipsize(i.name(), textW, TEXT), m.x + 15, rowY + 7, TEXT, m.text);
			Txt.draw(m.g, ellipsize(meta, textW, SMALL), m.x + 15, rowY + 17, SMALL, m.muted);
			Txt.draw(m.g, ext, right - 38 - extW, rowY + rh / 2f, SMALL, m.muted);
			m.iconButton(right - 33, rowY + 5, 14, "folder", () -> pl.aerion.mod.features.Schematics.open(i));
			m.iconButton(right - 15, rowY + 5, 14, "trash", () -> m.removing = key);
		}
		m.y += rh;
		m.endRow();
	}
}
