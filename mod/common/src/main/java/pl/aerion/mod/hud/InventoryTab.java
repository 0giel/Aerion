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
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Txt;

/** A page of the in-game menu: the inventory's colours. */
final class InventoryTab {
	private final AerionMenu m;

	InventoryTab(AerionMenu m) {
		this.m = m;
	}

	/** The inventory's colours, with a preview of an inventory in them on top. */
	void draw() {
		HudConfig cfg = AerionClient.hud();
		JsonObject inv = cfg.feature("inventory");
		m.beginCard(Lang.tr("aerion.sec.preview"));
		inventoryPreview();
		m.endCard();
		m.beginCard(Lang.tr("aerion.feature.inventory"));
		m.toggle(Lang.tr("aerion.panel.enabled"), HudConfig.bool(inv, "enabled", true), v -> inv.addProperty("enabled", v));
		for (Option o : OPTIONS.get("inventory")) m.option(inv, o, "inventory");
		m.note(Lang.tr("aerion.desc.inventory"));
		m.endCard();
	}

	/**
	 * A small inventory in the colours set below, drawn like the game's: the panel with its light
	 * and dark edges, a title, three rows of slots and the hotbar, a few items in them.
	 */
	void inventoryPreview() {
		m.beginRow("inventoryPreview");
		int[] r = pl.aerion.mod.Containers.previewRamp();
		int out = r[0], d2 = r[1], d1 = r[2], slot = r[3], panel = r[4], hi = r[5];
		int cell = 18, pw = 9 * cell + 14, ph = 17 + 3 * cell + 4 + cell + 7;
		int px = m.x + Math.max(0, (m.colW - pw) / 2), py = m.y + 2;
		// The edge: black outside, light at the top and left, dark at the bottom and right.
		m.g.fill(px + 1, py, px + pw - 1, py + 1, out);
		m.g.fill(px + 1, py + ph - 1, px + pw - 1, py + ph, out);
		m.g.fill(px, py + 1, px + 1, py + ph - 1, out);
		m.g.fill(px + pw - 1, py + 1, px + pw, py + ph - 1, out);
		m.g.fill(px + 1, py + 1, px + pw - 2, py + 3, hi);
		m.g.fill(px + 1, py + 3, px + 3, py + ph - 2, hi);
		m.g.fill(px + 3, py + ph - 3, px + pw - 1, py + ph - 1, d1);
		m.g.fill(px + pw - 3, py + 2, px + pw - 1, py + ph - 3, d1);
		m.g.fill(px + 3, py + 3, px + pw - 3, py + ph - 3, panel);
		Txt.draw(m.g, Lang.tr("aerion.nav.inventory"), px + 8, py + 10, SMALL, 0xFF000000 | pl.aerion.mod.Containers.previewText());
		int sx = px + 7, sy = py + 17, k = 0;
		for (int row = 0; row < 4; row++) {
			int ry = sy + row * cell + (row == 3 ? 4 : 0);
			for (int c = 0; c < 9; c++) {
				int cx = sx + c * cell;
				m.g.fill(cx, ry, cx + 17, ry + 1, d2);
				m.g.fill(cx, ry + 1, cx + 1, ry + 17, d2);
				m.g.fill(cx + 1, ry + 17, cx + 18, ry + 18, hi);
				m.g.fill(cx + 17, ry + 1, cx + 18, ry + 17, hi);
				m.g.fill(cx + 1, ry + 1, cx + 17, ry + 17, slot);
				// A few items: the hotbar's first ones, two in the rows above.
				net.minecraft.world.item.ItemStack[] items = previewItems();
				net.minecraft.world.item.ItemStack item = row == 3 && c < 5 ? items[c] : row == 0 && c == 2 ? items[5] : row == 1 && c == 6 ? items[6] : null;
				if (item != null) m.g.item(item, cx + 1, ry + 1);
			}
		}
		m.y += ph + 6;
		m.endRow();
	}
}
