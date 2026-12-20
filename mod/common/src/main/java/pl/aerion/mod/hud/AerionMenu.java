package pl.aerion.mod.hud;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.MixinGate;
import pl.aerion.mod.Logo;
import pl.aerion.mod.Particles;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Crosshair;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.features.GameMods;
import pl.aerion.mod.features.Sounds;
import pl.aerion.mod.features.Waypoints;
import pl.aerion.mod.platform.Gfx;

/**
 * Aerion's in-game menu: a sidebar (modules, features, sounds, keys, shared look) and calm tiles;
 * a tile opens its settings on tabs, one thing at a time. A module's look is set field by field on
 * top of the shared look. Controls are rebuilt every frame and leave their clickable areas in
 * {@link #hits}; changes go straight into hud.json's tree, which is saved when the menu closes.
 */
public final class AerionMenu implements Page {
	private static final int[] SWATCHES = {
		0xFFFFFFFF, 0xFF000000, 0xFFFF5555, 0xFFFFAA33, 0xFFFFE25A, 0xFF55DD77, 0xFF55AAFF, 0xFFB98CFF
	};
	/** Unbounded is wider than Inter, so headings in it are a size smaller. */
	private static final float TEXT = 8f, SMALL = 7f, HEADING = 9f;
	private static final int ROW = 16, SIDE = 104, GAP = 5;
	/** Space inside a setting's own panel: above and below its row, and on the sides. */
	private static final int ROW_PAD = 4, ROW_IN = 8;
	private static final String[] FEATURES = {"zoom", "toggleSprint", "toggleSneak", "freelook", "fullbright", "hitboxes", "overlays", "crosshair", "hurtCam", "lightLevels", "blockOutline", "chat", "perspective", "fovKey", "fovLock", "worldLook", "hitColor", "screens", "food", "chunkBorders", "ownName", "tntTimer", "streamer", "shulkerPreview", "quickMove", "effects", "wheel", "hotkeys", "packSets", "backgroundFps", "reconnect", "mapMemory", "badges", "screenshots", "heldItem", "invSearch", "tooltips", "oldAnimations", "itemPhysics", "nameTags", "tabList", "toasts", "clearGlass", "motionBlur", "worldColor", "particles", "fog", "skinLayers"};
	/** What a quick wheel slot can be (Features.WHEEL_ACTIONS). */
	private static final String[] W = Features.WHEEL_ACTIONS.toArray(new String[0]);
	private static final String[] SOUND_GROUPS = {"all", "recent", "block", "entity", "item", "ambient", "music", "other"};
	private static final int WIN_W = 480, WIN_H = 296;
	/** The new layout's window: wider, so a module's settings fit beside the list. */
	private static final int WIN_W_NEW = 600;
	/** Narrowest content where the list and the inspector go side by side. */
	private static final int SPLIT_MIN = 430;
	/** Settings too wide for the inspector: they open as a page. */
	private static final List<String> FULL_PAGE = List.of("hotkeys", "crosshair", "particles", "packSets");

	/** A module setting; `formats` lists {value, label} choices for a text format. */
	private record Option(String key, String def, String[] choices, String[] labels, int min, int max, boolean color, int step, String unit) {
		static Option toggle(String key, boolean on) {
			return new Option(key, on ? "1" : "0", null, null, 0, 0, false, 1, "");
		}

		static Option select(String key, String def, String... choices) {
			return new Option(key, def, choices, null, 0, 0, false, 1, "");
		}

		static Option format(String... pairs) {
			String[] values = new String[pairs.length / 2], labels = new String[pairs.length / 2];
			for (int i = 0; i < values.length; i++) {
				values[i] = pairs[2 * i];
				labels[i] = pairs[2 * i + 1];
			}
			return new Option("format", values[0], values, labels, 0, 0, false, 1, "");
		}

		static Option number(String key, int def, int min, int max) {
			return new Option(key, String.valueOf(def), null, null, min, max, false, 1, "");
		}

		/** A percentage slider that moves in `step`s. */
		static Option percent(String key, int def, int min, int max, int step) {
			return new Option(key, String.valueOf(def), null, null, min, max, false, step, "%");
		}

		static Option colour(String key, String def) {
			return new Option(key, def, null, null, 0, 0, true, 1, "");
		}

		boolean isToggle() {
			return choices == null && max == 0 && !color;
		}
	}

	/** The clock's date formats, each shown as today's date written that way. */
	private static Option dateFormats() {
		List<String> f = Hud.DATE_FORMATS;
		String[] values = f.toArray(new String[0]), labels = new String[values.length];
		java.time.LocalDate today = java.time.LocalDate.now();
		for (int i = 0; i < values.length; i++) labels[i] = today.format(java.time.format.DateTimeFormatter.ofPattern(values[i]));
		return new Option("dateFormat", values[0], values, labels, 0, 0, false, 1, "");
	}

	private static final Map<String, List<Option>> OPTIONS = Map.<String, List<Option>>ofEntries(
			Map.entry("fps", List.of(
					Option.format("{fps} FPS", "144 FPS", "FPS: {fps}", "FPS: 144", "[{fps} FPS]", "[144 FPS]", "{fps}", "144"),
					Option.toggle("low", false), Option.toggle("colored", false), Option.number("good", 60, 1, 360), Option.number("bad", 30, 1, 360), Option.select("show", "always", "always", "warn", "bad"),
					Option.colour("goodColor", "#55dd77"), Option.colour("fairColor", "#ffe25a"), Option.colour("badColor", "#ff5555"))),
			Map.entry("cps", List.of(Option.format("{left} | {right} CPS", "9 | 4 CPS", "{left} CPS", "9 CPS", "CPS: {left}", "CPS: 9"))),
			Map.entry("coords", List.of(
					Option.toggle("direction", true), Option.toggle("decimals", false), Option.toggle("lines", false),
					Option.toggle("nether", false), Option.toggle("biome", false))),
			Map.entry("direction", List.of(Option.toggle("degrees", true))),
			Map.entry("ping", List.of(
					Option.format("{ping} ms", "42 ms", "Ping: {ping}", "Ping: 42", "[{ping} ms]", "[42 ms]"),
					Option.toggle("colored", false), Option.number("good", 80, 1, 1000), Option.number("bad", 150, 1, 1000), Option.select("show", "always", "always", "warn", "bad"),
					Option.colour("goodColor", "#55dd77"), Option.colour("fairColor", "#ffe25a"), Option.colour("badColor", "#ff5555"))),
			Map.entry("clock", List.of(Option.toggle("h24", true), Option.toggle("seconds", false), Option.toggle("date", false), dateFormats())),
			Map.entry("memory", List.of(
					Option.format("{used}/{max} MB", "1840/6144 MB", "{percent}%", "30%", "RAM: {percent}%", "RAM: 30%"),
					Option.toggle("colored", false), Option.number("good", 70, 1, 100), Option.number("bad", 90, 1, 100), Option.select("show", "always", "always", "warn", "bad"),
					Option.colour("goodColor", "#55dd77"), Option.colour("fairColor", "#ffe25a"), Option.colour("badColor", "#ff5555"))),
			Map.entry("potions", List.of(
					Option.toggle("icon", true), Option.number("iconSize", 12, 9, 18), Option.toggle("name", true), Option.toggle("level", true),
					Option.toggle("duration", true), Option.toggle("colors", true), Option.toggle("tintText", false), Option.toggle("blink", false),
					Option.toggle("hideVanilla", true))),
			Map.entry("armor", List.of(
					Option.select("layout", "vertical", "vertical", "horizontal"),
					Option.select("durability", "percent", "percent", "value", "none"),
					Option.toggle("colored", true), Option.toggle("hand", true), Option.toggle("offhand", false),
					Option.select("look", "plain", "plain", "vanilla"), Option.toggle("split", true))),
			Map.entry("keystrokes", List.of(
					Option.toggle("wasd", true), Option.toggle("mouse", true), Option.toggle("space", true), Option.toggle("cps", true),
					Option.number("keySize", 18, 12, 30), Option.colour("pressed", "accent"))),
			Map.entry("minimap", List.of(
					Option.number("size", 80, 48, 160), Option.number("zoom", 1, 1, 4), Option.select("shape", "square", "square", "round"),
					Option.toggle("rotate", false), Option.toggle("smooth", true), Option.toggle("coords", true), Option.toggle("north", true), Option.number("refresh", 3, 1, 30))),
			Map.entry("speed", List.of(
					Option.format("{speed} m/s", "4.32 m/s", "{speed} b/s", "4.32 b/s", "{speed}", "4.32"),
					Option.toggle("decimals", true), Option.toggle("vertical", false))),
			Map.entry("totems", List.of(
					Option.format("{count}", "2", "x{count}", "x2", "{count}x", "2x"),
					Option.toggle("icon", true), Option.toggle("hideZero", false), Option.toggle("warn", true))),
			Map.entry("items", List.of(
					Option.format("{count}", "2", "x{count}", "x2", "{count}x", "2x"),
					Option.toggle("arrow", true), Option.toggle("pearl", true), Option.toggle("gapple", true), Option.toggle("rocket", true), Option.toggle("xp", true),
					Option.toggle("icon", true), Option.toggle("hideZero", true), Option.toggle("warn", true))),
			Map.entry("death", List.of(Option.toggle("distance", true))),
			Map.entry("reach", List.of(Option.format("{reach} m", "3.12 m", "Reach: {reach}", "Reach: 3.12", "{reach}", "3.12"), Option.toggle("hideIdle", false))),
			Map.entry("combo", List.of(Option.format("{combo} Combo", "3 Combo", "Combo: {combo}", "Combo: 3", "x{combo}", "x3"), Option.toggle("hideZero", true))),
			Map.entry("server", List.of(Option.toggle("hideSingle", false))),
			Map.entry("session", List.of(Option.toggle("label", true))),
			Map.entry("day", List.of(Option.toggle("time", true))),
			Map.entry("cooldowns", List.of(Option.toggle("pearl", true), Option.toggle("chorus", true), Option.toggle("shield", true), Option.toggle("windCharge", true),
					Option.toggle("weapons", true), Option.toggle("other", true), Option.toggle("attack", false))),
			Map.entry("light", List.of(Option.toggle("colored", true), Option.toggle("sky", false),
					Option.colour("goodColor", "#55dd77"), Option.colour("fairColor", "#ffe25a"), Option.colour("badColor", "#ff5555"))),
			Map.entry("packs", List.of(Option.toggle("all", false), Option.toggle("hideEmpty", true))),
			Map.entry("armorWarn", List.of(Option.number("threshold", 15, 1, 60), Option.toggle("held", true), Option.toggle("sound", true), Option.toggle("blink", true))),
			Map.entry("stopwatch", List.of(Option.select("mode", "up", "up", "down"), Option.number("minutes", 5, 0, 120), Option.number("seconds", 0, 0, 59), Option.toggle("sound", true))),
			Map.entry("totemWarn", List.of(Option.number("seconds", 30, 0, 300), Option.toggle("owned", true), Option.toggle("sound", true), Option.toggle("blink", true))),
			Map.entry("bossbar", List.of(Option.toggle("hide", false))),
			Map.entry("scoreboard", List.of(Option.toggle("hide", false))),
			Map.entry("chatbox", List.of(Option.toggle("hide", false))),
			Map.entry("title", List.of(Option.toggle("hide", false))),
			Map.entry("actionbar", List.of(Option.toggle("hide", false))),
			Map.entry("itemPhysics", List.of(Option.number("spin", 100, 0, 300))),
			Map.entry("skinLayers", List.of(Option.toggle("head", true), Option.toggle("body", true), Option.toggle("arms", true), Option.toggle("legs", true), Option.toggle("firstPerson", true),
					Option.number("thickness", 50, 10, 100), Option.number("distance", 24, 4, 64))),
			Map.entry("nameTags", List.of(Option.colour("color", "#ffffff"), Option.toggle("recolor", false), Option.colour("backgroundColor", "#000000"), Option.number("background", 25, 0, 100), Option.number("scale", 100, 50, 200), Option.toggle("shadow", false))),
			Map.entry("tabList", List.of(Option.toggle("ping", true), Option.toggle("hideHeader", false), Option.toggle("hideFooter", false))),
			Map.entry("toasts", List.of(Option.toggle("advancements", true), Option.toggle("recipes", true), Option.toggle("tutorial", true), Option.toggle("music", false), Option.toggle("system", false))),
			Map.entry("fog", List.of(Option.toggle("distance", true), Option.toggle("nether", false), Option.number("water", 200, 100, 400), Option.toggle("lava", false), Option.toggle("snow", false))),
			Map.entry("clearGlass", List.of(Option.toggle("frame", true), Option.toggle("join", false), Option.toggle("stained", true))),
			Map.entry("motionBlur", List.of(Option.number("strength", 3, 1, 5))),
			Map.entry("worldColor", List.of(Option.percent("level", 130, 0, 200, 10))),
			Map.entry("blockOutline", List.of(
					Option.select("lines", "shape", "shape", "simple", "box"), Option.colour("color", "#ffffff"), Option.number("opacity", 100, 0, 100), Option.number("width", 2, 1, 8),
					Option.colour("fillColor", "accent"), Option.number("fill", 0, 0, 100))),
			Map.entry("chunkBorders", List.of(Option.colour("color", "accent"), Option.percent("width", 100, 50, 500, 25), Option.toggle("grid", true), Option.percent("gridWidth", 100, 50, 500, 25))),
			Map.entry("tntTimer", List.of(Option.toggle("fade", true), Option.colour("startColor", "#55ff55"), Option.colour("midColor", "#ffe25a"), Option.colour("endColor", "#ff4040"), Option.percent("scale", 100, 50, 300, 10))),
			Map.entry("chat", List.of(Option.toggle("time", true), Option.toggle("seconds", false), Option.toggle("stack", true), Option.toggle("history", true),
					Option.toggle("highlight", true), Option.toggle("ding", true))),
			Map.entry("perspective", List.of(Option.toggle("hold", true), Option.select("view", "back", "back", "front"))),
			Map.entry("fovKey", List.of(Option.number("fov", 110, 10, 170))),
			Map.entry("fovLock", List.of(Option.toggle("spyglass", true))),
			Map.entry("fullbright", List.of(Option.number("level", 1500, 100, 1500))),
			Map.entry("worldLook", List.of(
					Option.toggle("fixTime", true), Option.number("hour", 12, 0, 23), Option.select("weather", "clear", "game", "clear", "rain", "thunder"))),
			Map.entry("hitColor", List.of(Option.number("opacity", 30, 0, 100), Option.toggle("split", false), Option.colour("color", "#55aaff"), Option.colour("playerColor", "#ff5555"), Option.colour("monsterColor", "#ffaa33"), Option.colour("otherColor", "#55aaff"))),
			Map.entry("menus", List.of(Option.select("layout", "live", "live", "tiles", "cards", "classic"), Option.select("look", "lookTheme", "lookTheme", "lookGlass", "lookSolid", "lookBlocky", "lookNeon"), Option.number("opacity", 85, 50, 100), Option.select("sounds", "soundsSoft", "soundsOff", "soundsSoft", "soundsBlocky"), Option.number("soundVolume", 40, 0, 100), Option.toggle("panel", true), Option.toggle("dragHud", true), Option.toggle("onlyUsed", false), Option.toggle("background", true),
					Option.select("scene", "aurora", "aurora", "picture", "panorama", "world"), Option.toggle("autoShots", false), new Option("shotEvery", "5", null, null, 1, 30, false, 1, " min"), Option.toggle("rotate", false), Option.number("blur", 6, 0, 20), Option.number("dim", 55, 0, 90), Option.colour("bgTop", "theme"), Option.colour("bgBottom", "theme"),
					Option.colour("auroraColor", "theme"), Option.percent("aurora", 100, 0, 200, 10), Option.percent("motion", 100, 0, 300, 10), Option.select("bgParticles", "auto", "auto", "none", "sparkles", "dust", "snow"), Option.toggle("player", true),
					Option.toggle("hotbar", false), Option.toggle("tooltips", false), Option.toggle("chat", false), Option.toggle("tabList", false))),
			Map.entry("inventory", List.of(
					Option.colour("panel", "theme"), Option.number("panelOpacity", 100, 10, 100),
					Option.colour("slotColor", "theme"), Option.number("slotOpacity", 100, 0, 100),
					Option.select("edges", "bevel", "bevel", "flat", "glow"))),
			Map.entry("screens", List.of(Option.select("veil", "none", "none2", "dark", "theme"), Option.number("opacity", 50, 0, 100), Option.toggle("blur", true))),
			Map.entry("lightLevels", List.of(
					Option.toggle("spawnable", true), Option.select("mode", "block", "block", "combined"), Option.number("radius", 8, 2, 16), Option.number("maxLevel", 15, 0, 15),
					Option.number("scale", 100, 40, 300), Option.colour("lowColor", "#ff5555"), Option.colour("midColor", "#ffe25a"), Option.colour("highColor", "#55dd77"))),
			Map.entry("crosshair", List.of(
					Option.select("shape", "cross", "cross", "dot", "circle", "x"),
					Option.number("size", 8, 1, 30), Option.number("gap", 3, 0, 20), Option.number("thickness", 2, 1, 8),
					Option.colour("color", "#ffffff"), Option.toggle("outline", true), Option.toggle("dot", false),
					Option.toggle("target", false), Option.colour("targetColor", "#ff5555"), Option.toggle("attack", true),
					Option.toggle("level", false), Option.select("levelShape", "square", "square", "round", "ring", "line"),
					Option.number("levelSize", 3, 1, 12), Option.colour("levelColor", "#55ffff"))),
			Map.entry("hurtCam", List.of(Option.number("strength", 50, 0, 200))),
			Map.entry("mirrors", List.of(Option.number("size", 16, 5, 60), Option.number("opacity", 100, 20, 100), Option.toggle("title", true), Option.select("shareQuality", "high", "low", "medium", "high", "max"), Option.toggle("shareSound", true), Option.number("othersVolume", 80, 0, 100), Option.number("fps", 12, 2, 30), Option.select("quality", "medium", "low", "medium", "high"),
					Option.select("shape", "curve", "curve", "straight"), Option.toggle("handle", true))),
			Map.entry("shulkerPreview", List.of(Option.toggle("withKey", true))),
			Map.entry("screenshots", List.of(Option.toggle("buttons", true), Option.toggle("autoCopy", false))),
			Map.entry("heldItem", List.of(Option.toggle("split", false), Option.number("scale", 100, 30, 150), Option.number("x", 0, -100, 100), Option.number("y", 0, -100, 100), Option.number("z", 0, -100, 100),
					Option.number("offScale", 100, 30, 150), Option.number("offX", 0, -100, 100), Option.number("offY", 0, -100, 100), Option.number("offZ", 0, -100, 100))),
			Map.entry("invSearch", List.of(Option.toggle("remember", true), Option.toggle("dim", true))),
			Map.entry("tooltips", List.of(Option.toggle("durability", true), Option.toggle("maps", true), Option.toggle("books", true), Option.toggle("bookPages", true), Option.number("bookLines", 14, 3, 14), Option.toggle("scroll", true))),
			Map.entry("oldAnimations", List.of(Option.toggle("swordBlock", true), Option.toggle("noDip", true), Option.toggle("instantSneak", true))),
			Map.entry("quickMove", List.of(Option.toggle("drag", true), Option.toggle("wheel", true), Option.toggle("wheelInvert", false))),
			Map.entry("wheel", List.of(Option.select("slot1", "fullbright", W), Option.select("slot2", "hitboxes", W), Option.select("slot3", "waypoint", W), Option.select("slot4", "map", W), Option.select("slot5", "perspective", W), Option.select("slot6", "streamer", W), Option.select("slot7", "none", W), Option.select("slot8", "none", W))),
			Map.entry("streamer", List.of(Option.toggle("name", true), Option.toggle("address", true), Option.toggle("coords", true), Option.toggle("debug", true), Option.toggle("disguise", true), Option.toggle("clouds", true))),
			Map.entry("reconnect", List.of(Option.number("auto", 0, 0, 60))),
			Map.entry("backgroundFps", List.of(Option.number("unfocused", 30, 5, 120), Option.number("minimized", 5, 1, 10))),
			Map.entry("effects", List.of(Option.select("glint", "default", "default", "red", "gold", "green", "aqua", "blue", "pink", "white", "custom"),
					Option.colour("glintColor", "#a050ff"), Option.number("glintStrength", 100, 0, 200), Option.toggle("shinyPots", false), Option.number("particles", 100, 0, 100),
					Option.toggle("crits", false), Option.toggle("sharpness", false))),
			Map.entry("food", List.of(Option.toggle("saturation", true), Option.toggle("preview", true), Option.toggle("tooltip", true))),
			Map.entry("hitboxes", List.of(
					Option.colour("color", "#ffffff"), Option.toggle("reach", true), Option.colour("reachColor", "#ff5555"),
					Option.number("width", 2, 1, 6), Option.number("fill", 0, 0, 100), new Option("range", "512", null, null, 8, 512, false, 8, ""),
					Option.toggle("aim", false), Option.colour("aimColor", "#ffe25a"), Option.toggle("players", true), Option.toggle("mobs", true), Option.toggle("others", false), Option.toggle("look", false))),
			Map.entry("overlays", List.of(
					Option.number("fireDrop", 0, 0, 100), Option.number("fireOpacity", 90, 0, 100), Option.toggle("pumpkin", false), Option.toggle("snow", false),
					Option.toggle("water", false), Option.toggle("block", false), Option.toggle("vignette", false), Option.toggle("portal", false),
					Option.toggle("nausea", false), Option.toggle("spyglass", false), Option.toggle("totem", false),
					Option.colour("tint", "#ff0000"), Option.number("tintOpacity", 0, 0, 80), Option.toggle("lowHealth", false), Option.number("lowHealthAt", 6, 1, 19))),
			Map.entry("blockInfo", List.of(Option.toggle("state", false))),
			Map.entry("fpsGraph", List.of(Option.number("width", 100, 50, 200), Option.number("height", 40, 20, 80), Option.toggle("value", true), Option.toggle("low", false), Option.toggle("colored", true),
					Option.number("good", 60, 1, 360), Option.number("bad", 30, 1, 360),
					Option.colour("goodColor", "#55dd77"), Option.colour("fairColor", "#ffe25a"), Option.colour("badColor", "#ff5555"))),
			Map.entry("playerList", List.of(Option.number("max", 10, 1, 50), Option.toggle("ping", true), Option.toggle("dimension", false))),
			Map.entry("toggles", List.of(
					Option.toggle("sprint", true), Option.toggle("sneak", true), Option.toggle("fullbright", true), Option.toggle("freelook", true))));

	/** `clipTop`..`clipBottom`: the scrolled view it was made in (a column of its own may have another). */
	private record Hit(int x, int y, int w, int h, DoubleConsumer action, boolean slider, boolean clipped, int clipTop, int clipBottom) {
		boolean contains(double px, double py) {
			return px >= x && py >= y && px < x + w && py < y + h;
		}

		void fire(double px) {
			action.accept(Math.max(0, Math.min(1, (px - x) / Math.max(1, w - 1))));
		}
	}

	private enum Section { START, HUD, PROFILES, FEATURES, SOUNDS, WAYPOINTS, MIRRORS, KEYS, ADD, GAME, INVENTORY, LOOK, SKINS }

	private enum Sub { GENERAL, LOOK, KEY }

	// Kept between openings, so the menu reopens where it was left.
	private static Section section = Section.START;

	/** The tile whose settings are shown, or null for the list. */
	private String detail;

	private Sub sub = Sub.GENERAL;
	/** The colour row with its palette open. */
	private String expanded;
	/** The key waiting for its new binding. */
	private KeyMapping capturing;
	/** The last key pressed was caught for a binding, so the letter it types belongs to nothing. */
	private boolean justBound;
	/** A command waiting for its key (Esc or a left click cancels). */
	private pl.aerion.mod.features.CommandKeys.Bind capturingCmd;
	/** The key picked on the keyboard: the list shows only its actions (null = Aerion's keys). */
	private static String pickedKey;

	private final List<Hit> hits = new ArrayList<>();
	private Hit sliding;
	private boolean changed, clipping, gameOptionsChanged;
	/** The text field being typed in (its row key), what it holds, and where it goes on Enter. */
	private String fieldKey, fieldText = "";
	private Consumer<String> fieldDone;
	/** The waypoint whose name is being typed. */
	private Waypoints.Point naming;
	/** The first key replaces the suggested name. */
	private boolean namingFresh;
	/** Drawing units per GUI pixel: the menu has its own size, whatever the game's GUI scale. */
	private float toUnits = 1f;
	private int unitsW, unitsH;
	private String soundGroup = "all", query = "";
	/** The particle editor's list: which group, and what was searched for. */
	private String particleGroup = "all", particleFind = "";
	/** What the particle sliders change: how many there are, or (true) how big each is. */
	private boolean particleSizes;
	private static final String[] PARTICLE_GROUPS = {"all", "recent", "changed"};
	/** The search over all settings in the sidebar: what is typed, and whether typing goes there. */
	private String find = "";
	private boolean finding;
	/** Quick search: only a search bar; picking a hit grows it into the full menu on that setting. */
	private boolean quick;
	/** The hit picked with the arrows (Enter opens it). */
	private int findPick;
	/** A setting opened from the search glows for a moment and is scrolled into view once. */
	private String flashRow;
	private long flashAt;
	private boolean flashScroll;
	/** Vertical position within the control being used, 0 at its top. */
	private double hitY;
	/** Picker state per colour row, so the hue survives black and white. */
	private final Map<String, float[]> pickers = new HashMap<>();
	private String hexRow, hexText = "";
	private Consumer<String> hexSet;
	private static List<String> allSounds;
	private int scroll, contentHeight, viewTop, viewBottom;
	/** The list beside the inspector scrolls on its own; `splitX` is where the inspector starts (-1: no split). */
	private int listScroll, listHeight, splitX = -1;
	/** While drawing inside a section: cards don't repeat its heading. */
	private boolean inFold;
	private int x, y, colW, mouseX, mouseY;
	private Gfx g;
	private int text, muted, accent, accentText, surface, sidebar, tile, line, control, track;
	/** Eased values of switches and hovers. */
	private final Map<String, Float> eased = new HashMap<>();
	private int cardTop;
	private long lastFrame;
	private float dt = 0.016f;

	private final long openedAt = System.nanoTime();
	/** The sidebar's highlight slides to the open section; and the page slides in when it changes. */
	private float navY = -1, navTargetY = -1;
	private String pageKey = "";
	private long pageAt;

	public AerionMenu() {}

	/** The look last shown, and the colours it is coming from while it changes (see `lookPalette`). */
	private static String shownLook;
	private static int[] lookFrom, lookShown;
	private static long lookAt;
	private static float cornersNow = 1f;

	/**
	 * The menu's colours in a look, from the theme's (`base`: surface, sidebar, tile, control, line,
	 * track, text, muted), then its see-through amount and corner roundness (per mille).
	 */
	private static int[] lookPalette(String look, int[] base, int accent) {
		int surface = base[0], sidebar = base[1], tile = base[2], control = base[3], line = base[4], track = base[5], text = base[6], muted = base[7];
		int corners = 1000;
		switch (look) {
			case "lookGlass" -> {
				tile = Colors.alpha(tile, 0x99);
				control = Colors.alpha(control, 0xB0);
				sidebar = Colors.alpha(sidebar, 0x70);
				line = Colors.alpha(Colors.mix(surface, text, 0.35f), 0x90);
			}
			case "lookBlocky" -> {
				// The game's own grey screens: square, flat, with a black edge.
				surface = 0xFF2B2B2B;
				sidebar = 0xFF1E1E1E;
				tile = 0xFF373737;
				control = 0xFF474747;
				line = 0xFF000000;
				track = 0xFF5A5A5A;
				text = 0xFFFFFFFF;
				muted = 0xFFA8A8A8;
				corners = 0;
			}
			case "lookNeon" -> {
				surface = Colors.mix(surface, 0xFF000000, 0.45f);
				sidebar = Colors.mix(surface, 0xFF000000, 0.25f);
				tile = Colors.mix(surface, accent, 0.07f);
				control = Colors.mix(surface, accent, 0.16f);
				line = Colors.alpha(accent, 0xB0);
				track = Colors.mix(surface, accent, 0.3f);
			}
			default -> {}
		}
		return new int[] {surface, sidebar, tile, control, line, track, text, muted, glassFor(look), corners};
	}

	private boolean openSounded;

	/** Opens on the HUD profiles. */
	static AerionMenu profiles() {
		section = Section.PROFILES;
		return new AerionMenu();
	}

	/** Opens on the list of the instance's mods. */
	/** The accounts page, after a switch failed. */
	static AerionMenu accounts() {
		section = Section.SKINS;
		skinTab = "account";
		return new AerionMenu();
	}

	static AerionMenu mods() {
		section = Section.ADD;
		addInstalled = true;
		GameMods.kind = GameMods.MOD;
		GameMods.opened();
		return new AerionMenu();
	}

	/** The same from the title screen's "Mods" button: closing it goes back there, not to the HUD layout. */
	public static AerionMenu modsFromTitle() {
		AerionMenu m = mods();
		m.fromTitle = true;
		return m;
	}

	private boolean fromTitle;
	/** From the title screen's skin button: the window has skins and capes only. */
	private boolean titleSkins;
	/** The whole menu from the title screen's "Aerion" button: closing goes back there. */
	private boolean titleMenu;
	/** Opened from the HUD layout's button: closing goes back to the layout, not to the game. */
	private boolean fromEditor;

	/** The whole menu, from the title screen. */
	public static AerionMenu fromTitleMenu() {
		AerionMenu m = new AerionMenu();
		m.titleMenu = true;
		return m;
	}

	/** From the HUD layout: closing it goes back there. */
	static AerionMenu fromEditor() {
		AerionMenu m = new AerionMenu();
		m.fromEditor = true;
		return m;
	}

	/** The skin and cape window the title screen's button opens. */
	public static AerionMenu skinsFromTitle() {
		section = Section.SKINS;
		AerionMenu m = new AerionMenu();
		m.fromTitle = true;
		m.titleSkins = true;
		return m;
	}

	/** Opens with the search over all settings, `typed` already in it (from the control panel). */
	static AerionMenu search(String typed) {
		AerionMenu m = new AerionMenu();
		m.finding = true;
		m.find = typed;
		return m;
	}

	/** Just a search bar in the middle of the screen (its own key). */
	public static AerionMenu quickSearch() {
		AerionMenu m = new AerionMenu();
		m.quick = true;
		m.finding = true;
		return m;
	}

	/** Opens on a module's or a feature's settings, in its own section. */
	static AerionMenu settings(String id) {
		AerionMenu m = new AerionMenu(id);
		section = isFeature(id) ? Section.FEATURES : Section.HUD;
		return m;
	}

	/** Game features, in the menu's order. */
	static List<String> features() {
		return List.of(FEATURES);
	}

	/** Opens directly on one module's settings. */
	public AerionMenu(String module) {
		section = Section.HUD;
		detail = module;
		reveal = true;
	}

	/** Width of the docked panel, in menu units. */
	private static final int DOCK_W = 232;

	/** Docked beside the HUD layout instead of in the middle: one module, changes seen live. */
	private boolean docked, dockLeft;
	private Runnable onClose;
	private int panelX, panelY, panelW, panelH;

	/** One module's settings in a panel at the screen's edge, over the HUD layout. */
	static AerionMenu docked(String module, Runnable onClose) {
		AerionMenu m = new AerionMenu(module);
		m.docked = true;
		m.onClose = onClose;
		return m;
	}

	/** Show another module's settings in the same panel. */
	void show(String module) {
		if (module.equals(detail)) return;
		detail = module;
		sub = isFeature(module) ? Sub.GENERAL : sub;
		expanded = null;
		capturing = null;
		scroll = 0;
	}

	String module() {
		return detail;
	}

	/** The panel goes to the side away from the module being set up. */
	void dockLeft(boolean left) {
		dockLeft = left;
	}

	/** Whether a point (GUI pixels) is on the docked panel. */
	boolean contains(double gx, double gy) {
		double px = gx * toUnits, py = gy * toUnits;
		return px >= panelX && py >= panelY && px < panelX + panelW && py < panelY + panelH;
	}

	private void leave() {
		if (docked) onClose.run();
		else if ((fromTitle || titleMenu) && pl.aerion.mod.platform.Game.screen() != null) pl.aerion.mod.platform.Game.screen().onClose();
		else if (fromEditor) toLayout();
		// The menu is the way in now (the HUD layout is its loud button): out goes back to the game.
		else exit(() -> {
			if (pl.aerion.mod.platform.Game.screen() instanceof pl.aerion.mod.platform.EditorScreen s) s.onClose();
		});
	}

	/** The new layout (live previews, settings beside the list) unless the player chose the classic one. */
	static boolean newLayout() {
		HudConfig cfg = AerionClient.hud();
		return cfg == null || !"classic".equals(HudConfig.opt(cfg.feature("menus"), "layout", "live"));
	}

	/** "Live": a panel at the screen's edge over the HUD itself (in a world; elsewhere the new layout). */
	static boolean liveLayout() {
		HudConfig cfg = AerionClient.hud();
		// "new" was the only choice besides classic before the live one: it means "not classic".
		String l = cfg == null ? "live" : HudConfig.opt(cfg.feature("menus"), "layout", "live");
		return l.equals("live") || l.equals("new");
	}

	private boolean live() {
		return !docked && liveLayout() && Minecraft.getInstance().level != null;
	}

	/** The live panel is shown (the HUD's and the game's switches); other sections open the full window. */
	private boolean panelMode() {
		return !quick && live() && !liveWide && (section == Section.START || section == Section.HUD || section == Section.FEATURES || panelSection());
	}

	/** A section from the Look or More tab open in the grown panel (not the full window). */
	private boolean panelSection() {
		return liveSection != null && section == liveSection && liveTab >= 2;
	}

	/** From a full window back to the live panel, on the tab it was left on. */
	private void backToPanel() {
		boolean keep = liveWide && (section == Section.HUD || section == Section.FEATURES);
		if (!keep) {
			section = liveTab == 0 ? Section.HUD : liveTab == 1 ? Section.FEATURES : Section.START;
			detail = null;
		}
		liveWide = false;
		expanded = null;
		capturing = null;
		query = "";
		scroll = 0;
	}

	@Override
	public boolean veil() {
		return !panelMode();
	}

	private static final java.util.Set<String> FEATURE_SET = java.util.Set.of(FEATURES);

	public static boolean isFeature(String id) {
		return FEATURE_SET.contains(id);
	}

	private static JsonObject item(HudConfig cfg, String id) {
		return isFeature(id) ? cfg.feature(id) : cfg.module(id);
	}

	/** Features that work until switched off (as the features themselves read hud.json). */
	private static final java.util.Set<String> ON_BY_DEFAULT = java.util.Set.of("zoom", "badges", "sounds", "inventory", "food", "shulkerPreview", "quickMove", "mapMemory", "backgroundFps", "reconnect", "screenshots", "invSearch", "tooltips");

	public static boolean enabled(HudConfig cfg, String id) {
		// Hotkeys keep their switch with their list (commands.json), not in hud.json.
		if (id.equals("hotkeys")) return pl.aerion.mod.features.CommandKeys.enabled();
		// Pack sets keep theirs in the game folder, as the sets are per instance.
		if (id.equals("packSets")) return pl.aerion.mod.features.PackSets.enabled();
		return HudConfig.bool(item(cfg, id), "enabled", ON_BY_DEFAULT.contains(id));
	}

	public static void setEnabled(HudConfig cfg, String id, boolean on) {
		if (id.equals("hotkeys")) pl.aerion.mod.features.CommandKeys.setEnabled(on);
		else if (id.equals("packSets")) pl.aerion.mod.features.PackSets.setEnabled(on);
		else item(cfg, id).addProperty("enabled", on);
	}

	private void toLayout() {
		exit(() -> Page.go(new HudEditor()));
	}

	/** Leaving: the panel slides away (the window shrinks and sinks), then `after` runs. */
	private long closingAt;
	private Runnable afterClose;
	private static final float EXIT_NS = 2.2e8f;

	private void exit(Runnable after) {
		if (closingAt != 0) return;
		MenuSounds.close();
		if (!animationsOn()) {
			after.run();
			return;
		}
		closingAt = System.nanoTime();
		afterClose = after;
	}

	static String name(String id) {
		return Lang.tr((isFeature(id) ? "aerion.feature." : "aerion.module.") + id);
	}

	/** A shorter name for the small switch tiles, where the full one is cut off. */
	static String shortName(String id) {
		String s = Lang.get("aerion.short." + id);
		return s != null ? s : name(id);
	}

	// --- input -------------------------------------------------------------------------------
	@Override
	public boolean pressed(double gx, double gy, int button) {
		if (closingAt != 0) return false;
		double px = gx * toUnits, py = gy * toUnits;
		if (capturing != null) {
			// Left click cancels, so the mouse can still leave this state; other buttons bind.
			if (button != InputConstants.MOUSE_BUTTON_LEFT) bind(InputConstants.Type.MOUSE.getOrCreate(button));
			capturing = null;
			return false;
		}
		if (capturingCmd != null) {
			if (button != InputConstants.MOUSE_BUTTON_LEFT) bindCommand(InputConstants.Type.MOUSE.getOrCreate(button));
			capturingCmd = null;
			return false;
		}
		if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;
		commitField();
		hexRow = null;
		naming = null;
		if (panelMode() && dragHud() && !onPanel(px, py)) {
			// A corner of the marked module: pulled, it makes the module bigger or smaller.
			String target = handlesOn;
			int[] open = resizable(target) ? Hud.BOUNDS.get(target) : null;
			int c = open == null ? -1 : HudEditor.cornerAt(open, gx, gy);
			if (c >= 0) {
				hudDrag = target;
				hudMoved = true;
				hudCorner = c;
				int[] fixed = HudEditor.cornerPoint(open, 3 - c);
				hudFixedX = fixed[0];
				hudFixedY = fixed[1];
				hudStartW = open[2];
				hudStartH = open[3];
				hudStartScale = Hud.scaleOf(AerionClient.hud().module(target));
				return false;
			}
			String id = HudEditor.at(gx, gy);
			int[] b = id == null ? null : Hud.BOUNDS.get(id);
			if (b != null) {
				// Grabbed beside the panel: dragged, it moves with the pointer; only clicked (let go
				// without moving), its settings open. Opening them while dragging would widen the
				// panel over where the module is going.
				hudDrag = id;
				hudMoved = false;
				hudGrabX = gx - b[0];
				hudGrabY = gy - b[1];
				hudPressX = gx;
				hudPressY = gy;
				return false;
			}
		}
		for (Hit h : List.copyOf(hits)) {
			if (h.clipped && (py < h.clipTop || py >= h.clipBottom)) continue;
			if (h.contains(px, py)) {
				if (h.slider) sliding = h;
				else MenuSounds.click();
				hitY = Math.max(0, Math.min(1, (py - h.y) / Math.max(1, h.h - 1)));
				h.fire(px);
				break;
			}
		}
		return false;
	}

	@Override
	public boolean keyPressed(InputConstants.Key key) {
		if (closingAt != 0) return true;
		boolean escape = key.getValue() == InputConstants.KEY_ESCAPE;
		justBound = capturing != null || capturingCmd != null;
		if (capturing != null) {
			if (!escape) bind(key);
			capturing = null;
			return true;
		}
		if (capturingCmd != null) {
			if (!escape) bindCommand(key);
			capturingCmd = null;
			return true;
		}
		if (finding) {
			int k = key.getValue();
			if (k == InputConstants.KEY_BACKSPACE) {
				if (!find.isEmpty()) find = find.substring(0, find.length() - 1);
				scroll = 0;
				findPick = 0;
			} else if (k == InputConstants.KEY_DOWN || k == InputConstants.KEY_UP) {
				int n = results().size();
				if (n > 0) findPick = Math.floorMod(findPick + (k == InputConstants.KEY_DOWN ? 1 : -1), n);
			} else if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
				List<Result> r = results();
				if (!r.isEmpty()) open(r.get(Math.min(findPick, r.size() - 1)));
			} else if (escape && quick && find.isEmpty()) {
				exit(() -> {
					if (pl.aerion.mod.platform.Game.screen() instanceof pl.aerion.mod.platform.EditorScreen s) s.onClose();
				});
			} else if (escape) {
				if (find.isEmpty()) finding = false;
				find = "";
				scroll = 0;
			} else {
				return false;
			}
			return true;
		}
		if (fieldKey != null) {
			int k = key.getValue();
			if (k == InputConstants.KEY_BACKSPACE && !fieldText.isEmpty()) fieldText = fieldText.substring(0, fieldText.length() - 1);
			else if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) commitField();
			else if (escape) fieldKey = null;
			return true;
		}
		if (wheelPicking != null && (escape || key.getValue() == InputConstants.KEY_BACKSPACE)) {
			if (!escape) {
				if (!wheelFind.isEmpty()) wheelFind = wheelFind.substring(0, wheelFind.length() - 1);
			} else if (wheelFind.isEmpty()) {
				wheelPicking = null;
			} else {
				wheelFind = "";
			}
			return true;
		}
		if (naming != null) {
			if (key.getValue() == InputConstants.KEY_BACKSPACE) {
				naming.name = namingFresh || naming.name.isEmpty() ? "" : naming.name.substring(0, naming.name.length() - 1);
				namingFresh = false;
			} else if (escape || key.getValue() == InputConstants.KEY_RETURN) {
				if (naming.name.isBlank()) naming.name = Lang.tr("aerion.waypoint.default");
				naming = null;
			}
			return true;
		}
		if (hexRow != null) {
			if (key.getValue() == InputConstants.KEY_BACKSPACE && !hexText.isEmpty()) hexText = hexText.substring(0, hexText.length() - 1);
			else if (escape || key.getValue() == InputConstants.KEY_RETURN) hexRow = null;
			return true;
		}
		if (searchable() && !query.isEmpty()) {
			if (escape) {
				query = "";
				scroll = 0;
				return true;
			}
			if (key.getValue() == InputConstants.KEY_BACKSPACE) {
				query = query.substring(0, query.length() - 1);
				scroll = 0;
				return true;
			}
		}
		// Esc steps back: settings to the list, the list out of the menu.
		if (escape && docked) {
			onClose.run();
			return true;
		}
		if (escape) {
			if (detail != null) {
				detail = null;
				expanded = null;
				scroll = 0;
			} else if (section == Section.ADD && (infoHit != null || infoItem != null)) {
				closeInfo();
			} else if (live() && panelSection()) {
				closePanelSection();
			} else if (live() && !panelMode()) {
				backToPanel();
			} else {
				leave();
			}
			return true;
		}
		// The menu key back to the game: with the same slide away as the other ways out.
		if (!docked && Features.isMenuKey(key)) {
			// Still held from opening the control panel (the key repeats): not a press to close on.
			if (!Features.menuKeyHeld()) exit(() -> {
				if (pl.aerion.mod.platform.Game.screen() instanceof pl.aerion.mod.platform.EditorScreen s) s.onClose();
			});
			return true;
		}
		return false;
	}

	@Override
	public boolean charTyped(int codepoint) {
		if (justBound) return true;
		if (fieldKey != null) {
			int max = fieldKey.startsWith("cmd:") ? pl.aerion.mod.features.CommandKeys.MAX_TEXT : 400;
			if (fieldText.length() < max && !Character.isISOControl(codepoint)) fieldText += new String(Character.toChars(codepoint));
			return true;
		}
		if (naming != null) {
			if (namingFresh) naming.name = "";
			namingFresh = false;
			if (naming.name.length() < 32 && !Character.isISOControl(codepoint)) naming.name += new String(Character.toChars(codepoint));
			return true;
		}
		if (hexRow != null) {
			if (Character.digit(codepoint, 16) >= 0 && hexText.length() < 6) {
				hexText += Character.toLowerCase((char) codepoint);
				if (hexText.length() == 6) {
					hexSet.accept("#" + hexText);
					touch();
					hexRow = null;
				}
			}
			return true;
		}
		if (wheelPicking != null) {
			if (wheelFind.length() < 30 && !Character.isISOControl(codepoint)) wheelFind += new String(Character.toChars(codepoint));
			return true;
		}
		if (finding) {
			if (find.length() < 40 && Character.isValidCodePoint(codepoint) && !Character.isISOControl(codepoint)) {
				find += new String(Character.toChars(codepoint));
				scroll = 0;
				findPick = 0;
			}
			return true;
		}
		// On the page that adds mods typing searches Modrinth, also beside the list of sections.
		boolean adding = section == Section.ADD && detail == null && (!panelMode() || panelSection());
		if (!adding && (panelMode() || (live() && (section == Section.HUD || section == Section.FEATURES || section == Section.START)))) {
			if (find.isEmpty() && Character.isWhitespace(codepoint)) return true;
			if (find.length() < 40 && Character.isValidCodePoint(codepoint) && !Character.isISOControl(codepoint)) {
				finding = true;
				find += new String(Character.toChars(codepoint));
				scroll = 0;
			}
			return true;
		}
		if (!searchable()) return false;
		if (query.length() < 40 && Character.isValidCodePoint(codepoint) && !Character.isISOControl(codepoint)) {
			query += new String(Character.toChars(codepoint));
			scroll = 0;
		}
		return true;
	}

	private void bindCommand(InputConstants.Key key) {
		capturingCmd.key = key.getName();
		pl.aerion.mod.features.CommandKeys.save();
	}

	private void bind(InputConstants.Key key) {
		capturing.setKey(key);
		KeyMapping.resetMapping();
		Minecraft.getInstance().options.save();
	}

	@Override
	public void dragged(double px, double py, int screenW, int screenH) {
		if (hudDrag != null && hudCorner >= 0) {
			HudEditor.resizeAt(hudDrag, hudCorner, hudFixedX, hudFixedY, hudStartW, hudStartH, hudStartScale, px, py, guiW, guiH);
			changed = true;
			return;
		}
		if (hudDrag != null) {
			int[] b = Hud.BOUNDS.get(hudDrag);
			if (b == null) return;
			if (!hudMoved && Math.abs(px - hudPressX) + Math.abs(py - hudPressY) < 3) return;
			// A locked module stays put; letting go still opens its settings.
			if (HudEditor.locked(hudDrag)) return;
			hudMoved = true;
			int[] guides = HudEditor.moveTo(hudDrag, b, px - hudGrabX, py - hudGrabY, guiW, guiH);
			guideX = guides[0];
			guideY = guides[1];
			changed = true;
			return;
		}
		if (sliding != null) {
			hitY = Math.max(0, Math.min(1, (py * toUnits - sliding.y) / Math.max(1, sliding.h - 1)));
			sliding.fire(px * toUnits);
			MenuSounds.tick((int) (px * toUnits));
		}
	}

	@Override
	public void released() {
		sliding = null;
		previewGrab = Float.NaN;
		if (hudDrag != null && !hudMoved && !hudDrag.equals(detail)) {
			section = Section.HUD;
			liveTab = 0;
			detail = hudDrag;
			sub = Sub.GENERAL;
			expanded = null;
			capturing = null;
			scroll = 0;
			reveal = true;
			find = "";
			finding = false;
		}
		hudDrag = null;
		hudCorner = -1;
		guideX = -1;
		guideY = -1;
	}

	@Override
	public void scrolled(double px, double py, double amount) {
		// The wheel over a module beside the panel makes it bigger or smaller.
		if (panelMode() && dragHud() && hudDrag == null && !onPanel(px * toUnits, py * toUnits)) {
			String id = HudEditor.at(px, py);
			if (id != null && !isFeature(id) && HudEditor.wheelScale(id, amount, guiW, guiH)) {
				changed = true;
				return;
			}
		}
		if (splitX >= 0 && px * toUnits < splitX) listScroll -= (int) Math.signum(amount) * ROW * 2;
		else scroll -= (int) Math.signum(amount) * ROW * 2;
	}

	@Override
	public void close() {
		if (changed) AerionClient.saveHud();
		changed = false;
		Recent.save();
		if (gameOptionsChanged) Features.saveOptions();
		gameOptionsChanged = false;
		Waypoints.save();
		GameMods.closed();
		addOpen = false;
	}

	// --- window ------------------------------------------------------------------------------
	@Override
	public void render(Gfx gfx, int mx, int my) {
		hits.clear();
		rowsDrawn.clear();
		cardSeq = 0;
		inCard = false;
		foldCard = false;
		g = gfx;
		Theme t = AerionClient.theme();
		text = t != null ? t.text : 0xFFFFFFFF;
		muted = t != null ? t.textMuted : 0xFFAAAAAA;
		accent = t != null ? t.accent : 0xFF7AA2FF;
		accentText = t != null ? t.accentText : 0xFF111111;
		surface = Colors.alpha(t != null ? t.surface : 0xFF1A1A1A, 0xFF);
		sidebar = Colors.mix(surface, 0xFF000000, t != null && t.light ? 0.04f : 0.18f);
		tile = Colors.mix(surface, text, 0.05f);
		line = Colors.mix(surface, text, 0.14f);
		control = Colors.mix(surface, text, 0.09f);
		track = Colors.mix(surface, text, 0.2f);
		String look = menuLook();
		int[] base = {surface, sidebar, tile, control, line, track, text, muted};
		int[] lookTo = lookPalette(look, base, accent);
		long lookNow = System.nanoTime();
		if (shownLook == null) shownLook = look;
		if (!look.equals(shownLook)) {
			// From what was on screen (also when it was itself still changing).
			lookFrom = lookShown != null ? lookShown : lookPalette(shownLook, base, accent);
			shownLook = look;
			lookAt = lookNow;
		}
		float lt = lookFrom == null || !animationsOn() ? 1f : Math.min(1f, (lookNow - lookAt) / 4.5e8f);
		int[] pal = lookTo;
		if (lt < 1f) {
			float e = lt * lt * lt * (lt * (lt * 6 - 15) + 10);
			pal = new int[lookTo.length];
			for (int i = 0; i < 8; i++) pal[i] = Colors.mix(lookFrom[i], lookTo[i], e);
			for (int i = 8; i < lookTo.length; i++) pal[i] = Math.round(lookFrom[i] + (lookTo[i] - lookFrom[i]) * e);
		} else {
			lookFrom = null;
		}
		lookShown = pal;
		surface = pal[0];
		sidebar = pal[1];
		tile = pal[2];
		control = pal[3];
		line = pal[4];
		track = pal[5];
		text = pal[6];
		muted = pal[7];
		glassBlend = pal[8];
		cornersNow = pal[9] / 1000f;
		long now = System.nanoTime();
		if (!openSounded) {
			openSounded = true;
			if (!docked) MenuSounds.open();
		}
		if (flashRow != null && now - flashAt > 2_400_000_000L) flashRow = null;
		if (lastFrame != 0) dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
		lastFrame = now;

		// Out of a world the chosen menu background is already there, blurred, as behind the game's own menus.
		if (!docked && !veil() && Minecraft.getInstance().level == null && t != null) {
			Draw.background(g, t, 0xFF);
			Particles.draw(g, t);
		}
		// A whole number of screen pixels per unit keeps text and lines sharp; about 60% of the
		// window's height, so a large window with a high GUI scale doesn't get a huge menu.
		int k = Gfx.realGuiScale(), realH = g.height() * k, realW = g.width() * k;
		int p = Math.max(2, (int) (realH * 0.62f / 280));
		toUnits = (float) k / p;
		unitsW = realW / p;
		unitsH = realH / p;
		mouseX = (int) (mx * toUnits);
		mouseY = (int) (my * toUnits);
		// Live: the HUD stays in view, as in game; the module under the pointer (or open) is marked
		// on it, a switched-off one shown faintly where it would be.
		boolean panel = panelMode();
		int[] focus = null;
		String focusId = null;
		boolean focusOn = false;
		guiW = g.width();
		guiH = g.height();
		if (panel) {
			Hud.render(g, true, false);
			// A module under the pointer (beside the panel) can be dragged: it is marked as on hover.
			hudHover = hudDrag == null && dragHud() && !onPanel(mouseX, mouseY) ? HudEditor.at(mx, my) : null;
			// Its corner squares stick out of it: on one, the module stays marked.
			if (hudHover == null && hudDrag == null && handlesOn != null && Hud.BOUNDS.get(handlesOn) != null
					&& HudEditor.cornerAt(Hud.BOUNDS.get(handlesOn), mx, my) >= 0) hudHover = handlesOn;
			handlesOn = null;
			if (hudDrag != null) {
				if (guideX >= 0) Draw.vline(g, guideX, 0, guiH, accent);
				if (guideY >= 0) Draw.hline(g, 0, guideY, guiW, accent);
			}
			focusId = hudDrag != null ? hudDrag : liveHover != null ? liveHover : hudHover != null ? hudHover : detail;
			if (focusId != null && !isFeature(focusId) && !pl.aerion.mod.features.Streamer.hides(focusId)) {
				focusOn = enabled(AerionClient.hud(), focusId);
				focus = focusOn && Hud.BOUNDS.containsKey(focusId) ? Hud.BOUNDS.get(focusId) : Hud.drawGhost(g, focusId);
			}
			// Not while a module is dragged: the panel would jump about under the pointer.
			if (hudDrag == null) liveSide(focusId, focus);
		}
		Draw.corners = cornersNow;
		g.push();
		g.scale(1f / toUnits);
		Gfx.pixels(p);
		float open = animationsOn() ? Hud.spring(Math.min(1f, (now - openedAt) / 3.2e8f)) : 1f;
		// Leaving: speeding up as it goes, then the next page (or the game) takes over.
		float gone = 0f;
		if (closingAt > 0) {
			float et = Math.min(1f, (now - closingAt) / EXIT_NS);
			gone = et * et * et;
			if (et >= 1f) {
				closingAt = -1;
				Runnable after = afterClose;
				afterClose = null;
				if (after != null) Minecraft.getInstance().execute(after);
			}
		}
		if (closingAt < 0) gone = 1f;
		if (panel) {
			if (focus != null && gone == 0f) mark(focus, focusId, focusOn);
			// The panel slides in from its edge, and back out past it when leaving.
			float away = (1f - open) * 30f + gone * (panelW + 12f);
			g.translate(liveLeft ? -away : away, 0);
		} else {
			// The window springs open: it grows from a little smaller and settles with a small
			// overshoot; leaving, it shrinks and sinks away.
			float pop = (0.9f + 0.1f * open) * (1f - 0.25f * gone);
			g.translate(unitsW / 2f * (1 - pop), unitsH / 2f * (1 - pop) + gone * 30f);
			g.scale(pop);
		}
		// Between the live panel and the full window the frame morphs from one to the other, the new
		// view showing inside it as it goes.
		if (lastPanel != null && lastPanel != panel && lastRect != null && animationsOn()) {
			morphFrom = lastRect;
			morphAt = now;
		}
		lastPanel = panel;
		float mt = morphFrom == null ? 1f : Math.min(1f, (now - morphAt) / 2.8e8f);
		if (mt >= 1f) morphFrom = null;
		try {
			if (morphFrom != null) {
				int[] to = targetRect(panel);
				float e = 1f - (float) Math.pow(1f - mt, 3);
				int rx = Math.round(morphFrom[0] + (to[0] - morphFrom[0]) * e), ry = Math.round(morphFrom[1] + (to[1] - morphFrom[1]) * e);
				int rw = Math.round(morphFrom[2] + (to[2] - morphFrom[2]) * e), rh = Math.round(morphFrom[3] + (to[3] - morphFrom[3]) * e);
				Draw.shadow(g, rx, ry, rw, rh, 6);
				Draw.rounded(g, rx, ry, rw, rh, 6, Colors.alpha(surface, glass() * 3 / 4));
				g.scissor(rx, ry, rx + rw, ry + rh);
				try {
					window();
				} finally {
					g.endScissor();
				}
				Draw.control(g, rx, ry, rw, rh, 6, line, 0);
			} else {
				window();
			}
			lastRect = new int[] {panelX, panelY, panelW, panelH};
		} finally {
			Draw.corners = 1f;
			Gfx.pixels(0);
			g.pop();
		}
	}

	/** Whether the last frame showed the live panel, and where its frame was (menu units). */
	private Boolean lastPanel;
	private int[] lastRect, morphFrom;
	private long morphAt;

	/** Where the panel or the full window will be (menu units), for the morph between them. */
	private int[] targetRect(boolean panel) {
		if (panel) {
			int w = Math.min(unitsW - 12, liveW < 0 ? LIVE_W : Math.round(liveW));
			return new int[] {liveLeft ? 6 : unitsW - w - 6, 6, w, unitsH - 12};
		}
		int w = Math.min(unitsW - 12, newLayout() ? WIN_W_NEW : WIN_W), h = Math.min(unitsH - 12, WIN_H);
		return new int[] {(unitsW - w) / 2, (unitsH - h) / 2, w, h};
	}

	private void window() {
		if (quick) {
			quickWindow();
			return;
		}
		// The start page belongs to the new layout.
		if (section == Section.START && (!newLayout() || docked)) section = Section.HUD;
		if (panelMode()) {
			liveWindow();
			return;
		}
		if (cards()) {
			cardsWindow();
			return;
		}
		int winW, winH, left, top, side;
		if (docked) {
			// Full height at the screen's edge, so the HUD stays in view beside it.
			winW = Math.min(unitsW - 12, DOCK_W);
			winH = unitsH - 12;
			left = dockLeft ? 6 : unitsW - winW - 6;
			top = 6;
			side = 0;
		} else {
			winW = Math.min(unitsW - 12, newLayout() ? WIN_W_NEW : WIN_W);
			winH = Math.min(unitsH - 12, WIN_H);
			left = (unitsW - winW) / 2;
			top = (unitsH - winH) / 2;
			side = SIDE;
		}
		panelX = left;
		panelY = top;
		panelW = winW;
		panelH = winH;
		Draw.shadow(g, left, top, winW, winH, 6);
		// A little see-through (the player's choice), with a faint light along the top edge like glass.
		glass = glass();
		// Lighter at the top, a touch denser at the bottom, so the world shows through mostly up high.
		int lit = Colors.mix(surface, text, 0.03f);
		Draw.roundedGradient(g, left, top, winW, winH, 6, Colors.alpha(lit, Math.max(0, glass - 0x10)), Colors.alpha(surface, Math.min(0xFF, glass + 0x10)));
		if (glass < 0xFF) Draw.hline(g, left + 6, top + 1, winW - 12, Colors.alpha(text, 0x18));
		if (fromTitle) {
			if (titleSkins) skinsSidebar(left, top, winH);
			else modsSidebar(left, top, winH);
			Draw.vline(g, left + SIDE, top + 1, winH - 2, line);
		} else if (!docked) {
			sidebar(left, top, winH);
			Draw.vline(g, left + SIDE, top + 1, winH - 2, line);
		}
		Draw.control(g, left, top, winW, winH, 6, line, 0);

		int mainX = left + side + 10, mainW = winW - side - 20;
		iconButton(left + winW - 20, top + 6, 14, "close", this::leave);
		if (live()) cornersIcon(left + winW - 36, top + 6, 14, false, this::backToPanel);
		boolean searching = !find.isEmpty();
		splitX = -1;
		if (live() && !searching && (section == Section.HUD || section == Section.FEATURES) && mainW >= SPLIT_MIN && (detail == null || !FULL_PAGE.contains(detail))) {
			liveSplit(left, top, winW, winH, mainX, mainW);
			return;
		}
		if (!docked && !searching && detail != null && newLayout() && (section == Section.HUD || section == Section.FEATURES) && mainW >= SPLIT_MIN && !FULL_PAGE.contains(detail)) {
			split(left, top, winW, winH, mainX, mainW);
			return;
		}
		if (docked && !searching && detail != null) {
			dockedPage(top, winH, mainX, mainW, left + winW);
			return;
		}
		int head;
		if (searching) {
			Txt.Display.draw(g, Lang.tr("aerion.find.title"), mainX, top + 13, HEADING, text);
			Txt.draw(g, Lang.tr("aerion.find.hint"), mainX, top + 25, SMALL, muted);
			head = 34;
		} else {
			head = detail != null ? pageHead(mainX, top + 6, mainW - 18) : listHead(mainX, top + 7);
			if (detail == null && (section == Section.HUD || section == Section.FEATURES)) searchBox(left + winW - 134, top + 6, 110);
		}

		pageBody(left + side, left + winW - 1, top + head, top + winH - 4, mainX, mainW, searching, left + winW - 5);
	}

	/**
	 * The open page under its heading, between `vTop` and `vBottom`: clipped, scrolled, sliding in
	 * when it changes, with its scroll bar at `barX`.
	 */
	private void pageBody(int clipL, int clipR, int vTop, int vBottom, int mainX, int mainW, boolean searching, int barX) {
		viewTop = vTop;
		viewBottom = vBottom;
		int maxScroll = Math.max(0, contentHeight - (viewBottom - viewTop));
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		clipping = true;
		g.scissor(clipL, viewTop, clipR, viewBottom);
		x = mainX;
		colW = mainW;
		y = viewTop + 2 - scroll;
		int start = y;
		// A new page slides in from the side with a little overshoot.
		String key = section + "/" + detail + "/" + sub;
		if (!key.equals(pageKey)) {
			pageKey = key;
			pageAt = System.nanoTime();
		}
		float slideIn = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
		g.push();
		g.translate((1f - slideIn) * 14f, 0);
		if (searching) resultsPage();
		else if (detail != null) detailBody();
		else switch (section) {
			case START -> startPage();
			case HUD, FEATURES -> {
				if (cards()) cardGrid(mainX, mainW);
				else tiles(mainX, mainW, found(List.of(section == Section.HUD ? Features.MODULE_IDS : FEATURES)));
			}
			case SOUNDS -> soundsPage();
			case WAYPOINTS -> waypointsPage();
			case MIRRORS -> mirrorsPage();
			case PROFILES -> profilesPage();
			case KEYS -> keysPage();
			case ADD -> addPage();
			case GAME -> gamePage();
			case INVENTORY -> inventoryPage();
			case LOOK -> lookPage();
			case SKINS -> skinsPage();
		}
		g.pop();
		contentHeight = y - start + 6;
		g.endScissor();
		clipping = false;
		if (maxScroll > 0) {
			int view = viewBottom - viewTop;
			int barH = Math.max(12, view * view / Math.max(1, contentHeight));
			int barY = viewTop + (view - barH) * scroll / maxScroll;
			Draw.rounded(g, barX, barY + 1, 2, barH - 2, 1, Colors.mix(surface, text, 0.3f));
		}
	}

	/**
	 * The list and one module's settings side by side: the list keeps its place and scroll while
	 * modules are set up one after another; each side scrolls on its own.
	 */
	private void split(int left, int top, int winW, int winH, int mainX, int mainW) {
		int inspW = Math.min(250, mainW * 52 / 100), listW = mainW - inspW - 14;
		int inspX = mainX + listW + 14;
		splitX = inspX - 7;
		int head = listHead(mainX, top + 7);
		searchBox(mainX + listW - 110, top + 6, 110);
		// The inspector's own heading: what it is and its switch (the window's close button beside).
		HudConfig cfg = AerionClient.hud();
		Icons.draw(g, detail, inspX, top + 9, 11, accent);
		Txt.Display.draw(g, ellipsize(name(detail), inspW - 60), inspX + 15, top + 14, HEADING, text);
		boolean on = enabled(cfg, detail);
		int sx = inspX + inspW - 46;
		switchAt("head" + detail, sx, top + 9, on);
		hit(sx - 2, top + 6, 24, 14, f -> {
			setEnabled(cfg, detail, !on);
			touch();
		}, false);
		viewTop = top + head;
		viewBottom = top + winH - 4;
		Draw.vline(g, splitX, viewTop - 6, viewBottom - viewTop + 2, line);
		clipping = true;

		// The list.
		int maxList = Math.max(0, listHeight - (viewBottom - viewTop));
		listScroll = Math.max(0, Math.min(maxList, listScroll));
		g.scissor(mainX - 2, viewTop, mainX + listW + 2, viewBottom);
		x = mainX;
		colW = listW;
		y = viewTop + 2 - listScroll;
		int start = y;
		tiles(mainX, listW, found(List.of(section == Section.HUD ? Features.MODULE_IDS : FEATURES)));
		listHeight = y - start + 6;
		g.endScissor();
		bar(mainX + listW + 2, listScroll, maxList, listHeight);

		// The inspector, under the module's preview.
		viewTop = pinPreview(inspX, viewTop, inspW);
		int maxScroll = Math.max(0, contentHeight - (viewBottom - viewTop));
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		g.scissor(inspX - 2, viewTop, left + winW - 1, viewBottom);
		x = inspX;
		colW = inspW;
		y = viewTop + 2 - scroll;
		start = y;
		String key = section + "/" + detail;
		if (!key.equals(pageKey)) {
			pageKey = key;
			pageAt = System.nanoTime();
		}
		float slideIn = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
		g.push();
		g.translate((1f - slideIn) * 10f, 0);
		inspector();
		g.pop();
		contentHeight = y - start + 6;
		g.endScissor();
		clipping = false;
		bar(left + winW - 5, scroll, maxScroll, contentHeight);
	}

	/**
	 * The panel beside the HUD layout: the same settings as the menu's own side panel (the module's
	 * preview, its sections as tabs), under a heading with its name and switch.
	 */
	private void dockedPage(int top, int winH, int mainX, int mainW, int right) {
		HudConfig cfg = AerionClient.hud();
		Icons.draw(g, detail, mainX, top + 9, 11, accent);
		Txt.Display.draw(g, ellipsize(name(detail), mainW - 62), mainX + 15, top + 14, HEADING, text);
		boolean on = enabled(cfg, detail);
		int sx = mainX + mainW - 44;
		switchAt("head" + detail, sx, top + 9, on);
		hit(sx - 2, top + 6, 24, 14, f -> {
			setEnabled(cfg, detail, !on);
			touch();
		}, false);
		viewTop = pinPreview(mainX, top + 28, mainW);
		viewBottom = top + winH - 4;
		int maxScroll = Math.max(0, contentHeight - (viewBottom - viewTop));
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		clipping = true;
		g.scissor(mainX - 2, viewTop, right - 1, viewBottom);
		x = mainX;
		colW = mainW;
		y = viewTop + 2 - scroll;
		int start = y;
		String key = "docked/" + detail;
		if (!key.equals(pageKey)) {
			pageKey = key;
			pageAt = System.nanoTime();
		}
		float slideIn = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
		g.push();
		g.translate((1f - slideIn) * 10f, 0);
		try {
			inspector();
		} finally {
			g.pop();
		}
		contentHeight = y - start + 6;
		g.endScissor();
		clipping = false;
		bar(right - 5, scroll, maxScroll, contentHeight);
	}

	// --- cards layout --------------------------------------------------------------------------
	/**
	 * "Cards", for players coming from other clients: sections as tabs along the top, the HUD
	 * profiles on the left, and every module and feature as a card with an Options button over a
	 * bar that switches it on and off.
	 */
	static boolean cardsLayout() {
		HudConfig cfg = AerionClient.hud();
		return cfg != null && "cards".equals(HudConfig.opt(cfg.feature("menus"), "layout", "live"));
	}

	private boolean cards() {
		return !docked && !fromTitle && cardsLayout();
	}

	/** Which cards the grid shows: everything, the HUD's modules or the game's features. Kept between openings. */
	private static String cardsKind = "all";
	/** The grid's cards in name order, per kind; made again when the language changes. */
	private static final Map<String, List<String>> CARDS_SORTED = new HashMap<>();
	private static String cardsLang = "";
	private static final java.text.Collator BY_NAME = java.text.Collator.getInstance();
	private static final int TOP_BAR = 24, CARD_H = 70;
	private static final int ON_GREEN = 0xFF3FB950, OFF_RED = 0xFFE5484D;

	private void cardsWindow() {
		if (section == Section.START) section = Section.HUD;
		int winW = Math.min(unitsW - 12, WIN_W_NEW), winH = Math.min(unitsH - 12, WIN_H);
		int left = (unitsW - winW) / 2, top = (unitsH - winH) / 2;
		panelX = left;
		panelY = top;
		panelW = winW;
		panelH = winH;
		Draw.shadow(g, left, top, winW, winH, 6);
		glass = glass();
		int lit = Colors.mix(surface, text, 0.03f);
		Draw.roundedGradient(g, left, top, winW, winH, 6, Colors.alpha(lit, Math.max(0, glass - 0x10)), Colors.alpha(surface, Math.min(0xFF, glass + 0x10)));
		if (glass < 0xFF) Draw.hline(g, left + 6, top + 1, winW - 12, Colors.alpha(text, 0x18));
		boolean mods = section == Section.HUD || section == Section.FEATURES || section == Section.PROFILES;
		int side = mods ? SIDE : 0, bodyTop = top + TOP_BAR;
		cardsTabs(left, top, winW);
		Draw.hline(g, left + 1, bodyTop, winW - 2, line);
		splitX = -1;
		if (mods) {
			cardsSide(left, bodyTop, winH - TOP_BAR);
			Draw.vline(g, left + SIDE, bodyTop + 1, winH - TOP_BAR - 2, line);
		}
		Draw.control(g, left, top, winW, winH, 6, line, 0);

		int mainX = left + side + 10, mainW = winW - side - 20;
		boolean searching = !find.isEmpty();
		int head;
		if (searching) {
			Txt.Display.draw(g, Lang.tr("aerion.find.title"), mainX, bodyTop + 13, HEADING, text);
			Txt.draw(g, Lang.tr("aerion.find.hint"), mainX, bodyTop + 25, SMALL, muted);
			head = 34;
		} else if (detail != null) {
			head = pageHead(mainX, bodyTop + 6, mainW - 18);
		} else if (section == Section.HUD || section == Section.FEATURES) {
			head = cardsChips(mainX, bodyTop + 7, mainW);
		} else {
			head = listHead(mainX, bodyTop + 7);
		}
		pageBody(left + side, left + winW - 1, bodyTop + head, top + winH - 4, mainX, mainW, searching, left + winW - 5);
	}

	/** The top bar: the logo, the sections as tabs (just icons when the window is too narrow), and close. */
	private void cardsTabs(int left, int top, int winW) {
		Theme t = AerionClient.theme();
		Logo.draw(g, t, left + 9, top + 6, 12);
		Section[] tabs = {Section.HUD, Section.SOUNDS, Section.WAYPOINTS, Section.MIRRORS, Section.KEYS, Section.ADD, Section.GAME, Section.INVENTORY, Section.LOOK};
		String[] icons = {"features", "sounds", "waypoints", "mirrors", "keys", "addMods", "brush", "inventory", "look"};
		if (!GameMods.available()) {
			tabs = without(tabs, 5);
			icons = without(icons, 5);
		}
		String[] labels = new String[tabs.length];
		int tx = left + 14 + Logo.width(12), room = left + winW - 26 - tx, full = 0;
		for (int i = 0; i < tabs.length; i++) {
			labels[i] = Lang.tr(tabs[i] == Section.HUD ? "aerion.editor.menu" : "aerion.nav." + navKey(tabs[i]));
			full += Math.round(Txt.width(labels[i], SMALL)) + 22;
		}
		boolean named = full <= room;
		for (int i = 0; i < tabs.length; i++) {
			Section s = tabs[i];
			boolean on = s == section || (s == Section.HUD && (section == Section.FEATURES || section == Section.PROFILES));
			boolean showName = named || on;
			int w = showName ? Math.round(Txt.width(labels[i], SMALL)) + 22 : 18, h = 15, ty = top + 5;
			boolean over = inside(tx, ty, w, h);
			if (on || over) Draw.rounded(g, tx, ty, w, h, 3, on ? picked() : control);
			Icons.draw(g, icons[i], tx + 5, ty + 3.5f, 8, on ? accent : over ? text : muted);
			if (showName) Txt.draw(g, labels[i], tx + 16, ty + h / 2f, SMALL, on || over ? text : muted);
			hit(tx, ty, w, h, f -> go(s, null), false);
			tx += w + 2;
		}
		iconButton(left + winW - 20, top + 5, 14, "close", this::leave);
	}

	private static <T> T[] without(T[] all, int at) {
		T[] out = java.util.Arrays.copyOf(all, all.length - 1);
		System.arraycopy(all, at + 1, out, at, out.length - at);
		return out;
	}

	/** The left column: the HUD profiles (a click switches, the cog opens its settings), a new one, and the HUD layout. */
	private void cardsSide(int left, int top, int h) {
		HudConfig cfg = AerionClient.hud();
		int side = Colors.alpha(sidebar, glass);
		g.scissor(left, top, left + 6, top + h);
		Draw.rounded(g, left, top - 6, 12, h + 6, 6, side);
		g.endScissor();
		g.fill(left + 6, top + 1, left + SIDE, top + h, side);
		int nx = left + 5, w = SIDE - 10, rowH = 18;
		Txt.Display.draw(g, Lang.tr("aerion.nav.profiles").toUpperCase(Locale.ROOT), nx + 4, top + 10, 5f, Colors.mix(sidebar, muted, 0.85f));
		int listTop = top + 18, foot = top + h - 44;
		List<String> names = Profiles.names(cfg);
		String active = Profiles.active(cfg);
		// Only whole rows, so nothing half hidden can be clicked; the wheel over the column scrolls it.
		splitX = left + SIDE;
		int fit = Math.max(1, (foot - listTop) / rowH), first = Math.max(0, Math.min(names.size() - fit, listScroll / rowH));
		listScroll = first * rowH;
		for (int i = first; i < Math.min(names.size(), first + fit); i++) {
			String name = names.get(i);
			int ry = listTop + (i - first) * rowH;
			boolean on = name.equals(active), over = inside(nx, ry, w, rowH - 2);
			if (on || over) Draw.rounded(g, nx, ry, w, rowH - 2, 3, on ? picked() : control);
			Icons.draw(g, "packs", nx + 4, ry + 3, 10, on ? accent : muted);
			Txt.draw(g, ellipsize(name, w - 36), nx + 18, ry + (rowH - 2) / 2f, TEXT, on || over ? text : muted);
			iconButton(nx + w - 15, ry + 1, 14, "settings", () -> {
				commitField();
				if (!name.equals(Profiles.active(cfg))) Profiles.switchTo(cfg, name);
				go(Section.PROFILES, null);
			});
			if (!on) hit(nx, ry, w, rowH - 2, f -> {
				commitField();
				Profiles.switchTo(cfg, name);
			}, false);
		}
		// Below: a new profile (a copy of this one), then the one loud button, to the HUD layout.
		int by = foot + 4, bh = 15;
		String add = "+ " + Lang.tr("aerion.profile.addLong");
		smallButton(nx, by, w, bh, ellipsize(add, w - 8, SMALL), false, () -> {
			commitField();
			Profiles.add(cfg);
			go(Section.PROFILES, null);
		});
		by += bh + 4;
		boolean over = inside(nx, by, w, 19);
		block(nx, by, w, 19, over ? Colors.mix(accent, 0xFFFFFFFF, 0.12f) : accent);
		Txt.center(g, ellipsize(Lang.tr("aerion.live.editHudShort"), w - 8), nx + w / 2f, by + 17 / 2f, TEXT, accentText);
		hit(nx, by, w, 19, f -> toLayout(), false);
	}

	/** Over the grid: which cards (all, HUD, features) and the search, which typing goes straight to. */
	private int cardsChips(int cx, int cy, int w) {
		int bx = cx;
		for (String k : new String[] {"all", "hud", "features"}) {
			String label = Lang.tr("aerion.menu." + k);
			int cw = Math.round(Txt.width(label, SMALL)) + 14;
			boolean on = k.equals(cardsKind) && query.isEmpty(), over = inside(bx, cy, cw, 14);
			Draw.rounded(g, bx, cy, cw, 14, 3, on ? picked() : over ? control : tile);
			Txt.center(g, label, bx + cw / 2f, cy + 7, SMALL, on || over ? text : muted);
			hit(bx, cy, cw, 14, f -> {
				cardsKind = k;
				query = "";
				scroll = 0;
			}, false);
			bx += cw + 3;
		}
		int sw = Math.min(130, cx + w - bx - 8);
		if (sw > 40) searchBox(cx + w - sw, cy, sw);
		return 26;
	}

	/** The cards for the chosen kind, or for the search, in name order. */
	private List<String> cardIds() {
		String lang = name("fps") + name("zoom");
		if (!lang.equals(cardsLang)) {
			CARDS_SORTED.clear();
			cardsLang = lang;
		}
		List<String> sorted = CARDS_SORTED.computeIfAbsent(cardsKind, k -> {
			List<String> all = new ArrayList<>();
			if (!k.equals("features")) all.addAll(List.of(Features.MODULE_IDS));
			if (!k.equals("hud")) all.addAll(List.of(FEATURES));
			all.sort((a, b) -> BY_NAME.compare(name(a), name(b)));
			return List.copyOf(all);
		});
		if (query.isEmpty()) return sorted;
		List<String> found = found(List.of());
		found.sort((a, b) -> BY_NAME.compare(name(a), name(b)));
		return found;
	}

	private void cardGrid(int left, int w) {
		HudConfig cfg = AerionClient.hud();
		List<String> items = cardIds();
		if (items.isEmpty()) {
			note(Lang.tr("aerion.sound.empty"));
			return;
		}
		int cols = Math.max(2, Math.min(5, (w + GAP) / (100 + GAP)));
		int cw = (w - (cols - 1) * GAP) / cols;
		for (int i = 0; i < items.size(); i++) {
			int ty = y + (i / cols) * (CARD_H + GAP);
			if (ty + CARD_H < viewTop || ty > viewBottom) continue;
			cardAt(cfg, items.get(i), left + (i % cols) * (cw + GAP), ty, cw, CARD_H);
		}
		y += ((items.size() + cols - 1) / cols) * (CARD_H + GAP);
	}

	/**
	 * One card: the icon and the name, an Options button (and beside it the HUD layout for a module,
	 * or the key for a feature that has one), and a bar that says whether it is on and switches it.
	 */
	private void cardAt(HudConfig cfg, String id, int cx, int cy, int w, int h) {
		boolean on = enabled(cfg, id), over = inside(cx, cy, w, h);
		float lift = ease("card" + id, over ? 1 : 0);
		Draw.rounded(g, cx, cy, w, h, 4, Colors.mix(tile, control, lift));
		Icons.draw(g, id, cx + (w - 16) / 2f, cy + 7, 16, on ? accent : muted);
		Txt.center(g, ellipsize(name(id), w - 10, SMALL), cx + w / 2f, cy + 31, SMALL, on || over ? text : muted);
		int pad = 4, bw = w - 2 * pad;
		// The bar: green when on, red when off, as players know it from other clients; soft, so a
		// page of cards is not a wall of colour.
		int barY = cy + h - pad - 14;
		boolean overBar = inside(cx + pad, barY, bw, 14);
		int bar = on ? Colors.mix(control, ON_GREEN, overBar ? 0.85f : 0.7f) : Colors.mix(control, OFF_RED, overBar ? 0.6f : 0.4f);
		block(cx + pad, barY, bw, 14, bar);
		int barText = Colors.luminance(bar) > 0.55f ? 0xFF111111 : 0xFFFFFFFF;
		Txt.center(g, Lang.tr(on ? "aerion.menu.on" : "aerion.menu.off"), cx + w / 2f, barY + 6, SMALL, barText);
		hit(cx + pad, barY, bw, 14, f -> {
			setEnabled(cfg, id, !on);
			changed = true;
			Recent.note(id);
		}, false);
		// Options, and the second small button.
		int oy = barY - 15;
		boolean module = !isFeature(id), key = !module && Features.key(id) != null;
		int ow = module || key ? bw - 15 : bw;
		smallButton(cx + pad, oy, ow, 13, Lang.tr("aerion.menu.options").toUpperCase(Locale.ROOT), false, () -> openCard(id, Sub.GENERAL));
		if (module) iconButton(cx + pad + ow + 2, oy, 13, "layout", this::toLayout);
		else if (key) iconButton(cx + pad + ow + 2, oy, 13, "keys", () -> openCard(id, Sub.KEY));
		hit(cx, cy, w, h, f -> openCard(id, Sub.GENERAL), false);
	}

	private void openCard(String id, Sub tab) {
		detail = id;
		section = isFeature(id) ? Section.FEATURES : Section.HUD;
		sub = tab;
		expanded = null;
		scroll = 0;
	}

	// --- live layout ---------------------------------------------------------------------------
	/** The live panel's width (menu units) and the height of one of its rows. */
	private static final int LIVE_W = 220, LIVE_ROW = 18;
	/** The settings column the panel grows by when a module or feature is opened. */
	private static final int LIVE_INSP_W = 240;
	/** The panel's width as it eases between the list alone and the list with settings (-1: not drawn yet). */
	private float liveW = -1;
	/** A HUD module dragged beside the live panel, where it was grabbed, and the lines it snaps to (GUI pixels). */
	private String hudDrag, hudHover;
	private double hudGrabX, hudGrabY, hudPressX, hudPressY;
	private boolean hudMoved;
	/** A corner of the open module being pulled (-1: none), and the module as it was then. */
	private int hudCorner = -1, hudFixedX, hudFixedY, hudStartW, hudStartH;
	private float hudStartScale;
	/** The module whose corner squares were drawn last frame. */
	private String handlesOn;

	/** The open module can be resized on the HUD: shown there, not locked. */
	private boolean resizable(String id) {
		return id != null && !isFeature(id) && dragHud() && Hud.BOUNDS.containsKey(id) && !HudEditor.locked(id);
	}
	private int guideX = -1, guideY = -1, guiW, guiH;

	/** Whether HUD modules can be dragged beside the open panel (the player's choice, on by default). */
	private static boolean dragHud() {
		HudConfig cfg = AerionClient.hud();
		return cfg == null || "1".equals(HudConfig.opt(cfg.feature("menus"), "dragHud", "1"));
	}

	/** Whether a point (menu units) is on the panel as last drawn. */
	private boolean onPanel(double ux, double uy) {
		return ux >= panelX && uy >= panelY && ux < panelX + panelW && uy < panelY + panelH;
	}
	/** The panel's tab: HUD, game, look, more. Kept between openings. */
	private static int liveTab;
	/** The live layout widened to the full window by its button (kept between openings). */
	private static boolean liveWide;
	/** The panel's rows in groups: the group's name first, then what is in it. */
	private static final String[][] HUD_GROUPS = {
		{"info", "text", "fps", "fpsGraph", "ping", "memory", "clock", "session", "server", "speed", "stopwatch", "packs"},
		{"combat", "cps", "keystrokes", "reach", "combo", "armor", "armorWarn", "totems", "totemWarn", "items", "potions", "cooldowns"},
		{"world", "coords", "direction", "minimap", "day", "light", "blockInfo", "death"},
		{"screen", "bossbar", "scoreboard", "chatbox", "title", "actionbar", "playerList", "toggles"}
	};
	private static final String[][] GAME_GROUPS = {
		{"view", "zoom", "freelook", "perspective", "fovKey", "fovLock", "crosshair", "hurtCam", "overlays", "heldItem", "oldAnimations", "motionBlur", "worldColor"},
		{"move", "toggleSprint", "toggleSneak"},
		{"light", "fullbright", "lightLevels", "worldLook", "fog", "chunkBorders", "blockOutline", "effects", "particles", "clearGlass", "itemPhysics"},
		{"combat", "hitboxes", "hitColor", "tntTimer", "ownName", "nameTags", "skinLayers"},
		{"chat", "chat", "food", "shulkerPreview", "quickMove", "invSearch", "tooltips", "badges", "tabList", "toasts"},
		{"tools", "wheel", "hotkeys", "packSets", "streamer", "screens", "screenshots", "backgroundFps", "reconnect", "mapMemory"}
	};
	private static String[][] hudGroups, gameGroups;
	/** The row under the pointer (marked on the HUD next frame); the open row's height last frame. */
	private String liveHover;
	/** Scroll the panel to the open row once (it was opened from the search or another screen). */
	private boolean reveal;
	private boolean liveLeft;
	private float liveSlide = -1;

	/** Groups with everything in `all` that no group names added to the last one. */
	private static String[][] complete(String[][] groups, String[] all) {
		List<String> named = new ArrayList<>();
		for (String[] grp : groups) for (int i = 1; i < grp.length; i++) named.add(grp[i]);
		List<String> rest = new ArrayList<>();
		for (String id : all) if (!named.contains(id)) rest.add(id);
		String[][] out = groups.clone();
		if (rest.isEmpty()) return out;
		List<String> last = new ArrayList<>(List.of(out[out.length - 1]));
		last.addAll(rest);
		out[out.length - 1] = last.toArray(new String[0]);
		return out;
	}

	private static void groups() {
		if (hudGroups == null) {
			hudGroups = complete(HUD_GROUPS, Features.MODULE_IDS);
			gameGroups = complete(GAME_GROUPS, FEATURES);
		}
	}

	/**
	 * The live layout's full window for modules and features: the panel's own rows and groups on
	 * the left, the chosen one's settings on the right, so both sizes look and work alike.
	 */
	private void liveSplit(int left, int top, int winW, int winH, int mainX, int mainW) {
		HudConfig cfg = AerionClient.hud();
		groups();
		liveTab = section == Section.HUD ? 0 : 1;
		int listW = Math.min(232, (mainW - 14) / 2), inspX = mainX + listW + 14, inspW = mainX + mainW - inspX;
		splitX = inspX - 7;
		viewTop = Math.max(top + 28, liveChips(cfg, mainX, top + 8));
		viewBottom = top + winH - 4;
		Draw.vline(g, splitX, top + 6, winH - 12, line);
		clipping = true;

		// The rows.
		int maxList = Math.max(0, listHeight - (viewBottom - viewTop));
		listScroll = Math.max(0, Math.min(maxList, listScroll));
		g.scissor(mainX - 5, viewTop, mainX + listW + 5, viewBottom);
		x = mainX;
		colW = listW;
		y = viewTop + 2 - listScroll;
		int start = y;
		liveHover = null;
		liveList(cfg, liveTab == 0 ? hudGroups : gameGroups);
		listHeight = y - start + 6;
		g.endScissor();
		bar(mainX + listW + 4, listScroll, maxList, listHeight);

		// The settings of the chosen one, or what to do.
		if (detail == null) {
			clipping = false;
			float mid = top + winH / 2f;
			Icons.draw(g, liveTab == 0 ? "fps" : "features", inspX + inspW / 2f - 9, mid - 24, 18, Colors.alpha(muted, 0x90));
			Txt.center(g, ellipsize(Lang.tr("aerion.hint." + navKey(section)), inspW - 10, SMALL), inspX + inspW / 2f, mid + 4, SMALL, muted);
			return;
		}
		Icons.draw(g, detail, inspX, top + 9, 11, accent);
		Txt.Display.draw(g, ellipsize(name(detail), inspW - 80), inspX + 15, top + 14, HEADING, text);
		boolean on = enabled(cfg, detail);
		int sx = inspX + inspW - 62;
		switchAt("head" + detail, sx, top + 9, on);
		String id = detail;
		hit(sx - 2, top + 6, 24, 14, f -> {
			setEnabled(cfg, id, !on);
			touch();
		}, false);
		viewTop = pinPreview(inspX, viewTop, inspW - 6);
		int maxScroll = Math.max(0, contentHeight - (viewBottom - viewTop));
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		g.scissor(inspX - 2, viewTop, left + winW - 1, viewBottom);
		x = inspX;
		colW = inspW - 6;
		y = viewTop + 2 - scroll;
		start = y;
		String key = section + "/" + detail;
		if (!key.equals(pageKey)) {
			pageKey = key;
			pageAt = System.nanoTime();
		}
		float slideIn = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
		g.push();
		g.translate((1f - slideIn) * 10f, 0);
		inspector();
		g.pop();
		contentHeight = y - start + 6;
		g.endScissor();
		clipping = false;
		bar(left + winW - 5, scroll, maxScroll, contentHeight);
	}

	/** The panel goes to the other edge when the open module is under it (and not under the other side too). */
	private void liveSide(String focusId, int[] focus) {
		if (detail == null || isFeature(detail)) return;
		int[] b = detail.equals(focusId) ? focus : Hud.BOUNDS.get(detail);
		if (b == null) return;
		int w = Math.min(unitsW - 12, liveW < 0 ? LIVE_W : Math.round(liveW));
		float x0 = b[0] * toUnits, x1 = (b[0] + b[2]) * toUnits;
		boolean underRight = x1 > unitsW - w - 6, underLeft = x0 < w + 6;
		if (underRight && !underLeft) liveLeft = true;
		else if (underLeft && !underRight) liveLeft = false;
	}

	/** A module marked on the HUD: an outline and a tag with its name and what is going on. */
	private void mark(int[] b, String id, boolean on) {
		int bx = Math.round(b[0] * toUnits) - 2, by = Math.round(b[1] * toUnits) - 2;
		int bw = Math.round(b[2] * toUnits) + 4, bh = Math.round(b[3] * toUnits) + 4;
		int color = on ? accent : Colors.alpha(text, 0xA0);
		Draw.control(g, bx, by, bw, bh, 3, color, Colors.alpha(on ? accent : text, 0x16));
		String tag = name(id) + " · " + Lang.tr(id.equals(detail) && on ? "aerion.live.editing" : on ? "aerion.state.on" : "aerion.live.off");
		int tw = Math.round(Txt.width(tag, SMALL)) + 10, th = 11;
		int tx = Math.max(2, Math.min(unitsW - tw - 2, bx));
		int ty = by - th - 2 >= 2 ? by - th - 2 : by + bh + 2;
		Draw.rounded(g, tx, ty, tw, th, 3, on ? accent : Colors.alpha(surface, 0xE0));
		Txt.draw(g, tag, tx + 5, ty + th / 2f, SMALL, on ? accentText : text);
		if (on && resizable(id) && (hudDrag == null || hudCorner >= 0)) {
			handlesOn = id;
			// Squares on the corners: pulled, the module grows or shrinks (the wheel does it too).
			for (int c = 0; c < 4; c++) {
				int[] p = HudEditor.cornerPoint(b, c);
				boolean over = hudCorner == c || hudDrag == null && HudEditor.cornerAt(b, mouseX / toUnits, mouseY / toUnits) == c;
				// Small round dots with a soft shadow (owner: the square ones looked rough).
				int hx = Math.round(p[0] * toUnits), hy = Math.round(p[1] * toUnits), d = over ? 6 : 4;
				Draw.rounded(g, hx - d / 2 - 1, hy - d / 2 - 1, d + 2, d + 2, d / 2 + 1, 0x48000000);
				Draw.rounded(g, hx - d / 2, hy - d / 2, d, d, d / 2, over ? 0xFFFFFFFF : accent);
			}
		}
	}

	/**
	 * The live layout: one panel at the screen's edge over the game and its HUD. Tabs for the HUD's
	 * modules and the game's features, short rows with what each shows now and its switch; a row
	 * opens its settings in place. Typing searches everything; other sections open the full window.
	 */
	private void liveWindow() {
		if (section == Section.HUD) liveTab = 0;
		else if (section == Section.FEATURES) liveTab = 1;
		// The start section stands for the look and more tabs; opened fresh on it, the panel shows the HUD.
		else if (liveTab < 2) section = Section.HUD;
		groups();
		HudConfig cfg = AerionClient.hud();
		boolean searching = !find.isEmpty();
		// A module or feature open: the panel grows and shows its settings beside the list (owner,
		// 2026-12-09); where the screen is too narrow for both, as a page over the list.
		boolean sectionOpen = !searching && panelSection();
		boolean open = !searching && detail != null && liveTab < 2;
		// Crosshair and hotkeys have wide settings (a preview, command rows): a wider column.
		boolean wide = open && FULL_PAGE.contains(detail);
		int inspW = sectionOpen ? sectionWidth(section) : wide ? 330 : LIVE_INSP_W;
		boolean split = (open || sectionOpen) && unitsW - 12 >= LIVE_W + inspW + 40;
		boolean page = open && !split;
		// Too narrow for a section or a wide page beside the list: the full window, as before.
		if ((sectionOpen || wide) && !split) {
			liveSection = null;
			liveWide = true;
			return;
		}
		int listW = Math.min(unitsW - 12, LIVE_W);
		float wantW = split ? LIVE_W + inspW : listW;
		liveW = liveW < 0 || !animationsOn() ? wantW : liveW + (wantW - liveW) * Math.min(1f, dt * 14f);
		if (Math.abs(wantW - liveW) < 0.5f) liveW = wantW;
		int w = Math.round(liveW), h = unitsH - 12;
		// Which edge: 1 left, 0 right; eased, so the panel slides across when it changes sides.
		float side = liveLeft ? 1 : 0;
		liveSlide = liveSlide < 0 || !animationsOn() ? side : liveSlide + (side - liveSlide) * Math.min(1f, dt * 12f);
		if (Math.abs(side - liveSlide) < 0.01f) liveSlide = side;
		int left = Math.round(6 * liveSlide + (unitsW - w - 6) * (1 - liveSlide)), top = 6;
		panelX = left;
		panelY = top;
		panelW = w;
		panelH = h;
		splitX = -1;
		Draw.shadow(g, left, top, w, h, 6);
		glass = glass();
		int lit = Colors.mix(surface, text, 0.03f);
		Draw.roundedGradient(g, left, top, w, h, 6, Colors.alpha(lit, Math.max(0, glass - 0x10)), Colors.alpha(surface, Math.min(0xFF, glass + 0x10)));
		if (glass < 0xFF) Draw.hline(g, left + 6, top + 1, w - 12, Colors.alpha(text, 0x18));
		Draw.control(g, left, top, w, h, 6, line, 0);
		int px = left + 9, pw = listW - 18;
		// The list keeps its width; the settings take what the panel grew by.
		if (w > listW + 1) liveInspector(cfg, left + listW, top, w - listW, h, split, inspW);

		// Head: the logo, close; the search under it.
		Logo.draw(g, AerionClient.theme(), px, top + 9, 11);
		iconButton(left + w - 21, top + 7, 14, "close", this::leave);
		expandButton(left + w - 37, top + 7, 14);
		int yy = top + 26;
		liveSearch(px, yy, pw);
		yy += 24;
		if (page) {
			yy = livePageHead(cfg, px, yy, pw);
		} else {
			yy = liveTabs(cfg, px, yy, pw, searching);
			if (!searching && liveTab < 2) yy = liveChips(cfg, px, yy);
		}

		// Foot: the one loud button, to the HUD layout.
		int footTop = top + h - 40;
		Draw.hline(g, left + 6, footTop, listW - 12, line);
		int by = footTop + 7, bh = 19;
		boolean over = inside(px, by, pw, bh);
		block(px, by, pw, bh, over ? Colors.mix(accent, 0xFFFFFFFF, 0.12f) : accent);
		String edit = Lang.tr("aerion.live.editHud");
		float ew = Txt.width(edit, TEXT);
		Icons.draw(g, "layout", px + pw / 2f - ew / 2f - 8, by + 4, 10, accentText);
		Txt.draw(g, edit, px + pw / 2f - ew / 2f + 6, by + (bh - 2) / 2f, TEXT, accentText);
		hit(px, by, pw, bh, f -> toLayout(), false);
		Txt.center(g, ellipsize(Lang.tr(dragHud() ? "aerion.live.hintDrag" : "aerion.live.hint"), pw, SMALL), px + pw / 2f, footTop + 33, SMALL, muted);

		// The list (it keeps its own scroll, so it is where it was after a page), or the page.
		viewTop = page ? pinPreview(px, yy + 2, pw) : yy;
		viewBottom = footTop - 2;
		// Every tab's list keeps its own scroll: a section beside it scrolls on its own.
		boolean list = !page && !searching;
		// The wheel goes to the list's scroll left of `splitX`: all of the panel while it shows, the
		// list's column beside the settings.
		splitX = list ? (w > listW + 1 ? left + listW : left + w + 1) : -1;
		int height = list ? listHeight : contentHeight;
		int max = Math.max(0, height - (viewBottom - viewTop));
		int off = Math.max(0, Math.min(max, list ? listScroll : scroll));
		if (list) listScroll = off;
		else scroll = off;
		clipping = true;
		g.scissor(left + 1, viewTop, left + listW - 1, viewBottom);
		x = px;
		colW = pw;
		y = viewTop + 2 - off;
		int start = y;
		liveHover = null;
		if (page) {
			reveal = false;
			String key = "live/" + detail;
			if (!key.equals(pageKey)) {
				pageKey = key;
				pageAt = System.nanoTime();
			}
			float slideIn = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
			g.push();
			g.translate((1f - slideIn) * 18f, 0);
			inspector();
			g.pop();
		} else if (searching) {
			resultsPage();
		} else switch (liveTab) {
			case 0 -> liveList(cfg, hudGroups);
			case 1 -> liveList(cfg, gameGroups);
			case 2 -> {
				liveNav(Section.GAME, Section.INVENTORY, Section.LOOK);
				if (Minecraft.getInstance().level != null) {
					liveAction("screenshots", "aerion.menuShot.take", "aerion.hint.takePicture", () -> pl.aerion.mod.MenuShots.ask(false));
					liveAction("freelook", "aerion.menuShot.takePanorama", "aerion.hint.takePanorama", () -> pl.aerion.mod.MenuShots.ask(true));
				}
			}
			// The account and the keys first: what players look for most.
			default -> liveNav(Section.SKINS, Section.KEYS, Section.PROFILES, Section.ADD, Section.SOUNDS, Section.WAYPOINTS, Section.MIRRORS);
		}
		height = y - start + 6;
		if (list) listHeight = height;
		else contentHeight = height;
		g.endScissor();
		clipping = false;
		bar(left + listW - 5, off, max, height);
	}

	/**
	 * The settings beside the list in the grown panel: a line between, the name and switch at the
	 * top (close sits right of them), then the settings, scrolling on their own. While the panel
	 * shrinks back (`split` false) only the frame and the line are left to slide away.
	 */
	private void liveInspector(HudConfig cfg, int ix, int top, int iw, int h, boolean split, int fullW) {
		Draw.vline(g, ix, top + 6, h - 12, line);
		boolean sectionOpen = panelSection();
		if (!split || (detail == null && !sectionOpen)) return;
		g.scissor(ix + 1, top + 1, ix + iw - 1, top + h - 1);
		try {
			int px = ix + 10, pw = fullW - 20;
			String id = sectionOpen ? "section/" + section : detail;
			// What it does, under its name: at most two lines (the rest is cut).
			descLines.clear();
			String about = sectionOpen ? null : Lang.get("aerion.desc." + id);
			if (about != null) {
				List<String> lines = wrap(about, pw - 84);
				descLines.addAll(lines.subList(0, Math.min(2, lines.size())));
				if (lines.size() > 2) descLines.set(1, ellipsize(descLines.get(1) + " " + lines.get(2), pw - 84, SMALL));
			}
			int headH = descLines.isEmpty() ? 26 : 26 + 9 * descLines.size();
			if (sectionOpen) {
				// A section's own menu: its name at the top.
				block(px - 2, top + 6, 16, 17, accent);
				Icons.draw(g, navIcon(section), px + 1, top + 9, 10, accentText);
				Txt.Display.draw(g, ellipsize(Lang.tr("aerion.nav." + navKey(section)), pw - 54), px + 19, top + 14, HEADING, text);
			} else {
				// The block motif behind the icon, the name, then on/off and the switch.
				block(px - 2, top + 6, 16, 17, accent);
				Icons.draw(g, id, px + 1, top + 9, 10, accentText);
				boolean on = enabled(cfg, id);
				int sx = px + pw - 58;
				String state = Lang.tr(on ? "aerion.state.on" : "aerion.state.off");
				float stw = Txt.width(state, SMALL);
				Txt.Display.draw(g, ellipsize(name(id), Math.round(pw - 84 - stw)), px + 19, top + 11, HEADING, text);
				Txt.draw(g, state, sx - 5 - stw, top + 14, SMALL, on ? Colors.mix(muted, text, 0.5f) : muted);
				switchAt("head" + id, sx, top + 9, on);
				for (int i = 0; i < descLines.size(); i++) {
					Txt.draw(g, descLines.get(i), px + 19, top + 21 + i * 9, SMALL, Colors.mix(muted, text, 0.45f));
				}
				hit(sx - 3, top + 5, 26, 18, f -> {
					setEnabled(cfg, id, !on);
					touch();
				}, false);
			}
			Draw.hline(g, ix + 6, top + headH, iw - 12, line);
			viewTop = sectionOpen ? top + headH + 4 : pinPreview(px, top + headH + 6, pw - 4);
			viewBottom = top + h - 4;
			int max = Math.max(0, contentHeight - (viewBottom - viewTop));
			scroll = Math.max(0, Math.min(max, scroll));
			clipping = true;
			g.scissor(ix + 1, viewTop, ix + iw - 1, viewBottom);
			x = px;
			colW = pw - 4;
			y = viewTop + 2 - scroll;
			int start = y;
			String key = "live/" + id;
			if (!key.equals(pageKey)) {
				pageKey = key;
				pageAt = System.nanoTime();
			}
			float slideIn = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
			g.push();
			g.translate((1f - slideIn) * 10f, 0);
			headDesc = !sectionOpen;
			try {
				if (sectionOpen) sectionBody();
				else inspector();
			} finally {
				headDesc = false;
			}
			g.pop();
			contentHeight = y - start + 6;
			g.endScissor();
			clipping = false;
			bar(ix + iw - 5, scroll, max, contentHeight);
		} finally {
			g.endScissor();
		}
	}

	/** The head shows what the open thing does (the side panel), so the page doesn't repeat it. */
	private boolean headDesc;
	private final List<String> descLines = new ArrayList<>();

	/** The section opened from the Look or More tab, if any (kept between openings). */
	private static Section liveSection;

	/** Width of a section's column in the grown panel: keys and windows need more room. */
	private static int sectionWidth(Section s) {
		return s == Section.KEYS || s == Section.MIRRORS || s == Section.ADD ? 330 : 270;
	}

	private void closePanelSection() {
		liveSection = null;
		section = Section.START;
		expanded = null;
		capturing = null;
		scroll = 0;
	}

	/** The page of a section, as in the full window. */
	private void sectionBody() {
		switch (section) {
			case SOUNDS -> soundsPage();
			case WAYPOINTS -> waypointsPage();
			case MIRRORS -> mirrorsPage();
			case PROFILES -> profilesPage();
			case KEYS -> keysPage();
			case ADD -> addPage();
			case GAME -> gamePage();
			case INVENTORY -> inventoryPage();
			case LOOK -> lookPage();
			case SKINS -> skinsPage();
			default -> {}
		}
	}

	private static String navIcon(Section s) {
		return switch (s) {
			case GAME -> "brush";
			case INVENTORY -> "inventory";
			case LOOK -> "look";
			case PROFILES -> "packs";
			case SOUNDS -> "sounds";
			case WAYPOINTS -> "waypoints";
			case MIRRORS -> "mirrors";
			case KEYS -> "keys";
			case ADD -> "addMods";
			case SKINS -> "skinLayers";
			default -> "settings";
		};
	}

	/** The open page's head: back to the list, what it is, its switch. */
	private int livePageHead(HudConfig cfg, int px, int py, int pw) {
		iconButton(px - 3, py + 1, 16, "back", () -> {
			detail = null;
			expanded = null;
			capturing = null;
			scroll = 0;
		});
		String id = detail;
		Icons.draw(g, id, px + 17, py + 4, 11, accent);
		Txt.Display.draw(g, ellipsize(name(id), pw - 66), px + 32, py + 9, HEADING, text);
		boolean on = enabled(cfg, id);
		int sx = px + pw - 20;
		switchAt("head" + id, sx, py + 4, on);
		hit(sx - 3, py, 26, 18, f -> {
			setEnabled(cfg, id, !on);
			touch();
		}, false);
		Draw.hline(g, px - 3, py + 22, pw + 6, line);
		return py + 26;
	}

	/** Widens the panel to the full window, on the same tab (the sidebar and Esc bring the panel back). */
	/** Four corners: pointing out (widen, as a full-screen button) or in (back to the panel). */
	private void cornersIcon(int bx, int by, int size, boolean out, Runnable action) {
		boolean over = inside(bx, by, size, size);
		if (over) Draw.rounded(g, bx, by, size, size, 3, control);
		int c = over ? text : muted, l = 3, a = bx + 3, b = by + 3, e = size - 7;
		for (int cx = 0; cx < 2; cx++) {
			for (int cy = 0; cy < 2; cy++) {
				// The corner's point: on the edge when pointing out, l-1 inside when pointing in.
				int px = cx == 0 ? (out ? a : a + l - 1) : (out ? a + e : a + e - l + 1);
				int py = cy == 0 ? (out ? b : b + l - 1) : (out ? b + e : b + e - l + 1);
				// Arms run along the edges when out, towards the edges when in.
				boolean right = (cx == 0) == out, down = (cy == 0) == out;
				int hx = right ? px : px - l + 1, vy = down ? py : py - l + 1;
				g.fill(hx, py, hx + l, py + 1, c);
				g.fill(px, vy, px + 1, vy + l, c);
			}
		}
		hit(bx, by, size, size, f -> action.run(), false);
	}

	private void expandButton(int bx, int by, int size) {
		cornersIcon(bx, by, size, true, () -> {
			liveWide = true;
			if (panelSection()) {
				detail = null;
			} else if (liveTab == 2) {
				section = Section.GAME;
				detail = null;
			} else if (liveTab == 3) {
				section = Section.START;
				detail = null;
			}
			find = "";
			finding = false;
			scroll = 0;
		});
	}

	/** The search over everything: click it, or just start typing anywhere on the panel. */
	private void liveSearch(int bx, int by, int w) {
		int h = 18;
		boolean over = inside(bx, by, w, h);
		Draw.rounded(g, bx, by, w, h, 4, finding ? control : over ? control : tile);
		if (finding) Draw.outline(g, bx, by, w, h, Colors.alpha(accent, 0xC0));
		Icons.draw(g, "search", bx + 6, by + 5, 8, muted);
		String shown = finding ? find + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : find;
		boolean empty = shown.isEmpty();
		Txt.draw(g, ellipsize(empty ? Lang.tr("aerion.live.search") : shown, w - 40, TEXT), bx + 18, by + h / 2f, TEXT, empty ? muted : text);
		if (!find.isEmpty()) {
			iconButton(bx + w - 16, by + 2, 14, "close", () -> {
				find = "";
				finding = false;
				scroll = 0;
			});
		}
		hit(bx, by, w, h, f -> {
			finding = true;
			query = "";
		}, false);
	}

	private int liveTabs(HudConfig cfg, int tx, int ty, int w, boolean searching) {
		String[] keys = {"hud", "game", "look", "more"};
		int gap = 2, tw = (w - 4 - 3 * gap) / 4, h = 18;
		Draw.rounded(g, tx, ty, w, h + 4, 5, tile);
		tx += 2;
		ty += 2;
		// The picked tab's lift and its mark slide over to a newly picked tab.
		if (!searching) {
			float at = glide("liveTabAt", liveTab);
			int px = Math.round(tx + at * (tw + gap));
			Draw.rounded(g, px, ty, tw, h, 4, picked());
			Draw.rounded(g, px + tw / 2 - 6, ty + h - 3, 12, 2, 1, accent);
		}
		for (int i = 0; i < keys.length; i++) {
			int cx = tx + i * (tw + gap), tab = i;
			boolean on = liveTab == i && !searching, over = inside(cx, ty, tw, h);
			if (over && !on) Draw.rounded(g, cx, ty, tw, h, 4, Colors.alpha(control, Math.round(0xFF * ease("liveTabOver" + i, 1))));
			else eased.put("liveTabOver" + i, 0f);
			String label = Lang.tr("aerion.live.tab." + keys[i]);
			String count = "";
			if (i < 2) {
				// How many are on of how many there are ("26" alone read as a count of something else).
				int n = 0, all = 0;
				for (String id : i == 0 ? Features.MODULE_IDS : FEATURES) {
					all++;
					if (enabled(cfg, id)) n++;
				}
				count = n + "/" + all;
			}
			float cw = count.isEmpty() ? 0 : Txt.width(count, SMALL) + 3;
			label = ellipsize(label, Math.round(tw - 6 - cw));
			float lw = Txt.width(label, TEXT), lx = cx + (tw - lw - cw) / 2f;
			Txt.draw(g, label, lx, ty + h / 2f, TEXT, on || over ? text : muted);
			if (!count.isEmpty()) Txt.draw(g, count, lx + lw + 3, ty + h / 2f, SMALL, on ? Colors.mix(muted, text, 0.5f) : muted);
			hit(cx, ty, tw, h, f -> {
				liveTab = tab;
				liveSection = null;
				section = tab == 0 ? Section.HUD : tab == 1 ? Section.FEATURES : Section.START;
				detail = null;
				expanded = null;
				capturing = null;
				find = "";
				finding = false;
				scroll = 0;
			}, false);
		}
		return ty + h + 8;
	}

	/** The profile chip's list is unfolded (kept between openings of the menu). */
	private static boolean liveProfilesOpen;

	/**
	 * Under the HUD tab: the profile in use, whose click unfolds the other profiles under the chips
	 * (a click switches), "+ New" and "Manage…" (the profiles page); on both: only what is switched on.
	 */
	private int liveChips(HudConfig cfg, int cx, int cy) {
		int h = 14, x0 = cx;
		if (liveTab != 0) liveProfilesOpen = false;
		if (liveTab == 0) {
			String prof = Lang.tr("aerion.live.profile").replace("{}", Profiles.active(cfg));
			int w = Math.min(120, Math.round(Txt.width(prof, SMALL)) + 30);
			boolean over = inside(cx, cy, w, h);
			Draw.rounded(g, cx, cy, w, h, 3, liveProfilesOpen ? picked() : over ? control : tile);
			Icons.draw(g, "packs", cx + 4, cy + 3, 8, muted);
			Txt.draw(g, ellipsize(prof, w - 26, SMALL), cx + 15, cy + h / 2f, SMALL, over || liveProfilesOpen ? text : Colors.mix(muted, text, 0.4f));
			dropArrow(cx + w - 8, Math.round(cy + h / 2f), liveProfilesOpen);
			hit(cx, cy, w, h, f -> liveProfilesOpen = !liveProfilesOpen, false);
			cx += w + 4;
		}
		boolean only = "on".equals(listFilter);
		String label = Lang.tr("aerion.live.onlyOn");
		int w = Math.round(Txt.width(label, SMALL)) + 14;
		boolean over = inside(cx, cy, w, h);
		Draw.rounded(g, cx, cy, w, h, 3, only ? picked() : over ? control : tile);
		Txt.center(g, label, cx + w / 2f, cy + h / 2f, SMALL, only || over ? text : muted);
		hit(cx, cy, w, h, f -> {
			listFilter = only ? "all" : "on";
			scroll = 0;
		}, false);
		int after = cy + h + 6;
		float open = unfold("liveProfiles", liveProfilesOpen);
		if (open <= 0f) return after;
		String active = Profiles.active(cfg);
		List<String[]> rows = new ArrayList<>();
		for (String name : Profiles.names(cfg)) if (!name.equals(active)) rows.add(new String[] {"p", name});
		rows.add(new String[] {"new", "+ " + Lang.tr("aerion.profile.add")});
		rows.add(new String[] {"manage", Lang.tr("aerion.profile.manage")});
		int rowH = 16, listW = Math.max(120, cx + w - x0), full = rows.size() * rowH + 4, shown = Math.round(full * open);
		int ly = after - 4;
		g.push();
		Draw.rounded(g, x0, ly, listW, shown, 4, tile);
		for (int i = 0; i < rows.size(); i++) {
			String[] r = rows.get(i);
			int ry = ly + 2 + i * rowH;
			if (ry + rowH > ly + shown) break;
			boolean on = inside(x0, ry, listW, rowH);
			if (on) Draw.rounded(g, x0 + 2, ry, listW - 4, rowH, 3, control);
			if (r[0].equals("manage")) Draw.hline(g, x0 + 6, ry, listW - 12, line);
			Txt.draw(g, ellipsize(r[1], listW - 16, SMALL), x0 + 8, ry + rowH / 2f, SMALL, r[0].equals("p") || on ? text : muted);
			hit(x0, ry, listW, rowH, f -> {
				liveProfilesOpen = false;
				switch (r[0]) {
					case "p" -> Profiles.switchTo(cfg, r[1]);
					case "new" -> Profiles.add(cfg);
					default -> go(Section.PROFILES, null);
				}
			}, false);
		}
		g.pop();
		return ly + shown + 6;
	}

	/** When the list last changed (another tab, "only on"): its rows come in one after another. */
	private String listKey = "";
	private long listAt;
	private int listRow;

	/** Groups of the module list folded shut (kept between openings of the menu). */
	private static final java.util.Set<String> FOLDED = new java.util.HashSet<>();

	/** A group's heading: a click folds it shut or opens it; shut, it says how many are on. */
	private void foldHead(String group, boolean folded, int on, int all) {
		int hy = y, hh = 14;
		boolean over = inside(x - 3, hy, colW + 6, hh);
		if (over) Draw.rounded(g, x - 4, hy, colW + 8, hh, 3, Colors.alpha(control, 0xB0));
		int color = over ? text : Colors.mix(muted, text, 0.2f);
		Txt.Display.draw(g, Lang.tr("aerion.live.group." + group).toUpperCase(Locale.ROOT), x + 1, hy + 6, 5.5f, color);
		int ax = x + colW - 4;
		dropArrow(ax, hy + 7, !folded);
		if (folded) {
			String count = on + "/" + all;
			Txt.draw(g, count, ax - 10 - Txt.width(count, SMALL), hy + 7, SMALL, on > 0 ? Colors.mix(muted, accent, 0.6f) : muted);
		}
		hit(x - 4, hy, colW + 8, hh, f -> {
			if (!FOLDED.remove(group)) FOLDED.add(group);
		}, false);
		y += hh + 1;
	}

	private void liveList(HudConfig cfg, String[][] groups) {
		boolean only = "on".equals(listFilter);
		String key = liveTab + "/" + listFilter;
		if (!key.equals(listKey)) {
			listKey = key;
			listAt = System.nanoTime();
		}
		listRow = 0;
		boolean any = false;
		for (String[] grp : groups) {
			List<String> ids = new ArrayList<>();
			for (int i = 1; i < grp.length; i++) if (!only || enabled(cfg, grp[i]) || grp[i].equals(detail)) ids.add(grp[i]);
			if (ids.isEmpty()) continue;
			any = true;
			boolean folded = FOLDED.contains(grp[0]);
			int on = 0;
			for (String id : ids) if (enabled(cfg, id)) on++;
			foldHead(grp[0], folded, on, ids.size());
			if (!folded) for (String id : ids) liveRow(cfg, id);
			y += folded ? 2 : 5;
		}
		if (!any) note(Lang.tr("aerion.live.noneOn"));
	}

	/** One module or feature: icon, name, what it shows now (or its key), switch; a click opens its settings (a page on the panel, the right side in the full window). */
	private void liveRow(HudConfig cfg, String id) {
		boolean on = enabled(cfg, id), open = id.equals(detail);
		int rx = x, ry = y, rw = colW;
		boolean over = inside(rx - 3, ry, rw + 6, LIVE_ROW);
		if (over) liveHover = id;
		float glow = ease("live" + id, over ? 1 : 0);
		if (open) {
			Draw.rounded(g, rx - 4, ry, rw + 8, LIVE_ROW, 4, Colors.mix(tile, text, over ? 0.13f : 0.1f));
			openMark(rx - 4, ry, LIVE_ROW);
		}
		else if (glow > 0) Draw.rounded(g, rx - 4, ry, rw + 8, LIVE_ROW, 4, Colors.alpha(control, Math.round(0xE0 * glow)));
		int sx = rx + rw - 21;
		// Coming in: each row a little after the one above, sliding in from the side.
		float in = 1f;
		if (animationsOn()) {
			float ms = (System.nanoTime() - listAt) / 1e6f - Math.min(listRow, 14) * 16f;
			in = Hud.spring(Math.max(0f, Math.min(1f, ms / 260f)));
		}
		listRow++;
		boolean moving = in < 1f;
		if (moving) {
			g.push();
			g.translate((1f - in) * 14f, 0);
		}
		if (ry + LIVE_ROW >= viewTop && ry <= viewBottom) {
			Icons.draw(g, id, rx + 1, ry + 4, 10, on ? accent : muted);
			String value = rowValue(id);
			float vw = 0;
			if (value != null && !value.isBlank()) {
				value = ellipsize(value, rw * 2 / 5, SMALL);
				vw = Txt.width(value, SMALL);
				Txt.draw(g, value, sx - 6 - vw, ry + LIVE_ROW / 2f, SMALL, on ? Colors.mix(muted, text, 0.3f) : Colors.alpha(muted, 0xA0));
			}
			Txt.draw(g, ellipsize(name(id), Math.round(sx - 10 - vw - (rx + 16))), rx + 16, ry + LIVE_ROW / 2f, TEXT, on || over || open ? text : muted);
			switchAt("live" + id, sx, ry + 4, on);
		}
		if (moving) g.pop();
		hit(sx - 3, ry, rw - (sx - 3 - rx) + 4, LIVE_ROW, f -> {
			setEnabled(cfg, id, !on);
			changed = true;
			Recent.note(id);
		}, false);
		hit(rx - 4, ry, rw + 8, LIVE_ROW, f -> {
			detail = open ? null : id;
			sub = Sub.GENERAL;
			expanded = null;
			capturing = null;
			scroll = 0;
		}, false);
		y += LIVE_ROW;
		if (open && reveal) {
			listScroll = Math.max(0, ry - (viewTop + 2 - listScroll) - 30);
			reveal = false;
		}
		y += 1;
	}

	/** What a row shows on the right, worked out at most four times a second (a value that changes faster can't be read anyway). */
	private final Map<String, String> values = new HashMap<>();
	private long valuesAt;

	private String rowValue(String id) {
		long now = System.currentTimeMillis();
		if (now - valuesAt > 250) {
			values.clear();
			valuesAt = now;
		}
		return values.computeIfAbsent(id, i -> {
			if (isFeature(i)) {
				KeyMapping k = Features.key(i);
				return k != null && !k.isUnbound() ? k.getTranslatedKeyMessage().getString() : "";
			}
			String v = Hud.valueText(i);
			return v == null ? "" : v;
		});
	}

	/** The look and more tabs: sections that open the full window (Esc comes back here). */
	private void liveNav(Section... list) {
		for (Section s : list) {
			if ((s == Section.ADD || s == Section.SKINS) && !GameMods.available()) continue;
			int rh = 28;
			boolean over = inside(x - 4, y, colW + 8, rh), open = s == section && panelSection();
			float glow = ease("liveNav" + s, over ? 1 : 0);
			int bg = Colors.mix(Colors.alpha(tile, 0x90), control, glow);
			Draw.rounded(g, x - 4, y, colW + 8, rh, 4, open ? Colors.mix(tile, text, over ? 0.13f : 0.1f) : bg);
			if (open) openMark(x - 4, y, rh);
			Icons.draw(g, navIcon(s), x + 1, y + 9, 10, open ? accent : over ? text : muted);
			String key = navKey(s);
			Txt.draw(g, Lang.tr("aerion.nav." + key), x + 16, y + 9, TEXT, text);
			Txt.draw(g, ellipsize(Lang.tr("aerion.hint." + key), colW - 30, SMALL), x + 16, y + 19, SMALL, muted);
			Txt.draw(g, "→", x + colW - 6, y + rh / 2f, SMALL, open ? accent : over ? text : muted);
			// Its own menu beside the list, in the grown panel; clicked again, it closes.
			hit(x - 4, y, colW + 8, rh, f -> {
				if (open) {
					closePanelSection();
					return;
				}
				go(s, null);
				liveSection = s;
			}, false);
			y += rh + 3;
		}
	}

	/** A row like the places above it that does something at once instead of opening a page. */
	private void liveAction(String icon, String name, String hint, Runnable run) {
		int rh = 28;
		boolean over = inside(x - 4, y, colW + 8, rh);
		float glow = ease("liveAction" + name, over ? 1 : 0);
		Draw.rounded(g, x - 4, y, colW + 8, rh, 4, Colors.mix(Colors.alpha(tile, 0x90), control, glow));
		Icons.draw(g, icon, x + 1, y + 9, 10, over ? text : muted);
		Txt.draw(g, Lang.tr(name), x + 16, y + 9, TEXT, text);
		Txt.draw(g, ellipsize(Lang.tr(hint), colW - 20, SMALL), x + 16, y + 19, SMALL, muted);
		hit(x - 4, y, colW + 8, rh, f -> run.run(), false);
		y += rh + 3;
	}

	// --- start page (new layout) ---------------------------------------------------------------
	/** The switches on the start page: features turned on and off often. */
	private static final String[] QUICK = {"fullbright", "hitboxes", "zoom", "streamer", "backgroundFps", "chunkBorders"};

	/** Search, the HUD profiles with their layouts, quick switches and what was changed lately. */
	private void startPage() {
		HudConfig cfg = AerionClient.hud();
		// No search bar of its own: the sidebar's is right beside it (two read as two searches).
		startHead("aerion.start.profiles");
		List<String> names = Profiles.names(cfg);
		String active = Profiles.active(cfg);
		int cols = Math.max(2, Math.min(4, (colW + GAP) / (100 + GAP)));
		int cw = (colW - (cols - 1) * GAP) / cols, thumbH = 40, chH = thumbH + 18;
		int count = names.size() + (names.size() < 16 ? 1 : 0);
		for (int i = 0; i < count; i++) {
			int cx = x + (i % cols) * (cw + GAP), cy = y + (i / cols) * (chH + GAP);
			boolean over = inside(cx, cy, cw, chH);
			if (i < names.size()) {
				String name = names.get(i);
				boolean on = name.equals(active);
				Draw.rounded(g, cx, cy, cw, chH, 4, over ? control : tile);
				thumb(cfg, name, on, cx + 4, cy + 4, cw - 8, thumbH - 4);
				Txt.draw(g, ellipsize(name, on ? cw - 56 : cw - 12), cx + 6, cy + thumbH + 8, TEXT, text);
				if (on) {
					String inUse = Lang.tr("aerion.profile.inUse");
					Txt.draw(g, inUse, cx + cw - 6 - Txt.width(inUse, SMALL), cy + thumbH + 8, SMALL, accent);
					Draw.control(g, cx, cy, cw, chH, 4, accent, 0);
				}
				hit(cx, cy, cw, chH, f -> {
					commitField();
					if (!name.equals(Profiles.active(cfg))) Profiles.switchTo(cfg, name);
				}, false);
			} else {
				Draw.control(g, cx, cy, cw, chH, 4, over ? accent : line, 0);
				Txt.center(g, "+ " + Lang.tr("aerion.profile.addLong"), cx + cw / 2f, cy + chH / 2f, TEXT, over ? text : muted);
				hit(cx, cy, cw, chH, f -> {
					commitField();
					Profiles.add(cfg);
				}, false);
			}
		}
		y += ((count + cols - 1) / cols) * (chH + GAP) + 6;

		startHead("aerion.start.quick");
		int qc = colW >= 420 ? 6 : 3, qw = (colW - (qc - 1) * GAP) / qc, qh = 30;
		for (int i = 0; i < QUICK.length; i++) {
			String id = QUICK[i];
			boolean on = enabled(cfg, id);
			int cx = x + (i % qc) * (qw + GAP), cy = y + (i / qc) * (qh + GAP);
			boolean over = inside(cx, cy, qw, qh);
			// On: an accent tint and edge, as on the control panel (not a solid block each).
			if (on) Draw.control(g, cx, cy, qw, qh, 3, Colors.alpha(accent, 0x90), Colors.mix(over ? control : tile, accent, 0.16f));
			else Draw.rounded(g, cx, cy, qw, qh, 3, over ? control : tile);
			Txt.draw(g, ellipsize(shortName(id), qw - 12), cx + 7, cy + 10, TEXT, text);
			Txt.draw(g, Lang.tr(on ? "aerion.state.on" : "aerion.state.off"), cx + 7, cy + 21, SMALL, on ? accent : muted);
			hit(cx, cy, qw, qh, f -> {
				setEnabled(cfg, id, !on);
				changed = true;
				Recent.note(id);
			}, false);
		}
		y += ((QUICK.length + qc - 1) / qc) * (qh + GAP) + 6;

		startHead("aerion.start.recent");
		List<Recent.Entry> recent = new ArrayList<>();
		for (Recent.Entry e : Recent.list()) if (isFeature(e.id()) || List.of(Features.MODULE_IDS).contains(e.id())) recent.add(e);
		if (recent.isEmpty()) {
			note(Lang.tr("aerion.start.recentEmpty"));
			return;
		}
		int rw = (colW - GAP) / 2, rh = 18;
		for (int i = 0; i < recent.size(); i++) {
			Recent.Entry e = recent.get(i);
			int cx = x + (i % 2) * (rw + GAP), cy = y + (i / 2) * (rh + 3);
			boolean over = inside(cx, cy, rw, rh);
			Draw.rounded(g, cx, cy, rw, rh, 3, over ? control : tile);
			boolean feature = isFeature(e.id());
			Icons.draw(g, e.id(), cx + 5, cy + 4, 10, muted);
			String when = ago(e.at());
			float ww = Txt.width(when, SMALL);
			Txt.draw(g, ellipsize(name(e.id()), Math.round(rw - 30 - ww)), cx + 19, cy + rh / 2f, TEXT, text);
			Txt.draw(g, when, cx + rw - 6 - ww, cy + rh / 2f, SMALL, muted);
			hit(cx, cy, rw, rh, f -> go(feature ? Section.FEATURES : Section.HUD, e.id()), false);
		}
		y += ((recent.size() + 1) / 2) * (rh + 3) + 4;
	}

	private void startHead(String key) {
		Txt.Display.draw(g, Lang.tr(key).toUpperCase(Locale.ROOT), x + 1, y + 4, 5.5f, Colors.mix(muted, text, 0.2f));
		y += 12;
	}

	/** How long ago, in words. */
	private static String ago(long at) {
		long min = Math.max(0, (System.currentTimeMillis() - at) / 60_000);
		if (min < 1) return Lang.tr("aerion.ago.now");
		if (min < 60) return Lang.tr("aerion.ago.min").replace("{}", String.valueOf(min));
		long h = min / 60;
		if (h < 24) return Lang.tr("aerion.ago.hour").replace("{}", String.valueOf(h));
		return Lang.tr("aerion.ago.days").replace("{}", String.valueOf(h / 24));
	}

	/** A profile's layout in small: where its modules are on the screen. */
	private void thumb(HudConfig cfg, String name, boolean active, int tx, int ty, int tw, int th) {
		Draw.rounded(g, tx, ty, tw, th, 3, 0xFF2D5A20);
		JsonObject mods = active ? cfg.modules() : Profiles.modules(cfg, name);
		if (mods == null) return;
		var win = Minecraft.getInstance().getWindow();
		int sw = Math.max(1, win.getGuiScaledWidth()), sh = Math.max(1, win.getGuiScaledHeight());
		float k = Math.min(tw / (float) sw, th / (float) sh);
		float ox = tx + (tw - sw * k) / 2f, oy = ty + (th - sh * k) / 2f;
		for (var e : mods.entrySet()) {
			if (!(e.getValue() instanceof JsonObject m) || !HudConfig.bool(m, "enabled", false)) continue;
			int[] b = Hud.BOUNDS.get(e.getKey());
			int w = b != null ? b[2] : 40, h = b != null ? b[3] : 10;
			float px, py;
			if (active && b != null) {
				px = b[0];
				py = b[1];
			} else {
				px = HudConfig.num(m, "x", 0) / 1000f * Math.max(0, sw - w);
				py = HudConfig.num(m, "y", 0) / 1000f * Math.max(0, sh - h);
			}
			Draw.rounded(g, Math.round(ox + px * k), Math.round(oy + py * k), Math.max(2, Math.round(w * k)), Math.max(2, Math.round(h * k)), 1, 0xA6ECECEC);
		}
	}

	/** The window's opacity (alpha 0..255) from the "Menu opacity" setting. */
	private int glass = 0xFF;

	/** The menu's own look (menus feature, `look`): from the theme, glass, solid, blocky or neon. */
	static String menuLook() {
		return pl.aerion.mod.MenuLook.look();
	}

	/** The menu's see-through amount this frame (mid-way while the look changes), or -1 before the first frame. */
	private static int glassBlend = -1;

	private static int glass() {
		return glassBlend >= 0 ? glassBlend : glassFor(menuLook());
	}

	private static int glassFor(String look) {
		switch (look) {
			case "lookSolid", "lookBlocky" -> {
				return 0xFF;
			}
			case "lookGlass" -> {
				return 0x8C;
			}
			default -> {}
		}
		HudConfig cfg = AerionClient.hud();
		int pct = 85;
		try {
			if (cfg != null) pct = Integer.parseInt(HudConfig.opt(cfg.feature("menus"), "opacity", "85"));
		} catch (NumberFormatException e) {
			// a hand-edited value: the default
		}
		return Math.round(Math.max(50, Math.min(100, pct)) * 2.55f);
	}

	/**
	 * A little piece of a sunny world behind a module's preview: sky shading down to the horizon,
	 * a strip of grass with a lighter edge and the dirt under it, like the HUD over the game.
	 */
	private void scene(int sx, int sy, int sw, int sh, int r) {
		Draw.roundedGradient(g, sx, sy, sw, sh, r, 0xFF6E9FDD, 0xFFB9D6F2);
		int grass = Math.max(4, sh / 5), dirt = Math.max(2, grass / 2), gy = sy + sh - grass;
		Draw.rounded(g, sx, gy, sw, grass, r, 0xFF6B4A2F);
		g.fill(sx, gy, sx + sw, gy + Math.min(r, grass), 0xFF6B4A2F);
		g.fill(sx, gy, sx + sw, gy + grass - dirt, 0xFF5D9A34);
		g.fill(sx, gy, sx + sw, gy + 1, 0xFF86C653);
		// Two soft clouds (a flat base with a bump, so they read as clouds and not as lines), right of
		// the "Preview" tag in the top-left corner.
		if (sw > 60) {
			cloud(sx + sw * 9 / 20, sy + sh / 7, sw / 7, 0x80FFFFFF);
			cloud(sx + sw * 3 / 4, sy + sh / 4, sw / 6, 0x66FFFFFF);
		}
	}

	private void cloud(int x, int y, int w, int color) {
		Draw.rounded(g, x, y + 2, w, 4, 2, color);
		Draw.rounded(g, x + w / 4, y, w / 3, 2, 1, color);
	}

	/** Something was changed: saved on leaving, and the module or feature open goes to the start page's "Recently changed". */
	private void touch() {
		changed = true;
		if (detail != null && !docked) Recent.note(detail);
	}

	private void bar(int bx, int at, int max, int height) {
		if (max <= 0) return;
		int view = viewBottom - viewTop;
		int barH = Math.max(12, view * view / Math.max(1, height));
		int barY = viewTop + (view - barH) * at / max;
		Draw.rounded(g, bx, barY + 1, 2, barH - 2, 1, Colors.mix(surface, text, 0.3f));
	}

	/** The module's preview is drawn above the scrolling settings, so it stays in sight. */
	private boolean pinned;

	/**
	 * The preview's height: enough for the module at the preview's size, between the usual height
	 * and a cap (a taller one is drawn smaller to fit); it grows and shrinks smoothly.
	 */
	private int previewHeight() {
		int base = panelMode() ? 44 : 56, cap = panelMode() ? 110 : 130;
		int[] s = detail == null ? null : Hud.previewSize(detail);
		float want = s == null ? base : Math.max(base, Math.min(cap, s[1] * toUnits * 1.4f + 10));
		return Math.round(glide("previewH", want));
	}

	/** The module as it looks now, on a little piece of the world; it follows every change. */
	private int preview(int px, int py, int pw) {
		int ph = previewHeight();
		scene(px, py, pw, ph, 5);
		if (!Hud.drawPreview(g, detail, px + 6, py + 5, pw - 12, ph - 10, toUnits * 1.4f, toUnits * 0.4f)) {
			Icons.draw(g, detail, px + pw / 2f - 8, py + ph / 2f - 8, 16, 0xFFFFFFFF);
		}
		String tag = Lang.tr("aerion.live.preview");
		int tw = Math.round(Txt.width(tag, SMALL)) + 8;
		Draw.rounded(g, px + 4, py + 4, tw, 10, 2, 0x8CFFFFFF);
		Txt.draw(g, tag, px + 8, py + 9, SMALL, 0xFF1F2A3D);
		return ph;
	}

	/**
	 * Pins an open module's preview at the top of its settings: drawn at `top`, outside the scroll,
	 * and the settings scroll under it. Returns where the scrolling part starts.
	 */
	private int pinPreview(int px, int top, int pw) {
		if (detail == null) return top;
		int at = top;
		if (!isFeature(detail)) {
			at += preview(px, at, pw) + 6;
		}
		List<String> tabs = sectionTabs(detail);
		if (tabs.size() > 1) {
			sectionStrip(px, at, pw, tabs);
			at += TAB_H + 6;
		}
		if (at == top) return top;
		pinned = true;
		return at;
	}

	/** The open section's tab, kept between modules and openings. */
	private static String tab = "options";
	private long tabAt;
	private static final int TAB_H = 16;

	/** The sections one module or feature has, in order. */
	private List<String> sectionTabs(String id) {
		List<String> tabs = new ArrayList<>();
		if (isFeature(id)) {
			if (Features.key(id) != null) {
				tabs.add("options");
				tabs.add("key");
			}
			return tabs;
		}
		if (!OPTIONS.getOrDefault(id, List.of()).isEmpty() || id.equals("text")) tabs.add("options");
		tabs.add("look");
		if (!gameElement(id)) tabs.add("behavior");
		tabs.add("place");
		if (Features.key(id) != null) tabs.add("key");
		return tabs;
	}

	/** The section shown: the chosen one if this module has it, else its first. */
	private String openTab(List<String> tabs) {
		// No tabs (a feature without a key): its settings, whatever tab was picked elsewhere.
		if (tabs.isEmpty()) return "options";
		return tabs.contains(tab) ? tab : tabs.get(0);
	}

	/** The sections as tabs along the top; the picked one's lift slides over to a new pick. */
	private void sectionStrip(int px, int py, int pw, List<String> tabs) {
		int n = tabs.size(), h = TAB_H;
		String open = openTab(tabs);
		Draw.rounded(g, px, py, pw, h, 4, tile);
		float at = glide("secTab:" + n, tabs.indexOf(open));
		int l = Math.round(px + 2 + at * (pw - 4) / n), r = Math.round(px + 2 + (at + 1) * (pw - 4) / n);
		Draw.rounded(g, l, py + 2, r - l, h - 4, 3, picked());
		Draw.rounded(g, (l + r) / 2 - 5, py + h - 3, 10, 1, 0, accent);
		for (int i = 0; i < n; i++) {
			String k = tabs.get(i);
			int cx = px + 2 + i * (pw - 4) / n, w = px + 2 + (i + 1) * (pw - 4) / n - cx;
			boolean on = k.equals(open), over = inside(cx, py, w, h);
			if (over && !on) Draw.rounded(g, cx, py + 2, w, h - 4, 3, Colors.alpha(control, 0xC0));
			String label = ellipsize(Lang.tr("aerion.tabs." + k), w - 4, SMALL);
			Txt.center(g, label, cx + w / 2f, py + h / 2f, SMALL, on || over ? text : muted);
			hit(cx, py, w, h, f -> {
				if (k.equals(openTab(tabs))) return;
				tab = k;
				tabAt = System.nanoTime();
				expanded = null;
				scroll = 0;
			}, false);
		}
	}

	/**
	 * One module's or feature's settings in the new layout: how it looks in game, what it does,
	 * then its settings in sections; the less used ones closed, each with one line of what is set.
	 * A page opened on a tab (search results, the layout editor) opens that section.
	 */
	private void inspector() {
		HudConfig cfg = AerionClient.hud();
		if (sub == Sub.LOOK) tab = "look";
		if (sub == Sub.KEY) tab = "key";
		sub = Sub.GENERAL;
		List<String> tabs = sectionTabs(detail);
		if (!pinned) {
			if (!isFeature(detail)) {
				y += preview(x, y, colW) + 6;
			}
			if (tabs.size() > 1) {
				sectionStrip(x, y, colW, tabs);
				y += TAB_H + 6;
			}
		}
		pinned = false;
		String open = openTab(tabs);
		String about = headDesc ? null : Lang.get("aerion.desc." + detail);
		if (about != null) description(about);
		if (isFeature(detail) && enabled(cfg, detail) && MixinGate.skipped().contains(detail)) restartHint(false);
		// A newly picked tab's settings slide in a little.
		float in = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - tabAt) / 2.4e8f)) : 1f;
		g.push();
		g.translate((1f - in) * 8f, 0);
		inFold = true;
		try {
			if (isFeature(detail)) {
				if (open.equals("key")) {
					sectionCard("key");
					keyTab();
					endSectionCard();
				} else {
					featureGeneral(cfg);
				}
			} else {
				JsonObject m = cfg.module(detail);
				sectionCard(open);
				switch (open) {
					case "options" -> moduleOptions(m);
					case "behavior" -> moduleBehavior(m);
					case "place" -> modulePlace(m);
					case "key" -> keyTab();
					default -> moduleLook(cfg, m);
				}
				endSectionCard();
			}
		} finally {
			inFold = false;
			g.pop();
		}
	}

	/** One section's settings on one surface (its groups share it, split by hairlines). */
	private void sectionCard(String key) {
		if (inCard) closeCard();
		openCard("tab:" + key);
		foldCard = true;
	}

	private void endSectionCard() {
		foldCard = false;
		if (inCard) closeCard();
		y -= 4;
	}


	/** Height of the sidebar's entries with their headings, and of the player at its foot. */
	private static final int NAV_H = 254, FOOT_H = 32;
	private boolean navCompact;

	private void sidebar(int left, int top, int h) {
		// Rounded on the left only, drawn once everywhere, so a see-through colour stays even.
		int side = Colors.alpha(sidebar, glass);
		g.scissor(left, top, left + 6, top + h);
		Draw.rounded(g, left, top, 12, h, 6, side);
		g.endScissor();
		g.fill(left + 6, top, left + SIDE, top + h, side);
		Logo.draw(g, AerionClient.theme(), left + 9, top + 8, 13);
		// A low window can't hold everything: first the player at the foot goes, then the headings.
		int need = NAV_H + (newLayout() && !live() ? 18 : 0) + (GameMods.available() ? 36 : 0);
		boolean foot = h >= need + FOOT_H;
		navCompact = h < need;
		int gap = navCompact ? 0 : 5;
		int nx = left + 5, ny = top + (navCompact ? 26 : 30);
		if (animationsOn() && navTargetY >= 0) {
			navY = navY < 0 ? navTargetY : navY + (navTargetY - navY) * Math.min(1f, dt * 14f);
			if (Math.abs(navTargetY - navY) < 0.3f) navY = navTargetY;
		}
		// Layers, bottom to top: the rows lit under the pointer, the accent block, icons and names.
		navTop.clear();
		ny = navSearch(nx, ny) + gap;
		ny = navHead(nx, ny, "aerion.navhead.mods");
		if (newLayout() && !live()) ny = navItem(nx, ny, Section.START, "layout", "aerion.nav.start");
		ny = navItem(nx, ny, Section.HUD, "fps", "aerion.nav.hud");
		ny = navItem(nx, ny, Section.PROFILES, "packs", "aerion.nav.profiles");
		ny = navItem(nx, ny, Section.FEATURES, "features", "aerion.nav.features") + gap;
		ny = navHead(nx, ny, "aerion.navhead.tools");
		ny = navItem(nx, ny, Section.SOUNDS, "sounds", "aerion.nav.sounds");
		ny = navItem(nx, ny, Section.WAYPOINTS, "waypoints", "aerion.nav.waypoints");
		ny = navItem(nx, ny, Section.MIRRORS, "mirrors", "aerion.nav.mirrors");
		ny = navItem(nx, ny, Section.KEYS, "keys", "aerion.nav.keys");
		if (GameMods.available()) ny = navItem(nx, ny, Section.ADD, "addMods", "aerion.nav.addMods");
		ny += gap;
		ny = navHead(nx, ny, "aerion.navhead.look");
		ny = navItem(nx, ny, Section.GAME, "brush", "aerion.nav.game");
		ny = navItem(nx, ny, Section.INVENTORY, "inventory", "aerion.nav.inventory");
		ny = navItem(nx, ny, Section.LOOK, "look", "aerion.nav.look");
		if (GameMods.available()) navItem(nx, ny, Section.SKINS, "skinLayers", "aerion.nav.skins");
		if (animationsOn() && navY >= 0) block(nx + 2, Math.round(navY) + 1, 14, 14, accent);
		for (Runnable r : navTop) r.run();
		navTop.clear();
		if (!foot) return;
		if (live()) {
			// As on the panel: the one loud button, to the HUD layout.
			int bx = left + 6, bw = SIDE - 12, by = top + h - 26, bh = 19;
			boolean over = inside(bx, by, bw, bh);
			block(bx, by, bw, bh, over ? Colors.mix(accent, 0xFFFFFFFF, 0.12f) : accent);
			Txt.center(g, ellipsize(Lang.tr("aerion.live.editHudShort"), bw - 8), bx + bw / 2f, by + (bh - 2) / 2f, TEXT, accentText);
			hit(bx, by, bw, bh, f -> toLayout(), false);
			return;
		}
		// The player at the foot, as in the launcher's sidebar: a click opens skins and capes.
		int py = top + h - 26;
		if (pl.aerion.mod.features.GameSkins.available()) {
			boolean over = inside(left + 5, py - 2, SIDE - 10, 22);
			if (over) Draw.rounded(g, left + 5, py - 2, SIDE - 10, 22, 3, control);
			hit(left + 5, py - 2, SIDE - 10, 22, f -> {
				section = Section.SKINS;
				detail = null;
				scroll = 0;
			}, false);
		}
		Draw.hline(g, left + 6, py - 4, SIDE - 12, line);
		g.playerFace(left + 9, py + 2, 16);
		String name = Minecraft.getInstance().getUser().getName();
		Txt.draw(g, ellipsize(name, SIDE - 36), left + 30, py + 6, TEXT, text);
		Txt.draw(g, "Aerion " + VERSION, left + 30, py + 15, 6f, muted);
	}

	private static final String VERSION = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("aerion")
			.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");

	private int navHead(int nx, int ny, String key) {
		if (navCompact) return ny;
		Txt.Display.draw(g, Lang.tr(key).toUpperCase(Locale.ROOT), nx + 4, ny + 4, 5f, Colors.mix(sidebar, muted, 0.85f));
		return ny + 10;
	}

	/**
	 * The top of the sidebar: a search through all the settings (click, type; Enter opens the first
	 * hit, Esc clears it) and, beside it, the HUD layout.
	 */
	private int navSearch(int nx, int ny) {
		int w = SIDE - 10 - 18, h = 16;
		boolean over = inside(nx, ny, w, h);
		Draw.rounded(g, nx, ny, w, h, 3, finding ? control : over ? control : tile);
		if (finding) Draw.outline(g, nx, ny, w, h, Colors.alpha(accent, 0xC0));
		Icons.draw(g, "search", nx + 4, ny + 4, 8, muted);
		String shown = finding ? find + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : find;
		boolean empty = shown.isEmpty();
		Txt.draw(g, ellipsize(empty ? Lang.tr("aerion.find") : shown, w - 20, SMALL), nx + 15, ny + h / 2f, SMALL, empty ? muted : text);
		hit(nx, ny, w, h, f -> {
			finding = true;
			query = "";
		}, false);
		int lx = nx + w + 2;
		// The HUD layout needs a world (from the title screen there is none to lay out over).
		if (Minecraft.getInstance().level == null) return ny + h + 2;
		boolean overLayout = inside(lx, ny, 16, h);
		if (overLayout) Draw.rounded(g, lx, ny, 16, h, 3, control);
		Icons.draw(g, "layout", lx + 3, ny + 3, 10, overLayout ? text : muted);
		hit(lx, ny, 16, h, f -> toLayout(), false);
		return ny + h + 2;
	}

	/** A hit of the settings search: what it is, where it lives, and how to get there. */
	private record Result(String title, String where, Runnable open, String id, String row) {
		Result(String title, String where, Runnable open, String id) {
			this(title, where, open, id, null);
		}
	}

	private static String plain(String s) {
		return java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace("ł", "l");
	}

	/** Whether the English name matches too ("fullbright", "full bright"): many know them by it. */
	private static boolean inEnglish(String id, String q) {
		String name = Lang.english((isFeature(id) ? "aerion.feature." : "aerion.module.") + id), bare = q.replace(" ", "");
		return plain(id).contains(bare) || name != null && plain(name).replace(" ", "").contains(bare);
	}

	/** Everything that matches: sections, modules, features and the settings inside them. */
	/** The hits for the text last searched: worked out again only when it changes. */
	private String resultsFor;
	private List<Result> resultsMemo = List.of();

	private List<Result> results() {
		String key = (quick ? "quick:" : "") + find;
		if (!key.equals(resultsFor)) {
			resultsMemo = quick && find.isBlank() ? suggestions() : searchAll();
			resultsFor = key;
		}
		return resultsMemo;
	}

	/** Whether the empty quick search shows what was changed lately (or, before anything was, popular switches). */
	private boolean suggestingRecent;

	/** What the empty quick search offers: the last changed modules and features, else popular ones. */
	private List<Result> suggestions() {
		List<Result> out = new ArrayList<>();
		for (Recent.Entry e : Recent.list()) {
			String id = e.id();
			boolean feature = isFeature(id);
			if (!feature && !List.of(Features.MODULE_IDS).contains(id)) continue;
			out.add(new Result(name(id), ago(e.at()), () -> go(feature ? Section.FEATURES : Section.HUD, id), id));
			if (out.size() == 6) break;
		}
		suggestingRecent = !out.isEmpty();
		if (out.isEmpty()) {
			for (String id : QUICK) out.add(new Result(name(id), Lang.tr("aerion.nav.features"), () -> go(Section.FEATURES, id), id));
		}
		return out;
	}

	private List<Result> searchAll() {
		String q = plain(find.trim());
		List<Result> out = new ArrayList<>();
		if (q.isEmpty()) return out;
		java.util.function.Predicate<String> hit = s -> s != null && plain(s).contains(q);
		if (hit.test(Lang.tr("aerion.nav.layout"))) out.add(new Result(Lang.tr("aerion.nav.layout"), "", this::toLayout, null));
		for (Section s : Section.values()) {
			if ((s == Section.ADD || s == Section.SKINS) && !GameMods.available()) continue;
			String label = Lang.tr("aerion.nav." + navKey(s));
			if (hit.test(label)) out.add(new Result(label, Lang.tr("aerion.find.section"), () -> go(s, null), null));
		}
		for (String id : Features.MODULE_IDS) if (hit.test(name(id)) || inEnglish(id, q)) out.add(new Result(name(id), Lang.tr("aerion.nav.hud"), () -> go(Section.HUD, id), id));
		for (String id : FEATURES) if (hit.test(name(id)) || inEnglish(id, q)) out.add(new Result(name(id), Lang.tr("aerion.nav.features"), () -> go(Section.FEATURES, id), id));
		for (var e : OPTIONS.entrySet()) {
			String owner = e.getKey();
			for (Option o : e.getValue()) {
				String own = Lang.get("aerion.opt." + owner + "." + o.key);
				String label = own != null ? own : Lang.tr("aerion.opt." + o.key);
				if (hit.test(label)) out.add(new Result(label, where(owner), () -> openOwner(owner), null, label));
			}
		}
		// Settings every HUD module has (when it shows, how it comes and goes).
		for (String k : new String[] {"showWhen", "showAll", "hideWhen", "showFor", "delay", "linger", "animate", "fade", "pulse"}) {
			String label = Lang.tr("aerion.opt." + k);
			if (hit.test(label)) out.add(new Result(label, Lang.tr("aerion.find.everyModule"), () -> go(Section.HUD, null), null));
		}
		return out.size() > 60 ? out.subList(0, 60) : out;
	}

	private String where(String owner) {
		return switch (owner) {
			case "mirrors" -> Lang.tr("aerion.nav.mirrors");
			case "menus" -> Lang.tr("aerion.nav.game");
			case "inventory" -> Lang.tr("aerion.nav.inventory");
			default -> name(owner);
		};
	}

	private void openOwner(String owner) {
		switch (owner) {
			case "mirrors" -> go(Section.MIRRORS, null);
			case "menus" -> go(Section.GAME, null);
			case "inventory" -> go(Section.INVENTORY, null);
			default -> go(List.of(Features.MODULE_IDS).contains(owner) ? Section.HUD : Section.FEATURES, owner);
		}
	}

	private void go(Section s, String id) {
		section = s;
		detail = id;
		reveal = id != null;
		sub = Sub.GENERAL;
		expanded = null;
		capturing = null;
		query = "";
		scroll = 0;
		find = "";
		finding = false;
	}

	private void open(Result r) {
		if (quick) {
			// The bar grows into the menu.
			quick = false;
			if (lastRect != null && animationsOn()) {
				morphFrom = lastRect;
				morphAt = System.nanoTime();
			}
		}
		r.open().run();
		find = "";
		finding = false;
		findPick = 0;
		if (r.row() != null) {
			flashRow = r.row();
			flashAt = System.nanoTime();
			flashScroll = true;
		}
	}

	/** The quick search: a bar, and the hits under it as it is typed into. */
	private void quickWindow() {
		clipping = false;
		List<Result> r = results();
		int w = Math.min(unitsW - 12, 250), barH = 22;
		int count = Math.min(8, r.size());
		boolean typed = !find.isBlank();
		// Empty, it suggests: a small heading over the last changed (or popular) settings.
		int head = typed || count == 0 ? 0 : 12;
		int listH = typed || count > 0 ? Math.max(1, count) * ROW + 8 + head : 0;
		int left = (unitsW - w) / 2, top = unitsH / 4;
		panelX = left;
		panelY = top;
		panelW = w;
		panelH = barH + listH;
		Draw.shadow(g, left, top, w, panelH, 6);
		Draw.rounded(g, left, top, w, panelH, 6, Colors.alpha(surface, Math.max(0xD0, glass())));
		Draw.control(g, left, top, w, panelH, 6, line, 0);
		Icons.draw(g, "search", left + 8, top + 7, 8, muted);
		String shown = find + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "");
		Txt.draw(g, ellipsize(find.isEmpty() ? Lang.tr("aerion.find") : shown, w - 30, TEXT), left + 21, top + barH / 2f, TEXT, find.isEmpty() ? muted : text);
		if (!typed && count == 0) return;
		Draw.hline(g, left + 6, top + barH, w - 12, line);
		if (head > 0) Txt.draw(g, Lang.tr(suggestingRecent ? "aerion.start.recent" : "aerion.find.popular"), left + 11, top + barH + 9, SMALL, muted);
		if (r.isEmpty()) {
			Txt.draw(g, Lang.tr("aerion.find.none"), left + 10, top + barH + 4 + ROW / 2f, SMALL, muted);
			return;
		}
		findPick = Math.min(findPick, count - 1);
		for (int i = 0; i < count; i++) {
			Result res = r.get(i);
			int ry = top + barH + 4 + head + i * ROW, rx = left + 4, rw = w - 8;
			boolean over = inside(rx, ry, rw, ROW);
			if (i == findPick || over) Draw.rounded(g, rx, ry, rw, ROW, 3, i == findPick ? control : Colors.alpha(control, 0x90));
			if (i == findPick) Draw.rounded(g, rx + 1, ry + 4, 2, ROW - 8, 1, accent);
			Txt.draw(g, ellipsize(res.title(), rw * 3 / 5), rx + 7, ry + ROW / 2f, TEXT, text);
			if (!res.where().isEmpty()) {
				String wh = ellipsize(res.where(), rw * 2 / 5 - 12, SMALL);
				Txt.draw(g, wh, rx + rw - 6 - Txt.width(wh, SMALL), ry + ROW / 2f, SMALL, muted);
			}
			hit(rx, ry, rw, ROW, f -> open(res), false);
		}
	}

	/** The hits, one row each: the setting and where it is; a click goes there. */
	private void resultsPage() {
		List<Result> r = results();
		if (r.isEmpty()) {
			note(Lang.tr("aerion.find.none"));
			return;
		}
		beginCard(null);
		int index = 0;
		for (Result res : r) {
			boolean pickedHit = index++ == Math.min(findPick, r.size() - 1);
			beginRow("find:" + res.title() + res.where());
			boolean over = inside(x, y, colW, ROW);
			if (over || pickedHit) Draw.rounded(g, x - 4, y + 1, colW + 8, ROW - 2, 3, Colors.alpha(control, 0xC0));
			if (pickedHit) openMark(x - 4, y, ROW);
			Txt.draw(g, ellipsize(res.title(), colW / 2), x, y + ROW / 2f, TEXT, text);
			int right = x + colW;
			if (res.id() != null) {
				// A module or a feature is switched right here, without going to it.
				HudConfig cfg = AerionClient.hud();
				String id = res.id();
				boolean on = enabled(cfg, id);
				switchAt("find" + id, right - 20, y + 3, on);
				hit(right - 24, y - ROW_PAD, 24 + ROW_IN, ROW + 2 * ROW_PAD, f -> {
					setEnabled(cfg, id, !on);
					changed = true;
					Recent.note(id);
				}, false);
				right -= 26;
			}
			if (!res.where().isEmpty()) {
				String w = ellipsize(res.where(), colW / 2 - 20 - (x + colW - right), SMALL);
				Txt.draw(g, w, right - Txt.width(w, SMALL), y + ROW / 2f, SMALL, muted);
			}
			hit(x, y, colW, ROW, f -> open(res), false);
			y += ROW;
			endRow();
		}
		endCard();
	}

	/** What the sidebar draws over its accent block: the entries' icons and names. */
	private final List<Runnable> navTop = new ArrayList<>();

	private int navItem(int nx, int ny, Section which, String icon, String label) {
		return navEntry(nx, ny, "nav" + which, section == which, icon, Lang.tr(label), "", () -> {
			section = which;
			detail = null;
			expanded = null;
			capturing = null;
			query = "";
			scroll = 0;
		});
	}

	/** One sidebar entry: `count` (may be empty) stands at its right end. */
	private int navEntry(int nx, int ny, String key, boolean on, String icon, String label, String count, Runnable go) {
		int w = SIDE - 10, h = 16;
		boolean over = inside(nx, ny, w, h);
		float glow = ease(key, over ? 1 : 0);
		// As in the launcher: the open section's icon sits on an accent block (it slides there), its
		// name turns bright; the others light up under the pointer.
		boolean slide = animationsOn() && navY >= 0;
		if (on) navTargetY = ny;
		float cover = slide ? Math.max(0f, 1f - Math.abs(navY - ny) / (h + 2f)) : on ? 1f : 0f;
		if (glow > 0) Draw.rounded(g, nx, ny, w, h, 3, Colors.alpha(control, Math.round(255 * glow)));
		if (on && !slide) block(nx + 2, ny + 1, 14, 14, accent);
		int iconColor = Colors.mix(over ? text : muted, accentText, cover), nameColor = on || over ? text : muted;
		float cw = count.isEmpty() ? 0 : Txt.width(count, SMALL) + 6;
		navTop.add(() -> {
			Icons.draw(g, icon, nx + 5, ny + 3, 10, iconColor);
			Txt.draw(g, ellipsize(label, Math.round(w - 22 - cw)), nx + 19, ny + h / 2f, TEXT, nameColor);
			if (!count.isEmpty()) Txt.draw(g, count, nx + w - cw, ny + h / 2f, SMALL, muted);
		});
		hit(nx, ny, w, h, f -> go.run(), false);
		return ny + h + 2;
	}

	private int listHead(int mx, int my) {
		if (titleSkins) {
			Txt.Display.draw(g, Lang.tr("aerion.skins." + skinTab), mx, my + 6, HEADING, text);
			Txt.draw(g, Lang.tr("aerion.skins.hint." + skinTab), mx, my + 18, SMALL, muted);
			return 34;
		}
		if (fromTitle) {
			Txt.Display.draw(g, Lang.tr("aerion.add." + GameMods.kind), mx, my + 6, HEADING, text);
			Txt.draw(g, Lang.tr("aerion.add.hint." + GameMods.kind), mx, my + 18, SMALL, muted);
			return 34;
		}
		String key = navKey(section);
		Txt.Display.draw(g, Lang.tr("aerion.nav." + key), mx, my + 6, HEADING, text);
		Txt.draw(g, Lang.tr("aerion.hint." + key), mx, my + 18, SMALL, muted);
		return 34;
	}

	private static String navKey(Section section) {
		return switch (section) {
			case START -> "start";
			case HUD -> "hud";
			case PROFILES -> "profiles";
			case FEATURES -> "features";
			case SOUNDS -> "sounds";
			case WAYPOINTS -> "waypoints";
			case MIRRORS -> "mirrors";
			case KEYS -> "keys";
			case ADD -> "addMods";
			case GAME -> "game";
			case INVENTORY -> "inventory";
			case LOOK -> "look";
			case SKINS -> "skins";
		};
	}

	private int pageHead(int mx, int my, int w) {
		HudConfig cfg = AerionClient.hud();
		String id = detail;
		if (docked) {
			// No list to go back to: the layout behind is where another module is picked.
			Icons.draw(g, id, mx, my + 1, 12, accent);
			Txt.Display.draw(g, ellipsize(name(id), w - 46), mx + 16, my + 7, HEADING, text);
		} else {
			iconButton(mx, my, 14, "back", () -> {
				detail = null;
				expanded = null;
				capturing = null;
				scroll = 0;
			});
			Icons.draw(g, id, mx + 19, my + 1, 12, text);
			Txt.Display.draw(g, name(id), mx + 35, my + 7, HEADING, text);
		}
		boolean on = enabled(cfg, id);
		switchAt("head" + id, mx + w - 22, my + 2, on);
		hit(mx + w - 24, my, 24, 14, f -> {
			setEnabled(cfg, id, !on);
			touch();
		}, false);
		int tx = mx;
		tx = subTab(tx, my + 19, "aerion.tab.general", Sub.GENERAL);
		if (!isFeature(id)) tx = subTab(tx, my + 19, "aerion.tab.look", Sub.LOOK);
		// Some items (badges) have no key of their own.
		if (Features.key(id) != null) subTab(tx, my + 19, "aerion.tab.key", Sub.KEY);
		else if (sub == Sub.KEY) sub = Sub.GENERAL;
		Draw.hline(g, mx, my + 33, w + 18, line);
		return 42;
	}

	private int subTab(int tx, int ty, String label, Sub which) {
		String s = Lang.tr(label);
		int w = Math.round(Txt.width(s, TEXT)) + 12;
		boolean on = sub == which, over = inside(tx, ty, w, 14);
		Txt.center(g, s, tx + w / 2f, ty + 6, TEXT, on || over ? text : muted);
		if (on) g.fill(tx, ty + 13, tx + w, ty + 14, accent);
		hit(tx, ty, w, 14, f -> {
			sub = which;
			expanded = null;
			capturing = null;
			scroll = 0;
		}, false);
		return tx + w + 2;
	}

	// --- tiles -------------------------------------------------------------------------------
	/** The section's tiles; a search looks through modules and features together. */
	private List<String> found(List<String> section) {
		if (query.isEmpty()) return section;
		String q = query.toLowerCase(Locale.ROOT);
		List<String> out = new ArrayList<>();
		List<String> all = new ArrayList<>(List.of(Features.MODULE_IDS));
		all.addAll(List.of(FEATURES));
		for (String id : all) {
			if (id.toLowerCase(Locale.ROOT).contains(q) || name(id).toLowerCase(Locale.ROOT).contains(q)) out.add(id);
		}
		return out;
	}

	private boolean searchable() {
		return detail == null && capturing == null && section != Section.KEYS && section != Section.LOOK && section != Section.GAME && section != Section.INVENTORY && section != Section.WAYPOINTS && section != Section.MIRRORS && section != Section.PROFILES;
	}

	/** Typing goes straight here, so there is nothing to click first. */
	private void searchBox(int bx, int by, int w) {
		Draw.rounded(g, bx, by, w, 14, 3, tile);
		Icons.draw(g, "search", bx + 4, by + 3, 8, muted);
		if (query.isEmpty()) Txt.draw(g, Lang.tr("aerion.search"), bx + 15, by + 7, SMALL, muted);
		else Txt.draw(g, query + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), bx + 15, by + 7, SMALL, text);
	}

	/** Which tiles the list shows: all, only the switched-on ones, or only the switched-off ones. */
	private static String listFilter = "all";

	private void filters(int left) {
		int bx = left;
		for (String f : new String[] {"all", "on", "off"}) {
			String label = Lang.tr("aerion.filter." + f);
			int w = Math.round(Txt.width(label, SMALL)) + 14;
			boolean on = f.equals(listFilter), over = inside(bx, y, w, 14);
			// The chosen filter is marked softly; the accent is kept for what switches things on.
			Draw.rounded(g, bx, y, w, 14, 3, on ? picked() : over ? control : tile);
			Txt.center(g, label, bx + w / 2f, y + 7, SMALL, on || over ? text : muted);
			hit(bx, y, w, 14, fr -> {
				listFilter = f;
				scroll = 0;
			}, false);
			bx += w + 3;
		}
		y += 20;
	}

	private void commitField() {
		if (fieldKey == null) return;
		fieldKey = null;
		fieldDone.accept(fieldText);
	}

	/** A text setting: click to type, Enter (or a click elsewhere) keeps it, Esc drops it. */
	private void textRow(String key, String label, String value, String placeholder, Consumer<String> done) {
		beginRow("field:" + key);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		int bx = controlX(), w = x + colW - bx;
		boolean typing = key.equals(fieldKey), over = inside(bx, y + 1, w, ROW - 3);
		Draw.control(g, bx, y + 1, w, ROW - 3, 3, typing ? accent : over ? track : line, typing ? tile : control);
		String shown = typing ? fieldText + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : value;
		boolean empty = !typing && value.isEmpty();
		// While typing, the end (where the letters go) stays in view.
		String fit = typing ? tail(shown, w - 10, SMALL) : ellipsize(empty ? placeholder : shown, w - 10);
		Txt.draw(g, fit, bx + 5, y + 1 + (ROW - 3) / 2f, SMALL, empty ? muted : text);
		hit(bx, y + 1, w, ROW - 3, f -> {
			fieldKey = key;
			fieldText = value;
			fieldDone = done;
		}, false);
		y += ROW;
		endRow();
	}

	/** HUD profiles: which one is in use, and the active one's name, servers and removal. */
	private void profilesPage() {
		HudConfig cfg = AerionClient.hud();
		String active = Profiles.active(cfg);
		List<String> names = Profiles.names(cfg);
		beginCard(null);
		for (String name : names) {
			beginRow("profile:" + name);
			boolean on = name.equals(active);
			Icons.draw(g, "packs", x, y + 3, 10, on ? accent : muted);
			Txt.draw(g, ellipsize(name, colW - 90), x + 15, y + ROW / 2f, TEXT, text);
			String servers = Profiles.servers(cfg, name);
			int right = x + colW;
			if (on) {
				String inUse = Lang.tr("aerion.profile.inUse");
				Txt.draw(g, inUse, right - Txt.width(inUse, SMALL), y + ROW / 2f, SMALL, accent);
			} else {
				String use = Lang.tr("aerion.profile.use");
				int w = Math.round(Txt.width(use, SMALL)) + 14;
				smallButton(right - w, y + 2, w, ROW - 4, use, false, () -> {
					commitField();
					Profiles.switchTo(cfg, name);
				});
			}
			y += ROW;
			if (!servers.isEmpty()) {
				Txt.draw(g, ellipsize(servers, colW - 20), x + 15, y + 2, SMALL, muted);
				y += 8;
			}
			endRow();
		}
		String add = "+ " + Lang.tr("aerion.profile.addLong");
		button(x, y, Math.round(Txt.width(add, TEXT)) + 20, 15, add, false, () -> {
			commitField();
			Profiles.add(cfg);
		});
		y += 21;
		endCard();

		beginCard(Lang.tr("aerion.profile.settings").replace("{}", active));
		textRow("name", Lang.tr("aerion.profile.name"), active, "", v -> Profiles.rename(cfg, Profiles.active(cfg), v));
		endCard();
		beginCard(Lang.tr("aerion.profile.serversLabel"));
		note(Lang.tr("aerion.profile.serversHint"));
		for (String srv : Profiles.serverList(cfg, active)) {
			beginRow("server:" + srv);
			Icons.draw(g, "play", x, y + 3, 10, muted);
			Txt.draw(g, ellipsize(srv, colW - 40), x + 15, y + ROW / 2f, TEXT, text);
			iconButton(x + colW - 15, y + 1, 14, "close", () -> Profiles.removeServer(cfg, active, srv));
			y += ROW;
			endRow();
		}
		textRow("addServer", "+ " + Lang.tr("aerion.profile.addServer"), "", "pvp.serwer.pl", v -> Profiles.addServers(cfg, Profiles.active(cfg), v));
		String server = Profiles.server();
		if (server != null) {
			toggle(Lang.tr("aerion.profile.thisServer").replace("{}", server), Profiles.onServer(cfg, active, server), v -> Profiles.toggleServer(cfg, active));
		}
		endCard();
		if (names.size() > 1) {
			String del = Lang.tr("aerion.profile.delete");
			int w = Math.round(Txt.width(del, SMALL)) + 16;
			boolean over = inside(x, y, w, 14);
			Draw.rounded(g, x, y, w, 14, 3, over ? 0xFFE5484D : Colors.mix(control, 0xFFE5484D, 0.35f));
			Txt.center(g, del, x + w / 2f, y + 7, SMALL, 0xFFFFFFFF);
			hit(x, y, w, 14, f -> {
				fieldKey = null;
				Profiles.delete(cfg, active);
			}, false);
			y += 20;
		}
		note(Lang.tr("aerion.profile.keyHint"));
	}

	// --- adding mods from the game ---------------------------------------------------------------
	/** The list was asked for since the menu opened. */
	private boolean addOpen;
	/** The installed ones are shown instead of the search. */
	private static boolean addInstalled;
	/** The file whose removal waits for a second click. */
	private String removing;
	private static final int ADD_ROW = 30;

	/**
	 * Mods, resource packs and shaders from Modrinth, and what the instance has. Mod Menu, when it
	 * is there, stays the place for the list of loaded mods and their settings.
	 */
	private void addPage() {
		if (!addOpen) {
			addOpen = true;
			GameMods.opened();
		}
		if (!GameMods.shaders() && GameMods.kind.equals(GameMods.SHADER)) GameMods.kind = GameMods.MOD;
		List<Say> says = addSays();
		int bar = addBarHeight(says), bottom = viewBottom;
		if (bar > 0) {
			// The list ends above the bar, for the eye and for clicks.
			viewBottom = bottom - bar - 3;
			g.scissor(x - 10, viewTop, x + colW + 10, viewBottom);
		}
		List<String> kinds = addKinds();
		// From the title screen the sidebar has the kinds.
		if (!fromTitle) {
		rowKey = "add:kind";
		segments(x, colW, kinds.toArray(String[]::new), kinds.stream().map(k -> Lang.tr("aerion.add." + k)).toArray(String[]::new), GameMods.kind, v -> {
			GameMods.kind = v;
			closeInfo();
			GameMods.message = null;
			removing = null;
			scroll = 0;
		});
		y += ROW;
		}
		int have = GameMods.of(GameMods.kind).size();
		rowKey = "add:view";
		segments(x, colW, new String[] {"find", "have"}, new String[] {Lang.tr("aerion.add.find"), Lang.tr("aerion.add.have") + (have > 0 ? " · " + have : "")}, addInstalled ? "have" : "find", v -> {
			addInstalled = v.equals("have");
			closeInfo();
			GameMods.message = null;
			removing = null;
			query = "";
			scroll = 0;
		});
		y += ROW + 2;
		if (infoHit != null || infoItem != null) infoPage();
		else if (addInstalled) addHave();
		else addFind();
		if (bar == 0) return;
		g.endScissor();
		viewBottom = bottom;
		addBar(says, bottom - bar, bar);
		y += bar + 3;
	}

	private static List<String> addKinds() {
		List<String> kinds = new ArrayList<>(List.of(GameMods.MOD, GameMods.PACK));
		if (GameMods.shaders()) kinds.add(GameMods.SHADER);
		return kinds;
	}

	/**
	 * The sidebar of the window the title screen's "Mods" button opens: only mods, packs and
	 * shaders, each with how many the instance has; the rest of Aerion's menu stays out of it.
	 */
	private void modsSidebar(int left, int top, int h) {
		int side = Colors.alpha(sidebar, glass);
		g.scissor(left, top, left + 6, top + h);
		Draw.rounded(g, left, top, 12, h, 6, side);
		g.endScissor();
		g.fill(left + 6, top, left + SIDE, top + h, side);
		Logo.draw(g, AerionClient.theme(), left + 9, top + 8, 13);
		navCompact = false;
		int nx = left + 5, ny = top + 30;
		if (animationsOn() && navTargetY >= 0) {
			navY = navY < 0 ? navTargetY : navY + (navTargetY - navY) * Math.min(1f, dt * 14f);
			if (Math.abs(navTargetY - navY) < 0.3f) navY = navTargetY;
		}
		navTop.clear();
		ny = navHead(nx, ny, "aerion.navhead.mods");
		for (String k : addKinds()) {
			int n = GameMods.of(k).size();
			String icon = k.equals(GameMods.MOD) ? "addMods" : k.equals(GameMods.PACK) ? "packs" : "worldLook";
			ny = navEntry(nx, ny, "kind" + k, GameMods.kind.equals(k), icon, Lang.tr("aerion.add." + k), n > 0 ? String.valueOf(n) : "", () -> {
				GameMods.kind = k;
				closeInfo();
				GameMods.message = null;
				removing = null;
				query = "";
				scroll = 0;
			});
		}
		if (animationsOn() && navY >= 0) block(nx + 2, Math.round(navY) + 1, 14, 14, accent);
		for (Runnable r : navTop) r.run();
		navTop.clear();
		if (h < ny - top + FOOT_H) return;
		int py = top + h - 26;
		Draw.hline(g, left + 6, py - 4, SIDE - 12, line);
		g.playerFace(left + 9, py + 2, 16);
		Txt.draw(g, ellipsize(Minecraft.getInstance().getUser().getName(), SIDE - 36), left + 30, py + 6, TEXT, text);
		Txt.draw(g, "Aerion " + VERSION, left + 30, py + 15, 6f, muted);
	}

	/** `skin`, `cape` or `account`: the open part of the skins page. */
	private static String skinTab = "skin";

	/** The title screen's skins window: Skin and Cape in the sidebar. */
	private void skinsSidebar(int left, int top, int h) {
		int side = Colors.alpha(sidebar, glass);
		g.scissor(left, top, left + 6, top + h);
		Draw.rounded(g, left, top, 12, h, 6, side);
		g.endScissor();
		g.fill(left + 6, top, left + SIDE, top + h, side);
		Logo.draw(g, AerionClient.theme(), left + 9, top + 8, 13);
		navCompact = false;
		int nx = left + 5, ny = top + 30;
		if (animationsOn() && navTargetY >= 0) {
			navY = navY < 0 ? navTargetY : navY + (navTargetY - navY) * Math.min(1f, dt * 14f);
			if (Math.abs(navTargetY - navY) < 0.3f) navY = navTargetY;
		}
		navTop.clear();
		ny = navHead(nx, ny, "aerion.nav.skins");
		var gs = pl.aerion.mod.features.GameSkins.skins;
		ny = navEntry(nx, ny, "skinTab", skinTab.equals("skin"), "skinLayers", Lang.tr("aerion.skins.skin"), gs.isEmpty() ? "" : String.valueOf(gs.size()), () -> {
			skinTab = "skin";
			scroll = 0;
		});
		var gc = pl.aerion.mod.features.GameSkins.capes;
		ny = navEntry(nx, ny, "capeTab", skinTab.equals("cape"), "look", Lang.tr("aerion.skins.cape"), gc.isEmpty() ? "" : String.valueOf(gc.size()), () -> {
			skinTab = "cape";
			scroll = 0;
		});
		if (pl.aerion.mod.features.GameAccounts.available()) {
			var ga = pl.aerion.mod.features.GameAccounts.accounts;
			navEntry(nx, ny, "accountTab", skinTab.equals("account"), "ownName", Lang.tr("aerion.skins.account"), ga.size() < 2 ? "" : String.valueOf(ga.size()), () -> {
				skinTab = "account";
				scroll = 0;
			});
		}
		if (animationsOn() && navY >= 0) block(nx + 2, Math.round(navY) + 1, 14, 14, accent);
		for (Runnable r : navTop) r.run();
		navTop.clear();
		int py = top + h - 26;
		// The player at the foot: a click shows the accounts to play with.
		if (pl.aerion.mod.features.GameAccounts.available()) {
			if (inside(left + 5, py - 2, SIDE - 10, 22)) Draw.rounded(g, left + 5, py - 2, SIDE - 10, 22, 3, control);
			hit(left + 5, py - 2, SIDE - 10, 22, f -> {
				skinTab = "account";
				scroll = 0;
			}, false);
		}
		Draw.hline(g, left + 6, py - 4, SIDE - 12, line);
		g.playerFace(left + 9, py + 2, 16);
		Txt.draw(g, ellipsize(Minecraft.getInstance().getUser().getName(), SIDE - 36), left + 30, py + 6, TEXT, text);
		Txt.draw(g, "Aerion " + VERSION, left + 30, py + 15, 6f, muted);
	}

	private static final int SKIN_W = 66, SKIN_H = 100, SKIN_GAP = 6, PREVIEW_W = 104;

	/** How far the preview player is turned (degrees from the front), and whether it wears an elytra. */
	private static float previewYaw = 28f;
	private static boolean previewElytra = true;
	/** Where a drag over the preview started (NaN: none), and the turn then. */
	private float previewGrab = Float.NaN, previewGrabYaw;

	/**
	 * The player as they look now, with what was just picked: dragging turns it, and the buttons
	 * under it put an elytra on (the cape shows on it) and turn it round.
	 */
	private void playerPreview(int px, int py, int pw, int ph) {
		Draw.rounded(g, px, py, pw, ph, 5, tile);
		int boxH = ph - 26;
		boolean wings = Gfx.elytraReady();
		try {
			g.player(px + 6, py + 6, px + pw - 6, py + boxH, previewYaw, previewElytra && wings);
		} catch (RuntimeException e) {
			// Only the preview is lost, never the window.
			AerionClient.warnOnce("preview", e);
		}
		hit(px, py, pw, boxH, f -> {
			if (Float.isNaN(previewGrab)) {
				previewGrab = (float) f;
				previewGrabYaw = previewYaw;
			}
			previewYaw = (previewGrabYaw + ((float) f - previewGrab) * 400f) % 360f;
		}, true);
		int by = py + ph - 22, turnW = 18, elytraW = pw - 12 - turnW - 4;
		if (wings) button(px + 6, by, elytraW, 16, Lang.tr("aerion.skins.elytra"), previewElytra, () -> previewElytra = !previewElytra);
		else {
			// Items exist only after the first world: until then the button waits, saying so.
			Draw.rounded(g, px + 6, by, elytraW, 16, 3, Colors.alpha(control, 0x80));
			Txt.center(g, Lang.tr("aerion.skins.elytra"), px + 6 + elytraW / 2f, by + 8, TEXT, Colors.alpha(text, 0x70));
			Txt.center(g, Lang.tr("aerion.skins.elytraLater"), px + pw / 2f, by - 6, 6f, muted);
		}
		int tx = px + 6 + elytraW + 4;
		boolean over = inside(tx, by, turnW, 16);
		Draw.rounded(g, tx, by, turnW, 16, 3, body(false, over));
		Icons.draw(g, "redo", tx + 4, by + 3, 10, text);
		hit(tx, by, turnW, 16, f -> previewYaw = (previewYaw + 180f) % 360f, false);
	}

	/**
	 * Skins from the launcher's library and the account's capes, as cards with the look from the
	 * front; a click puts one on the account. The game itself shows it after a restart.
	 */
	private void skinsPage() {
		pl.aerion.mod.features.GameSkins.opened();
		if (!titleSkins) {
			rowKey = "skins:tab";
			boolean accounts = pl.aerion.mod.features.GameAccounts.available();
			String[] keys = accounts ? new String[] {"skin", "cape", "account"} : new String[] {"skin", "cape"};
			String[] names = accounts ? new String[] {Lang.tr("aerion.skins.skin"), Lang.tr("aerion.skins.cape"), Lang.tr("aerion.skins.account")} : new String[] {Lang.tr("aerion.skins.skin"), Lang.tr("aerion.skins.cape")};
			segments(x, colW, keys, names, skinTab, v -> {
				skinTab = v;
				scroll = 0;
			});
			y += ROW + 2;
		}
		if (skinTab.equals("account")) {
			accountsPage();
			return;
		}
		String err = pl.aerion.mod.features.GameSkins.error;
		// Here the new look shows at once; only others on a server need the player to join again.
		boolean restart = pl.aerion.mod.features.GameSkins.changed && pl.aerion.mod.features.Reconnect.onServer();
		int bar = err != null || restart ? 30 : 0, bottom = viewBottom;
		if (bar > 0) {
			viewBottom = bottom - bar - 3;
			g.scissor(x - 10, viewTop, x + colW + 10, viewBottom);
		}
		// The player as they look now, beside the cards, when the page is wide enough.
		int fullW = colW, previewTop = y, previewH = 0;
		if (colW >= 2 * (SKIN_W + SKIN_GAP) + PREVIEW_W + 8) {
			previewH = Math.max(120, Math.min(190, viewBottom - y - 6));
			playerPreview(x + colW - PREVIEW_W, previewTop, PREVIEW_W, previewH);
			colW -= PREVIEW_W + 10;
		}
		if (!pl.aerion.mod.features.GameSkins.listed) {
			if (err == null) note(Lang.tr("aerion.skins.loading"));
		} else if (!pl.aerion.mod.features.GameSkins.microsoft) {
			// The library still shows; only a Microsoft account can wear one.
			note(Lang.tr("aerion.skins.offline"));
			if (skinTab.equals("skin")) skinCards();
		} else if (skinTab.equals("cape")) {
			capeCards();
		} else {
			skinCards();
		}
		colW = fullW;
		y = Math.max(y, previewTop + previewH + 6);
		if (bar == 0) return;
		g.endScissor();
		viewBottom = bottom;
		int top = bottom - bar;
		Draw.rounded(g, x, top, colW, bar, 5, Colors.mix(surface, control, 0.6f) | 0xFF000000);
		if (err != null) {
			Icons.draw(g, "armorWarn", x + 7, top + 10.5f, 9, WARN);
			Txt.draw(g, ellipsize(Lang.tr(err), colW - 30, SMALL), x + 20, top + 15, SMALL, text);
		} else {
			String label = Lang.tr("aerion.skins.rejoin");
			int w = Math.round(Txt.width(label, TEXT)) + 20;
			Icons.draw(g, "check", x + 7, top + 10.5f, 9, accent);
			Txt.draw(g, ellipsize(Lang.tr("aerion.skins.restart"), colW - w - 32, SMALL), x + 20, top + 15, SMALL, text);
			button(x + colW - w - 6, top + 7, w, 16, label, true, () -> {
				close();
				pl.aerion.mod.features.GameSkins.changed = false;
				pl.aerion.mod.features.Reconnect.rejoin();
			});
		}
		y += bar + 3;
	}

	/**
	 * The launcher's accounts as cards with their skin; picking another asks before the game starts
	 * again with it, back in the same place.
	 */
	private void accountsPage() {
		pl.aerion.mod.features.GameAccounts.opened();
		String err = pl.aerion.mod.features.GameAccounts.error, picked = pl.aerion.mod.features.GameAccounts.picked;
		int bar = err != null || picked != null ? 30 : 0, bottom = viewBottom;
		if (bar > 0) {
			viewBottom = bottom - bar - 3;
			g.scissor(x - 10, viewTop, x + colW + 10, viewBottom);
		}
		var list = pl.aerion.mod.features.GameAccounts.accounts;
		String pickedName = null;
		if (!pl.aerion.mod.features.GameAccounts.listed) {
			if (err == null) note(Lang.tr("aerion.skins.loading"));
		} else {
			int cols = Math.max(1, (colW + SKIN_GAP) / (SKIN_W + SKIN_GAP));
			int top = y, n = 0;
			boolean relogin = false;
			for (var a : list) {
				boolean on = pl.aerion.mod.features.GameAccounts.playing(a);
				if (a.id().equals(picked)) pickedName = a.name();
				relogin |= !a.usable() && !on;
				Runnable pick = on || !a.usable() ? null : () -> {
					pl.aerion.mod.features.GameAccounts.picked = a.id();
					pl.aerion.mod.features.GameAccounts.error = null;
				};
				int[] at = cardFrame(n++, cols, "acc" + a.id(), a.name(), on, pick);
				// Picked, not yet played: an outline without the tick.
				if (a.id().equals(picked)) Draw.outline(g, at[0], at[1], SKIN_W, SKIN_H, accent);
				var tex = pl.aerion.mod.features.GameSkins.texture(a.file());
				if (tex == null || a.h() != a.w()) Icons.draw(g, "skinLayers", at[0] + SKIN_W / 2f - 12, at[1] + 24, 24, a.usable() || on ? muted : Colors.alpha(muted, 0x60));
				else skinFront(tex, a.w(), a.h(), "slim".equals(a.variant()), at[0] + SKIN_W / 2 - 16, at[1] + 8, 2);
				if (!a.usable() && !on) Icons.draw(g, "armorWarn", at[0] + 4, at[1] + 4, 9, WARN);
			}
			y = top + ((n + cols - 1) / cols) * (SKIN_H + SKIN_GAP);
			if (relogin) note(Lang.tr("aerion.account.unusable"));
			note(Lang.tr("aerion.account.addHint"));
		}
		if (bar == 0) return;
		g.endScissor();
		viewBottom = bottom;
		int top = bottom - bar;
		Draw.rounded(g, x, top, colW, bar, 5, Colors.mix(surface, control, 0.6f) | 0xFF000000);
		if (err != null) {
			Icons.draw(g, "armorWarn", x + 7, top + 10.5f, 9, WARN);
			Txt.draw(g, ellipsize(Lang.tr(err), colW - 30, SMALL), x + 20, top + 15, SMALL, text);
		} else {
			boolean busy = pl.aerion.mod.features.GameAccounts.switching;
			String label = Lang.tr(busy ? "aerion.skins.loading" : "aerion.account.switch");
			int w = Math.round(Txt.width(label, TEXT)) + 20;
			Txt.draw(g, ellipsize(Lang.tr("aerion.account.ask").replace("{}", pickedName == null ? "" : pickedName), colW - w - 20, SMALL), x + 8, top + 15, SMALL, text);
			button(x + colW - w - 6, top + 7, w, 16, label, true, () -> pl.aerion.mod.features.GameAccounts.switchNow(this::close));
		}
		y += bar + 3;
	}

	private void skinCards() {
		var list = pl.aerion.mod.features.GameSkins.skins;
		var current = pl.aerion.mod.features.GameSkins.current;
		boolean known = list.stream().anyMatch(pl.aerion.mod.features.GameSkins.Look::on);
		List<Runnable> cards = new ArrayList<>();
		int cols = Math.max(1, (colW + SKIN_GAP) / (SKIN_W + SKIN_GAP));
		int[] n = {0};
		// What the account wears now, when it isn't one of the library's.
		if (current != null && !known) cards.add(() -> skinCard(n[0]++, cols, "current", Lang.tr("aerion.skins.yours"), current.file(), current.w(), current.h(), current.variant().equals("slim"), true, null));
		boolean wear = pl.aerion.mod.features.GameSkins.microsoft;
		cards.add(() -> skinCard(n[0]++, cols, "default", Lang.tr("aerion.skins.default"), null, 0, 0, false, false, wear ? () -> pl.aerion.mod.features.GameSkins.applySkin(null) : null));
		for (var s : list) cards.add(() -> skinCard(n[0]++, cols, s.id(), s.name(), s.file(), s.w(), s.h(), "slim".equals(s.variant()), s.on(), wear ? () -> pl.aerion.mod.features.GameSkins.applySkin(s.id()) : null));
		int top = y;
		for (Runnable c : cards) c.run();
		y = top + ((cards.size() + cols - 1) / cols) * (SKIN_H + SKIN_GAP);
		note(Lang.tr("aerion.skins.addHint"));
	}

	private void capeCards() {
		var list = pl.aerion.mod.features.GameSkins.capes;
		int cols = Math.max(1, (colW + SKIN_GAP) / (SKIN_W + SKIN_GAP));
		int top = y, n = 0;
		boolean any = pl.aerion.mod.features.GameSkins.capeOn();
		capeCard(n++, cols, "none", Lang.tr("aerion.skins.none"), null, 0, 0, !any, () -> pl.aerion.mod.features.GameSkins.setCape(null));
		for (var c : list) capeCard(n++, cols, c.id(), c.name() == null || c.name().isEmpty() ? Lang.tr("aerion.skins.cape") : c.name(), c.file(), c.w(), c.h(), c.on(), () -> pl.aerion.mod.features.GameSkins.setCape(c.id()));
		y = top + ((n + cols - 1) / cols) * (SKIN_H + SKIN_GAP);
		if (list.isEmpty()) note(Lang.tr("aerion.skins.noCapes"));
	}

	/** The frame of a card: where it is (x, y), lit under the pointer, marked when worn. */
	private int[] cardFrame(int index, int cols, String key, String name, boolean on, Runnable pick) {
		int cx = x + (index % cols) * (SKIN_W + SKIN_GAP), cy = y + (index / cols) * (SKIN_H + SKIN_GAP);
		boolean over = inside(cx, cy, SKIN_W, SKIN_H);
		String busy = pl.aerion.mod.features.GameSkins.busy;
		Draw.rounded(g, cx, cy, SKIN_W, SKIN_H, 5, Colors.mix(tile, control, ease("skin" + key, over && pick != null ? 1 : 0)));
		if (on) Draw.outline(g, cx, cy, SKIN_W, SKIN_H, accent);
		Txt.center(g, ellipsize(name == null ? "" : name, SKIN_W - 8, SMALL), cx + SKIN_W / 2f, cy + SKIN_H - 9, SMALL, on ? text : muted);
		if (on) Icons.draw(g, "check", cx + SKIN_W - 13, cy + 4, 9, accent);
		if (key.equals(busy)) Txt.center(g, "…", cx + SKIN_W / 2f, cy + SKIN_H - 20, TEXT, accent);
		if (pick != null && !on && busy == null) hit(cx, cy, SKIN_W, SKIN_H, f -> pick.run(), false);
		return new int[] {cx, cy};
	}

	private void skinCard(int index, int cols, String key, String name, String file, int w, int h, boolean slim, boolean on, Runnable pick) {
		int[] at = cardFrame(index, cols, key, name, on, pick);
		var tex = pl.aerion.mod.features.GameSkins.texture(file);
		if (tex == null) {
			// The default skin: a plain figure.
			Icons.draw(g, "skinLayers", at[0] + SKIN_W / 2f - 12, at[1] + 24, 24, muted);
			return;
		}
		// 16 x 32 skin pixels, twice as big.
		skinFront(tex, w, h, slim, at[0] + SKIN_W / 2 - 16, at[1] + 8, 2);
	}

	private void capeCard(int index, int cols, String key, String name, String file, int w, int h, boolean on, Runnable pick) {
		int[] at = cardFrame(index, cols, key, name, on, pick);
		var tex = pl.aerion.mod.features.GameSkins.texture(file);
		if (tex == null) {
			Icons.draw(g, "close", at[0] + SKIN_W / 2f - 10, at[1] + 28, 20, muted);
			return;
		}
		// The cape's outside: 10 x 16 of its 64 x 32 (bigger for HD capes).
		int f = Math.max(1, w / 64);
		g.push();
		g.translate(at[0] + SKIN_W / 2f - 15, at[1] + 12);
		g.scale(3f / f);
		g.region(tex, 0, 0, 10 * f, 16 * f, f, f, w, h, 0xFFFFFFFF);
		g.pop();
	}

	/** A skin from the front: head, body, arms and legs with their outer layer, `scale` times its pixels. */
	private void skinFront(net.minecraft.resources.Identifier tex, int w, int h, boolean slim, int sx, int sy, float scale) {
		int f = Math.max(1, w / 64);
		boolean modern = h >= w;
		int arm = slim ? 3 : 4;
		g.push();
		g.translate(sx, sy);
		g.scale(scale / f);
		int[][] parts = {
				{8, 8, 8, 8, 4, 0}, {20, 20, 8, 12, 4, 8}, {44, 20, arm, 12, 4 - arm, 8},
				{modern ? 36 : 44, modern ? 52 : 20, arm, 12, 12, 8}, {4, 20, 4, 12, 4, 20}, {modern ? 20 : 4, modern ? 52 : 20, 4, 12, 8, 20}};
		for (int[] p : parts) g.region(tex, p[4] * f, p[5] * f, p[2] * f, p[3] * f, p[0] * f, p[1] * f, w, h, 0xFFFFFFFF);
		// The outer layer: hat on every skin, the rest only on 64 x 64 ones.
		int[][] outer = modern ? new int[][] {
				{40, 8, 8, 8, 4, 0}, {20, 36, 8, 12, 4, 8}, {44, 36, arm, 12, 4 - arm, 8},
				{52, 52, arm, 12, 12, 8}, {4, 36, 4, 12, 4, 20}, {4, 52, 4, 12, 8, 20}} : new int[][] {{40, 8, 8, 8, 4, 0}};
		for (int[] p : outer) g.region(tex, p[4] * f, p[5] * f, p[2] * f, p[3] * f, p[0] * f, p[1] * f, w, h, 0xFFFFFFFF);
		g.pop();
	}

	/** A line of the bar under the list: its icon, colour and text. */
	private record Say(String icon, int color, String text) {}

	private List<Say> addSays() {
		List<Say> out = new ArrayList<>();
		if (GameMods.error != null) out.add(new Say("armorWarn", WARN, Lang.tr(GameMods.error)));
		if (GameMods.message != null) out.add(new Say("check", accent, GameMods.message));
		if (GameMods.changed) {
			for (GameMods.Problem p : GameMods.problems) {
				// The bar must leave room for the list; the rest shows as these get solved.
				if (out.size() >= 3) break;
				out.add(new Say("armorWarn", WARN, Lang.tr("aerion.add.problem." + p.kind()).replace("{}", p.name()).replace("{other}", p.other())));
			}
		}
		return out;
	}

	private int addBarHeight(List<Say> says) {
		int h = 0;
		for (Say s : says) h += wrap(s.text, colW - 28).size() * 10 + 3;
		if (GameMods.changed || GameMods.error != null) h += 20;
		return h == 0 ? 0 : h + 9;
	}

	/**
	 * What went wrong or was done, and the restart that puts mod changes to work: a bar that stays
	 * under the list, so the list never moves under the pointer.
	 */
	private void addBar(List<Say> says, int top, int h) {
		Draw.rounded(g, x, top, colW, h, 5, Colors.mix(surface, control, 0.6f) | 0xFF000000);
		int by = top + 5;
		for (Say s : says) {
			Icons.draw(g, s.icon, x + 7, by + 0.5f, 9, s.color);
			for (String row : wrap(s.text, colW - 28)) {
				Txt.draw(g, row, x + 20, by + 5, SMALL, text);
				by += 10;
			}
			by += 3;
		}
		if (GameMods.error != null) {
			String again = Lang.tr("aerion.add.retry");
			int w = Math.round(Txt.width(again, SMALL)) + 16;
			smallButton(x + colW - w - 6, by, w, 15, again, false, GameMods::retry);
		} else if (GameMods.changed) {
			String label = Lang.tr("aerion.hint.restartNow");
			int w = AerionClient.canRelaunch() ? Math.round(Txt.width(label, TEXT)) + 20 : 0;
			Txt.draw(g, ellipsize(Lang.tr("aerion.add.restart"), colW - w - 20, SMALL), x + 8, by + 7, SMALL, muted);
			if (w > 0) button(x + colW - w - 6, by - 1, w, 16, label, true, () -> {
				close();
				AerionClient.restartAndReturn();
			});
		}
	}

	private static final int WARN = 0xFFF2A33A;

	private void addFind() {
		// Typing goes straight into the search, as on the sounds page.
		Draw.control(g, x, y, colW, 16, 3, query.isEmpty() ? line : accent, tile);
		Icons.draw(g, "search", x + 5, y + 4, 8, muted);
		if (query.isEmpty()) Txt.draw(g, ellipsize(Lang.tr("aerion.add.search"), colW - 24, SMALL), x + 17, y + 8, SMALL, muted);
		else Txt.draw(g, tail(query + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), colW - 36, SMALL), x + 17, y + 8, SMALL, text);
		if (!query.isEmpty()) iconButton(x + colW - 14, y + 2, 12, "close", () -> query = "");
		hit(x, y, colW, 16, f -> finding = false, false);
		y += 21;
		GameMods.search(query);
		if (GameMods.hits.isEmpty()) {
			if (GameMods.error == null) note(Lang.tr(GameMods.searching ? "aerion.add.searching" : "aerion.add.nothing"));
			return;
		}
		int top = y;
		for (GameMods.Hit h : GameMods.hits) {
			if (y + ADD_ROW > viewTop && y < viewBottom) hitRow(h);
			y += ADD_ROW + 3;
		}
		if (GameMods.hits.size() < GameMods.total && y > top) {
			String more = Lang.tr(GameMods.searching ? "aerion.add.searching" : "aerion.add.more");
			smallButton(x, y, colW, 15, more, false, GameMods::more);
			y += 20;
		}
	}

	private void addRowFrame(String key, String icon, String title) {
		boolean over = inside(x, y, colW, ADD_ROW);
		Draw.rounded(g, x, y, colW, ADD_ROW, 4, Colors.mix(tile, control, ease("add" + key, over ? 1 : 0)));
		var picture = GameMods.icon(icon);
		if (picture != null) {
			g.texture(picture, x + 5, y + 5, 20, 20, 20, 20, 0xFFFFFFFF);
		} else {
			// Its first letter until the picture comes (or when it has none).
			Draw.rounded(g, x + 5, y + 5, 20, 20, 3, track);
			Txt.Display.center(g, title.isEmpty() ? "?" : title.substring(0, title.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT), x + 15, y + 15, HEADING, muted);
		}
	}

	private void hitRow(GameMods.Hit h) {
		addRowFrame(h.project, h.icon, h.title);
		boolean busy = GameMods.busy(h.project);
		String label = Lang.tr(busy ? "aerion.add.adding" : "aerion.add.add");
		int w = Math.round(Txt.width(label, SMALL)) + 16, bx = x + colW - w - 6;
		if (h.installed && !busy) {
			bx = x + colW - 20;
			Icons.draw(g, "check", bx + 2, y + 10, 10, accent);
		} else if (busy) {
			Txt.draw(g, label, bx + 8, y + ADD_ROW / 2f, SMALL, muted);
		} else {
			smallButton(bx, y + 8, w, 14, label, false, () -> {
				removing = null;
				GameMods.install(h);
			});
		}
		int room = bx - x - 36;
		String count = downloads(h.downloads);
		float cw = Txt.width(count, SMALL);
		String title = ellipsize(h.title, Math.round(room - cw - 14), TEXT);
		Txt.draw(g, title, x + 31, y + 9, TEXT, text);
		float tw = Txt.width(title, TEXT);
		Icons.draw(g, "addMods", x + 31 + tw + 5, y + 5.5f, 6, muted);
		Txt.draw(g, count, x + 31 + tw + 12, y + 9.5f, SMALL, muted);
		Txt.draw(g, ellipsize(h.description, room, SMALL), x + 31, y + 20, SMALL, muted);
		// The rest of the row opens its page (the buttons above come first).
		hit(x, y, colW, ADD_ROW, f -> openInfo(h, null), false);
	}

	/** 1234567 as "1.2M", 45300 as "45k". */
	private static String downloads(long n) {
		if (n >= 10_000_000) return n / 1_000_000 + "M";
		if (n >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", Math.floor(n / 100_000d) / 10);
		return n >= 1000 ? n / 1000 + "k" : String.valueOf(n);
	}

	private void addHave() {
		boolean mods = GameMods.kind.equals(GameMods.MOD);
		if (mods) {
			int n = GameMods.updates(), bx = x;
			if (n > 0) {
				String all = Lang.tr("aerion.add.updateAll").replace("{}", String.valueOf(n));
				int w = Math.round(Txt.width(all, TEXT)) + 20;
				button(bx, y, w, 16, all, false, () -> GameMods.update(null));
				bx += w + 4;
			}
			if (GameMods.modMenu()) {
				String open = Lang.tr("aerion.add.modMenu");
				smallButton(bx, y, Math.round(Txt.width(open, SMALL)) + 16, 15, open, false, () -> {
					close();
					GameMods.openModMenu();
				});
				bx += 1;
			}
			if (bx > x) y += 21;
			if (GameMods.checking()) note(Lang.tr("aerion.add.checking"));
		}
		List<GameMods.Item> list = GameMods.of(GameMods.kind);
		if (!query.isBlank()) {
			String q = plain(query.trim());
			list.removeIf(i -> !plain(i.title).contains(q));
			Txt.draw(g, query + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), x + 13, y + 6, SMALL, text);
			Icons.draw(g, "search", x, y + 2, 8, muted);
			y += 15;
		}
		if (list.isEmpty()) {
			if (GameMods.error == null) note(Lang.tr(GameMods.listed ? "aerion.add.none" : "aerion.add.searching"));
			return;
		}
		// Always by name: a row must not jump away from the pointer when it is switched.
		for (GameMods.Item i : list) {
			GameMods.Confirm c = GameMods.confirm;
			boolean ask = c != null && c.item().file.equals(i.file);
			if (ask || (y + ADD_ROW > viewTop && y < viewBottom)) haveRow(i, mods);
			y += ADD_ROW + 3;
			if (ask) confirmRow(c);
		}
	}

	private void haveRow(GameMods.Item i, boolean mod) {
		String key = i.kind + i.file;
		addRowFrame(key, i.icon, i.title);
		boolean busy = GameMods.busy(i.file), pack = i.kind.equals(GameMods.PACK);
		int bx = x + colW - 20;
		if (key.equals(removing)) {
			String sure = Lang.tr("aerion.add.sure");
			int w = Math.round(Txt.width(sure, SMALL)) + 14;
			bx = x + colW - w - 6;
			boolean over = inside(bx, y + 8, w, 14);
			Draw.rounded(g, bx, y + 8, w, 14, 3, over ? 0xFFE5484D : Colors.mix(control, 0xFFE5484D, 0.6f));
			Txt.center(g, sure, bx + w / 2f, y + 15, SMALL, 0xFFFFFFFF);
			hit(bx, y + 8, w, 14, f -> {
				removing = null;
				GameMods.remove(i, false);
			}, false);
			// A click anywhere else on the row keeps it.
			hit(x, y, colW, ADD_ROW, f -> removing = null, false);
		} else if (busy) {
			Txt.draw(g, "…", bx + 4, y + ADD_ROW / 2f, TEXT, muted);
		} else if ("remove".equals(i.pending) || "update".equals(i.pending)) {
			iconButton(bx, y + 8, 14, "undo", () -> GameMods.undo(i));
		} else {
			iconButton(bx, y + 8, 14, "trash", () -> removing = key);
			if (mod || pack) {
				boolean on = mod ? i.on() : GameMods.packInUse(i.file);
				bx -= 25;
				switchAt("add" + key, bx, y + 10, on);
				hit(bx - 3, y + 4, 26, 22, f -> {
					removing = null;
					GameMods.message = null;
					if (mod) GameMods.switchMod(i, !on, false);
					else GameMods.usePack(i.file, !on);
				}, false);
			}
			if (i.update != null && i.pending == null) {
				String up = Lang.tr("aerion.add.update");
				int w = Math.round(Txt.width(up, SMALL)) + 12;
				bx -= w + 6;
				smallButton(bx, y + 8, w, 14, up, false, () -> GameMods.update(i));
			}
		}
		int room = bx - x - 36;
		Txt.draw(g, ellipsize(i.title, room), x + 31, y + 9, TEXT, i.on() ? text : muted);
		String state = null;
		if (i.waits()) {
			state = "update".equals(i.pending) && i.update != null ? Lang.tr("aerion.add.waits.update").replace("{}", i.update)
					: Lang.tr("aerion.add.waits." + ("remove".equals(i.pending) ? "remove" : i.on() ? "on" : "off"));
		}
		String under = state != null ? state : i.update != null ? (i.version == null ? "" : i.version + " ") + "→ " + i.update : i.version != null ? i.version : i.file;
		Txt.draw(g, ellipsize(under, room, SMALL), x + 31, y + 20, SMALL, state != null ? accent : muted);
		hit(x, y, colW, ADD_ROW, f -> openInfo(null, i), false);
	}

	/** The mod (or pack, or shader) whose page is open on the add page, from the search or the list. */
	private static GameMods.Hit infoHit;
	private static GameMods.Item infoItem;
	/** The page's tab: `about`, `gallery` or `versions`. */
	private static String infoTab = "about";
	private int infoBack;

	private void openInfo(GameMods.Hit h, GameMods.Item i) {
		removing = null;
		infoHit = h;
		infoItem = i;
		infoTab = "about";
		infoBack = scroll;
		scroll = 0;
	}

	private void closeInfo() {
		if (infoHit == null && infoItem == null) return;
		infoHit = null;
		infoItem = null;
		pageLines = null;
		GameMods.dropPictures();
		scroll = infoBack;
	}

	private static final int INFO_SIDE = 112, INFO_GAP = 12;

	/**
	 * A project's page, as the launcher shows it: the head (picture, name, author, downloads, what
	 * it is, the buttons), then Description with the details beside it, Gallery and Versions.
	 */
	private void infoPage() {
		GameMods.Hit h = infoHit;
		GameMods.Item it = infoItem;
		String project = h != null ? h.project : it.project;
		GameMods.Info in = GameMods.info(project, it);
		String title = !in.title.isEmpty() ? in.title : h != null ? h.title : it.title;
		int top = y;
		iconButton(x, y + 9, 14, "back", this::closeInfo);
		int px = x + 19, ps = 34;
		var picture = GameMods.icon(in.icon != null ? in.icon : h != null ? h.icon : it.icon);
		if (picture != null) g.texture(picture, px, y, ps, ps, ps, ps, 0xFFFFFFFF);
		else {
			Draw.rounded(g, px, y, ps, ps, 4, track);
			Txt.Display.center(g, title.isEmpty() ? "?" : title.substring(0, title.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT), px + ps / 2f, y + ps / 2f, HEADING, muted);
		}
		int tx = px + ps + 8, room = x + colW - tx;
		Txt.Display.draw(g, ellipsize(title, room), tx, y + 7, HEADING, text);
		List<String> about = new ArrayList<>();
		String author = !in.author.isEmpty() ? in.author : h != null && h.author != null ? h.author : "";
		if (!author.isEmpty()) about.add(Lang.tr("aerion.add.by").replace("{}", author));
		long dl = in.downloads >= 0 ? in.downloads : h != null ? h.downloads : -1;
		if (dl >= 0) about.add(Lang.tr("aerion.add.downloads").replace("{}", downloads(dl)));
		if (it != null && it.version != null) about.add(it.version);
		Txt.draw(g, ellipsize(String.join(" · ", about), room, SMALL), tx, y + 19, SMALL, muted);
		y += ps + 6;
		String summary = !in.description.isEmpty() ? in.description : h != null && h.description != null ? h.description : "";
		for (String row : wrap(summary, colW - 6, TEXT)) {
			Txt.draw(g, row, x, y + 5, TEXT, Colors.mix(muted, text, 0.6f));
			y += 11;
		}
		y += 5;
		infoButtons(in, h, it);
		y += 24;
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
			rowKey = "add:infoTab";
			segments(x, colW, tabs.toArray(String[]::new), names.toArray(String[]::new), infoTab, v -> {
				infoTab = v;
				scroll = Math.min(scroll, y - top);
			});
			y += ROW + 4;
		}
		switch (infoTab) {
			case "gallery" -> galleryTab(in);
			case "versions" -> versionsTab(in);
			default -> {
				boolean side = colW >= 330;
				int bodyW = side ? colW - INFO_SIDE - INFO_GAP : colW, start = y;
				if (side) {
					int keep = y;
					infoSide(in, x + bodyW + INFO_GAP, INFO_SIDE);
					int sideEnd = y;
					y = keep;
					pageBody(in, bodyW);
					y = Math.max(y, sideEnd);
				} else {
					pageBody(in, bodyW);
					y += 8;
					infoSide(in, x, colW);
				}
				if (y == start) note(Lang.tr(in.loading ? "aerion.add.loadingInfo" : "aerion.add.noInfo"));
			}
		}
	}

	/** Installed (or Add), Update, and the page on Modrinth. */
	private void infoButtons(GameMods.Info in, GameMods.Hit h, GameMods.Item it) {
		int bx = x;
		boolean installed = it != null || h != null && h.installed;
		String busyKey = h != null ? h.project : it.file;
		if (GameMods.busy(busyKey)) {
			Txt.draw(g, Lang.tr("aerion.add.adding"), bx, y + 8, SMALL, muted);
			bx += Math.round(Txt.width(Lang.tr("aerion.add.adding"), SMALL)) + 10;
		} else if (installed) {
			String label = Lang.tr("aerion.add.installed");
			int w = Math.round(Txt.width(label, SMALL)) + 20;
			Draw.rounded(g, bx, y + 1, w, 15, 3, Colors.alpha(accent, 0x30));
			Icons.draw(g, "check", bx + 4, y + 4.5f, 8, accent);
			Txt.draw(g, label, bx + 15, y + 8.5f, SMALL, accent);
			bx += w + 6;
		} else if (h != null) {
			String label = Lang.tr("aerion.add.add");
			int w = Math.round(Txt.width(label, TEXT)) + 22;
			button(bx, y, w, 17, label, true, () -> GameMods.install(h));
			bx += w + 6;
		}
		if (it != null && it.update != null && it.pending == null && !GameMods.busy(it.file)) {
			String label = Lang.tr("aerion.add.update");
			int w = Math.round(Txt.width(label, TEXT)) + 20;
			button(bx, y, w, 17, label, false, () -> GameMods.update(it));
			bx += w + 6;
		}
		String url = in.url;
		if (url != null && url.startsWith("https://modrinth.com/")) {
			String open = Lang.tr("aerion.add.page");
			int w = Math.round(Txt.width(open, TEXT)) + 20;
			button(bx, y, w, 17, open, false, () -> openLink(url));
		}
	}

	private static void openLink(String url) {
		if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) return;
		try {
			pl.aerion.mod.platform.Game.openUri(java.net.URI.create(url));
		} catch (Exception e) {
			// Not an address the system can open: nothing happens.
		}
	}

	/** Beside the description: licence, loaders, game versions, where it runs, links. */
	private void infoSide(GameMods.Info in, int sx, int sw) {
		int keepX = x;
		x = sx;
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
			Txt.draw(g, Lang.tr("aerion.add.side.links").toUpperCase(Locale.ROOT), x, y + 4, 6f, muted);
			y += 10;
			for (String[] l : in.links) {
				String key = "aerion.add.link." + l[0];
				String label = Lang.get(key) != null ? Lang.tr(key) : l[0];
				boolean over = inside(x, y, sw, 11);
				Txt.draw(g, ellipsize(label, sw, SMALL), x, y + 5, SMALL, over ? Colors.mix(accent, 0xFFFFFFFF, 0.3f) : accent);
				if (over) Draw.hline(g, x, y + 9, Math.round(Math.min(sw, Txt.width(label, SMALL))), accent);
				String url = l[1];
				hit(x, y, sw, 11, f -> openLink(url), false);
				y += 11;
			}
			y += 6;
		}
		x = keepX;
	}

	private void sideItem(String key, String value, int sw) {
		Txt.draw(g, Lang.tr("aerion.add.side." + key).toUpperCase(Locale.ROOT), x, y + 4, 6f, muted);
		y += 10;
		for (String row : wrap(value, sw, SMALL)) {
			Txt.draw(g, row, x, y + 5, SMALL, text);
			y += 10;
		}
		y += 6;
	}

	private void galleryTab(GameMods.Info in) {
		for (GameMods.Picture p : in.gallery) {
			int w = colW, h = p.w() > 0 ? Math.round((float) p.h() * w / p.w()) : w / 2;
			drawPicture(p.file(), x, y, w, h, null);
			y += h + 4;
			if (!p.title().isEmpty()) {
				Txt.draw(g, ellipsize(p.title(), colW, SMALL), x, y + 5, SMALL, muted);
				y += 12;
			}
			y += 8;
		}
	}

	private void versionsTab(GameMods.Info in) {
		GameMods.versions(in);
		if (in.versions == null) {
			note(Lang.tr("aerion.add.searching"));
			return;
		}
		if (!in.versionsFor.isEmpty()) note(Lang.tr("aerion.add.versionsFor").replace("{}", in.versionsFor));
		if (in.versions.isEmpty()) {
			note(Lang.tr("aerion.add.noVersions"));
			return;
		}
		String have = infoItem != null ? infoItem.version : null;
		for (GameMods.Version v : in.versions) {
			if (y + 24 > viewTop && y < viewBottom) {
				boolean mine = have != null && have.equals(v.number());
				Draw.rounded(g, x, y, colW, 24, 4, mine ? Colors.mix(tile, accent, 0.18f) : tile);
				Txt.draw(g, ellipsize(v.name() != null && !v.name().isEmpty() ? v.name() : v.number(), colW / 2), x + 7, y + 8, TEXT, text);
				String date = v.published() != null && v.published().length() >= 10 ? v.published().substring(0, 10) : "";
				Txt.draw(g, ellipsize(v.number() + (date.isEmpty() ? "" : " · " + date), colW / 2, SMALL), x + 7, y + 18, SMALL, muted);
				String kind = v.kind() == null ? "release" : v.kind();
				String label = Lang.tr("aerion.add.kind." + kind);
				int kw = Math.round(Txt.width(label, SMALL)) + 10, kx = x + colW - kw - 6;
				int kc = kind.equals("release") ? accent : kind.equals("beta") ? WARN : 0xFFE5484D;
				Draw.rounded(g, kx, y + 5, kw, 14, 3, Colors.alpha(kc, 0x30));
				Txt.center(g, label, kx + kw / 2f, y + 12, SMALL, kc);
				String count = downloads(v.downloads());
				Txt.draw(g, count, kx - 8 - Txt.width(count, SMALL), y + 12, SMALL, muted);
				if (mine) Icons.draw(g, "check", kx - 22 - Txt.width(count, SMALL), y + 8, 8, accent);
			}
			y += 27;
		}
	}

	/** A picture of the page, or a tile while it loads; a click follows its link. */
	private void drawPicture(String file, int px, int py, int w, int h, String link) {
		if (py + h <= viewTop || py >= viewBottom) return;
		var tex = GameMods.picture(file);
		if (tex != null) g.texture(tex, px, py, w, h, w, h, 0xFFFFFFFF);
		else Draw.rounded(g, px, py, w, h, 3, track);
		if (link != null) {
			if (inside(px, py, w, h)) Draw.outline(g, px, py, w, h, Colors.alpha(accent, 0xA0));
			hit(px, py, w, h, f -> openLink(link), false);
		}
	}

	// --- the description: laid out once per page and width ---------------------------------------
	/** One thing on a line: a word (with what it looks like) or a picture. */
	private record Piece(int x, int w, String text, float size, int style, String link, String picture, int h) {}

	private record PageLine(int y, int h, List<Piece> pieces, boolean rule, int quote) {}

	private List<PageLine> pageLines;
	private GameMods.Info pageOf;
	private int pageW, pageBlocks, pageHeight;

	private static final int BODY = 0, BOLD = 1, LINK = 2, HEAD = 3, CODE = 4;

	private void pageBody(GameMods.Info in, int w) {
		if (pageLines == null || pageOf != in || pageW != w || pageBlocks != in.blocks.size()) {
			pageOf = in;
			pageW = w;
			pageBlocks = in.blocks.size();
			pageLines = layoutPage(in.blocks, w);
		}
		int top = y, body = Colors.mix(muted, text, 0.55f);
		for (PageLine l : pageLines) {
			int ly = top + l.y();
			if (ly + l.h() <= viewTop || ly >= viewBottom) continue;
			if (l.rule()) {
				Draw.hline(g, x, ly + l.h() / 2, w, line);
				continue;
			}
			if (l.quote() > 0) g.fill(x, ly, x + 2, ly + l.h(), Colors.alpha(accent, 0x90));
			for (Piece p : l.pieces()) {
				int px = x + p.x();
				if (p.picture() != null) {
					drawPicture(p.picture(), px, ly + (l.h() - p.h()) / 2, p.w(), p.h(), p.link());
					continue;
				}
				int color = switch (p.style()) {
					case BOLD, HEAD -> text;
					case LINK -> accent;
					case CODE -> Colors.mix(muted, text, 0.8f);
					default -> body;
				};
				float cy = ly + l.h() / 2f;
				if (p.style() == HEAD && p.size() > TEXT) Txt.Display.draw(g, p.text(), px, cy, p.size(), color);
				else Txt.draw(g, p.text(), px, cy, p.size(), color);
				if (p.link() != null) {
					boolean over = inside(px, ly, p.w(), l.h());
					if (over) Draw.hline(g, px, Math.round(cy + p.size() / 2f + 1), p.w(), accent);
					String link = p.link();
					hit(px, ly, p.w(), l.h(), f -> openLink(link), false);
				}
			}
		}
		y = top + pageHeight;
	}

	/**
	 * Lines of words and pictures for a column `w` wide. A picture's pixels count as half a menu
	 * unit (as the launcher shows them), never wider than the column.
	 */
	private List<PageLine> layoutPage(List<GameMods.Block> blocks, int w) {
		List<PageLine> out = new ArrayList<>();
		int[] at = {0};
		for (GameMods.Block b : blocks) {
			switch (b.kind()) {
				case "hr" -> {
					out.add(new PageLine(at[0], 10, List.of(), true, 0));
					at[0] += 10;
					continue;
				}
				case "h" -> at[0] += out.isEmpty() ? 0 : 6;
				default -> {}
			}
			boolean head = b.kind().equals("h");
			float size = head ? (b.n() <= 1 ? 11f : b.n() == 2 ? 10f : TEXT) : b.kind().equals("code") ? SMALL : TEXT;
			int lineH = head ? Math.round(size) + 6 : 11;
			int indent = b.kind().equals("li") ? 10 * Math.max(1, b.n()) : b.kind().equals("q") ? 8 : 0;
			int quote = b.kind().equals("q") ? 1 : 0;
			List<Piece> row = new ArrayList<>();
			int[] cx = {indent};
			int[] rowH = {lineH};
			Runnable flush = () -> {
				if (row.isEmpty()) return;
				int used = row.get(row.size() - 1).x() + row.get(row.size() - 1).w();
				List<Piece> placed = new ArrayList<>(row);
				if (b.center()) {
					int shift = Math.max(0, (w - used) / 2);
					placed.replaceAll(p -> new Piece(p.x() + shift, p.w(), p.text(), p.size(), p.style(), p.link(), p.picture(), p.h()));
				}
				out.add(new PageLine(at[0], rowH[0], placed, false, quote));
				at[0] += rowH[0] + (rowH[0] > lineH ? 3 : 0);
				row.clear();
				cx[0] = indent;
				rowH[0] = lineH;
			};
			if (b.kind().equals("li")) {
				String mark = b.mark().isEmpty() ? "•" : b.mark();
				float mw = Txt.width(mark, size);
				row.add(new Piece(indent - 3 - Math.round(mw), Math.round(mw), mark, size, BODY, null, null, 0));
			}
			for (GameMods.Run r : b.runs()) {
				if (r.picture() != null) {
					int pw = Math.max(1, r.w() / 2), ph = Math.max(1, r.h() / 2);
					if (pw > w - indent) {
						ph = Math.max(1, ph * (w - indent) / pw);
						pw = w - indent;
					}
					if (cx[0] > indent && cx[0] + pw > w) flush.run();
					row.add(new Piece(cx[0], pw, null, size, BODY, r.link(), r.picture(), ph));
					cx[0] += pw + 3;
					rowH[0] = Math.max(rowH[0], ph);
					continue;
				}
				int style = head ? HEAD : b.kind().equals("code") ? CODE : r.link() != null ? LINK : r.bold() ? BOLD : BODY;
				String[] parts = r.text().split("\n", -1);
				for (int k = 0; k < parts.length; k++) {
					if (k > 0) flush.run();
					String part = parts[k];
					int from = 0;
					// Words with the space after them, so a run may end in the middle of one.
					while (from < part.length()) {
						int sp = part.indexOf(' ', from);
						int to = sp < 0 ? part.length() : sp + 1;
						String word = part.substring(from, to);
						from = to;
						float ww = head && size > TEXT ? Txt.Display.width(word, size) : Txt.width(word, size);
						String bare = word.stripTrailing();
						float bw = head && size > TEXT ? Txt.Display.width(bare, size) : Txt.width(bare, size);
						if (bare.isEmpty()) {
							if (cx[0] > indent) cx[0] += Math.round(ww);
							continue;
						}
						if (cx[0] > indent && cx[0] + bw > w) flush.run();
						// A word wider than the column is cut where it fits.
						while (bw > w - indent && bare.length() > 1) {
							int cut = bare.length() - 1;
							while (cut > 1 && Txt.width(bare.substring(0, cut), size) > w - indent) cut--;
							row.add(new Piece(cx[0], Math.round(Txt.width(bare.substring(0, cut), size)), bare.substring(0, cut), size, style, r.link(), null, 0));
							flush.run();
							bare = bare.substring(cut);
							bw = Txt.width(bare, size);
						}
						row.add(new Piece(cx[0], Math.round(bw), bare, size, style, r.link(), null, 0));
						cx[0] += Math.round(ww);
					}
				}
			}
			flush.run();
			at[0] += head ? 2 : 5;
		}
		pageHeight = at[0];
		return out;
	}

	/** Other mods need the one being switched off: they go off with it, or nothing happens. */
	private void confirmRow(GameMods.Confirm c) {
		beginCard(null);
		note(Lang.tr("aerion.add.needed").replace("{}", String.join(", ", c.names())));
		String yes = Lang.tr("aerion.add.offTogether"), no = Lang.tr("aerion.add.cancel");
		int w = Math.round(Txt.width(yes, SMALL)) + 16;
		smallButton(x, y, w, 14, yes, true, () -> {
			if (c.remove()) GameMods.remove(c.item(), true);
			else GameMods.switchMod(c.item(), false, true);
		});
		smallButton(x + w + 4, y, Math.round(Txt.width(no, SMALL)) + 16, 14, no, false, () -> GameMods.confirm = null);
		y += 18;
		endCard();
	}

	private void tiles(int left, int w, List<String> all) {
		filters(left);
		HudConfig cfg = AerionClient.hud();
		List<String> items = new ArrayList<>();
		for (String id : all) {
			boolean on = enabled(cfg, id);
			if (listFilter.equals("all") || listFilter.equals("on") == on) items.add(id);
		}
		if (items.isEmpty()) {
			note(Lang.tr("aerion.sound.empty"));
			return;
		}
		// As many columns as fit tiles of at least 76 units (2 to 4); live previews need some height.
		int cols = Math.max(2, Math.min(4, (w + GAP) / (76 + GAP)));
		int cw = (w - (cols - 1) * GAP) / cols, ch = newLayout() ? 54 : 50;
		for (int i = 0; i < items.size(); i++) {
			int ty = y + (i / cols) * (ch + GAP);
			// Out of view: not drawn at all (each tile draws its module live).
			if (clipping && (ty + ch < viewTop || ty > viewBottom)) continue;
			tileAt(cfg, items.get(i), left + (i % cols) * (cw + GAP), ty, cw, ch);
		}
		y += ((items.size() + cols - 1) / cols) * (ch + GAP);
	}

	/**
	 * A big icon over a band with the name. A tile that is on shows it with its switch and an icon in
	 * the accent; the band stays quiet, so a page of switched-on tiles isn't a wall of colour.
	 */
	private void tileAt(HudConfig cfg, String id, int cx, int cy, int w, int h) {
		boolean on = enabled(cfg, id), over = inside(cx, cy, w, h);
		float lift = ease("tile" + id, over ? 1 : 0);
		if (animationsOn()) cy -= Math.round(lift * 2f);
		// A long name takes two lines in a taller band instead of being cut off.
		// New layout: the switch sits in the band beside the name, so it never covers the preview.
		boolean fresh = newLayout();
		String[] lines = twoLines(name(id), fresh ? w - 34 : w - 8, SMALL);
		int band = lines.length == 1 ? 15 : 23;
		Draw.rounded(g, cx, cy, w, h, 4, Colors.mix(tile, control, lift));
		int bandColor = Colors.mix(control, track, lift);
		Draw.rounded(g, cx, cy + h - band, w, band, 4, bandColor);
		g.fill(cx, cy + h - band, cx + w, cy + h - band + 4, bandColor);
		// An icon, in the accent when on (the owner preferred icons to live previews, 2026-12-07).
		int icon = fresh ? 18 : 16;
		Icons.draw(g, id, cx + (w - icon) / 2f, cy + (h - band - icon) / 2f, icon, on ? accent : muted);
		if (id.equals(detail)) Draw.control(g, cx, cy, w, h, 4, accent, 0);
		int nameColor = on || over ? text : muted;
		float mid = cy + h - band / 2f;
		if (fresh) {
			for (int i = 0; i < lines.length; i++) Txt.draw(g, lines[i], cx + 6, mid + (lines.length == 1 ? 0 : i == 0 ? -4 : 4), SMALL, nameColor);
		} else if (lines.length == 1) {
			Txt.center(g, lines[0], cx + w / 2f, mid, SMALL, nameColor);
		} else {
			Txt.center(g, lines[0], cx + w / 2f, mid - 4, SMALL, nameColor);
			Txt.center(g, lines[1], cx + w / 2f, mid + 4, SMALL, nameColor);
		}
		int sx = cx + w - 24, sy = fresh ? Math.round(mid - 4.5f) : cy + 5;
		switchAt("tile" + id, sx, sy, on);
		hit(sx - 3, fresh ? cy + h - band : cy, 27, fresh ? band : 16, f -> {
			setEnabled(cfg, id, !on);
			touch();
		}, false);
		hit(cx, cy, w, h, f -> {
			// Beside the list, the open one closes again; another one takes its place.
			boolean again = id.equals(detail) && splitX >= 0;
			detail = again ? null : id;
			sub = Sub.GENERAL;
			scroll = 0;
		}, false);
	}

	/** One line when it fits, else split at the space that balances two lines; the second is cut if still too long. */
	private static String[] twoLines(String s, int width, float size) {
		if (Txt.width(s, size) <= width) return new String[] {s};
		int best = -1;
		float bestWidth = Float.MAX_VALUE;
		for (int i = s.indexOf(' '); i > 0; i = s.indexOf(' ', i + 1)) {
			float wider = Math.max(Txt.width(s.substring(0, i), size), Txt.width(s.substring(i + 1), size));
			if (wider < bestWidth) {
				bestWidth = wider;
				best = i;
			}
		}
		if (best < 0) return new String[] {ellipsize(s, width, size)};
		return new String[] {ellipsize(s.substring(0, best), width, size), ellipsize(s.substring(best + 1), width, size)};
	}

	private static String ellipsize(String s, int width) {
		return ellipsize(s, width, TEXT);
	}

	/** The end of a text that fits the width, "…" in front when cut. */
	private static String tail(String s, int width, float size) {
		if (Txt.width(s, size) <= width) return s;
		int from = 0;
		while (from < s.length() - 1 && Txt.width("…" + s.substring(from), size) > width) from++;
		return "…" + s.substring(from);
	}

	/** Cut texts by text, width and size: measuring letter by letter every frame adds up. */
	private static final Map<String, String> CUT = new HashMap<>();

	private static String ellipsize(String s, int width, float size) {
		if (Txt.width(s, size) <= width) return s;
		String key = s + '\u0000' + width + '\u0000' + size;
		String cut = CUT.get(key);
		if (cut != null) return cut;
		String t = s;
		while (t.length() > 1 && Txt.width(t + "…", size) > width) t = t.substring(0, t.length() - 1);
		if (CUT.size() > 4000) CUT.clear();
		CUT.put(key, t + "…");
		return t + "…";
	}

	// --- settings of one tile ----------------------------------------------------------------
	private void detailBody() {
		HudConfig cfg = AerionClient.hud();
		// What the module or feature does, before its settings.
		String about = sub == Sub.GENERAL ? Lang.get("aerion.desc." + detail) : null;
		if (about != null) description(about);
		if (sub == Sub.GENERAL && isFeature(detail) && enabled(cfg, detail) && MixinGate.skipped().contains(detail)) restartHint(false);
		if (sub == Sub.KEY) {
			keyTab();
		} else if (isFeature(detail)) {
			featureGeneral(cfg);
		} else if (sub == Sub.LOOK) {
			moduleLook(cfg, cfg.module(detail));
		} else {
			moduleGeneral(cfg.module(detail));
		}
	}

	private void moduleGeneral(JsonObject m) {
		moduleOptions(m);
		moduleBehavior(m);
		modulePlace(m);
	}

	private static boolean gameElement(String id) {
		return List.of("bossbar", "scoreboard", "chatbox", "title", "actionbar").contains(id);
	}

	/** The module's own options (none for some). */
	private void moduleOptions(JsonObject m) {
		List<Option> options = OPTIONS.getOrDefault(detail, List.of());
		if (!options.isEmpty() || detail.equals("text")) {
			beginCard(Lang.tr("aerion.sec.options"));
			for (Option o : options) {
				// The countdown's time and bell only when it counts down.
				if (detail.equals("stopwatch") && !o.key.equals("mode") && !"down".equals(HudConfig.opt(m, "mode", "up"))) continue;
				option(m, o);
			}
			if (detail.equals("totemWarn")) {
				// Empty: the default text (shown greyed in the field).
				textRow("totemWarn.text", Lang.tr("aerion.opt.totemWarn.text"), HudConfig.opt(m, "text", ""), "! " + Lang.tr("aerion.hud.noTotem"), v -> setOption(m, "text", v.trim()));
				note(Lang.tr("aerion.hint.totemText"));
			}
			if (detail.equals("text")) {
				textRow("text.text", Lang.tr("aerion.opt.text.text"), HudConfig.opt(m, "text", Hud.DEFAULT_TEXT), Hud.DEFAULT_TEXT, v -> setOption(m, "text", v));
				note(Lang.tr("aerion.hint.text") + " " + Hud.PLACEHOLDERS);
			}
			if (List.of("bossbar", "scoreboard", "chatbox", "title", "actionbar").contains(detail)) note(Lang.tr("aerion.hint.element"));
			endCard();
		}
	}


	/** Shown only in some situations, and how it comes and goes. */
	private void moduleBehavior(JsonObject m) {
		if (!gameElement(detail)) {
			beginCard(Lang.tr("aerion.sec.behavior"));
			String[] ids = Situations.IDS.toArray(new String[0]);
			// Several situations each: shown in any of them (or all at once), hidden in any.
			situations(Lang.tr("aerion.opt.showWhen"), "always", ids, HudConfig.opt(m, "showWhen", "always"), v -> setOption(m, "showWhen", v));
			if (Situations.picked(HudConfig.opt(m, "showWhen", "always")).size() > 1) {
				toggle(Lang.tr("aerion.opt.showAll"), "1".equals(HudConfig.opt(m, "showAll", "0")), v -> setOption(m, "showAll", v ? "1" : "0"));
			}
			situations(Lang.tr("aerion.opt.hideWhen"), "never", ids, HudConfig.opt(m, "hideWhen", "never"), v -> setOption(m, "hideWhen", v));
			slider(Lang.tr("aerion.opt.showFor"), HudConfig.num(optionsOf(m), "showFor", 0), 0, 0, 60, 1, " s", v -> setOption(m, "showFor", String.valueOf(v)));
			slider(Lang.tr("aerion.opt.delay"), HudConfig.num(optionsOf(m), "delay", 0), 0, 0, 10, 1, " s", v -> setOption(m, "delay", String.valueOf(v)));
			slider(Lang.tr("aerion.opt.linger"), HudConfig.num(optionsOf(m), "linger", 0), 0, 0, 30, 1, " s", v -> setOption(m, "linger", String.valueOf(v)));
			toggle(Lang.tr("aerion.opt.animate"), "1".equals(HudConfig.opt(m, "animate", "1")), v -> setOption(m, "animate", v ? "1" : "0"));
			slider(Lang.tr("aerion.opt.fade"), HudConfig.num(optionsOf(m), "fade", 170), 170, 50, 1500, 50, " ms", v -> setOption(m, "fade", String.valueOf(v)));
			// Only modules coloured green/yellow/red can turn worse.
			if (List.of("fps", "ping", "memory", "light", "armorWarn").contains(detail)) toggle(Lang.tr("aerion.opt.pulse"), "1".equals(HudConfig.opt(m, "pulse", "1")), v -> setOption(m, "pulse", v ? "1" : "0"));
			note(Lang.tr("aerion.hint.behavior"));
			endCard();
		}
	}

	/**
	 * What the module costs while playing: its time per frame over the last second, green when
	 * light, yellow from 0.1 ms, red from 0.5 ms.
	 */
	private void costRow(String id) {
		beginRow("cost:" + id);
		Txt.draw(g, Lang.tr("aerion.place.cost"), x, y + ROW / 2f, TEXT, text);
		double ms = pl.aerion.mod.Cost.lastMs(id);
		String value = ms <= 0 ? Lang.tr("aerion.place.costIdle") : Lang.tr("aerion.place.costValue").replace("{ms}", String.format(java.util.Locale.ROOT, ms < 0.01 ? "%.3f" : "%.2f", ms));
		int color = ms <= 0 ? muted : ms < 0.1 ? 0xFF55DD77 : ms < 0.5 ? 0xFFFFE25A : 0xFFFF5555;
		Txt.draw(g, ellipsize(value, x + colW - controlX(), SMALL), controlX(), y + ROW / 2f, SMALL, color);
		y += ROW;
		endRow();
	}

	/** Size and where it sits on the screen. */
	private void modulePlace(JsonObject m) {
		beginCard(Lang.tr("aerion.sec.place"));
		slider(Lang.tr("aerion.panel.scale"), HudConfig.num(m, "scale", 100), defaultOf(m, "scale", 100), 25, 400, 5, "%", v -> m.addProperty("scale", v));
		toggle(Lang.tr("aerion.opt.lock"), "1".equals(HudConfig.opt(m, "lock", "0")), v -> setOption(m, "lock", v ? "1" : "0"));
		if (!gameElement(detail)) costRow(detail);
		if (!gameElement(detail)) {
			attachRow(m);
			if (Hud.leader(AerionClient.hud(), detail) != null) {
				// In a column the place comes from the module above; corner, anchor and x/y don't apply.
				slider(Lang.tr("aerion.place.gap"), HudConfig.num(optionsOf(m), "gap", 2), 2, 0, 20, 1, "", v -> setOption(m, "gap", String.valueOf(v)));
				note(Lang.tr("aerion.hint.attached"));
				endCard();
				return;
			}
		}
		grid(m);
		String[] anchors = {"free", "tl", "t", "tr", "l", "c", "r", "bl", "b", "br"};
		cycle(Lang.tr("aerion.place.anchor"), anchors, choiceLabels(anchors), HudConfig.opt(m, "anchor", "free"), v -> setOption(m, "anchor", v));
		if (!"free".equals(HudConfig.opt(m, "anchor", "free"))) {
			slider(Lang.tr("aerion.place.margin"), HudConfig.num(optionsOf(m), "margin", 4), 4, 0, 40, 1, "", v -> setOption(m, "margin", String.valueOf(v)));
		} else {
			slider(Lang.tr("aerion.place.x"), HudConfig.num(m, "x", 0) / 10, defaultOf(m, "x", 0) / 10, 0, 100, 1, "%", v -> m.addProperty("x", v * 10));
			slider(Lang.tr("aerion.place.y"), HudConfig.num(m, "y", 0) / 10, defaultOf(m, "y", 0) / 10, 0, 100, 1, "%", v -> m.addProperty("y", v * 10));
		}
		endCard();
	}

	/** "Attach to": the switched-on modules this one can sit under (none that are below it already). */
	private void attachRow(JsonObject m) {
		HudConfig cfg = AerionClient.hud();
		List<String> values = new ArrayList<>(List.of("none"));
		List<String> labels = new ArrayList<>(List.of(Lang.tr("aerion.choice.none")));
		for (String id : Hud.MODULES.keySet()) {
			if (id.equals(detail) || gameElement(id) || !HudConfig.bool(cfg.module(id), "enabled", false) || Hud.inColumnOf(cfg, id, detail)) continue;
			values.add(id);
			labels.add(Lang.tr("aerion.module." + id));
		}
		String current = Hud.leader(cfg, detail);
		if (current != null && !values.contains(current)) {
			values.add(current);
			labels.add(Lang.tr("aerion.module." + current));
		}
		cycle(Lang.tr("aerion.place.attach"), values.toArray(String[]::new), labels.toArray(String[]::new), current == null ? "none" : current, v -> {
			if (!(m.get("options") instanceof JsonObject)) m.add("options", new JsonObject());
			if ("none".equals(v)) m.getAsJsonObject("options").remove("attach");
			else m.getAsJsonObject("options").addProperty("attach", v);
		});
	}

	private static final HudConfig SHIPPED = HudConfig.defaults();

	/** A module's value as Aerion ships it (its place and size), found by which module {@code m} is. */
	private static int defaultOf(JsonObject m, String key, int fallback) {
		for (var e : AerionClient.hud().modules().entrySet()) {
			if (e.getValue() == m) return HudConfig.num(SHIPPED.module(e.getKey()), key, fallback);
		}
		return fallback;
	}

	private static int defaultNumber(Option o) {
		try {
			return Integer.parseInt(o.def);
		} catch (NumberFormatException e) {
			return o.min;
		}
	}

	private static JsonObject optionsOf(JsonObject m) {
		return m.get("options") instanceof JsonObject o ? o : new JsonObject();
	}

	private static String[] choiceLabels(String[] ids) {
		String[] out = new String[ids.length];
		for (int i = 0; i < ids.length; i++) out[i] = Lang.tr("aerion.choice." + ids[i]);
		return out;
	}

	/** One button that steps through the values (for lists too long to show side by side). */
	/** One of many (situations, anchor, badge): a drop-down list. */
	private void cycle(String label, String[] values, String[] labels, String current, Consumer<String> set) {
		dropdown(label, values, labels, current, set);
	}

	/** Nine spots for the corners, edges and centre, drawn on a little screen. */
	private void grid(JsonObject m) {
		beginRow("grid");
		int cw = 11, ch = 6, gap = 2, pad = 3;
		int frameW = 3 * cw + 2 * gap + 2 * pad, frameH = 3 * ch + 2 * gap + 2 * pad;
		Txt.draw(g, Lang.tr("aerion.place.corner"), x, y + 2 + frameH / 2f, TEXT, text);
		int cx = controlX(), top = y + 2;
		Draw.control(g, cx, top, frameW, frameH, 2, line, Colors.mix(tile, 0xFF000000, 0.25f));
		int[] xs = {8, 500, 992}, ys = {10, 500, 990};
		int mx = HudConfig.num(m, "x", 0), my = HudConfig.num(m, "y", 0);
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				int tx = cx + pad + col * (cw + gap), ty = top + pad + row * (ch + gap);
				int vx = xs[col], vy = ys[row];
				String here = HudConfig.opt(m, "anchor", "free");
				boolean on = here.equals("free") ? Math.abs(mx - vx) < 15 && Math.abs(my - vy) < 15 : here.equals(new String[][] {{"tl", "t", "tr"}, {"l", "c", "r"}, {"bl", "b", "br"}}[row][col]);
				boolean over = inside(tx, ty, cw, ch);
				Draw.rounded(g, tx, ty, cw, ch, 1, on ? accent : over ? Colors.mix(surface, text, 0.35f) : Colors.mix(surface, text, 0.16f));
				String code = new String[][] {{"tl", "t", "tr"}, {"l", "c", "r"}, {"bl", "b", "br"}}[row][col];
				hit(tx, ty, cw, ch, f -> {
					m.addProperty("x", vx);
					m.addProperty("y", vy);
					setOption(m, "anchor", code);
					touch();
				}, false);
			}
		}
		y += frameH + 4;
		endRow();
	}

	/** Options that only mean something with another one set are left out until then. */
	private boolean relevant(JsonObject f, String key) {
		return switch (detail + "." + key) {
			case "hitColor.color" -> !HudConfig.flag(f, "split", false);
			case "hitColor.playerColor", "hitColor.monsterColor", "hitColor.otherColor" -> HudConfig.flag(f, "split", false);
			case "hitboxes.aimColor" -> HudConfig.flag(f, "aim", false);
			case "hitboxes.reachColor" -> HudConfig.flag(f, "reach", true);
			case "tntTimer.midColor", "tntTimer.endColor" -> HudConfig.flag(f, "fade", true);
			case "chunkBorders.gridWidth" -> HudConfig.flag(f, "grid", true);
			case "clearGlass.join" -> HudConfig.flag(f, "frame", true);
			case "tooltips.bookLines", "tooltips.bookPages" -> HudConfig.flag(f, "books", true);
			default -> true;
		};
	}

	private void featureGeneral(HudConfig cfg) {
		if (detail.equals("hotkeys")) {
			hotkeysBody();
			return;
		}
		if (detail.equals("particles")) {
			particlesBody(cfg.feature("particles"));
			return;
		}
		if (detail.equals("packSets")) {
			packSetsBody();
			return;
		}
		JsonObject f = cfg.feature(detail);
		if (detail.equals("crosshair")) crosshairPreview(f);
		beginCard(null);
		if (detail.equals("zoom")) {
			slider(Lang.tr("aerion.feature.zoomFactor"), HudConfig.num(f, "factor", 4), 4, 2, 10, 1, "x", v -> f.addProperty("factor", v));
			toggle(Lang.tr("aerion.feature.zoomSmooth"), HudConfig.bool(f, "smooth", true), v -> f.addProperty("smooth", v));
			toggle(Lang.tr("aerion.feature.zoomScroll"), HudConfig.bool(f, "scroll", true), v -> f.addProperty("scroll", v));
		} else if (detail.equals("freelook")) {
			toggle(Lang.tr("aerion.feature.freelookHold"), HudConfig.bool(f, "hold", true), v -> f.addProperty("hold", v));
		}
		for (Option o : OPTIONS.getOrDefault(detail, List.of())) {
			// The glint's own colour only once "Custom" is picked.
			if (detail.equals("effects") && o.key().equals("glintColor") && !HudConfig.opt(f, "glint", "default").equals("custom")) continue;
			if (!relevant(f, o.key())) continue;
			// The other hand's own numbers only once "Each hand on its own" is on.
			if (detail.equals("heldItem")) {
				boolean split = pl.aerion.mod.features.HeldItem.split();
				if (o.key().equals("split")) {
					toggle(Lang.tr("aerion.opt.heldItem.split"), split, v -> setOption(f, "split", v ? "1" : "0"));
					continue;
				}
				if (o.key().startsWith("off") && !split) continue;
				String hand = o.key().equals("offScale") ? "offHand" : o.key().equals("scale") && split ? "mainHand" : null;
				if (hand != null) {
					beginCard(null);
					Txt.Display.draw(g, Lang.tr("aerion.opt.heldItem." + hand).toUpperCase(Locale.ROOT), x + 1, y + 4, 5.5f, muted);
					y += 12;
				}
			}
			option(f, o);
		}
		if (detail.equals("badges")) badgePick(f);
		if (detail.equals("clearGlass") && !pl.aerion.mod.features.ClearGlass.canJoin() && HudConfig.flag(f, "join", false)) note(Lang.tr("aerion.hint.joinNeeds"));
		if (detail.equals("hurtCam")) note(Lang.tr("aerion.hint.hurtCam"));
		if (detail.equals("chat")) {
			chatOpacity();
			// Words: comma separated, kept short (hud.json values are at most 64 characters).
			textRow("chatWords", Lang.tr("aerion.opt.chat.words"), HudConfig.opt(f, "words", ""), Lang.tr("aerion.chat.wordsHint"), v -> setOption(f, "words", v.length() > 64 ? v.substring(0, 64) : v.trim()));
			textRow("chatHide", Lang.tr("aerion.opt.chat.hide"), HudConfig.opt(f, "hide", ""), Lang.tr("aerion.chat.hideHint"), v -> setOption(f, "hide", v.length() > 64 ? v.substring(0, 64) : v.trim()));
		}
		if (y == cardTop) note(Lang.tr(Features.key(detail) != null ? "aerion.hint.noOptions" : "aerion.hint.noOptionsSwitch"));
		endCard();
		if (List.of("freelook", "fullbright", "hitboxes", "overlays").contains(detail)) note(Lang.tr("aerion.panel.serverWarning"));
		if (detail.equals("fog")) note(Lang.tr("aerion.fog.serverWarning"));
		if (detail.equals("hitboxes")) entityList(f);
	}

	/** Which of your badges shows next to your own name (others see the first one on the list). */
	private void badgePick(JsonObject f) {
		List<String> owned = pl.aerion.mod.Badges.mine();
		if (owned.isEmpty()) {
			note(Lang.tr("aerion.badge.none"));
			return;
		}
		List<String> values = new ArrayList<>(List.of("auto", "none"));
		values.addAll(owned);
		String[] ids = values.toArray(new String[0]);
		cycle(Lang.tr("aerion.badge.mine"), ids, choiceLabels(ids), HudConfig.opt(f, "mine", "auto"), v -> setOption(f, "mine", v));
		note(Lang.tr("aerion.badge.hint"));
	}

	/** The game's own chat options, here because they belong with the rest. */
	private void chatOpacity() {
		var options = Minecraft.getInstance().options;
		slider(Lang.tr("aerion.chat.background"), (int) Math.round(options.textBackgroundOpacity().get() * 100), 50, 0, 100, 5, "%", v -> {
			options.textBackgroundOpacity().set(v / 100.0);
			gameOptionsChanged = true;
		});
		slider(Lang.tr("aerion.chat.text"), (int) Math.round(options.chatOpacity().get() * 100), 100, 10, 100, 5, "%", v -> {
			options.chatOpacity().set(v / 100.0);
			gameOptionsChanged = true;
		});
	}

	/** The crosshair on a sample of sky and ground. */
	private void crosshairPreview(JsonObject f) {
		// Drawn in screen pixels at the game's size: the strip grows for a big one.
		int k = Gfx.guiScale(), reach = (HudConfig.number(f, "size", 8, 1, 30) + HudConfig.number(f, "gap", 3, 0, 20)) * Gfx.realGuiScale();
		int h = Math.max(34, (reach + 12) / k + 1);
		g.gradient(x, y, x + colW, y + h / 2, 0xFF6F9BE8, 0xFFA8C8FF);
		g.gradient(x, y + h / 2, x + colW, y + h, 0xFF6A9A45, 0xFF4B7D2E);
		g.push();
		g.scale(1f / k);
		Crosshair.paint(g, f, (x + colW / 2) * k, (y + h / 2) * k, 0xFF000000 | Chroma.parse(HudConfig.opt(f, "color", "#ffffff"), 0xFFFFFFFF));
		// The level mark sits on the horizon; shown a little above, as when looking slightly down.
		if (HudConfig.flag(f, "level", false)) Crosshair.levelDot(g, f, (x + colW / 2) * k, (y + h / 2) * k - Math.max(6, reach / 2));
		g.pop();
		y += h + 5;
	}

	private void option(JsonObject m, Option o) {
		option(m, o, detail);
	}

	private void option(JsonObject m, Option o, String owner) {
		// A module's own wording when it has one, else the shared one ("Text format", "Color by value").
		String own = Lang.get("aerion.opt." + owner + "." + o.key);
		String label = own != null ? own : Lang.tr("aerion.opt." + o.key);
		if (owner.equals("wheel") && o.key.startsWith("slot")) {
			wheelSlot(m, o, label);
			return;
		}
		String value = HudConfig.opt(m, o.key, o.def);
		if (owner.equals("menus") && o.key.equals("layout") && value.equals("new")) value = "live";
		if (o.isToggle()) {
			toggle(label, "1".equals(value), v -> setOption(m, o.key, v ? "1" : "0"));
		} else if (o.color) {
			if (o.def.equals("theme")) {
				color(owner + "." + o.key, label, new String[] {"theme", "accent"}, new String[] {Lang.tr("aerion.choice.theme"), Lang.tr("aerion.style.accent")}, value, v -> setOption(m, o.key, v));
			} else {
				// The glint is a texture written into a pack: a colour that keeps moving can't be one.
				color(owner + "." + o.key, label, new String[] {"accent"}, new String[] {Lang.tr("aerion.style.accent")}, value, !o.key.equals("glintColor"), v -> setOption(m, o.key, v));
			}
		} else if (o.choices != null && owner.equals("memory") && o.key.equals("format")) {
			multiDropdown(label, o.choices, o.labels, value, v -> setOption(m, o.key, v));
		} else if (o.choices != null) {
			String[] labels = o.labels;
			if (labels == null) {
				labels = new String[o.choices.length];
				for (int i = 0; i < labels.length; i++) labels[i] = Lang.tr("aerion.choice." + o.choices[i]);
			}
			// The menu's look sits under its layout and is drawn the same way: name above, choices across.
			boolean stacked = owner.equals("menus") && (o.key.equals("look") || o.key.equals("layout"));
			choice(label, o.choices, labels, value, stacked, v -> setOption(m, o.key, v));
		} else {
			int n;
			try {
				n = Integer.parseInt(value);
			} catch (NumberFormatException e) {
				n = Integer.parseInt(o.def);
			}
			slider(label, n, defaultNumber(o), o.min, o.max, o.step, o.unit, v -> setOption(m, o.key, String.valueOf(v)));
		}
	}

	// --- quick wheel slots ----------------------------------------------------------------------
	/** The slot whose picker is open, and what is typed to narrow it. */
	private String wheelPicking;
	private String wheelFind = "";
	private boolean wheelReveal;

	private static String wheelName(String v) {
		return "none".equals(v) ? Lang.tr("aerion.choice.none") : Features.wheelLabel(v);
	}

	/** A slot: what is in it; a click opens the picker under it. */
	private void wheelSlot(JsonObject m, Option o, String label) {
		String cur = HudConfig.opt(m, o.key, o.def);
		boolean open = o.key.equals(wheelPicking), none = "none".equals(cur) || !Features.wheelValid(cur);
		if (open && wheelReveal) {
			// Just opened: the slot goes near the top, so its picker is in view.
			scroll = Math.max(0, y - (viewTop + 2 - scroll) - 4);
			wheelReveal = false;
		}
		beginRow("wheel:" + o.key);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		int bx = controlX(), bw = controlW(), bh = ROW - 4, by = y + 2;
		boolean over = inside(bx, by, bw, bh);
		Draw.rounded(g, bx, by, bw, bh, 3, open || over ? Colors.mix(control, text, 0.08f) : control);
		if (!none) Icons.draw(g, Features.wheelIcon(cur), bx + 4, by + 2, bh - 4, accent);
		Txt.draw(g, ellipsize(none ? Lang.tr("aerion.choice.none") : wheelName(cur), bw - bh - 10, SMALL), bx + (none ? 7 : bh + 3), by + bh / 2f, SMALL, none ? muted : text);
		hit(bx, by, bw, bh, f -> {
			wheelPicking = open ? null : o.key;
			wheelFind = "";
			wheelReveal = !open;
		}, false);
		y += ROW;
		endRow();
		if (open) wheelPicker(m, o.key, cur);
	}

	/**
	 * Everything a slot can hold, in groups (actions, game features, HUD modules, the hotkeys'
	 * commands), narrowed by typing; and a field for a command of the player's own.
	 */
	private void wheelPicker(JsonObject m, String key, String cur) {
		int sh = 14;
		Draw.rounded(g, x, y, colW, sh, 3, Colors.mix(tile, accent, 0.12f));
		Draw.outline(g, x, y, colW, sh, Colors.alpha(accent, 0x90));
		Icons.draw(g, "search", x + 4, y + 3, 8, muted);
		boolean empty = wheelFind.isEmpty();
		String shown = empty ? Lang.tr("aerion.wheel.find") : wheelFind + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "");
		Txt.draw(g, ellipsize(shown, colW - 20, SMALL), x + 15, y + sh / 2f, SMALL, empty ? muted : text);
		y += sh + 5;
		List<String> commands = new ArrayList<>();
		for (var b : pl.aerion.mod.features.CommandKeys.binds()) {
			String t = b.text == null ? "" : b.text.strip();
			if (!t.isEmpty() && !commands.contains("cmd:" + t)) commands.add("cmd:" + t);
		}
		List<String> feats = new ArrayList<>(), mods = new ArrayList<>();
		for (String f : FEATURES) if (!f.equals("wheel")) feats.add("f:" + f);
		for (String id : Features.MODULE_IDS) mods.add("m:" + id);
		String q = plain(wheelFind.trim());
		boolean any = false;
		any |= wheelGroup(m, key, cur, "aerion.wheel.actions", Features.WHEEL_ACTIONS, q);
		any |= wheelGroup(m, key, cur, "aerion.nav.features", feats, q);
		any |= wheelGroup(m, key, cur, "aerion.nav.hud", mods, q);
		any |= wheelGroup(m, key, cur, "aerion.wheel.commands", commands, q);
		if (!any) note(Lang.tr("aerion.find.none"));
		textRow("wheelcmd:" + key, Lang.tr("aerion.wheel.custom"), cur.startsWith("cmd:") ? cur.substring(4) : "", "/home", v -> {
			if (v.isBlank()) return;
			setOption(m, key, "cmd:" + v.strip());
			touch();
			wheelPicking = null;
		});
		y += 4;
	}

	private boolean wheelGroup(JsonObject m, String key, String cur, String title, List<String> values, String q) {
		List<String> shown = new ArrayList<>();
		for (String v : values) if (q.isEmpty() || plain(wheelName(v)).contains(q)) shown.add(v);
		if (shown.isEmpty()) return false;
		Txt.Display.draw(g, Lang.tr(title).toUpperCase(Locale.ROOT), x + 1, y + 4, 5.5f, muted);
		y += 11;
		int cw = (colW - 3) / 2, ch = 14;
		for (int i = 0; i < shown.size(); i++) {
			String v = shown.get(i);
			int cx = x + (i % 2) * (cw + 3), cy = y + (i / 2) * (ch + 2);
			if (clipping && (cy + ch < viewTop || cy > viewBottom)) continue;
			boolean on = v.equals(cur), over = inside(cx, cy, cw, ch);
			Draw.rounded(g, cx, cy, cw, ch, 3, on ? picked() : over ? control : tile);
			boolean none = "none".equals(v);
			if (!none) Icons.draw(g, Features.wheelIcon(v), cx + 3, cy + 3, 8, on ? accent : muted);
			Txt.draw(g, ellipsize(wheelName(v), cw - (none ? 8 : 16), SMALL), cx + (none ? 5 : 14), cy + ch / 2f, SMALL, on || over ? text : Colors.mix(muted, text, 0.4f));
			hit(cx, cy, cw, ch, f -> {
				setOption(m, key, v);
				touch();
				wheelPicking = null;
			}, false);
		}
		y += ((shown.size() + 1) / 2) * (ch + 2) + 5;
		return true;
	}

	private static void setOption(JsonObject m, String key, String value) {
		JsonObject options;
		if (m.get("options") instanceof JsonObject o) {
			options = o;
		} else {
			options = new JsonObject();
			m.add("options", options);
		}
		options.addProperty(key, value);
	}

	// --- look --------------------------------------------------------------------------------
	/** Reads and writes one look: the shared one, or a module's values on top of it. */
	private final class Look {
		final JsonObject shared, module;

		Look(JsonObject shared, JsonObject module) {
			this.shared = shared;
			this.module = module;
		}

		JsonObject own() {
			return module != null && module.get("style") instanceof JsonObject s ? s : null;
		}

		boolean overridden(String key) {
			JsonObject o = own();
			return o != null && o.has(key);
		}

		JsonObject read(String key) {
			return overridden(key) ? own() : shared;
		}

		JsonObject write() {
			if (module == null) return shared;
			JsonObject o = own();
			if (o == null) {
				o = new JsonObject();
				module.add("style", o);
			}
			return o;
		}

		void reset(String key) {
			JsonObject o = own();
			if (o == null) return;
			o.remove(key);
			if (o.isEmpty()) module.remove("style");
			touch();
		}

		/** The arrow at the end of a row, when this module differs from the shared look. */
		void mark(String key, int rowY) {
			if (!overridden(key)) return;
			int ix = x + colW - 11;
			int iy = rowY + ROW_PAD + 2;
			boolean over = inside(ix, iy, 11, 11);
			Icons.draw(g, "undo", ix + 1, iy + 1, 9, over ? text : muted);
			hit(ix, iy, 11, 11, f -> reset(key), false);
		}
	}

	/** Whether the chosen menu background has any use for this setting (others change nothing, so they aren't shown). */
	private static boolean backgroundUses(JsonObject menus, String key) {
		String scene = HudConfig.opt(menus, "scene", "aurora");
		boolean own = HudConfig.flag(menus, "background", true), aurora = scene.equals("aurora"), picture = scene.equals("picture");
		return switch (key) {
			case "autoShots", "rotate" -> own && picture;
			case "shotEvery" -> own && picture && HudConfig.flag(menus, "autoShots", false);
			case "scene", "bgTop", "bgBottom", "bgParticles" -> own;
			case "blur" -> own && picture;
			case "dim" -> own && (picture || scene.equals("world") || scene.equals("panorama"));
			case "auroraColor", "aurora" -> own && aurora;
			case "motion" -> own && (aurora || picture);
			case "soundVolume" -> !"soundsOff".equals(HudConfig.opt(menus, "sounds", "soundsSoft"));
			case "opacity" -> !List.of("lookSolid", "lookBlocky").contains(menuLook());
			default -> true;
		};
	}

	/** Which card of the game menus page an option is on. */
	private static String menusCard(String key) {
		return switch (key) {
			case "layout", "look", "opacity", "sounds", "soundVolume", "panel", "dragHud", "onlyUsed" -> "aerionMenu";
			case "hotbar", "tooltips", "chat", "tabList" -> "inTheme";
			default -> "titleScreen";
		};
	}

	/** A picture for the menu, taken now or with a key. */
	private void shotRows() {
		if (Minecraft.getInstance().level != null) {
			beginRow("menuShotNow");
			int w = (colW - 4) / 2;
			button(x, y, w, ROW, Lang.tr("aerion.menuShot.take"), false, () -> pl.aerion.mod.MenuShots.ask(false));
			button(x + w + 4, y, colW - w - 4, ROW, Lang.tr("aerion.menuShot.takePanorama"), false, () -> pl.aerion.mod.MenuShots.ask(true));
			y += ROW + 2;
			endRow();
		}
		keyRow(Lang.tr("key.aerion.menuShot"), Features.key("menuShot"));
		note(Lang.tr("aerion.hint.picture"));
	}

	/** What the game's own screens look like: themed buttons, background and player, and the inventory. */
	private void gamePage() {
		HudConfig cfg = AerionClient.hud();
		themePicker();
		JsonObject menus = cfg.feature("menus");
		// Three cards, each about one thing: Aerion's own menu, the title screen, the game's parts.
		String card = null;
		for (Option o : OPTIONS.get("menus")) {
			String group = menusCard(o.key);
			if (!group.equals(card)) {
				card = group;
				beginCard(Lang.tr("aerion.sec." + group));
			}
			if (!backgroundUses(menus, o.key)) continue;
			option(menus, o, "menus");
			if (o.key.equals("scene")) shotRows();
		}
		note(Lang.tr("aerion.hint.menus"));
		endCard();
	}

	/** The inventory's colours, with a preview of an inventory in them on top. */
	private void inventoryPage() {
		HudConfig cfg = AerionClient.hud();
		JsonObject inv = cfg.feature("inventory");
		beginCard(Lang.tr("aerion.sec.preview"));
		inventoryPreview();
		endCard();
		beginCard(Lang.tr("aerion.feature.inventory"));
		toggle(Lang.tr("aerion.panel.enabled"), HudConfig.bool(inv, "enabled", true), v -> inv.addProperty("enabled", v));
		for (Option o : OPTIONS.get("inventory")) option(inv, o, "inventory");
		note(Lang.tr("aerion.desc.inventory"));
		endCard();
	}

	/** Made on first use: item stacks cannot be built while the game is still loading. */
	private static net.minecraft.world.item.ItemStack[] previewItems;

	private static net.minecraft.world.item.ItemStack[] previewItems() {
		if (previewItems == null) previewItems = new net.minecraft.world.item.ItemStack[] {
			new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD),
			new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE),
			new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 12),
			new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TORCH, 48),
			new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64),
			new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_LOG, 23),
			new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE, 3)
		};
		return previewItems;
	}

	/**
	 * A small inventory in the colours set below, drawn like the game's: the panel with its light
	 * and dark edges, a title, three rows of slots and the hotbar, a few items in them.
	 */
	private void inventoryPreview() {
		beginRow("inventoryPreview");
		int[] r = pl.aerion.mod.Containers.previewRamp();
		int out = r[0], d2 = r[1], d1 = r[2], slot = r[3], panel = r[4], hi = r[5];
		int cell = 18, pw = 9 * cell + 14, ph = 17 + 3 * cell + 4 + cell + 7;
		int px = x + Math.max(0, (colW - pw) / 2), py = y + 2;
		// The edge: black outside, light at the top and left, dark at the bottom and right.
		g.fill(px + 1, py, px + pw - 1, py + 1, out);
		g.fill(px + 1, py + ph - 1, px + pw - 1, py + ph, out);
		g.fill(px, py + 1, px + 1, py + ph - 1, out);
		g.fill(px + pw - 1, py + 1, px + pw, py + ph - 1, out);
		g.fill(px + 1, py + 1, px + pw - 2, py + 3, hi);
		g.fill(px + 1, py + 3, px + 3, py + ph - 2, hi);
		g.fill(px + 3, py + ph - 3, px + pw - 1, py + ph - 1, d1);
		g.fill(px + pw - 3, py + 2, px + pw - 1, py + ph - 3, d1);
		g.fill(px + 3, py + 3, px + pw - 3, py + ph - 3, panel);
		Txt.draw(g, Lang.tr("aerion.nav.inventory"), px + 8, py + 10, SMALL, 0xFF000000 | pl.aerion.mod.Containers.previewText());
		int sx = px + 7, sy = py + 17, k = 0;
		for (int row = 0; row < 4; row++) {
			int ry = sy + row * cell + (row == 3 ? 4 : 0);
			for (int c = 0; c < 9; c++) {
				int cx = sx + c * cell;
				g.fill(cx, ry, cx + 17, ry + 1, d2);
				g.fill(cx, ry + 1, cx + 1, ry + 17, d2);
				g.fill(cx + 1, ry + 17, cx + 18, ry + 18, hi);
				g.fill(cx + 17, ry + 1, cx + 18, ry + 17, hi);
				g.fill(cx + 1, ry + 1, cx + 17, ry + 17, slot);
				// A few items: the hotbar's first ones, two in the rows above.
				net.minecraft.world.item.ItemStack[] items = previewItems();
				net.minecraft.world.item.ItemStack item = row == 3 && c < 5 ? items[c] : row == 0 && c == 2 ? items[5] : row == 1 && c == 6 ? items[6] : null;
				if (item != null) g.item(item, cx + 1, ry + 1);
			}
		}
		y += ph + 6;
		endRow();
	}

	/** The player's themes as tiles; a click asks the launcher to switch to that one. */
	private void themePicker() {
		Theme t = AerionClient.theme();
		if (t == null || t.choices.isEmpty()) return;
		beginCard(Lang.tr("aerion.sec.theme"));
		beginRow("themes");
		int tw = 62, th = 30, gap = 4;
		int perRow = Math.max(1, (colW + gap) / (tw + gap));
		int startY = y;
		for (int i = 0; i < t.choices.size(); i++) {
			Theme.Choice c = t.choices.get(i);
			int tx = x + (i % perRow) * (tw + gap), ty = startY + (i / perRow) * (th + gap);
			boolean on = c.id().equals(t.id) || (t.id.isEmpty() && c.name().equals(t.name));
			boolean over = inside(tx, ty, tw, th);
			if (on) Draw.rounded(g, tx - 1, ty - 1, tw + 2, th + 2, 5, accent);
			Draw.rounded(g, tx, ty, tw, th, 4, c.bg());
			Draw.rounded(g, tx + 5, ty + 5, 9, 9, 2, c.surface());
			Draw.rounded(g, tx + 16, ty + 5, 9, 9, 2, c.accent());
			if (over && !on) Draw.outline(g, tx, ty, tw, th, Colors.alpha(text, 0x80));
			Txt.draw(g, ellipsize(c.name(), tw - 10), tx + 5, ty + th - 8, SMALL, Colors.luminance(c.bg()) > 0.55f ? 0xFF1A1A1A : 0xFFF2F2F2);
			if (!on) hit(tx, ty, tw, th, f -> AerionClient.requestTheme(c.id()), false);
		}
		y = startY + ((t.choices.size() + perRow - 1) / perRow) * (th + gap) - gap;
		endRow();
		note(Lang.tr("aerion.hint.theme"));
		endCard();
	}

	private void lookPage() {
		HudConfig cfg = AerionClient.hud();
		beginCard(null);
		toggle(Lang.tr("aerion.panel.hud"), cfg.enabled(), v -> cfg.root.addProperty("enabled", v));
		toggle(Lang.tr("aerion.style.animations"), animationsOn(), v -> cfg.root.addProperty("animations", v));
		endCard();
		beginCard(Lang.tr("aerion.sec.presets"));
		beginRow("presets");
		int bx = x, by = y + 2;
		String active = activePreset(cfg.style());
		for (String id : PRESETS) {
			String label = Lang.tr("aerion.preset." + id);
			int w = Math.round(Txt.width(label, SMALL)) + 14;
			smallButton(bx, by, w, ROW - 4, label, id.equals(active), () -> {
				// Picking the active look again takes it off: back to the default one.
				applyPreset(cfg.style(), id.equals(active) && !id.equals("default") ? "default" : id);
				touch();
			});
			bx += w + 3;
		}
		if (active == null) Txt.draw(g, Lang.tr("aerion.preset.custom"), bx + 4, by + (ROW - 4) / 2f, SMALL, muted);
		y += ROW;
		endRow();
		note(Lang.tr("aerion.hint.presets"));
		endCard();
		lookFields(new Look(cfg.style(), null));
	}

	private static final String[] PRESETS = {"default", "minimal", "glass", "neon", "retro", "vanilla"};

	/** What an unset look value means. */
	private static final Map<String, String> LOOK_DEFAULTS = Map.ofEntries(
			Map.entry("text", "theme"), Map.entry("background", "theme"), Map.entry("opacity", "55"), Map.entry("border", "none"),
			Map.entry("borderWidth", "1"), Map.entry("radius", "0"), Map.entry("padding", "3"), Map.entry("shadow", "true"),
			Map.entry("align", "left"), Map.entry("font", "smooth"), Map.entry("outline", "false"), Map.entry("gradient", "none"),
			Map.entry("bar", "none"), Map.entry("chromaWave", "false"));

	/** The values a preset sets; everything else it leaves at the default. */
	private static Map<String, String> presetValues(String id) {
		return switch (id) {
			case "minimal" -> Map.of("background", "none", "border", "none", "outline", "true", "shadow", "false", "padding", "2");
			case "glass" -> Map.of("background", "theme", "opacity", "40", "gradient", "#000000", "radius", "4", "padding", "4", "border", "#ffffff", "shadow", "true");
			case "neon" -> Map.of("background", "theme", "opacity", "75", "border", "accent", "radius", "2", "bar", "left");
			case "vanilla" -> Map.of("font", "game", "background", "vanilla", "shadow", "true", "padding", "5");
			case "retro" -> Map.of("font", "game", "background", "#000000", "opacity", "60", "border", "#ffffff", "shadow", "true", "padding", "3");
			default -> Map.of();
		};
	}

	/** The ready-made look the shared style is exactly, or null when it was changed by hand. */
	static String activePreset(JsonObject style) {
		for (String id : PRESETS) {
			Map<String, String> values = presetValues(id);
			boolean same = true;
			for (var e : LOOK_DEFAULTS.entrySet()) {
				String have = HudConfig.str(style, e.getKey(), e.getValue());
				if (!have.equals(values.getOrDefault(e.getKey(), e.getValue()))) {
					same = false;
					break;
				}
			}
			if (same) return id;
		}
		return null;
	}

	/** Menu animations (springy window and tiles); also read by the launcher's switch. */
	public static boolean animationsOn() {
		HudConfig cfg = AerionClient.hud();
		// What the HUD file says, else what the theme says.
		pl.aerion.mod.Theme t = AerionClient.theme();
		return cfg != null && cfg.root.has("animations") ? HudConfig.bool(cfg.root, "animations", true) : t == null || t.animations;
	}

	/** A whole look in one click: the shared style's values are replaced, module overrides stay. */
	private static void applyPreset(JsonObject st, String id) {
		for (String k : LOOK_DEFAULTS.keySet()) st.remove(k);
		for (var e : presetValues(id).entrySet()) {
			String v = e.getValue();
			if (v.equals("true") || v.equals("false")) st.addProperty(e.getKey(), Boolean.parseBoolean(v));
			else if (v.chars().allMatch(Character::isDigit)) st.addProperty(e.getKey(), Integer.parseInt(v));
			else st.addProperty(e.getKey(), v);
		}
	}

	private void moduleLook(HudConfig cfg, JsonObject m) {
		note(Lang.tr("aerion.look.ownHint"));
		Look look = new Look(cfg.style(), m);
		lookFields(look);
		if (look.own() != null) {
			y += 2;
			String label = Lang.tr("aerion.look.useShared");
			int w = Math.round(Txt.width(label, SMALL)) + 14;
			smallButton(x, y, w, 13, label, false, () -> {
				m.remove("style");
				touch();
			});
			y += 16;
		}
	}

	private static boolean usesChroma(Look l) {
		for (String key : new String[] {"text", "background", "border"}) {
			if (Chroma.VALUE.equals(HudConfig.str(l.read(key), key, ""))) return true;
		}
		return false;
	}

	private void lookFields(Look l) {
		String theme = Lang.tr("aerion.style.theme"), none = Lang.tr("aerion.style.none"), acc = Lang.tr("aerion.style.accent");
		reserve = l.module != null ? 14 : 0;

		beginCard(Lang.tr("aerion.sec.text"));
		int top = y;
		color("text", Lang.tr("aerion.style.text"), new String[] {"theme"}, new String[] {theme}, HudConfig.str(l.read("text"), "text", "theme"), v -> l.write().addProperty("text", v));
		l.mark("text", top);
		if (Chroma.VALUE.equals(HudConfig.str(l.read("text"), "text", "theme"))) {
			top = y;
			toggle(Lang.tr("aerion.style.chromaWave"), HudConfig.bool(l.read("chromaWave"), "chromaWave", false), v -> l.write().addProperty("chromaWave", v));
			l.mark("chromaWave", top);
		}
		top = y;
		choiceRow(Lang.tr("aerion.style.font"), new String[] {"game", "smooth"}, new String[] {Lang.tr("aerion.style.game"), Lang.tr("aerion.style.smooth")}, HudConfig.str(l.read("font"), "font", "smooth"), v -> l.write().addProperty("font", v));
		l.mark("font", top);
		top = y;
		toggle(Lang.tr("aerion.style.shadow"), HudConfig.bool(l.read("shadow"), "shadow", true), v -> l.write().addProperty("shadow", v));
		l.mark("shadow", top);
		top = y;
		toggle(Lang.tr("aerion.style.outline"), HudConfig.bool(l.read("outline"), "outline", false), v -> l.write().addProperty("outline", v));
		l.mark("outline", top);
		if (HudConfig.bool(l.read("outline"), "outline", false)) {
			top = y;
			color("outlineColor", Lang.tr("aerion.style.outlineColor"), new String[] {"accent"}, new String[] {Lang.tr("aerion.style.accent")},
					HudConfig.str(l.read("outlineColor"), "outlineColor", "#000000"), v -> l.write().addProperty("outlineColor", v));
			l.mark("outlineColor", top);
		}
		top = y;
		choiceRow(Lang.tr("aerion.style.align"), new String[] {"left", "center", "right"}, new String[] {Lang.tr("aerion.style.left"), Lang.tr("aerion.style.center"), Lang.tr("aerion.style.right")}, HudConfig.str(l.read("align"), "align", "left"), v -> l.write().addProperty("align", v));
		l.mark("align", top);

		endCard();
		beginCard(Lang.tr("aerion.sec.background"));
		top = y;
		color("background", Lang.tr("aerion.style.background"), new String[] {"theme", "none", "vanilla"}, new String[] {theme, none, Lang.tr("aerion.preset.vanilla")}, HudConfig.str(l.read("background"), "background", "theme"), v -> l.write().addProperty("background", v));
		l.mark("background", top);
		if (usesChroma(l)) {
			top = y;
			slider(Lang.tr("aerion.style.chromaSpeed"), HudConfig.num(l.read("chromaSpeed"), "chromaSpeed", Chroma.DEFAULT_SPEED), Chroma.DEFAULT_SPEED, 1, 10, 1, "", v -> l.write().addProperty("chromaSpeed", v));
			l.mark("chromaSpeed", top);
		}
		top = y;
		slider(Lang.tr("aerion.style.opacity"), HudConfig.num(l.read("opacity"), "opacity", 55), 55, 0, 100, 5, "%", v -> l.write().addProperty("opacity", v));
		l.mark("opacity", top);
		top = y;
		color("gradient", Lang.tr("aerion.style.gradient"), new String[] {"none", "accent"}, new String[] {none, acc}, HudConfig.str(l.read("gradient"), "gradient", "none"), v -> l.write().addProperty("gradient", v));
		l.mark("gradient", top);
		top = y;
		slider(Lang.tr("aerion.style.padding"), HudConfig.num(l.read("padding"), "padding", 3), 3, 0, 10, 1, "", v -> l.write().addProperty("padding", v));
		l.mark("padding", top);
		top = y;
		slider(Lang.tr("aerion.style.radius"), HudConfig.num(l.read("radius"), "radius", 0), 0, 0, 8, 1, "", v -> l.write().addProperty("radius", v));
		l.mark("radius", top);

		endCard();
		beginCard(Lang.tr("aerion.sec.border"));
		top = y;
		String border = HudConfig.str(l.read("border"), "border", "none");
		color("border", Lang.tr("aerion.style.border"), new String[] {"none", "accent"}, new String[] {none, acc}, border, v -> l.write().addProperty("border", v));
		l.mark("border", top);
		top = y;
		String[] bars = {"none", "left", "top", "right", "bottom"};
		choice(Lang.tr("aerion.style.bar"), bars, choiceLabels(bars), HudConfig.str(l.read("bar"), "bar", "none"), v -> l.write().addProperty("bar", v));
		l.mark("bar", top);
		if (!"none".equals(border)) {
			top = y;
			slider(Lang.tr("aerion.style.borderWidth"), HudConfig.num(l.read("borderWidth"), "borderWidth", 1), 1, 1, 4, 1, "", v -> l.write().addProperty("borderWidth", v));
			l.mark("borderWidth", top);
		}
		endCard();
		reserve = 0;
	}

	// --- sounds ------------------------------------------------------------------------------
	private static List<String> allSounds() {
		if (allSounds == null) {
			List<String> ids = new ArrayList<>();
			for (Identifier id : BuiltInRegistries.SOUND_EVENT.keySet()) ids.add(id.toString());
			java.util.Collections.sort(ids);
			allSounds = ids;
		}
		return allSounds;
	}

	private static String groupOf(String id) {
		String path = id.substring(id.indexOf(':') + 1);
		int dot = path.indexOf('.');
		String first = dot < 0 ? path : path.substring(0, dot);
		return switch (first) {
			case "block", "entity", "item" -> first;
			case "ambient", "weather" -> "ambient";
			case "music", "music_disc" -> "music";
			default -> "other";
		};
	}

	private List<String> shownSounds() {
		List<String> source = soundGroup.equals("recent") ? Sounds.recent() : allSounds();
		// Spaces match the underscores and dots of the ids, as the names are shown with spaces.
		String q = query.toLowerCase(java.util.Locale.ROOT).trim().replaceAll("[\\s·]+", "_");
		List<String> out = new ArrayList<>();
		for (String id : source) {
			boolean group = soundGroup.equals("all") || soundGroup.equals("recent") || groupOf(id).equals(soundGroup);
			if (group && (q.isEmpty() || id.replace('.', '_').contains(q))) out.add(id);
		}
		return out;
	}

	private void soundsPage() {
		HudConfig cfg = AerionClient.hud();
		JsonObject f = cfg.feature("sounds");
		toggle(Lang.tr("aerion.sound.enable"), HudConfig.bool(f, "enabled", true), v -> f.addProperty("enabled", v));
		if (HudConfig.bool(f, "enabled", true) && MixinGate.skipped().contains("sounds")) restartHint(true);
		// Groups, wrapping to a second row when the labels don't fit.
		int bx = x;
		for (String group : SOUND_GROUPS) {
			String label = Lang.tr("aerion.sound." + group);
			int w = Math.round(Txt.width(label, SMALL)) + 10;
			if (bx + w > x + colW) {
				bx = x;
				y += 14;
			}
			smallButton(bx, y, w, 12, label, group.equals(soundGroup), () -> {
				soundGroup = group;
				scroll = 0;
			});
			bx += w + 2;
		}
		y += 16;
		// Typing goes straight into the search box.
		String reset = Lang.tr("aerion.sound.resetAll");
		int resetW = Math.round(Txt.width(reset, SMALL)) + 10, boxW = colW - resetW - 4;
		Draw.control(g, x, y, boxW, 13, 2, line, tile);
		Icons.draw(g, "search", x + 3, y + 2.5f, 8, muted);
		boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
		if (query.isEmpty()) Txt.draw(g, Lang.tr("aerion.sound.search"), x + 14, y + 6.5f, SMALL, muted);
		else Txt.draw(g, query + (blink ? "|" : ""), x + 14, y + 6.5f, SMALL, text);
		smallButton(x + boxW + 4, y, resetW, 13, reset, false, () -> {
			f.remove("options");
			touch();
		});
		y += 17;
		List<String> list = shownSounds();
		if (list.isEmpty()) {
			note(Lang.tr(soundGroup.equals("recent") && query.isEmpty() ? "aerion.sound.recentEmpty" : "aerion.sound.empty"));
			return;
		}
		// There are well over a thousand sounds: only the rows on screen are drawn.
		for (String id : list) {
			if (y + 14 > viewTop && y < viewBottom) soundRow(f, id);
			y += 14;
		}
	}

	private void soundRow(JsonObject f, String id) {
		String shown = id.startsWith("minecraft:") ? id.substring(10) : id;
		int value;
		try {
			value = Integer.parseInt(HudConfig.opt(f, id, "100"));
		} catch (NumberFormatException e) {
			value = 100;
		}
		int bx = x + colW - 124, w = 92;
		// "ambient.basalt_deltas.additions" reads as a faint "ambient" and "Basalt deltas · additions".
		int dot = shown.indexOf('.');
		String kind = dot > 0 ? shown.substring(0, dot) : "";
		String label = soundName(dot > 0 ? shown.substring(dot + 1) : shown);
		float kindW = kind.isEmpty() ? 0 : Txt.width(kind, SMALL) + 5;
		float room = bx - x - 6 - kindW;
		if (Txt.width(label, SMALL) > room) {
			while (label.length() > 1 && Txt.width(label + "…", SMALL) > room) label = label.substring(0, label.length() - 1);
			label = label + "…";
		}
		if (!kind.isEmpty()) Txt.draw(g, kind, x, y + 7, SMALL, Colors.mix(surface, muted, 0.6f));
		Txt.draw(g, label, x + kindW, y + 7, SMALL, value == 100 ? muted : text);
		int trackW = w - 26, ty = y + 6;
		Draw.rounded(g, bx, ty, trackW, 3, 1, track);
		int fill = Math.round(trackW * value / 100f);
		if (fill > 0) Draw.rounded(g, bx, ty, fill, 3, 1, value == 100 ? muted : accent);
		Draw.rounded(g, bx + Math.max(0, Math.min(trackW - 6, fill - 3)), ty - 2, 6, 7, 3, value == 100 ? text : accent);
		String pct = value + "%";
		Txt.draw(g, pct, bx + w - Txt.width(pct, SMALL), y + 7.5f, SMALL, value == 100 ? muted : text);
		hit(bx, y, trackW, 14, fr -> {
			int v = (int) Math.round(fr * 20) * 5;
			if (v == 100) {
				if (f.get("options") instanceof JsonObject o) o.remove(id);
			} else {
				setOption(f, id, String.valueOf(v));
			}
			touch();
		}, true);
		resetButton(bx + w + 2, y + 1, value != 100, () -> {
			if (f.get("options") instanceof JsonObject o) o.remove(id);
		});
		int px = bx + w + 16;
		boolean over = inside(px, y + 1, 14, 12);
		if (over) Draw.rounded(g, px, y + 1, 14, 12, 2, control);
		Icons.draw(g, "play", px + 3, y + 3, 8, over ? text : muted);
		hit(px, y + 1, 14, 12, fr -> preview(id), false);
	}

	/** A sound path for people: underscores to spaces, dots to separators, first letter capital. */
	static String soundName(String path) {
		String s = path.replace('_', ' ').replace(".", " · ");
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	private static void preview(String id) {
		Identifier key = Identifier.tryParse(id);
		if (key != null) BuiltInRegistries.SOUND_EVENT.get(key).ifPresent(sound -> pl.aerion.mod.platform.Game.uiSound(sound, 1f));
	}

	// --- hitboxes of each kind of entity --------------------------------------------------------
	private String entityGroup = "near", entityFind = "", entityOpen;
	private static final String[] ENTITY_GROUPS = {"near", "all", "changed"};

	/** Every kind of entity with its own switch and colour, on top of the groups above. */
	private void entityList(JsonObject f) {
		y += 4;
		Txt.Display.draw(g, Lang.tr("aerion.hitboxes.each").toUpperCase(Locale.ROOT), x + 1, y + 4, 5.5f, muted);
		y += 12;
		int bx = x;
		for (String group : ENTITY_GROUPS) {
			String label = Lang.tr("aerion.hitboxes." + group);
			int w = Math.round(Txt.width(label, SMALL)) + 10;
			smallButton(bx, y, w, 12, label, group.equals(entityGroup), () -> entityGroup = group);
			bx += w + 2;
		}
		y += 16;
		boolean typing = "entityFind".equals(fieldKey);
		String find = typing ? fieldText : entityFind;
		Draw.control(g, x, y, colW, 13, 2, typing ? accent : inside(x, y, colW, 13) ? track : line, tile);
		Icons.draw(g, "search", x + 3, y + 2.5f, 8, muted);
		if (find.isEmpty() && !typing) Txt.draw(g, Lang.tr("aerion.hitboxes.search"), x + 14, y + 6.5f, SMALL, muted);
		else Txt.draw(g, ellipsize(find, colW - 22) + (typing && System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), x + 14, y + 6.5f, SMALL, text);
		hit(x, y, colW, 13, fr -> {
			fieldKey = "entityFind";
			fieldText = entityFind;
			fieldDone = v -> entityFind = v.trim();
		}, false);
		y += 17;
		String q = plain(find.trim());
		List<String> list = new ArrayList<>();
		for (String id : entityGroup.equals("near") ? pl.aerion.mod.features.Hitboxes.near() : pl.aerion.mod.features.Hitboxes.all()) {
			if (entityGroup.equals("changed") && !entityChanged(f, id)) continue;
			if (!q.isEmpty() && !plain(pl.aerion.mod.features.Hitboxes.name(id)).contains(q) && !id.contains(q)) continue;
			list.add(id);
		}
		if (!entityGroup.equals("near")) list.sort((a, b) -> BY_NAME.compare(pl.aerion.mod.features.Hitboxes.name(a), pl.aerion.mod.features.Hitboxes.name(b)));
		if (list.isEmpty()) note(Lang.tr(entityGroup.equals("near") && find.isEmpty() ? "aerion.hitboxes.nearEmpty" : "aerion.hitboxes.none"));
		for (String id : list) {
			boolean open = id.equals(entityOpen);
			if (open || y + 15 > viewTop && y < viewBottom) entityRow(f, id, open);
			else y += 15;
		}
	}

	private static boolean entityChanged(JsonObject f, String id) {
		return HudConfig.opt(f, pl.aerion.mod.features.Hitboxes.SHOW + id, null) != null || HudConfig.opt(f, pl.aerion.mod.features.Hitboxes.COLOR + id, null) != null;
	}

	/** A kind of entity: its name, its colour (a click opens the picker) and its switch. */
	private void entityRow(JsonObject f, String id, boolean open) {
		String showKey = pl.aerion.mod.features.Hitboxes.SHOW + id, colorKey = pl.aerion.mod.features.Hitboxes.COLOR + id;
		boolean group = pl.aerion.mod.features.Hitboxes.groupShown(f, id), shown = HudConfig.flag(f, showKey, group);
		String color = HudConfig.opt(f, colorKey, null), used = color != null ? color : HudConfig.opt(f, "color", "#ffffff");
		boolean changed = entityChanged(f, id);
		int right = x + colW;
		if (open && wheelReveal) {
			// Just opened: the row goes near the top, so its picker is in view.
			scroll = Math.max(0, y - (viewTop + 2 - scroll) - 4);
			wheelReveal = false;
		}
		Txt.draw(g, ellipsize(pl.aerion.mod.features.Hitboxes.name(id), colW - 62, SMALL), x, y + 7.5f, SMALL, shown ? text : muted);
		resetButton(right - 56, y + 1, changed, () -> {
			if (f.get("options") instanceof JsonObject o) {
				o.remove(showKey);
				o.remove(colorKey);
			}
			entityOpen = null;
		});
		int sx = right - 38;
		if (open || inside(sx - 1, y + 2, 12, 12)) Draw.outline(g, sx, y + 3, 10, 10, text);
		swatch(sx, y + 3, 10, 10, used, Chroma.VALUE.equals(used), used.startsWith("#"));
		hit(sx - 2, y, 14, 15, fr -> {
			entityOpen = open ? null : id;
			wheelReveal = !open;
		}, false);
		switchAt("entity" + id, right - 20, y + 3, shown);
		hit(right - 22, y, 22, 15, fr -> {
			if (shown != group) ((JsonObject) f.get("options")).remove(showKey);
			else setOption(f, showKey, shown ? "0" : "1");
			touch();
		}, false);
		y += 15;
		if (!open) return;
		String now = used.startsWith("#") ? used : hex(Chroma.parse(used, 0xFFFFFFFF));
		picker("entity:" + id, now, v -> setOption(f, colorKey, v));
		y += 4;
	}

	// --- particle editor -----------------------------------------------------------------------
	/** Every particle with a slider: 0 % hides it, 2000 % makes twenty times as many. */
	private void particlesBody(JsonObject f) {
		choice(Lang.tr("aerion.particles.change"), new String[] {"amount", "size"}, new String[] {Lang.tr("aerion.particles.amount"), Lang.tr("aerion.particles.size")},
				particleSizes ? "size" : "amount", v -> particleSizes = v.equals("size"));
		int bx = x;
		for (String group : PARTICLE_GROUPS) {
			String label = Lang.tr("aerion.particles." + group);
			int w = Math.round(Txt.width(label, SMALL)) + 10;
			smallButton(bx, y, w, 12, label, group.equals(particleGroup), () -> {
				particleGroup = group;
				scroll = 0;
			});
			bx += w + 2;
		}
		y += 16;
		String reset = Lang.tr("aerion.sound.resetAll");
		int resetW = Math.round(Txt.width(reset, SMALL)) + 10, boxW = colW - resetW - 4;
		boolean typing = "particleFind".equals(fieldKey);
		String find = typing ? fieldText : particleFind;
		Draw.control(g, x, y, boxW, 13, 2, typing ? accent : inside(x, y, boxW, 13) ? track : line, tile);
		Icons.draw(g, "search", x + 3, y + 2.5f, 8, muted);
		if (find.isEmpty() && !typing) Txt.draw(g, Lang.tr("aerion.particles.search"), x + 14, y + 6.5f, SMALL, muted);
		else Txt.draw(g, ellipsize(find, boxW - 22) + (typing && System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), x + 14, y + 6.5f, SMALL, text);
		hit(x, y, boxW, 13, fr -> {
			fieldKey = "particleFind";
			fieldText = particleFind;
			fieldDone = v -> {
				particleFind = v.trim();
				scroll = 0;
			};
		}, false);
		smallButton(x + boxW + 4, y, resetW, 13, reset, false, () -> {
			f.remove("options");
			touch();
		});
		y += 17;
		List<String> list = shownParticles(f, find);
		if (list.isEmpty()) {
			note(Lang.tr(particleGroup.equals("recent") && find.isEmpty() ? "aerion.particles.recentEmpty" : "aerion.particles.empty"));
			return;
		}
		// Only the rows on screen are drawn.
		for (String id : list) {
			if (y + 14 > viewTop && y < viewBottom) particleRow(f, id);
			y += 14;
		}
	}

	private List<String> shownParticles(JsonObject f, String find) {
		List<String> source = particleGroup.equals("recent") ? pl.aerion.mod.features.ParticleEditor.recent() : pl.aerion.mod.features.ParticleEditor.all();
		String q = find.toLowerCase(Locale.ROOT).trim();
		List<String> out = new ArrayList<>();
		for (String id : source) {
			if (particleGroup.equals("changed") && !particleChanged(f, id)) continue;
			if (!q.isEmpty() && !id.replace('_', ' ').contains(q) && !particleName(id).toLowerCase(Locale.ROOT).contains(q)) continue;
			out.add(id);
		}
		// By the name shown (the language's own order); the two block entries stay first.
		if (!particleGroup.equals("recent")) {
			out.sort((p1, p2) -> {
				boolean b1 = p1.startsWith("aerion:"), b2 = p2.startsWith("aerion:");
				if (b1 != b2) return b1 ? -1 : 1;
				return BY_NAME.compare(particleName(p1), particleName(p2));
			});
		}
		return out;
	}

	private void particleRow(JsonObject f, String id) {
		boolean size = particleSizes;
		String key = size ? pl.aerion.mod.features.ParticleEditor.SIZE + id : id;
		int max = size ? pl.aerion.mod.features.ParticleEditor.MAX_SIZE : pl.aerion.mod.features.ParticleEditor.MAX;
		int value = particleValue(f, key, max);
		int bx = x + colW - 120, w = 104;
		Txt.draw(g, ellipsize(particleName(id), bx - x - 6, SMALL), x, y + 7, SMALL, value == 100 ? muted : text);
		int trackW = w - 36, ty = y + 6;
		// The game's own amount (100 %) is marked on the track.
		int mark = Math.round(trackW * particleAt(100, max));
		g.fill(bx + mark, ty - 2, bx + mark + 1, ty + 5, muted);
		Draw.slider(g, bx, ty, trackW, 3, particleAt(value, max), 7, track, value == 100 ? muted : accent, value == 100 ? text : accent);
		String pct = value == 0 ? Lang.tr("aerion.particles.off") : value + "%";
		Txt.draw(g, pct, bx + w - Txt.width(pct, SMALL), y + 7.5f, SMALL, value == 100 ? muted : value == 0 ? 0xFFE5484D : text);
		hit(bx, y, trackW, 14, fr -> {
			int v = particleFrom((float) fr, max);
			if (size) v = Math.max(10, v);
			if (v == 100) {
				if (f.get("options") instanceof JsonObject o) o.remove(key);
			} else {
				setOption(f, key, String.valueOf(v));
			}
			touch();
		}, true);
		resetButton(bx + w + 2, y + 1, value != 100, () -> {
			if (f.get("options") instanceof JsonObject o) o.remove(key);
		});
	}

	// The slider's first half is 0–200 %, where small steps matter; the second goes up to the most.
	private static float particleAt(int value, int max) {
		return value <= 200 ? value / 400f : 0.5f + 0.5f * (value - 200) / (max - 200);
	}

	private static int particleFrom(float at, int max) {
		if (at > 0.5f) return Math.min(max, 200 + Math.round((at - 0.5f) * 2 * (max - 200) / 50) * 50);
		int v = Math.round(at * 40) * 10;
		// Close to the game's amount snaps to it.
		return Math.abs(v - 100) <= 10 ? 100 : v;
	}

	private static int particleValue(JsonObject f, String key, int max) {
		return HudConfig.number(f, key, 100, 0, max);
	}

	/** Whether the player changed this particle's amount or size. */
	private static boolean particleChanged(JsonObject f, String id) {
		return particleValue(f, id, pl.aerion.mod.features.ParticleEditor.MAX) != 100
				|| particleValue(f, pl.aerion.mod.features.ParticleEditor.SIZE + id, pl.aerion.mod.features.ParticleEditor.MAX_SIZE) != 100;
	}

	/** A particle's name: the mod's own for common ones, else its id with spaces. */
	static String particleName(String id) {
		String path = id.substring(id.indexOf(':') + 1);
		String own = Lang.get("aerion.particle." + path);
		if (own != null) return own;
		String s = path.replace('_', ' ');
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	// --- waypoints ---------------------------------------------------------------------------
	/** Windows of the computer in the world: hanging them, laying them out, settings and keys. */
	private void mirrorsPage() {
		HudConfig cfg = AerionClient.hud();
		JsonObject f = cfg.feature("mirrors");
		beginCard(null);
		toggle(Lang.tr("aerion.mirrors.enable"), HudConfig.bool(f, "enabled", false), v -> f.addProperty("enabled", v));
		// Others' windows can be turned off whether or not this player hangs any.
		toggle(Lang.tr("aerion.opt.mirrors.others"), !"0".equals(HudConfig.opt(f, "others", "1")), v -> setOption(f, "others", v ? "1" : "0"));
		endCard();
		var player = Minecraft.getInstance().player;
		if (player != null) {
			String hang = Lang.tr("aerion.mirrors.hangButton"), arrange = Lang.tr("aerion.mirrors.arrange");
			String hide = Lang.tr(pl.aerion.screens.client.Mirrors.hidden() ? "aerion.mirrors.show" : "aerion.mirrors.hide");
			int bx = x, hw = Math.round(Txt.width(hang, TEXT)) + 20, aw = Math.round(Txt.width(arrange, TEXT)) + 20;
			button(bx, y, hw, 15, hang, true, () -> {
				f.addProperty("enabled", true);
				touch();
				Page.go(new pl.aerion.mod.mirror.MirrorsPage());
			});
			button(bx + hw + 6, y, aw, 15, arrange, false, pl.aerion.screens.client.Mirrors::arrange);
			button(bx + hw + aw + 12, y, Math.round(Txt.width(hide, TEXT)) + 20, 15, hide, false, pl.aerion.screens.client.Mirrors::toggleHidden);
			y += 19;
			List<pl.aerion.screens.client.Mirrors.Panel> panels = pl.aerion.screens.client.Mirrors.all();
			if (panels.isEmpty()) {
				note(Lang.tr("aerion.mirrors.empty"));
			} else {
				beginCard(Lang.tr("aerion.mirrors.panels"));
				for (pl.aerion.screens.client.Mirrors.Panel p : new ArrayList<>(panels)) mirrorRow(p);
				endCard();
				if (panels.stream().anyMatch(p -> p.shared)) note(Lang.tr(pl.aerion.screens.client.ScreenShare.supported() ? "aerion.share.ok" : "aerion.share.unsupported"));
				if (panels.stream().anyMatch(p -> p.shared)) whoWatches(player.getName().getString());
			}
		}
		beginCard(Lang.tr("aerion.sec.settings"));
		for (Option o : OPTIONS.get("mirrors")) option(f, o, "mirrors");
		endCard();
		beginCard(Lang.tr("aerion.nav.keys"));
		keyRow(Lang.tr("key.aerion.mirrors"), Features.key("mirrors"));
		keyRow(Lang.tr("key.aerion.mirrorGrab"), Features.key("mirrorGrab"));
		keyRow(Lang.tr("key.aerion.mirrorType"), Features.key("mirrorType"));
		keyRow(Lang.tr("key.aerion.mirrorArrange"), Features.key("mirrorArrange"));
		keyRow(Lang.tr("key.aerion.mirrorHide"), Features.key("mirrorHide"));
		endCard();
		note(Lang.tr("aerion.mirrors.keys"));
	}

	/** Who may see the shared windows on this server: everyone, or the players ticked. */
	private void whoWatches(String self) {
		var allow = pl.aerion.screens.client.Mirrors.allow();
		beginCard(Lang.tr("aerion.share.who"));
		choiceRow(Lang.tr("aerion.share.whoLabel"), new String[] {"all", "list"}, new String[] {Lang.tr("aerion.share.everyone"), Lang.tr("aerion.share.chosen")},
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
			if (names.isEmpty()) note(Lang.tr("aerion.share.nobody"));
			for (String n : names) {
				boolean on = allow.names().stream().anyMatch(a -> a.equalsIgnoreCase(n));
				beginRow("allow:" + n);
				Txt.draw(g, ellipsize(n, colW - 140), x, y + ROW / 2f, TEXT, text);
				String label = Lang.tr(on ? "aerion.share.may" : "aerion.share.mayNot");
				int w = Math.round(Txt.width(label, SMALL)) + 14;
				smallButton(x + colW - w, y + 2, w, ROW - 4, label, on, () -> {
					List<String> next = new ArrayList<>(allow.names());
					if (on) next.removeIf(a -> a.equalsIgnoreCase(n));
					else next.add(n);
					pl.aerion.screens.client.Mirrors.setAllow(false, next);
				});
				y += ROW;
				endRow();
			}
			// Anyone by name, also players not here now.
			textRow("allowAdd", Lang.tr("aerion.share.add"), "", Lang.tr("aerion.share.addHint"), typed -> {
				String n = typed.trim();
				if (n.matches("[A-Za-z0-9_]{1,16}") && allow.names().stream().noneMatch(a -> a.equalsIgnoreCase(n))) {
					List<String> next = new ArrayList<>(allow.names());
					next.add(n);
					pl.aerion.screens.client.Mirrors.setAllow(false, next);
				}
			});
			// The server checks names only: on servers without account checks a name proves nothing.
			note(Lang.tr("aerion.share.offline"));
		}
		endCard();
	}

	private void mirrorRow(pl.aerion.screens.client.Mirrors.Panel p) {
		beginRow("mirror" + System.identityHashCode(p));
		String remove = Lang.tr("aerion.mirrors.remove"), shape = Lang.tr(p.curved ? "aerion.choice.curve" : "aerion.choice.straight");
		String pin = Lang.tr("aerion.mirrors.pin");
		int rw = Math.round(Txt.width(remove, SMALL)) + 12, sw = Math.round(Txt.width(shape, SMALL)) + 12, pw = Math.round(Txt.width(pin, SMALL)) + 12;
		int bx = x + colW - rw;
		smallButton(bx, y + 2, rw, ROW - 4, remove, false, () -> pl.aerion.screens.client.Mirrors.remove(p));
		bx -= sw + 3;
		smallButton(bx, y + 2, sw, ROW - 4, shape, false, () -> {
			p.curved = !p.curved;
			pl.aerion.screens.client.Mirrors.save();
		});
		bx -= pw + 3;
		smallButton(bx, y + 2, pw, ROW - 4, pin, p.pinned, () -> pl.aerion.screens.client.Mirrors.togglePin(p));
		// Shared with the players nearby (on a server with the Aerion Screens mod).
		String share = Lang.tr(p.shared ? "aerion.share.on" : "aerion.share.off");
		int shw = Math.round(Txt.width(share, SMALL)) + 12;
		bx -= shw + 3;
		smallButton(bx, y + 2, shw, ROW - 4, share, p.shared, () -> pl.aerion.screens.client.Mirrors.toggleShare(p));
		bx -= 19;
		smallButton(bx, y + 2, 16, ROW - 4, "+", false, () -> pl.aerion.screens.client.Mirrors.resize(p, 1.15f));
		bx -= 19;
		smallButton(bx, y + 2, 16, ROW - 4, "-", false, () -> pl.aerion.screens.client.Mirrors.resize(p, 1 / 1.15f));
		Txt.draw(g, ellipsize(p.title, bx - x - 8), x, y + ROW / 2f, TEXT, text);
		y += ROW;
		endRow();
	}

	private void waypointsPage() {
		HudConfig cfg = AerionClient.hud();
		JsonObject f = cfg.feature("waypoints");
		beginCard(null);
		toggle(Lang.tr("aerion.waypoint.show"), HudConfig.bool(f, "enabled", false), v -> f.addProperty("enabled", v));
		if (HudConfig.bool(f, "enabled", false) && MixinGate.skipped().contains("waypoints")) restartHint(true);
		for (Option o : List.of(Option.select("labels", "aim", "aim", "always"), Option.toggle("beam", true), Option.toggle("distance", true), Option.toggle("minimap", true), Option.toggle("death", true), Option.toggle("nether", true), Option.number("scale", 100, 40, 300))) {
			option(f, o, "waypoints");
		}
		endCard();
		var player = Minecraft.getInstance().player;
		if (player == null) return;
		String add = Lang.tr("aerion.waypoint.add"), open = Lang.tr("aerion.map.open");
		int addW = Math.round(Txt.width(add, TEXT)) + 20;
		button(x, y, addW, 15, add, true, () -> {
			f.addProperty("enabled", true);
			touch();
			naming = Waypoints.addHere(Lang.tr("aerion.waypoint.default"));
			namingFresh = true;
		});
		button(x + addW + 6, y, Math.round(Txt.width(open, TEXT)) + 20, 15, open, false, () -> Page.go(new MapPage()));
		y += 19;
		List<Waypoints.Point> points = Waypoints.all();
		if (points.isEmpty()) {
			note(Lang.tr("aerion.waypoint.empty"));
			return;
		}
		// Nearest first; points in other dimensions after them.
		String here = Waypoints.dimension(player);
		List<Waypoints.Point> sorted = new ArrayList<>(points);
		sorted.sort(java.util.Comparator.comparingDouble(w -> {
			double[] at = Waypoints.position(w, here);
			return at == null ? Double.MAX_VALUE : player.distanceToSqr(at[0] + 0.5, at[1], at[2] + 0.5);
		}));
		beginCard(null);
		for (Waypoints.Point w : sorted) waypointRow(w, player);
		endCard();
	}

	private void waypointRow(Waypoints.Point w, net.minecraft.client.player.LocalPlayer player) {
		String id = "wp" + System.identityHashCode(w);
		beginRow(id);
		int rowY = y, right = x + colW;
		Draw.control(g, x, rowY + 3, 10, 10, 2, line, Waypoints.color(w));
		hit(x, rowY + 2, 10, 12, f -> expanded = id.equals(expanded) ? null : id, false);
		boolean editing = naming == w;
		String shown = editing ? w.name + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : w.name;
		Txt.draw(g, ellipsize(shown, colW - 156), x + 15, rowY + ROW / 2f, TEXT, w.enabled ? text : muted);
		hit(x + 15, rowY, colW - 156, ROW, f -> naming = w, false);
		double[] at = Waypoints.position(w, Waypoints.dimension(player));
		String where = at != null
				? Math.round(Math.sqrt(player.distanceToSqr(at[0] + 0.5, at[1], at[2] + 0.5))) + " m"
				: Lang.tr("aerion.waypoint.otherDim");
		Txt.draw(g, where, right - 52 - Txt.width(where, SMALL), rowY + ROW / 2f, SMALL, muted);
		iconButton(right - 47, rowY + 1, 14, "settings", () -> expanded = id.equals(expanded) ? null : id);
		iconButton(right - 31, rowY + 1, 14, w.enabled ? "freelook" : "hide", () -> {
			w.enabled = !w.enabled;
			Waypoints.save();
		});
		iconButton(right - 15, rowY + 1, 14, "close", () -> Waypoints.remove(w));
		y += ROW;
		endRow();
		if (!id.equals(expanded)) return;
		color(id, Lang.tr("aerion.waypoint.color"), new String[] {}, new String[] {}, w.color, v -> w.color = v);
		textRow(id + "x", "X", String.valueOf(w.x), "0", v -> setCoord(w, 0, v));
		textRow(id + "y", "Y", String.valueOf(w.y), "64", v -> setCoord(w, 1, v));
		textRow(id + "z", "Z", String.valueOf(w.z), "0", v -> setCoord(w, 2, v));
		String share = Lang.tr("aerion.waypoint.share"), map = Lang.tr("aerion.waypoint.onMap"), here = Lang.tr("aerion.waypoint.moveHere");
		int bx = x;
		for (String[] b : new String[][] {{"share", share}, {"map", map}, {"here", here}}) {
			int bw = Math.round(Txt.width(b[1], SMALL)) + 14;
			smallButton(bx, y, bw, 13, b[1], false, () -> {
				switch (b[0]) {
					case "share" -> Waypoints.share(w);
					case "map" -> Page.go(new MapPage(w.x, w.z));
					default -> {
						w.x = player.getBlockX();
						w.y = player.getBlockY();
						w.z = player.getBlockZ();
						w.dimension = Waypoints.dimension(player);
						Waypoints.save();
					}
				}
			});
			bx += bw + 4;
		}
		y += 19;
	}

	/** A coordinate typed into a waypoint's field; anything but a whole number is ignored. */
	private static void setCoord(Waypoints.Point w, int axis, String v) {
		try {
			int n = Math.max(-30_000_000, Math.min(30_000_000, Integer.parseInt(v.strip())));
			if (axis == 0) w.x = n;
			else if (axis == 1) w.y = n;
			else w.z = n;
			Waypoints.save();
		} catch (NumberFormatException e) {
			// Not a number: the old value stays.
		}
	}

	// --- keys --------------------------------------------------------------------------------
	private void keyTab() {
		KeyMapping k = Features.key(detail);
		if (k == null) {
			note(Lang.tr("aerion.key.none.feature"));
			return;
		}
		String label = switch (detail) {
			case "zoom", "freelook", "perspective", "fovKey" -> Lang.tr("aerion.key.hold");
			case "toggleSprint" -> Lang.tr("aerion.key.sprint");
			case "toggleSneak" -> Lang.tr("aerion.key.sneak");
			default -> Lang.tr("aerion.key.toggle");
		};
		beginCard(null);
		// The stopwatch's start key first: it is the one used while playing.
		if (detail.equals("stopwatch")) {
			keyRow(Lang.tr("key.aerion.stopwatch"), Features.key("stopwatchStart"));
			keyRow(Lang.tr("key.aerion.stopwatchMode"), Features.key("stopwatchMode"));
		}
		keyRow(label, k);
		if (detail.equals("fullbright")) {
			keyRow(Lang.tr("aerion.key.brighter"), Features.key("fullbrightUp"));
			keyRow(Lang.tr("aerion.key.darker"), Features.key("fullbrightDown"));
		}
		endCard();
		note(Lang.tr("aerion.hint.keys"));
	}

	private void keysPage() {
		keyboard();
		if (pickedKey != null) {
			List<KeyMapping> on = KeyBoard.byKey().getOrDefault(pickedKey, List.of());
			beginCard(Lang.tr("aerion.key.onKey").replace("{}", keyName(pickedKey)));
			if (on.isEmpty()) note(Lang.tr("aerion.key.free"));
			for (KeyMapping k : on) keyRow(Component.translatable(k.getName()).getString(), k);
			endCard();
			return;
		}
		beginCard(null);
		keyRow(Lang.tr("aerion.key.menu"), Features.key("menu"));
		keyRow(Lang.tr("key.aerion.quickSearch"), Features.key("quickSearch"));
		endCard();
		beginCard(Lang.tr("aerion.key.features"));
		keyRow(Lang.tr("aerion.feature.zoom"), Features.key("zoom"));
		keyRow(Lang.tr("aerion.feature.freelook"), Features.key("freelook"));
		keyRow(Lang.tr("aerion.feature.fullbright"), Features.key("fullbright"));
		keyRow(Lang.tr("aerion.feature.fullbright") + ": " + Lang.tr("aerion.key.brighter"), Features.key("fullbrightUp"));
		keyRow(Lang.tr("aerion.feature.fullbright") + ": " + Lang.tr("aerion.key.darker"), Features.key("fullbrightDown"));
		keyRow(Lang.tr("aerion.feature.fovLock"), Features.key("fovLock"));
		keyRow(Lang.tr("aerion.feature.hitboxes"), Features.key("hitboxes"));
		keyRow(Lang.tr("aerion.feature.overlays"), Features.key("overlays"));
		keyRow(Lang.tr("aerion.nav.sounds"), Features.key("sounds"));
		keyRow(Lang.tr("aerion.feature.crosshair"), Features.key("crosshair"));
		keyRow(Lang.tr("aerion.feature.hurtCam"), Features.key("hurtCam"));
		keyRow(Lang.tr("aerion.feature.lightLevels"), Features.key("lightLevels"));
		keyRow(Lang.tr("aerion.feature.blockOutline"), Features.key("blockOutline"));
		keyRow(Lang.tr("aerion.feature.chat"), Features.key("chat"));
		keyRow(Lang.tr("aerion.feature.perspective"), Features.key("perspective"));
		keyRow(Lang.tr("aerion.feature.fovKey"), Features.key("fovKey"));
		keyRow(Lang.tr("aerion.feature.worldLook"), Features.key("worldLook"));
		keyRow(Lang.tr("aerion.feature.hitColor"), Features.key("hitColor"));
		keyRow(Lang.tr("aerion.feature.screens"), Features.key("screens"));
		keyRow(Lang.tr("aerion.feature.packSets"), Features.key("packSets"));
		keyRow(Lang.tr("aerion.feature.chunkBorders"), Features.key("chunkBorders"));
		keyRow(Lang.tr("aerion.feature.ownName"), Features.key("ownName"));
		keyRow(Lang.tr("aerion.feature.tntTimer"), Features.key("tntTimer"));
		keyRow(Lang.tr("aerion.feature.streamer"), Features.key("streamer"));
		keyRow(Lang.tr("aerion.feature.wheel"), Features.key("wheel"));
		keyRow(Lang.tr("aerion.feature.shulkerPreview"), Features.key("shulkerPreview"));
		keyRow(Lang.tr("key.aerion.stopwatch"), Features.key("stopwatchStart"));
		keyRow(Lang.tr("key.aerion.mirrors"), Features.key("mirrors"));
		keyRow(Lang.tr("key.aerion.mirrorGrab"), Features.key("mirrorGrab"));
		keyRow(Lang.tr("key.aerion.mirrorType"), Features.key("mirrorType"));
		keyRow(Lang.tr("aerion.waypoint.add"), Features.key("waypointAdd"));
		keyRow(Lang.tr("aerion.map.title"), Features.key("map"));
		keyRow(Lang.tr("key.aerion.profile"), Features.key("profile"));
		keyRow(Lang.tr("aerion.key.sprint"), Features.key("toggleSprint"));
		keyRow(Lang.tr("aerion.key.sneak"), Features.key("toggleSneak"));
		endCard();
		beginCard(Lang.tr("aerion.key.modules"));
		for (String id : Features.MODULE_IDS) keyRow(Lang.tr("aerion.module." + id), Features.key(id));
		endCard();
	}

	/** Hotkeys: each a key, a command or message, sent at once or put into the chat, and remove. */
	private void hotkeysBody() {
		beginCard(null);
		List<pl.aerion.mod.features.CommandKeys.Bind> list = pl.aerion.mod.features.CommandKeys.binds();
		for (int i = 0; i < list.size(); i++) {
			pl.aerion.mod.features.CommandKeys.Bind b = list.get(i);
			String field = "cmd:" + i;
			beginRow(field);
			int keyW = Math.min(86, colW / 4), bh = ROW - 3;
			boolean listening = capturingCmd == b;
			String keyLabel = listening ? Lang.tr("aerion.key.press") : b.key.isEmpty() ? Lang.tr("aerion.cmd.setKey") : keyName(b.key);
			button(x, y + 1, keyW, bh, ellipsize(keyLabel, keyW - 6, SMALL), listening, () -> {
				commitField();
				capturing = null;
				capturingCmd = b;
			});
			String mode = Lang.tr(b.send ? "aerion.cmd.send" : "aerion.cmd.toChat");
			int modeW = Math.round(Math.max(Txt.width(Lang.tr("aerion.cmd.send"), SMALL), Txt.width(Lang.tr("aerion.cmd.toChat"), SMALL))) + 12;
			int right = x + colW, closeX = right - bh, modeX = closeX - 3 - modeW;
			int fx = x + keyW + 4, fw = modeX - 4 - fx;
			boolean typing = field.equals(fieldKey), over = inside(fx, y + 1, fw, bh);
			Draw.control(g, fx, y + 1, fw, bh, 3, typing ? accent : over ? track : line, typing ? tile : control);
			String shown = typing ? fieldText + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : b.text;
			boolean empty = !typing && b.text.isEmpty();
			Txt.draw(g, ellipsize(empty ? "/spawn" : shown, fw - 10), fx + 5, y + 1 + bh / 2f, SMALL, empty ? muted : text);
			hit(fx, y + 1, fw, bh, f -> {
				capturingCmd = null;
				fieldKey = field;
				fieldText = b.text;
				fieldDone = v -> {
					b.text = pl.aerion.mod.features.CommandKeys.clean(v);
					pl.aerion.mod.features.CommandKeys.save();
				};
			}, false);
			smallButton(modeX, y + 2, modeW, bh - 2, mode, b.send, () -> {
				b.send = !b.send;
				pl.aerion.mod.features.CommandKeys.save();
			});
			iconButton(closeX, y + 1, bh, "close", () -> {
				if (field.equals(fieldKey)) fieldKey = null;
				if (capturingCmd == b) capturingCmd = null;
				pl.aerion.mod.features.CommandKeys.remove(b);
			});
			y += ROW;
			// Where it works: everywhere, or only on one server (switched with the server joined now).
			String here = Profiles.server();
			boolean limited = b.server != null && !b.server.isEmpty();
			String where = limited ? Lang.tr("aerion.cmd.onlyOn").replace("{}", b.server) : Lang.tr("aerion.cmd.everywhere");
			int ww = Math.round(Txt.width(ellipsize(where, colW - keyW - 10, SMALL), SMALL)) + 12;
			boolean canChange = limited || here != null;
			smallButton(x + keyW + 4, y, ww, 11, ellipsize(where, colW - keyW - 10, SMALL), limited, () -> {
				if (b.server != null && !b.server.isEmpty()) b.server = "";
				else if (here != null) b.server = here;
				pl.aerion.mod.features.CommandKeys.save();
			});
			if (!canChange) Txt.draw(g, Lang.tr("aerion.cmd.joinToLimit"), x + keyW + 10 + ww, y + 6, SMALL, muted);
			y += 14;
			// The key's other actions run too.
			if (!b.key.isEmpty()) {
				for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
					// F3 combinations and spectator keys don't fire on their own: no clash.
					if (!other.isUnbound() && other.saveString().equals(b.key) && KeyBoard.context(other).equals("game")) {
						Txt.draw(g, Lang.tr("aerion.key.taken").replace("{}", Component.translatable(other.getName()).getString()), x + keyW + 4, y + 3, SMALL, 0xFFFFAA33);
						y += 9;
						break;
					}
				}
			}
			endRow();
		}
		if (list.size() < pl.aerion.mod.features.CommandKeys.MAX) {
			String add = "+ " + Lang.tr("aerion.cmd.add");
			button(x, y, Math.round(Txt.width(add, TEXT)) + 20, 15, add, false, () -> {
				commitField();
				capturingCmd = pl.aerion.mod.features.CommandKeys.add();
			});
			y += 21;
		}
		if (capturingCmd != null) {
			Txt.draw(g, Lang.tr("aerion.cmd.pressKey"), x + 2, y + 2, SMALL, accent);
			y += 11;
		}
		note(Lang.tr("aerion.cmd.hint"));
		endCard();
	}

	/** Saved sets of resource packs: the packs in use now, then each set with Use, Save here, Delete. */
	private void packSetsBody() {
		beginCard(null);
		List<String> now = new ArrayList<>();
		for (String id : pl.aerion.mod.features.PackSets.current()) {
			if (!pl.aerion.mod.features.PackSets.builtIn(id)) now.add(pl.aerion.mod.features.PackSets.title(id));
		}
		java.util.Collections.reverse(now);
		String nowText = now.isEmpty() ? Lang.tr("aerion.packSets.onlyGame") : String.join(", ", now);
		Txt.draw(g, ellipsize(Lang.tr("aerion.packSets.now").replace("{}", nowText), colW - 4, SMALL), x + 2, y + 6, SMALL, muted);
		y += 16;
		List<pl.aerion.mod.features.PackSets.Set> list = pl.aerion.mod.features.PackSets.sets();
		for (int i = 0; i < list.size(); i++) {
			pl.aerion.mod.features.PackSets.Set set = list.get(i);
			String field = "packSet:" + i;
			beginRow(field);
			int bh = ROW - 3, right = x + colW, closeX = right - bh, saveX = closeX - 2 - bh;
			boolean active = pl.aerion.mod.features.PackSets.isCurrent(set);
			String use = Lang.tr(active ? "aerion.packSets.active" : "aerion.packSets.apply");
			int useW = Math.round(Math.max(Txt.width(Lang.tr("aerion.packSets.apply"), SMALL), Txt.width(Lang.tr("aerion.packSets.active"), SMALL))) + 14;
			int useX = saveX - 4 - useW, fw = useX - 4 - x;
			boolean typing = field.equals(fieldKey), over = inside(x, y + 1, fw, bh);
			Draw.control(g, x, y + 1, fw, bh, 3, typing ? accent : over ? track : line, typing ? tile : control);
			String shown = typing ? fieldText + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : set.name;
			Txt.draw(g, ellipsize(shown, fw - 10), x + 5, y + 1 + bh / 2f, SMALL, text);
			hit(x, y + 1, fw, bh, f -> {
				fieldKey = field;
				fieldText = set.name;
				fieldDone = v -> {
					String name = v.strip();
					if (!name.isEmpty()) set.name = name.length() > 32 ? name.substring(0, 32) : name;
					pl.aerion.mod.features.PackSets.save();
				};
			}, false);
			button(useX, y + 1, useW, bh, use, active, () -> {
				commitField();
				if (!pl.aerion.mod.features.PackSets.isCurrent(set)) pl.aerion.mod.features.PackSets.apply(set);
			});
			iconButton(saveX, y + 1, bh, "check", () -> {
				commitField();
				pl.aerion.mod.features.PackSets.update(set);
			});
			iconButton(closeX, y + 1, bh, "close", () -> {
				if (field.equals(fieldKey)) fieldKey = null;
				pl.aerion.mod.features.PackSets.remove(set);
			});
			y += ROW;
			// Which packs the set holds, newest on top as in the game's list.
			List<String> names = new ArrayList<>();
			for (String id : set.packs) if (!pl.aerion.mod.features.PackSets.builtIn(id)) names.add(pl.aerion.mod.features.PackSets.title(id));
			java.util.Collections.reverse(names);
			int missing = pl.aerion.mod.features.PackSets.missing(set);
			String holds = (names.isEmpty() ? Lang.tr("aerion.packSets.onlyGame") : String.join(", ", names))
					+ (missing > 0 ? "  \u00b7  " + Lang.tr("aerion.packSets.missing").replace("{}", String.valueOf(missing)) : "");
			Txt.draw(g, ellipsize(holds, colW - 8, SMALL), x + 4, y + 3, SMALL, missing > 0 ? 0xFFFFAA33 : muted);
			y += 12;
			endRow();
		}
		if (list.isEmpty()) {
			note(Lang.tr("aerion.packSets.empty"));
		}
		if (list.size() < pl.aerion.mod.features.PackSets.MAX) {
			String add = "+ " + Lang.tr("aerion.packSets.save");
			button(x, y, Math.round(Txt.width(add, TEXT)) + 20, 15, add, false, () -> {
				commitField();
				pl.aerion.mod.features.PackSets.saveCurrent();
			});
			y += 21;
		}
		String packsButton = Lang.tr("aerion.packSets.open");
		button(x, y, Math.round(Txt.width(packsButton, TEXT)) + 20, 15, packsButton, false, () -> {
			commitField();
			Minecraft mc = Minecraft.getInstance();
			// The game's own packs screen; closing it comes back here.
			pl.aerion.mod.platform.Game.setScreen(new net.minecraft.client.gui.screens.packs.PackSelectionScreen(mc.getResourcePackRepository(), repo -> {
				mc.options.updateResourcePacks(repo);
				pl.aerion.mod.platform.Game.setScreen(new pl.aerion.mod.platform.EditorScreen(this, null));
			}, mc.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
		});
		y += 21;
		keyRow(Lang.tr("aerion.packSets.key"), Features.key("packSets"));
		note(Lang.tr("aerion.packSets.hint"));
		endCard();
	}

	/** A key's name as the game shows it. */
	private static String keyName(String key) {
		return InputConstants.getKey(key).getDisplayName().getString();
	}

	/**
	 * The keyboard and mouse as in the launcher: bound keys in the accent, keys whose actions clash
	 * in red. Clicking a key lists its actions; while a binding waits, clicking a key binds it.
	 */
	private void keyboard() {
		Map<String, List<KeyMapping>> byKey = KeyBoard.byKey();
		int u = Math.max(10, (int) ((colW - 2) / KeyBoard.WIDTH));
		int top = y + 2, left = x + Math.max(0, (colW - Math.round(u * KeyBoard.WIDTH)) / 2);
		int conflicts = 0;
		for (List<KeyMapping> l : byKey.values()) if (KeyBoard.clashes(l)) conflicts++;
		keyBlock(KeyBoard.MAIN, left, top, u, byKey);
		keyBlock(KeyBoard.NAV, left + Math.round(15.5f * u), top, u, byKey);
		y = top + 6 * u + u / 4 + 4;
		String mouse = Lang.tr("aerion.key.mouse");
		Txt.draw(g, mouse, left, y + u / 2f, SMALL, muted);
		float mx = left + Txt.width(mouse, SMALL) + 6;
		for (KeyBoard.Cap c : KeyBoard.MOUSE) {
			keyCap(c, Math.round(mx), y, Math.round(c.w() * u) - 1, u - 1, byKey);
			mx += c.w() * u;
		}
		String status = conflicts > 0 ? Lang.tr("aerion.key.conflicts").replace("{}", String.valueOf(conflicts)) : Lang.tr("aerion.key.noConflicts");
		Txt.draw(g, status, mx + 8, y + u / 2f, SMALL, conflicts > 0 ? 0xFFFF6B6B : muted);
		if (pickedKey != null) {
			String all = Lang.tr("aerion.key.showAll");
			int w = Math.round(Txt.width(all, SMALL)) + 12;
			smallButton(x + colW - w, y, w, u - 1, all, false, () -> pickedKey = null);
		}
		y += u + 6;
		if (capturing != null) {
			Txt.draw(g, Lang.tr("aerion.key.pressFor").replace("{}", Component.translatable(capturing.getName()).getString()), x + 2, y + 4, SMALL, accent);
			y += 11;
		}
	}

	private void keyBlock(List<List<KeyBoard.Cap>> rows, int left, int top, int u, Map<String, List<KeyMapping>> byKey) {
		for (int r = 0; r < rows.size(); r++) {
			float cx = left;
			int cy = top + r * u + (r > 0 ? u / 4 : 0);
			for (KeyBoard.Cap c : rows.get(r)) {
				if (c.name() != null) keyCap(c, Math.round(cx), cy, Math.round(c.w() * u) - 1, u - 1, byKey);
				cx += c.w() * u;
			}
		}
	}

	private void keyCap(KeyBoard.Cap c, int cx, int cy, int w, int h, Map<String, List<KeyMapping>> byKey) {
		List<KeyMapping> on = byKey.get(c.name());
		boolean clash = KeyBoard.clashes(on), bound = on != null && !on.isEmpty(), over = inside(cx, cy, w, h);
		int red = 0xFFE5484D;
		int fill = clash ? Colors.mix(control, red, 0.45f) : bound ? Colors.mix(control, accent, 0.45f) : over ? track : control;
		int edge = clash ? red : bound || over ? accent : line;
		Draw.control(g, cx, cy, w, h, 2, edge, fill);
		if (c.name().equals(pickedKey)) Draw.outline(g, cx - 1, cy - 1, w + 2, h + 2, text);
		float size = Math.min(SMALL, h * 0.42f);
		String label = c.label();
		if (Txt.width(label, size) > w - 2) label = label.substring(0, Math.min(2, label.length()));
		Txt.center(g, label, cx + w / 2f, cy + h / 2f, size, bound || clash ? text : muted);
		if (clash && on != null) Txt.draw(g, String.valueOf(on.size()), cx + w - 5, cy + 3, 5f, text);
		hit(cx, cy, w, h, f -> {
			if (capturingCmd != null) {
				bindCommand(InputConstants.getKey(c.name()));
				capturingCmd = null;
			} else if (capturing != null) {
				bind(InputConstants.getKey(c.name()));
				capturing = null;
			} else {
				pickedKey = c.name().equals(pickedKey) ? null : c.name();
				scroll = 0;
			}
		}, false);
	}

	private void keyRow(String label, KeyMapping k) {
		if (k == null) return;
		beginRow("key:" + label);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		int bx = controlX(), w = x + colW - bx - 15;
		boolean listening = capturing == k;
		if (k.isUnbound() && !listening) {
			// An empty slot stays quiet, so the bound keys stand out in the list.
			boolean over = inside(bx, y + 1, w, ROW - 3);
			Draw.control(g, bx, y + 1, w, ROW - 3, 3, over ? track : control, over ? control : tile);
			Txt.center(g, Lang.tr("aerion.key.none"), bx + w / 2f, y + 1 + (ROW - 3) / 2f, SMALL, muted);
			hit(bx, y + 1, w, ROW - 3, f -> capturing = k, false);
		} else {
			String shown = listening ? Lang.tr("aerion.key.press") : k.getTranslatedKeyMessage().getString();
			button(bx, y + 1, w, ROW - 3, shown, listening, () -> capturing = k);
			iconButton(bx + w + 2, y + 1, ROW - 3, "close", () -> {
				capturing = k;
				bind(InputConstants.UNKNOWN);
				capturing = null;
			});
		}
		y += ROW;
		if (!k.isUnbound()) {
			for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
				if (other != k && other.same(k) && KeyBoard.context(other).equals(KeyBoard.context(k))) {
					String who = Component.translatable(other.getName()).getString();
					Txt.draw(g, ellipsize(Lang.tr("aerion.key.taken").replace("{}", who), x + colW - bx, SMALL), bx, y + 3, SMALL, 0xFFFFAA33);
					y += 9;
					break;
				}
			}
		}
		endRow();
	}

	// --- controls ----------------------------------------------------------------------------
	/** Room kept free at the end of rows for the arrow that restores a shared value. */
	private int reserve;

	private int controlX() {
		return x + Math.min(112, colW * 45 / 100);
	}

	private int controlW() {
		return x + colW - controlX() - reserve;
	}

	private void hit(int hx, int hy, int w, int h, DoubleConsumer action, boolean slider) {
		hits.add(new Hit(hx, hy, w, h, action, slider, clipping, viewTop, viewBottom));
	}

	private boolean inside(int cx, int cy, int w, int h) {
		if (clipping && (mouseY < viewTop || mouseY >= viewBottom)) return false;
		return mouseX >= cx && mouseY >= cy && mouseX < cx + w && mouseY < cy + h;
	}

	/** A control's fill: the accent when chosen (as in the sidebar), lighter under the pointer. */
	private int body(boolean on, boolean over) {
		return on ? (over ? Colors.mix(accent, 0xFFFFFFFF, 0.08f) : accent) : over ? track : control;
	}

	private void button(int bx, int by, int w, int h, String label, boolean on, Runnable action) {
		boolean over = inside(bx, by, w, h);
		if (on) block(bx, by, w, h, body(true, over));
		else Draw.rounded(g, bx, by, w, h, 3, body(false, over));
		Txt.center(g, label, bx + w / 2f, by + h / 2f, TEXT, on ? accentText : text);
		hit(bx, by, w, h, f -> action.run(), false);
	}

	/**
	 * The launcher's own shape: a solid block with a darker lower edge (main buttons, the open
	 * section's icon tile).
	 */
	private void block(int bx, int by, int w, int h, int color) {
		Draw.rounded(g, bx, by, w, h, 3, Colors.mix(color, 0xFF000000, 0.22f));
		Draw.rounded(g, bx, by, w, h - 2, 3, color);
	}

	private void smallButton(int bx, int by, int w, int h, String label, boolean on, Runnable action) {
		boolean over = inside(bx, by, w, h);
		Draw.rounded(g, bx, by, w, h, 3, body(on, over));
		Txt.center(g, label, bx + w / 2f, by + h / 2f, SMALL, on ? accentText : over ? text : muted);
		hit(bx, by, w, h, f -> action.run(), false);
	}

	private void iconButton(int bx, int by, int size, String icon, Runnable action) {
		boolean over = inside(bx, by, size, size);
		if (over) Draw.rounded(g, bx, by, size, size, 3, control);
		Icons.draw(g, icon, bx + 2, by + 2, size - 4, over ? text : muted);
		hit(bx, by, size, size, f -> action.run(), false);
	}

	private float ease(String key, float target) {
		float v = eased.getOrDefault(key, target);
		v += (target - v) * Math.min(1f, dt * 16f);
		if (Math.abs(target - v) < 0.01f) v = target;
		eased.put(key, v);
		return v;
	}

	/** Like {@link #ease}, but jumps straight to the target when animations are off. */
	private float glide(String key, float target) {
		if (!animationsOn()) {
			eased.put(key, target);
			return target;
		}
		return ease(key, target);
	}

	/** How far an opening (a section, a drop-down) has unfolded, 0..1; closed, it starts again from 0. */
	private float unfold(String key, boolean open) {
		if (!open) {
			eased.put("unfold" + key, 0f);
			return 0f;
		}
		return glide("unfold" + key, 1f);
	}

	private void switchAt(String key, int sx, int sy, boolean on) {
		float t = ease("sw" + key, on ? 1 : 0);
		// Even sizes, so both round ends and the knob's margin come out alike at any scale.
		Draw.rounded(g, sx, sy, 20, 10, 5, Colors.mix(track, accent, t));
		Draw.rounded(g, sx + 1 + Math.round(10 * t), sy + 1, 8, 8, 4, Colors.mix(muted, accentText, t));
	}

	/** Heights of groups last frame, so a group's surface can be drawn before its rows. */
	private final Map<String, Integer> cards = new HashMap<>();
	/** Set while a group is open: its rows sit flush on its surface, split by hairlines. */
	private boolean inCard, foldCard;
	private String cardKey;
	private int cardStart, cardRows, cardSeq;
	private static final int CARD_PAD = 2;

	/**
	 * A group of settings: a quiet heading, then one surface that holds the group's rows (inside an
	 * open section, the section's heading stands for it).
	 */
	private void beginCard(String title) {
		// Inside an open section the section's card holds every group: no card of its own.
		if (foldCard) return;
		if (inCard) closeCard();
		openCard(title);
		if (title != null && !inFold) {
			// The group's name at the top of its card, as a section's, a hairline under it.
			Txt.Display.draw(g, title, x, y + 9, 6.5f, text);
			y += 18;
			Draw.hline(g, x - ROW_IN, y, colW + 2 * ROW_IN, Colors.mix(tile, text, 0.07f));
			y += 1;
			cardTop = y;
		}
	}

	private void openCard(String title) {
		cardKey = section + ":" + detail + ":" + liveTab + ":" + title + ":" + cardSeq++;
		cardStart = y;
		Integer h = cards.get(cardKey);
		// Its first frame has no height yet: the rows show without the surface for one frame.
		if (h != null && y + h >= viewTop - 40) Draw.rounded(g, x, y, colW, h, 5, tile);
		x += ROW_IN;
		colW -= 2 * ROW_IN;
		y += CARD_PAD;
		cardTop = y;
		cardRows = 0;
		inCard = true;
	}

	private void endCard() {
		if (foldCard) return;
		if (!inCard) {
			y += 6;
			return;
		}
		closeCard();
	}

	private void closeCard() {
		inCard = false;
		x -= ROW_IN;
		colW += 2 * ROW_IN;
		if (y == cardTop && !foldCard) {
			// Nothing in it: no surface.
			y = cardStart;
			cards.remove(cardKey);
			return;
		}
		y += CARD_PAD;
		cards.put(cardKey, y - cardStart);
		y += 9;
	}

	/** Heights of setting panels last frame, so a panel can be drawn before its contents. */
	private final Map<String, Integer> rows = new HashMap<>();
	/** The rows drawn so far in this frame. */
	private final java.util.Set<String> rowsDrawn = new java.util.HashSet<>();
	private String rowKey;
	private int rowTop;

	/**
	 * One setting. In a group: flush on the group's surface, a hairline above all but the first,
	 * lighter under the pointer. On its own: on a panel of its own.
	 */
	private void beginRow(String key) {
		rowKey = section + ":" + detail + ":" + sub + ":" + key;
		// Two rows may read the same ("Size" of each hand): each has its own height and motion.
		String name = rowKey;
		for (int n = 2; !rowsDrawn.add(rowKey); n++) rowKey = name + "#" + n;
		rowTop = y;
		int h = rows.getOrDefault(rowKey, ROW + 2 * ROW_PAD);
		if (flashRow != null && (key.equals(flashRow) || key.endsWith(":" + flashRow))) {
			if (flashScroll) {
				scroll = Math.max(0, y - (viewTop + 2 - scroll) - 30);
				flashScroll = false;
			}
			float age = (System.nanoTime() - flashAt) / 1e9f, a = age < 1.4f ? 1f : Math.max(0f, 1f - (age - 1.4f) / 0.8f);
			int fx = inCard ? x - ROW_IN + 1 : x, fw = inCard ? colW + 2 * ROW_IN - 2 : colW;
			if (a > 0) Draw.control(g, fx, y, fw, h, 3, Colors.alpha(accent, Math.round(0xFF * a)), 0);
		}
		if (inCard) {
			if (cardRows++ > 0) Draw.hline(g, x, y, colW, Colors.mix(tile, text, 0.07f));
			float glow = ease("row" + rowKey, inside(x - ROW_IN, y, colW + 2 * ROW_IN, h) ? 1 : 0);
			if (glow > 0.02f) Draw.rounded(g, x - ROW_IN + 2, y + 1, colW + 2 * ROW_IN - 4, h - 1, 3, Colors.alpha(control, Math.round(0xFF * glow)));
		} else {
			boolean over = inside(x, y, colW, h);
			Draw.rounded(g, x, y, colW, h, 4, Colors.mix(tile, control, ease("row" + rowKey, over ? 1 : 0)));
			x += ROW_IN;
			colW -= 2 * ROW_IN;
		}
		y += ROW_PAD;
	}

	private void endRow() {
		y += ROW_PAD;
		rows.put(rowKey, y - rowTop);
		if (inCard) return;
		x -= ROW_IN;
		colW += 2 * ROW_IN;
		y += 3;
	}

	/** What is picked among choices: lifted, not coloured (the accent is for actions). */
	private int picked() {
		return Colors.mix(control, text, 0.16f);
	}

	/** The small accent mark at the left of the open row in a list. */
	private void openMark(int mx, int my, int h) {
		Draw.rounded(g, mx, my + 4, 2, h - 8, 1, accent);
	}

	/**
	 * "Starts working after a restart", with a button that restarts the game straight back into
	 * this world or server when the launcher can bring it back.
	 */
	private void restartHint(boolean small) {
		if (small) note(Lang.tr("aerion.hint.restart"));
		else description(Lang.tr("aerion.hint.restart"));
		if (!AerionClient.canRelaunch()) return;
		String label = Lang.tr("aerion.hint.restartNow");
		int w = Math.min(colW, (int) Txt.width(label, TEXT) + 20);
		button(x, y, w, 16, label, true, () -> {
			close();
			AerionClient.restartAndReturn();
		});
		y += 22;
	}

	/** A module's description: readable text, a little apart from the settings under it. */
	private void description(String s) {
		y += 1;
		// Wrapped by the small size's widths, with room for the slightly larger letters.
		for (String row : wrap(s, colW - 16)) {
			Txt.draw(g, row, x + 2, y + 5, 7.5f, Colors.mix(muted, text, 0.45f));
			y += 11;
		}
		y += 6;
	}

	private void note(String s) {
		if (inCard) y += 2;
		for (String row : wrap(s, colW)) {
			Txt.draw(g, row, x, y + 5, SMALL, muted);
			y += 10;
		}
		y += 3;
	}

	private static List<String> wrap(String s, int width) {
		return wrap(s, width, SMALL);
	}

	/** Lines of at most `width` in text of `size`; a word longer than a line is cut where it fits. */
	private static List<String> wrap(String s, int width, float size) {
		List<String> rows = new ArrayList<>();
		StringBuilder row = new StringBuilder();
		for (String word : s.split(" ")) {
			String next = row.isEmpty() ? word : row + " " + word;
			if (Txt.width(next, size) > width && !row.isEmpty()) {
				rows.add(row.toString());
				row = new StringBuilder(word);
				while (row.length() > 1 && Txt.width(row.toString(), size) > width) {
					int cut = row.length() - 1;
					while (cut > 1 && Txt.width(row.substring(0, cut), size) > width) cut--;
					rows.add(row.substring(0, cut));
					row.delete(0, cut);
				}
			} else {
				row = new StringBuilder(next);
			}
		}
		if (!row.isEmpty()) rows.add(row.toString());
		return rows;
	}

	private void toggle(String label, boolean on, Consumer<Boolean> set) {
		beginRow(label);
		int w = colW - reserve;
		// A label too long for a narrow column takes two lines instead of running under the switch.
		String[] lines = twoLines(label, w - 28, TEXT);
		int extra = lines.length > 1 ? 9 : 0;
		if (lines.length > 1) {
			Txt.draw(g, lines[0], x, y + ROW / 2f - 4, TEXT, text);
			Txt.draw(g, lines[1], x, y + ROW / 2f + 6, TEXT, text);
		} else {
			Txt.draw(g, lines[0], x, y + ROW / 2f, TEXT, text);
		}
		int mid = y + extra / 2;
		switchAt(rowKey, x + w - 20, mid + 3, on);
		hit(x - ROW_IN, y - ROW_PAD, w + 2 * ROW_IN, ROW + extra + 2 * ROW_PAD, f -> {
			set.accept(!on);
			touch();
		}, false);
		y += ROW + extra;
		endRow();
	}

	/**
	 * A small arrow that puts a slider back to its default value; faint and inactive while the value
	 * already is the default.
	 */
	private void resetButton(int px, int py, boolean changed, Runnable reset) {
		boolean over = changed && inside(px, py, 12, 12);
		if (over) Draw.rounded(g, px, py, 12, 12, 2, control);
		Icons.draw(g, "undo", px + 2, py + 2, 8, over ? text : changed ? muted : Colors.alpha(muted, 0x40));
		if (changed) hit(px, py, 12, 12, f -> {
			reset.run();
			touch();
		}, false);
	}

	/** Value slider; the number sits on the bar, the reset arrow after it. */
	private void slider(String label, int value, int def, int min, int max, int step, String unit, Consumer<Integer> set) {
		beginRow(label);
		int bx = controlX(), w = controlW() - 44, ty = y + ROW / 2 - 1;
		Txt.draw(g, ellipsize(label, bx - x - 6), x, y + ROW / 2f, TEXT, text);
		// The fill and knob glide to a new value (but follow the pointer while dragged); the knob
		// grows a little under the pointer.
		float f = (float) (Math.max(min, Math.min(max, value)) - min) / Math.max(1, max - min);
		boolean held = sliding != null && sliding.x == bx && sliding.y == y, over = held || inside(bx, y, w, ROW);
		if (held) eased.put("slide" + rowKey, f);
		else f = glide("slide" + rowKey, f);
		float grow = glide("knob" + rowKey, over ? 1 : 0);
		Draw.slider(g, bx, ty, w, 3, f, 7 + 2 * grow, track, accent, Colors.mix(accent, 0xFFFFFFFF, grow));
		// The number can be typed: a click on it opens a small field, Enter keeps it (within the
		// slider's range), Esc drops it.
		String numKey = "num:" + rowKey;
		boolean typing = numKey.equals(fieldKey);
		int nx = bx + w + 3, nw = 28;
		if (typing) {
			Draw.control(g, nx, y + 2, nw, ROW - 4, 3, accent, tile);
			String typed = tail(fieldText + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), nw - 4, SMALL);
			Txt.draw(g, typed, nx + nw - 2 - Txt.width(typed, SMALL), y + ROW / 2f, SMALL, text);
		} else {
			String shown = value + unit;
			boolean overNum = inside(nx, y + 2, nw, ROW - 4);
			if (overNum) Draw.rounded(g, nx, y + 2, nw, ROW - 4, 3, control);
			Txt.draw(g, shown, bx + w + 30 - Txt.width(shown, SMALL), y + ROW / 2f, SMALL, overNum ? text : muted);
		}
		hit(nx, y + 2, nw, ROW - 4, fr -> {
			fieldKey = numKey;
			fieldText = String.valueOf(value);
			fieldDone = typed -> {
				String digits = typed.replaceAll("[^0-9-]", "");
				try {
					int v = Integer.parseInt(digits);
					set.accept(Math.max(min, Math.min(max, v)));
					touch();
				} catch (NumberFormatException ignored) {
					// Nothing usable typed: the value stays.
				}
			};
		}, false);
		hit(bx, y, w, ROW, fr -> {
			int v = min + Math.round((float) (fr * (max - min)) / step) * step;
			set.accept(Math.max(min, Math.min(max, v)));
			touch();
		}, true);
		resetButton(bx + w + 32, y + (ROW - 12) / 2, value != def, () -> set.accept(def));
		y += ROW;
		endRow();
	}

	/** Mutually exclusive buttons on the label's row, or under it when they don't fit. */
	private void choice(String label, String[] values, String[] labels, String current, Consumer<String> set) {
		choice(label, values, labels, current, false, set);
	}

	/** `stacked`: the name on its own line and the choices across the whole row, even when they would fit beside it. */
	private void choice(String label, String[] values, String[] labels, String current, boolean stacked, Consumer<String> set) {
		float widest = 0;
		for (String l : labels) widest = Math.max(widest, Txt.width(l, SMALL));
		if (widest + 8 > (float) (colW - reserve) / values.length) {
			dropdown(label, values, labels, current, set);
		} else if (stacked || widest + 8 > (float) controlW() / values.length) {
			beginRow(label);
			Txt.draw(g, label, x, y + 6, TEXT, text);
			y += 13;
			segments(x, colW - reserve, values, labels, current, set);
			y += ROW - 4;
			endRow();
		} else {
			choiceRow(label, values, labels, current, set);
		}
	}

	/**
	 * Too many choices for one strip (e.g. a quick wheel slot): a drop-down showing the chosen one;
	 * a click opens the list under it, picking closes it.
	 */
	private void dropdown(String label, String[] values, String[] labels, String current, Consumer<String> set) {
		String id = "drop:" + label;
		boolean open = id.equals(expanded);
		beginRow(id);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		int bx = controlX(), bw = controlW(), bh = ROW - 4, by = y + 2;
		String shown = current;
		for (int i = 0; i < values.length; i++) if (values[i].equals(current)) shown = labels[i];
		boolean over = inside(bx, by, bw, bh);
		Draw.rounded(g, bx, by, bw, bh, 3, open || over ? Colors.mix(control, text, 0.08f) : control);
		Txt.draw(g, ellipsize(shown, bw - 22, SMALL), bx + 7, by + bh / 2f, SMALL, text);
		// A small arrow: down when closed, up when open.
		int ax = bx + bw - 12, ay = by + bh / 2;
		dropArrow(ax, ay, open);
		hit(bx, by, bw, bh, f -> expanded = open ? null : id, false);
		y += ROW;
		float unfolded = unfold(id, open);
		if (open) {
			int ih = ROW - 5, full = values.length * ih + 4, cut = Math.round(full * unfolded), top = y - 1;
			// It unfolds downwards: drawn whole, cut at what has opened so far.
			g.scissor(bx - 1, top, bx + bw + 1, top + cut);
			Draw.rounded(g, bx, y - 1, bw, full, 3, Colors.alpha(control, 0xF0));
			int iy = y + 1;
			for (int i = 0; i < values.length; i++) {
				String v = values[i];
				boolean on = v.equals(current), hover = inside(bx + 2, iy, bw - 4, ih);
				if (on || hover) Draw.rounded(g, bx + 2, iy, bw - 4, ih, 2, on ? picked() : Colors.mix(control, text, 0.08f));
				Txt.draw(g, labels[i], bx + 7, iy + ih / 2f, SMALL, on || hover ? text : muted);
				hit(bx + 2, iy, bw - 4, ih, f -> {
					set.accept(v);
					touch();
					expanded = null;
				}, false);
				iy += ih;
			}
			g.endScissor();
			y = top + cut + 4;
		}
		endRow();
	}

	/**
	 * Several choices at once from one drop-down, kept as "a|b" (in the order offered): a click
	 * ticks or unticks one and the list stays open; the last one can't be unticked.
	 */
	private void multiDropdown(String label, String[] values, String[] labels, String current, Consumer<String> set) {
		String id = "drop:" + label;
		boolean open = id.equals(expanded);
		List<String> on = new ArrayList<>(List.of(current.split("\\|")));
		beginRow(id);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		int bx = controlX(), bw = controlW(), bh = ROW - 4, by = y + 2;
		StringBuilder shown = new StringBuilder();
		for (int i = 0; i < values.length; i++) if (on.contains(values[i])) shown.append(shown.isEmpty() ? "" : "  ").append(labels[i]);
		if (shown.isEmpty()) shown.append(current);
		boolean over = inside(bx, by, bw, bh);
		Draw.rounded(g, bx, by, bw, bh, 3, open || over ? Colors.mix(control, text, 0.08f) : control);
		Txt.draw(g, ellipsize(shown.toString(), bw - 22, SMALL), bx + 7, by + bh / 2f, SMALL, text);
		dropArrow(bx + bw - 12, by + bh / 2, open);
		hit(bx, by, bw, bh, f -> expanded = open ? null : id, false);
		y += ROW;
		float unfolded = unfold(id, open);
		if (open) {
			int ih = ROW - 5, full = values.length * ih + 4, cut = Math.round(full * unfolded), top = y - 1;
			g.scissor(bx - 1, top, bx + bw + 1, top + cut);
			Draw.rounded(g, bx, y - 1, bw, full, 3, Colors.alpha(control, 0xF0));
			int iy = y + 1;
			for (int i = 0; i < values.length; i++) {
				String v = values[i];
				boolean ticked = on.contains(v), hover = inside(bx + 2, iy, bw - 4, ih);
				if (hover) Draw.rounded(g, bx + 2, iy, bw - 4, ih, 2, Colors.mix(control, text, 0.08f));
				Draw.rounded(g, bx + 6, iy + ih / 2 - 3, 7, 7, 2, ticked ? accent : track);
				if (ticked) Icons.draw(g, "check", bx + 6.5f, iy + ih / 2f - 2.5f, 6, accentText);
				Txt.draw(g, labels[i], bx + 18, iy + ih / 2f, SMALL, ticked || hover ? text : muted);
				hit(bx + 2, iy, bw - 4, ih, f -> {
					List<String> next = new ArrayList<>();
					for (String w : values) if (w.equals(v) ? !ticked : on.contains(w)) next.add(w);
					if (!next.isEmpty()) set.accept(String.join("|", next));
					touch();
				}, false);
				iy += ih;
			}
			g.endScissor();
			y = top + cut + 4;
		}
		endRow();
	}

	/**
	 * Several situations picked from one drop-down (stored as "combat,lowHealth"): a click on one
	 * ticks or unticks it and the list stays open; the first row (`none`: "always" or "never")
	 * clears them.
	 */
	private void situations(String label, String none, String[] values, String current, Consumer<String> set) {
		String id = "drop:" + label;
		boolean open = id.equals(expanded);
		List<String> on = Situations.picked(current);
		beginRow(id);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		int bx = controlX(), bw = controlW(), bh = ROW - 4, by = y + 2;
		String shown = on.isEmpty() ? Lang.tr("aerion.choice." + none) : Lang.tr("aerion.choice." + on.get(0)) + (on.size() > 1 ? " +" + (on.size() - 1) : "");
		boolean over = inside(bx, by, bw, bh);
		Draw.rounded(g, bx, by, bw, bh, 3, open || over ? Colors.mix(control, text, 0.08f) : control);
		Txt.draw(g, ellipsize(shown, bw - 22, SMALL), bx + 7, by + bh / 2f, SMALL, text);
		int ax = bx + bw - 12, ay = by + bh / 2;
		dropArrow(ax, ay, open);
		hit(bx, by, bw, bh, f -> expanded = open ? null : id, false);
		y += ROW;
		float unfolded = unfold(id, open);
		if (open) {
			int ih = ROW - 5, count = values.length + 1, full = count * ih + 4, cut = Math.round(full * unfolded), top = y - 1;
			g.scissor(bx - 1, top, bx + bw + 1, top + cut);
			Draw.rounded(g, bx, y - 1, bw, full, 3, Colors.alpha(control, 0xF0));
			int iy = y + 1;
			for (int i = 0; i < count; i++) {
				String v = i == 0 ? none : values[i - 1];
				boolean ticked = i == 0 ? on.isEmpty() : on.contains(v), hover = inside(bx + 2, iy, bw - 4, ih);
				if (hover) Draw.rounded(g, bx + 2, iy, bw - 4, ih, 2, Colors.mix(control, text, 0.08f));
				// A tick box: filled with the accent when picked.
				int cb = ih - 5, cx = bx + 6, cy = iy + (ih - cb) / 2;
				Draw.rounded(g, cx, cy, cb, cb, 2, ticked ? accent : Colors.mix(control, text, 0.18f));
				if (ticked) Icons.draw(g, "check", cx + 0.5f, cy + 0.5f, cb - 1, accentText);
				Txt.draw(g, Lang.tr("aerion.choice." + v), cx + cb + 6, iy + ih / 2f, SMALL, ticked || hover ? text : muted);
				hit(bx + 2, iy, bw - 4, ih, f -> {
					List<String> next = new ArrayList<>(on);
					if (v.equals(none)) next.clear();
					else if (!next.remove(v)) next.add(v);
					set.accept(next.isEmpty() ? none : String.join(",", next));
					touch();
				}, false);
				iy += ih;
			}
			g.endScissor();
			y = top + cut + 4;
		}
		endRow();
	}

	private void choiceRow(String label, String[] values, String[] labels, String current, Consumer<String> set) {
		beginRow(label);
		Txt.draw(g, label, x, y + ROW / 2f, TEXT, text);
		y += 2;
		segments(controlX(), controlW(), values, labels, current, set);
		y += ROW - 2;
		endRow();
	}

	private void segments(int sx, int width, String[] values, String[] labels, String current, Consumer<String> set) {
		int n = values.length, h = ROW - 4;
		Draw.rounded(g, sx, y, width, h, 3, control);
		// The picked part's lift slides over to a newly picked one.
		int pick = -1;
		for (int i = 0; i < n; i++) if (values[i].equals(current)) pick = i;
		if (pick >= 0) {
			float at = glide("seg" + rowKey + "@" + sx, pick);
			int l = Math.round(sx + at * width / n), r = Math.round(sx + (at + 1) * width / n);
			Draw.rounded(g, l + 1, y + 1, r - l - 2, h - 2, 2, picked());
		}
		for (int i = 0; i < n; i++) {
			String v = values[i];
			// Edges from the whole width, so strips of 3 and 4 parts end at the same place.
			int cx = sx + i * width / n, w = sx + (i + 1) * width / n - cx;
			boolean on = v.equals(current), over = inside(cx, y, w, h);
			// The chosen part is lifted, not filled with the accent: it is a choice, not an action.
			if (!on && over) Draw.rounded(g, cx + 1, y + 1, w - 2, h - 2, 2, Colors.mix(control, text, 0.06f));
			Txt.center(g, labels[i], cx + w / 2f, y + h / 2f, SMALL, on || over ? text : muted);
			hit(cx, y, w, h, f -> {
				set.accept(v);
				touch();
			}, false);
		}
	}

	/** Named choices, chroma, and a custom colour whose picker opens on demand. */
	private void color(String id, String label, String[] words, String[] wordLabels, String current, Consumer<String> set) {
		color(id, label, words, wordLabels, current, true, set);
	}

	private void color(String id, String label, String[] words, String[] wordLabels, String current, boolean withChroma, Consumer<String> set) {
		beginRow("color:" + id);
		boolean open = id.equals(expanded);
		boolean custom = current != null && current.startsWith("#");
		boolean chroma = Chroma.VALUE.equals(current);
		// On the row: a swatch of what is set and its name; a click opens the choices under it.
		String shown = custom ? colorName(Theme.color(current, 0xFFFFFFFF)) : chroma ? Lang.tr("aerion.style.chroma") : current;
		for (int i = 0; i < words.length; i++) if (words[i].equals(current)) shown = wordLabels[i];
		int bx = controlX(), bw = controlW(), bh = ROW - 4, by = y + 2;
		Txt.draw(g, ellipsize(label, bx - x - 6), x, y + ROW / 2f, TEXT, text);
		boolean over = inside(bx, by, bw, bh);
		Draw.rounded(g, bx, by, bw, bh, 3, open || over ? Colors.mix(control, text, 0.08f) : control);
		swatch(bx + 3, by + 2, bh - 4, bh - 4, current, chroma, custom);
		Txt.draw(g, ellipsize(shown, bw - bh - 16, SMALL), bx + bh + 3, by + bh / 2f, SMALL, text);
		int ax = bx + bw - 9, ay = by + bh / 2;
		dropArrow(ax, ay, open);
		hit(bx, by, bw, bh, f -> expanded = open ? null : id, false);
		y += ROW;
		if (open) {
			// The choices: named ones, chroma, and the custom colour with its picker.
			int cx = controlX(), cy = y + 1, ch = ROW - 5, right = x + colW - reserve;
			for (int i = 0; i < words.length; i++) {
				String v = words[i];
				int w = Math.round(Txt.width(wordLabels[i], SMALL)) + 10;
				if (cx + w > right && cx > controlX()) {
					cx = controlX();
					cy += ch + 2;
				}
				smallButton(cx, cy, w, ch, wordLabels[i], v.equals(current), () -> {
					set.accept(v);
					touch();
					expanded = null;
				});
				cx += w + 2;
			}
			if (withChroma) {
				String chromaLabel = Lang.tr("aerion.style.chroma");
				int cw = Math.round(Txt.width(chromaLabel, SMALL)) + 10;
				if (cx + cw > right && cx > controlX()) {
					cx = controlX();
					cy += ch + 2;
				}
				smallButton(cx, cy, cw, ch, "", chroma, () -> {
					set.accept(Chroma.VALUE);
					touch();
					expanded = null;
				});
				// The word itself shows what chroma does.
				float pen = cx + 5;
				for (int cp : chromaLabel.codePoints().toArray()) {
					String c = new String(Character.toChars(cp));
					Txt.draw(g, c, pen, cy + ch / 2f, SMALL, Chroma.color(-pen / 60f + 8f, Chroma.DEFAULT_SPEED));
					pen += Txt.width(c, SMALL);
				}
				cx += cw + 2;
			}
			String word = Lang.tr("aerion.style.custom");
			int w = Math.round(Txt.width(custom ? word + " " + current : word, SMALL)) + 10;
			if (cx + w > right && cx > controlX()) {
				cx = controlX();
				cy += ch + 2;
			}
			smallButton(cx, cy, w, ch, custom ? word + " " + current : word, custom, () -> {
				if (!custom) {
					set.accept("#ffffff");
					touch();
				}
			});
			y = cy + ch + 4;
			if (custom) picker(id, current, set);
		}
		endRow();
	}

	/** A colour's everyday name (red, light blue…), so a row reads without the code. */
	private static String colorName(int argb) {
		float[] hsv = Colors.toHsv(argb);
		String key;
		if (hsv[1] < 0.15f) key = hsv[2] > 0.85f ? "white" : hsv[2] < 0.2f ? "black" : "gray";
		else if (hsv[2] < 0.15f) key = "black";
		else {
			float h = hsv[0] * 360f;
			key = h < 15 ? "red" : h < 40 ? "orange" : h < 70 ? "yellow" : h < 165 ? "green" : h < 195 ? "cyan" : h < 255 ? "blue" : h < 290 ? "purple" : h < 340 ? "pink" : "red";
		}
		return Lang.tr("aerion.color." + key);
	}

	/** A small square of a colour value: the colour, chroma's rainbow, the theme's two colours, or empty for none. */
	/** A drop-down's arrow: down when closed, up when open (the launcher's chevron icons). */
	private void dropArrow(int ax, int ay, boolean open) {
		Icons.draw(g, open ? "chevronUp" : "chevronDown", ax - 3.5f, ay - 4f, 8, muted);
	}

	private void swatch(int sx, int sy, int w, int h, String value, boolean chroma, boolean custom) {
		if (custom) {
			Draw.control(g, sx, sy, w, h, 2, 0x60000000, Theme.color(value, 0xFFFFFFFF));
		} else if (chroma) {
			for (int i = 0; i < w; i++) g.fill(sx + i, sy, sx + i + 1, sy + h, Chroma.color(-i / 6f, Chroma.DEFAULT_SPEED));
		} else if ("accent".equals(value)) {
			Draw.rounded(g, sx, sy, w, h, 2, accent);
		} else if ("vanilla".equals(value)) {
			Draw.vanillaBox(g, sx, sy, w, h, 1f);
		} else if ("theme".equals(value)) {
			// Follows the launcher's theme: its palette mark in the theme's accent.
			Icons.draw(g, "look", sx - 0.5f, sy - 0.5f, Math.max(w, h) + 1, accent);
		} else {
			// None: an empty frame with a slash.
			Draw.outline(g, sx, sy, w, h, muted);
			for (int i = 1; i < Math.min(w, h) - 1; i++) g.fill(sx + w - 1 - i, sy + i, sx + w - i, sy + i + 1, muted);
		}
	}

	/** Saturation and brightness square, hue bar, preview, colour code and ready colours. */
	private void picker(String id, String current, Consumer<String> set) {
		int color = Theme.color(current, 0xFFFFFFFF);
		float[] kept = pickers.get(id);
		if (kept == null || (Colors.hsv(kept[0], kept[1], kept[2]) & 0xFFFFFF) != (color & 0xFFFFFF)) {
			kept = Colors.toHsv(color);
			pickers.put(id, kept);
		}
		float[] hsv = kept;
		Runnable apply = () -> {
			set.accept(hex(Colors.hsv(hsv[0], hsv[1], hsv[2])));
			touch();
		};
		int sx = controlX(), total = x + colW - sx - reserve, side = 54, w = total - side - 5, h = 56;
		for (int i = 0; i < w; i++) {
			g.gradient(sx + i, y, sx + i + 1, y + h, Colors.hsv(hsv[0], (float) i / Math.max(1, w - 1), 1f), 0xFF000000);
		}
		int mx = sx + Math.round(hsv[1] * (w - 1)), my = y + Math.round((1 - hsv[2]) * (h - 1));
		Draw.outline(g, mx - 1, my - 1, 3, 3, 0xFF000000);
		Draw.rounded(g, mx - 1, my - 1, 3, 3, 1, 0xFFFFFFFF);
		hit(sx, y, w, h, f -> {
			hsv[1] = (float) f;
			hsv[2] = 1f - (float) hitY;
			apply.run();
		}, true);
		// Preview and code on the right.
		int rx = sx + w + 5;
		Draw.rounded(g, rx, y, side, 26, 3, 0xFF000000 | color);
		boolean editing = id.equals(hexRow);
		Draw.control(g, rx, y + 30, side, 14, 2, editing ? accent : line, control);
		String shown = editing ? "#" + hexText + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : current;
		Txt.center(g, shown, rx + side / 2f, y + 37, SMALL, text);
		hit(rx, y + 30, side, 14, f -> {
			hexRow = id;
			hexText = "";
			hexSet = set;
		}, false);
		y += h + 3;
		// Hue.
		for (int i = 0; i < total; i++) g.fill(sx + i, y, sx + i + 1, y + 6, Colors.hsv((float) i / total, 1f, 1f));
		int hx = sx + Math.round(hsv[0] * (total - 1));
		Draw.outline(g, hx - 1, y, 2, 6, 0xFF000000);
		g.fill(hx - 1, y, hx + 1, y + 6, 0xFFFFFFFF);
		hit(sx, y - 1, total, 8, f -> {
			hsv[0] = Math.min(0.999f, (float) f);
			apply.run();
		}, true);
		y += 9;
		int cx = sx;
		for (int c : SWATCHES) {
			String code = hex(c);
			Draw.control(g, cx, y, 11, 11, 2, code.equalsIgnoreCase(current) ? accent : line, c);
			hit(cx, y, 11, 11, f -> {
				set.accept(code);
				touch();
			}, false);
			cx += 13;
		}
		y += 15;
	}

	private static String hex(int argb) {
		return String.format("#%06x", argb & 0xFFFFFF);
	}
}
