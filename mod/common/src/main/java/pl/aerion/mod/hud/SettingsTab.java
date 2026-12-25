package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuData.*;
import static pl.aerion.mod.hud.MenuBase.*;
import static pl.aerion.mod.hud.MenuControls.*;
import static pl.aerion.mod.hud.MenuNav.*;
import static pl.aerion.mod.hud.MenuLayouts.*;
import static pl.aerion.mod.hud.AerionMenu.*;

import com.google.gson.JsonObject;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Lang;

/** A page of the in-game menu: Aerion's own settings. */
final class SettingsTab implements MenuPage {
	private final AerionMenu m;

	SettingsTab(AerionMenu m) {
		this.m = m;
	}

	/**
	 * Aerion's own settings in one place: how the menu opens and sounds, then the first setup
	 * again and the keys. The looks stay on the game look page.
	 */
	/** Which card of the Settings page a menu option is on. */
	static String settingsCard(String key) {
		return switch (key) {
			case "layout", "side", "scale", "panel" -> "menuWindow";
			case "openAnim", "animSpeed" -> "menuOpen";
			case "sounds", "soundVolume" -> "menuSounds";
			case "onlyUsed" -> "performance";
			default -> "behavior";
		};
	}

	/** Settings of another menu layout or background change nothing, so they aren't shown. */
	private static boolean shown(JsonObject menus, String key) {
		return key.equals("side") ? MenuBase.islandLayout() : backgroundUses(menus, key);
	}

	@Override
	public void draw() {
		JsonObject menus = AerionClient.hud().feature("menus");
		// One small card per thing: the window, how it opens, its sounds, what it does, loading.
		for (String card : new String[] {"menuWindow", "menuOpen", "menuSounds", "behavior", "performance"}) {
			m.beginCard(Lang.tr("aerion.sec." + card));
			for (Option o : OPTIONS.get("menus")) {
				if (menuSetting(o.key) && settingsCard(o.key).equals(card) && shown(menus, o.key)) m.moduleTab.option(menus, o, "menus");
			}
			m.endCard();
		}
		m.beginCard(Lang.tr("aerion.sec.general"));
		m.beginRow("settingsMore");
		int w = (m.colW - 4) / 2;
		m.button(m.x, m.y, w, ROW, Lang.tr("aerion.setup.again"), false, GuidePage::open);
		m.button(m.x + w + 4, m.y, m.colW - w - 4, ROW, Lang.tr("aerion.nav.keys"), false, () -> {
			m.go(Section.KEYS, null);
			// In the live panel the keys open beside the list, where these settings were.
			if (liveSection != null) liveSection = Section.KEYS;
		});
		m.y += ROW + 2;
		m.endRow();
		m.note(Lang.tr("aerion.hint.settingsMore"));
		m.endCard();
	}
}
