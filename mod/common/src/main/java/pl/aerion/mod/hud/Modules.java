package pl.aerion.mod.hud;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import pl.aerion.mod.hud.MenuData.Option;

/**
 * Every HUD module and every game feature, each described once: its id, its group in the menu,
 * what hud.json holds for it until the launcher writes one, and its options. The menu's groups,
 * the key list, the defaults and the options pages are all read from here.
 *
 * <p>To add a HUD module: one {@code hud(...)} line in its group below, its drawing in
 * {@link HudModules}, its texts in {@code Lang} ({@code aerion.module.<id>}, {@code aerion.desc.<id>},
 * {@code key.aerion.module.<id>}, {@code aerion.opt.<id>.<option>}) and the same defaults in the
 * launcher ({@code aerion_mod/hud.rs}, {@code src/lib/hud/modules.ts}). A game feature: one
 * {@code feature(...)} line, its code, its texts. See docs/DEVELOPING.md.
 *
 * <p>Pure data: Features reads the ids while the game is still building its options, so nothing
 * here may touch Minecraft.
 */
public final class Modules {
	private Modules() {}

	/** A HUD module; {@code x}/{@code y} are per-mille of the free space (see {@link HudConfig}). */
	record HudModule(String id, String group, boolean on, int x, int y, List<Option> options) {}

	/**
	 * A game feature, or (with no group) a setting kept with the features in hud.json. {@code
	 * defaults} is its hud.json object in lenient JSON, or null when Aerion writes none.
	 */
	record Feature(String id, String group, String defaults, List<Option> options) {}

	static final String ON = "{enabled:true}", OFF = "{enabled:false}";

	/** The clock's date formats (the option holds the pattern itself). */
	static final List<String> DATE_FORMATS = List.of("dd.MM.yyyy", "dd-MM-yyyy", "dd/MM/yyyy", "MM/dd/yyyy", "yyyy-MM-dd", "d MMM yyyy", "EEE d MMM");

	/** What a quick wheel slot can do besides a module, a feature or a command. */
	public static final List<String> WHEEL_ACTIONS = List.of("none", "fullbright", "hitboxes", "chunkBorders", "lightLevels", "perspective", "waypoint", "map",
			"profile", "mirrors", "streamer", "stopwatch", "stopwatchMode", "packSet", "menuShot");

	/** The wheel actions as the slot options' choices. */
	private static final String[] W = WHEEL_ACTIONS.toArray(new String[0]);

	/** The clock's date formats, each shown as today's date written that way. */
	private static Option dateFormats() {
		String[] values = DATE_FORMATS.toArray(new String[0]), labels = new String[values.length];
		java.time.LocalDate today = java.time.LocalDate.now();
		for (int i = 0; i < values.length; i++) labels[i] = today.format(java.time.format.DateTimeFormatter.ofPattern(values[i]));
		return new Option("dateFormat", values[0], values, labels, 0, 0, false, 1, "");
	}

	private static HudModule hud(String id, String group, boolean on, int x, int y, Option... options) {
		return new HudModule(id, group, on, x, y, List.of(options));
	}

	private static Feature feature(String id, String group, String defaults, Option... options) {
		return new Feature(id, group, defaults, List.of(options));
	}

	/** A setting saved with the features but not shown as one (no tile, no group). */
	private static Feature setting(String id, String defaults, Option... options) {
		return new Feature(id, null, defaults, List.of(options));
	}

	/** The HUD tab's groups, in menu order; each module names one of them. */
	static final String[] HUD_GROUP_ORDER = {"perf", "time", "combat", "gear", "world", "screen"};

	/** The game tab's groups, in menu order. */
	static final String[] GAME_GROUP_ORDER = {"view", "control", "light", "effects", "players", "inventory", "talk", "tools"};

	/** Every HUD module, group by group in menu order. */
	static final List<HudModule> HUD = List.of(
			hud("fps", "perf", true, 8, 10,
					Option.format("{fps} FPS", "144 FPS", "FPS: {fps}", "FPS: 144", "[{fps} FPS]", "[144 FPS]", "{fps}", "144"),
					Option.toggle("low", false), Option.toggle("colored", false), Option.number("good", 60, 1, 360), Option.number("bad", 30, 1, 360), Option.select("show", "always", "always", "warn", "bad"),
					Option.colour("goodColor", "#55dd77"), Option.colour("fairColor", "#ffe25a"), Option.colour("badColor", "#ff5555")),
			hud("fpsGraph", "perf", false, 992, 700,
					Option.number("width", 100, 50, 200), Option.number("height", 40, 20, 80), Option.toggle("value", true), Option.toggle("low", false), Option.toggle("colored", true),
					Option.number("good", 60, 1, 360), Option.number("bad", 30, 1, 360),
					Option.colour("goodColor", "#55dd77"), Option.colour("fairColor", "#ffe25a"), Option.colour("badColor", "#ff5555")),
			hud("ping", "perf", false, 8, 390,
					Option.format("{ping} ms", "42 ms", "Ping: {ping}", "Ping: 42", "[{ping} ms]", "[42 ms]"),
					Option.toggle("colored", false), Option.number("good", 80, 1, 1000), Option.number("bad", 150, 1, 1000), Option.select("show", "always", "always", "warn", "bad"),
					Option.colour("goodColor", "#55dd77"), Option.colour("fairColor", "#ffe25a"), Option.colour("badColor", "#ff5555")),
			hud("memory", "perf", false, 8, 490,
					Option.format("{used}/{max} MB", "1840/6144 MB", "{percent}%", "30%", "RAM: {percent}%", "RAM: 30%"),
					Option.toggle("colored", false), Option.number("good", 70, 1, 100), Option.number("bad", 90, 1, 100), Option.select("show", "always", "always", "warn", "bad"),
					Option.colour("goodColor", "#55dd77"), Option.colour("fairColor", "#ffe25a"), Option.colour("badColor", "#ff5555")),
			hud("clock", "time", false, 700, 10,
					Option.toggle("h24", true), Option.toggle("seconds", false), Option.toggle("date", false), dateFormats()),
			hud("session", "time", false, 500, 170,
					Option.toggle("label", true)),
			hud("stopwatch", "time", false, 700, 90,
					Option.select("mode", "up", "up", "down"), Option.number("minutes", 5, 0, 120), Option.number("seconds", 0, 0, 59), Option.toggle("sound", true)),
			hud("day", "time", false, 500, 250,
					Option.toggle("time", true)),
			hud("cps", "combat", false, 8, 290,
					Option.format("{left} | {right} CPS", "9 | 4 CPS", "{left} CPS", "9 CPS", "CPS: {left}", "CPS: 9")),
			hud("keystrokes", "combat", false, 8, 760,
					Option.toggle("wasd", true), Option.toggle("mouse", true), Option.toggle("space", true), Option.toggle("cps", true),
					Option.number("keySize", 18, 12, 30), Option.colour("pressed", "accent")),
			hud("reach", "combat", false, 500, 620,
					Option.format("{reach} m", "3.12 m", "Reach: {reach}", "Reach: 3.12", "{reach}", "3.12"), Option.toggle("hideIdle", false)),
			hud("combo", "combat", false, 500, 680,
					Option.format("{combo} Combo", "3 Combo", "Combo: {combo}", "Combo: 3", "x{combo}", "x3"), Option.toggle("hideZero", true)),
			hud("cooldowns", "combat", false, 700, 560,
					Option.toggle("pearl", true), Option.toggle("chorus", true), Option.toggle("shield", true), Option.toggle("windCharge", true),
					Option.toggle("weapons", true), Option.toggle("other", true), Option.toggle("attack", false)),
			hud("armor", "gear", true, 992, 900,
					Option.select("layout", "vertical", "vertical", "horizontal"),
					Option.select("durability", "percent", "percent", "value", "none"),
					Option.toggle("colored", true), Option.toggle("hand", true), Option.toggle("offhand", false),
					Option.select("look", "plain", "plain", "vanilla"), Option.toggle("split", true), Option.toggle("bottles", true)),
			hud("armorWarn", "gear", false, 500, 330,
					Option.number("threshold", 15, 1, 60), Option.toggle("held", true), Option.toggle("sound", true), Option.toggle("blink", true)),
			hud("totems", "gear", false, 860, 900,
					Option.format("{count}", "2", "x{count}", "x2", "{count}x", "2x"),
					Option.toggle("icon", true), Option.toggle("hideZero", false), Option.toggle("warn", true)),
			hud("totemWarn", "gear", false, 500, 370,
					Option.number("seconds", 30, 0, 300), Option.toggle("owned", true), Option.toggle("sound", true), Option.toggle("blink", true)),
			hud("items", "gear", false, 860, 560,
					Option.format("{count}", "2", "x{count}", "x2", "{count}x", "2x"),
					Option.toggle("arrow", true), Option.toggle("pearl", true), Option.toggle("gapple", true), Option.toggle("rocket", true), Option.toggle("xp", true),
					Option.toggle("icon", true), Option.toggle("hideZero", true), Option.toggle("warn", true)),
			hud("potions", "gear", true, 992, 480,
					Option.toggle("icon", true), Option.number("iconSize", 12, 9, 18), Option.toggle("name", true), Option.toggle("level", true),
					Option.toggle("duration", true), Option.toggle("colors", true), Option.toggle("tintText", false), Option.toggle("blink", false),
					Option.toggle("hideVanilla", true)),
			hud("coords", "world", true, 8, 110,
					Option.toggle("direction", true), Option.toggle("decimals", false), Option.toggle("lines", false),
					Option.toggle("nether", false), Option.toggle("biome", false)),
			hud("direction", "world", false, 500, 10,
					Option.toggle("degrees", true)),
			hud("speed", "world", false, 8, 590,
					Option.format("{speed} m/s", "4.32 m/s", "{speed} b/s", "4.32 b/s", "{speed}", "4.32"),
					Option.toggle("decimals", true), Option.toggle("vertical", false)),
			hud("minimap", "world", false, 992, 10,
					Option.number("size", 80, 48, 160), Option.number("zoom", 1, 1, 4), Option.select("shape", "square", "square", "round"),
					Option.toggle("rotate", false), Option.toggle("smooth", true), Option.toggle("coords", true), Option.toggle("north", true), Option.number("refresh", 3, 1, 30)),
			hud("light", "world", false, 500, 90,
					Option.toggle("colored", true), Option.toggle("sky", false),
					Option.colour("goodColor", "#55dd77"), Option.colour("fairColor", "#ffe25a"), Option.colour("badColor", "#ff5555")),
			hud("blockInfo", "world", false, 300, 90,
					Option.toggle("state", false)),
			hud("horseStats", "world", false, 300, 130,
					Option.toggle("name", true), Option.toggle("score", true), Option.toggle("speed", true), Option.toggle("jump", true),
					Option.toggle("health", true), Option.toggle("strength", true), Option.toggle("bars", true), Option.toggle("colored", true),
					Option.toggle("ridden", true)),
			hud("death", "world", false, 8, 680,
					Option.toggle("distance", true)),
			hud("text", "screen", false, 500, 450),
			hud("server", "screen", false, 8, 200,
					Option.toggle("hideSingle", false)),
			hud("packs", "screen", false, 500, 410,
					Option.toggle("all", false), Option.toggle("hideEmpty", true)),
			hud("playerList", "screen", false, 992, 300,
					Option.number("max", 10, 1, 50), Option.toggle("ping", true), Option.toggle("dimension", false)),
			hud("bossbar", "screen", false, 500, 55,
					Option.toggle("hide", false)),
			hud("scoreboard", "screen", false, 1000, 500,
					Option.toggle("hide", false)),
			hud("chatbox", "screen", false, 0, 733,
					Option.toggle("hide", false)),
			hud("title", "screen", false, 500, 470,
					Option.toggle("hide", false)),
			hud("actionbar", "screen", false, 500, 770,
					Option.toggle("hide", false)),
			hud("toggles", "screen", true, 8, 960,
					Option.toggle("sprint", true), Option.toggle("sneak", true), Option.toggle("fullbright", true), Option.toggle("freelook", true)));

	/** Every game feature, group by group in menu order. */
	static final List<Feature> FEATURES = List.of(
			feature("zoom", "view", "{enabled:true,factor:4,smooth:true}"),
			feature("freelook", "view", "{enabled:false,hold:true}"),
			feature("perspective", "view", OFF,
					Option.toggle("hold", true), Option.select("view", "back", "back", "front")),
			feature("fovKey", "view", OFF,
					Option.number("fov", 110, 10, 170)),
			feature("fovLock", "view", OFF,
					Option.toggle("spyglass", true)),
			feature("crosshair", "view", OFF,
					Option.select("shape", "cross", "cross", "dot", "circle", "x"),
					Option.number("size", 8, 1, 30), Option.number("gap", 3, 0, 20), Option.number("thickness", 2, 1, 8),
					Option.colour("color", "#ffffff"), Option.toggle("outline", true), Option.toggle("dot", false),
					Option.toggle("target", false), Option.colour("targetColor", "#ff5555"), Option.toggle("attack", true),
					Option.toggle("level", false), Option.select("levelShape", "square", "square", "round", "ring", "line"),
					Option.number("levelSize", 3, 1, 12), Option.colour("levelColor", "#55ffff")),
			feature("hurtCam", "view", OFF,
					Option.number("strength", 50, 0, 200)),
			feature("overlays", "view", OFF,
					Option.number("fireDrop", 0, 0, 100), Option.number("fireOpacity", 90, 0, 100), Option.toggle("pumpkin", false), Option.toggle("snow", false),
					Option.toggle("water", false), Option.toggle("block", false), Option.toggle("vignette", false), Option.toggle("portal", false),
					Option.toggle("nausea", false), Option.toggle("spyglass", false), Option.toggle("totem", false),
					Option.colour("tint", "#ff0000"), Option.number("tintOpacity", 0, 0, 80), Option.toggle("lowHealth", false), Option.number("lowHealthAt", 6, 1, 19)),
			feature("heldItem", "view", OFF,
					Option.toggle("split", false), Option.number("scale", 100, 30, 150), Option.number("x", 0, -100, 100), Option.number("y", 0, -100, 100), Option.number("z", 0, -100, 100),
					Option.number("offScale", 100, 30, 150), Option.number("offX", 0, -100, 100), Option.number("offY", 0, -100, 100), Option.number("offZ", 0, -100, 100)),
			feature("oldAnimations", "view", OFF,
					Option.toggle("swordBlock", true), Option.toggle("noDip", true), Option.toggle("instantSneak", true)),
			feature("motionBlur", "view", OFF,
					Option.number("strength", 3, 1, 5)),
			feature("toggleSprint", "control", OFF),
			feature("toggleSneak", "control", OFF),
			feature("wheel", "control", OFF,
					Option.select("slot1", "fullbright", W), Option.select("slot2", "hitboxes", W), Option.select("slot3", "waypoint", W), Option.select("slot4", "map", W), Option.select("slot5", "perspective", W), Option.select("slot6", "streamer", W), Option.select("slot7", "none", W), Option.select("slot8", "none", W)),
			feature("hotkeys", "control", null),
			feature("quickMove", "control", ON,
					Option.toggle("drag", true), Option.toggle("wheel", true), Option.toggle("wheelInvert", false)),
			feature("fullbright", "light", OFF,
					Option.number("level", 1500, 100, 1500)),
			feature("lightLevels", "light", OFF,
					Option.toggle("spawnable", true), Option.select("mode", "block", "block", "combined"), Option.number("radius", 8, 2, 16), Option.number("maxLevel", 15, 0, 15),
					Option.number("scale", 100, 40, 300), Option.colour("lowColor", "#ff5555"), Option.colour("midColor", "#ffe25a"), Option.colour("highColor", "#55dd77")),
			feature("worldLook", "light", OFF,
					Option.toggle("fixTime", true), Option.number("hour", 12, 0, 23), Option.select("weather", "clear", "game", "clear", "rain", "thunder")),
			feature("worldColor", "light", OFF,
					Option.percent("level", 130, 0, 200, 10)),
			feature("fog", "light", OFF,
					Option.toggle("distance", true), Option.toggle("nether", false), Option.number("water", 200, 100, 400), Option.toggle("lava", false), Option.toggle("snow", false)),
			feature("chunkBorders", "light", OFF,
					Option.colour("color", "accent"), Option.percent("width", 100, 50, 500, 25), Option.toggle("grid", true), Option.percent("gridWidth", 100, 50, 500, 25)),
			feature("blockOutline", "light", OFF,
					Option.select("lines", "shape", "shape", "simple", "box"), Option.colour("color", "#ffffff"), Option.number("opacity", 100, 0, 100), Option.number("width", 2, 1, 8),
					Option.colour("fillColor", "accent"), Option.number("fill", 0, 0, 100)),
			feature("clearGlass", "light", OFF,
					Option.toggle("frame", true), Option.toggle("join", false), Option.toggle("stained", true)),
			feature("effects", "effects", OFF,
					Option.select("glint", "default", "default", "red", "gold", "green", "aqua", "blue", "pink", "white", "custom"),
					Option.colour("glintColor", "#a050ff"), Option.number("glintStrength", 100, 0, 200), Option.toggle("shinyPots", false), Option.number("particles", 100, 0, 100),
					Option.toggle("crits", false), Option.toggle("sharpness", false)),
			feature("particles", "effects", null),
			feature("itemPhysics", "effects", OFF,
					Option.number("spin", 100, 0, 300)),
			feature("hitColor", "effects", OFF,
					Option.number("opacity", 30, 0, 100), Option.toggle("split", false), Option.colour("color", "#55aaff"), Option.colour("playerColor", "#ff5555"), Option.colour("monsterColor", "#ffaa33"), Option.colour("otherColor", "#55aaff")),
			feature("hitboxes", "players", OFF,
					Option.colour("color", "#ffffff"), Option.toggle("reach", true), Option.colour("reachColor", "#ff5555"),
					Option.number("width", 2, 1, 6), Option.number("fill", 0, 0, 100), new Option("range", "512", null, null, 8, 512, false, 8, ""),
					Option.toggle("aim", false), Option.colour("aimColor", "#ffe25a"), Option.toggle("players", true), Option.toggle("mobs", true), Option.toggle("others", false), Option.toggle("look", false)),
			feature("nameTags", "players", OFF,
					Option.colour("color", "#ffffff"), Option.toggle("recolor", false), Option.colour("backgroundColor", "#000000"), Option.number("background", 25, 0, 100), Option.number("scale", 100, 50, 200), Option.toggle("shadow", false)),
			feature("ownName", "players", OFF),
			feature("skinLayers", "players", OFF,
					Option.toggle("head", true), Option.toggle("body", true), Option.toggle("arms", true), Option.toggle("legs", true), Option.toggle("firstPerson", true),
					Option.number("thickness", 50, 10, 100), Option.number("distance", 24, 4, 64)),
			feature("tntTimer", "players", OFF,
					Option.toggle("fade", true), Option.colour("startColor", "#55ff55"), Option.colour("midColor", "#ffe25a"), Option.colour("endColor", "#ff4040"), Option.percent("scale", 100, 50, 300, 10)),
			feature("invSearch", "inventory", ON,
					Option.toggle("remember", true), Option.toggle("dim", true)),
			feature("shulkerPreview", "inventory", ON,
					Option.toggle("withKey", true)),
			feature("tooltips", "inventory", ON,
					Option.toggle("durability", true), Option.toggle("maps", true), Option.toggle("books", true), Option.toggle("bookPages", true), Option.number("bookLines", 14, 3, 14), Option.toggle("scroll", true)),
			feature("food", "inventory", ON,
					Option.toggle("saturation", true), Option.toggle("preview", true), Option.toggle("tooltip", true)),
			feature("mountStats", "inventory", ON,
					Option.toggle("score", true), Option.toggle("beside", false)),
			feature("chat", "talk", OFF,
					Option.toggle("time", true), Option.toggle("seconds", false), Option.toggle("stack", true), Option.toggle("history", true),
					Option.toggle("highlight", true), Option.toggle("ding", true)),
			feature("tabList", "talk", OFF,
					Option.toggle("ping", true), Option.toggle("hideHeader", false), Option.toggle("hideFooter", false)),
			feature("toasts", "talk", OFF,
					Option.toggle("advancements", true), Option.toggle("recipes", true), Option.toggle("tutorial", true), Option.toggle("music", false), Option.toggle("system", false)),
			feature("badges", "talk", ON),
			feature("packSets", "tools", null),
			feature("streamer", "tools", OFF,
					Option.toggle("name", true), Option.toggle("address", true), Option.toggle("coords", true), Option.toggle("debug", true), Option.toggle("disguise", true), Option.toggle("clouds", true)),
			feature("screens", "tools", OFF,
					Option.select("veil", "none", "none2", "dark", "theme"), Option.number("opacity", 50, 0, 100), Option.toggle("blur", true)),
			feature("screenshots", "tools", ON,
					Option.toggle("buttons", true), Option.toggle("autoCopy", false)),
			feature("backgroundFps", "tools", ON,
					Option.number("unfocused", 30, 5, 120), Option.number("minimized", 5, 1, 10)),
			feature("reconnect", "tools", ON,
					Option.number("auto", 0, 0, 60)),
			feature("mapMemory", "tools", ON));

	/** Settings kept with the features in hud.json that are no tile of their own (the menu, inventory, mirrors…). */
	static final List<Feature> SETTINGS = List.of(
			setting("sounds", ON),
			setting("inventory", ON,
					Option.colour("panel", "theme"), Option.number("panelOpacity", 100, 10, 100),
					Option.colour("slotColor", "theme"), Option.number("slotOpacity", 100, 0, 100),
					Option.select("edges", "bevel", "bevel", "flat", "glow")),
			setting("menus", ON,
					Option.select("layout", MenuBase.DEFAULT_LAYOUT, "islands", "live", "tiles", "cards", "classic"), Option.select("side", "auto", "auto", "left", "right"), Option.select("look", "lookTheme", "lookTheme", "lookGlass", "lookSolid", "lookBlocky", "lookNeon"), Option.number("opacity", 85, 50, 100), Option.percent("scale", 100, 70, 150, 10), Option.select("openAnim", "pop", "pop", "slide", "none"), Option.percent("animSpeed", 100, 50, 200, 25), Option.select("sounds", "soundsSoft", "soundsOff", "soundsSoft", "soundsBlocky"), Option.number("soundVolume", 40, 0, 100), Option.toggle("panel", true), Option.toggle("pause", true), Option.select("remember", "always", "never", "min1", "min5", "always"), Option.toggle("dragHud", true), Option.toggle("onlyUsed", false), Option.toggle("background", true),
					Option.select("scene", "aurora", "aurora", "picture", "panorama", "world"), Option.toggle("autoShots", false), new Option("shotEvery", "5", null, null, 1, 30, false, 1, " min"), Option.toggle("rotate", false), Option.number("blur", 6, 0, 20), Option.number("dim", 55, 0, 90), Option.colour("bgTop", "theme"), Option.colour("bgBottom", "theme"),
					Option.colour("auroraColor", "theme"), Option.percent("aurora", 100, 0, 200, 10), Option.percent("motion", 100, 0, 300, 10), Option.select("bgParticles", "auto", "auto", "none", "sparkles", "dust", "snow"), Option.toggle("player", true),
					Option.toggle("hotbar", false), Option.toggle("tooltips", false), Option.toggle("chat", false), Option.toggle("tabList", false)),
			setting("waypoints", OFF),
			setting("mirrors", OFF,
					Option.number("size", 16, 5, 60), Option.number("opacity", 100, 20, 100), Option.toggle("title", true), Option.select("shareQuality", "high", "low", "medium", "high", "max"), Option.toggle("shareSound", true), Option.number("othersVolume", 80, 0, 100), Option.number("fps", 12, 2, 30), Option.select("quality", "medium", "low", "medium", "high"),
					Option.select("shape", "curve", "curve", "straight"), Option.toggle("handle", true)));

	/** Every HUD module's id, in menu order. */
	public static final String[] HUD_IDS = HUD.stream().map(HudModule::id).toArray(String[]::new);

	/** Every game feature's id, in menu order. */
	public static final String[] FEATURE_IDS = FEATURES.stream().map(Feature::id).toArray(String[]::new);

	/** The HUD tab's groups: each group's name first, then its modules (the menu's format). */
	static String[][] hudGroups() {
		List<String[]> out = new ArrayList<>();
		for (String g : HUD_GROUP_ORDER) {
			List<String> row = new ArrayList<>(List.of(g));
			for (HudModule m : HUD) if (m.group().equals(g)) row.add(m.id());
			out.add(row.toArray(new String[0]));
		}
		return out.toArray(new String[0][]);
	}

	/** The game tab's groups, in the same format. */
	static String[][] gameGroups() {
		List<String[]> out = new ArrayList<>();
		for (String g : GAME_GROUP_ORDER) {
			List<String> row = new ArrayList<>(List.of(g));
			for (Feature f : FEATURES) if (g.equals(f.group())) row.add(f.id());
			out.add(row.toArray(new String[0]));
		}
		return out.toArray(new String[0][]);
	}

	/** Every module's, feature's and setting's options by id (only those that have some). */
	static Map<String, List<Option>> options() {
		Map<String, List<Option>> out = new LinkedHashMap<>();
		for (HudModule m : HUD) if (!m.options().isEmpty()) out.put(m.id(), m.options());
		for (Feature f : FEATURES) if (!f.options().isEmpty()) out.put(f.id(), f.options());
		for (Feature f : SETTINGS) if (!f.options().isEmpty()) out.put(f.id(), f.options());
		return out;
	}
}
