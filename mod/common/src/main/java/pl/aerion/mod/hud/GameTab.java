package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuData.*;
import static pl.aerion.mod.hud.MenuBase.*;
import static pl.aerion.mod.hud.MenuControls.*;
import static pl.aerion.mod.hud.MenuNav.*;
import static pl.aerion.mod.hud.MenuLayouts.*;
import static pl.aerion.mod.hud.AerionMenu.*;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Lang;
import pl.aerion.mod.features.Features;

/** A page of the in-game menu: the game's own screens (look, inventory, pictures for the menu). */
final class GameTab implements MenuPage {
	private final AerionMenu m;

	GameTab(AerionMenu m) {
		this.m = m;
	}

	/** A picture for the menu, taken now or with a key. */
	void shotRows() {
		if (Minecraft.getInstance().level != null) {
			m.beginRow("menuShotNow");
			int w = (m.colW - 4) / 2;
			m.button(m.x, m.y, w, ROW, Lang.tr("aerion.menuShot.take"), false, () -> pl.aerion.mod.MenuShots.ask(false));
			m.button(m.x + w + 4, m.y, m.colW - w - 4, ROW, Lang.tr("aerion.menuShot.takePanorama"), false, () -> pl.aerion.mod.MenuShots.ask(true));
			m.y += ROW + 2;
			m.endRow();
		}
		m.keysTab.keyRow(Lang.tr("key.aerion.menuShot"), Features.key("menuShot"));
		m.note(Lang.tr("aerion.hint.picture"));
	}

	/** What the game's own screens look like: themed buttons, background and player, and the inventory. */
	@Override
	public void draw() {
		HudConfig cfg = AerionClient.hud();
		m.lookTab.themePicker();
		JsonObject menus = cfg.feature("menus");
		// Three cards, each about one thing: Aerion's own menu, the title screen, the game's parts.
		String card = null;
		for (Option o : OPTIONS.get("menus")) {
			String group = menusCard(o.key);
			if (!group.equals(card)) {
				card = group;
				// Only the menu's look is left of its card here: the rest is on the Settings page.
				m.beginCard(Lang.tr("aerion.sec." + (group.equals("aerionMenu") ? "menuStyle" : group)));
			}
			if (!backgroundUses(menus, o.key) || menuSetting(o.key) || !o.relevant(OPTIONS.get("menus"), other -> HudConfig.opt(menus, other.key, other.def))) continue;
			m.moduleTab.option(menus, o, "menus");
			if (o.key.equals("scene")) shotRows();
		}
		m.note(Lang.tr("aerion.hint.menus"));
		m.endCard();
	}
}
