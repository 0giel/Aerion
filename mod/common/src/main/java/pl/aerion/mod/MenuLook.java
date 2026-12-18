package pl.aerion.mod;

import com.google.gson.JsonObject;
import pl.aerion.mod.hud.HudConfig;

/**
 * Which parts of the game's menus follow the launcher theme (hud.json "features.menus", the
 * "Game look" page): the themed buttons and sliders, the themed menu background, and the player
 * with the "Host a world" button on the title screen, each on unless switched off; and the
 * parts beyond the menus ({@link GameLook}), each off until switched on.
 */
public final class MenuLook {
	private MenuLook() {}

	/** The buttons' own colour ("#rrggbb"), or "theme" for the theme's accent. */
	private static String buttonColor = "theme";
	private static boolean buttons = true, background = true, player = true;
	/** The theme beyond the menus (hotbar, tooltips, chat, tabList): off until switched on. */
	private static java.util.Set<String> parts = java.util.Set.of();
	private static long at;

	private static void read() {
		long now = System.currentTimeMillis();
		if (now - at < 250) return;
		at = now;
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return;
		JsonObject f = cfg.feature("menus");
		buttons = !"lookBlocky".equals(look(f));
		buttonColor = HudConfig.opt(f, "buttonColor", "theme");
		background = !"0".equals(HudConfig.opt(f, "background", "1"));
		player = !"0".equals(HudConfig.opt(f, "player", "1"));
		java.util.Set<String> on = new java.util.HashSet<>();
		for (String p : PARTS) if ("1".equals(HudConfig.opt(f, p, "0"))) on.add(p);
		parts = on;
	}

	/** The parts of the game beyond the menus that can follow the theme. */
	public static final String[] PARTS = {"hotbar", "tooltips", "chat", "tabList"};

	/** Whether that part ({@link #PARTS}) follows the theme. */
	public static boolean part(String name) {
		read();
		return parts.contains(name);
	}

	/** Whether a title screen button ("realms", "icons") was hidden by the player. */
	public static boolean hidden(String name) {
		pl.aerion.mod.hud.HudConfig cfg = AerionClient.hud();
		if (cfg == null) return false;
		return "0".equals(HudConfig.opt(cfg.feature("menus"), "show." + name, "1"));
	}

	/**
	 * The menu look (menus feature, `look`): theme, glass, solid, vanilla (`lookBlocky`) or neon. It
	 * styles the Aerion menu and the game's buttons alike; with vanilla the buttons are the game's
	 * own. Before the look was one choice, "buttons" off meant the game's buttons: kept as vanilla
	 * until a look is picked.
	 */
	public static String look() {
		HudConfig cfg = AerionClient.hud();
		return cfg == null ? "lookTheme" : look(cfg.feature("menus"));
	}

	private static String look(JsonObject f) {
		String look = HudConfig.opt(f, "look", "");
		if (!look.isEmpty()) return look;
		return "0".equals(HudConfig.opt(f, "buttons", "1")) ? "lookBlocky" : "lookTheme";
	}

	/** Reads the settings again at the next question (right after one was changed). */
	public static void refresh() {
		at = 0;
	}

	public static String buttonColor() {
		read();
		return buttonColor;
	}

	public static boolean buttons() {
		read();
		return buttons;
	}

	public static boolean background() {
		read();
		return background;
	}

	public static boolean player() {
		read();
		return player;
	}
}
