package pl.aerion.mod.hud;

import java.util.List;
import pl.aerion.mod.hud.MenuBase.Section;

/**
 * The islands layout's menu: the menu's many sections gathered into a few places, each with its
 * sections as tabs. A new section is added to one of these places and shows up by itself
 * ({@code PlaceTest} fails for one that was forgotten).
 *
 * @param icon the place's icon in the menu
 * @param label the key of its name (short: it stands under the icon)
 */
record Place(String icon, String label, List<Section> sections) {
	private static Place of(String icon, String label, Section... sections) {
		return new Place(icon, label, List.of(sections));
	}

	/** In the menu's order. */
	static final List<Place> ALL = List.of(
			of("fps", "aerion.live.tab.hud", Section.HUD, Section.PROFILES),
			of("features", "aerion.live.tab.game", Section.FEATURES),
			of("look", "aerion.live.tab.look", Section.LOOK, Section.GAME, Section.INVENTORY),
			of("skinLayers", "aerion.islands.skin", Section.SKINS),
			of("friends", "aerion.nav.friends", Section.FRIENDS),
			of("waypoints", "aerion.live.group.world", Section.SOUNDS, Section.WAYPOINTS, Section.SCHEMATICS),
			of("addMods", "aerion.live.group.extras", Section.ADD, Section.CLOUD, Section.MIRRORS),
			of("settings", "aerion.nav.settings", Section.SETTINGS, Section.KEYS));

	/** The place a section is in (the start page is the first place: this layout has none). */
	static Place with(Section section) {
		for (Place p : ALL) if (p.sections.contains(section)) return p;
		return ALL.get(0);
	}
}
