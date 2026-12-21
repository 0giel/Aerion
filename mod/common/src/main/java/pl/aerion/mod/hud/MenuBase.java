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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.features.GameMods;
import pl.aerion.mod.features.Waypoints;
import pl.aerion.mod.platform.Gfx;

/** Part of {@link AerionMenu}: The menu's state, its fixed data and the helpers without a page of their own. */
abstract class MenuBase {
	static final int[] SWATCHES = {
		0xFFFFFFFF, 0xFF000000, 0xFFFF5555, 0xFFFFAA33, 0xFFFFE25A, 0xFF55DD77, 0xFF55AAFF, 0xFFB98CFF
	};
	/** Unbounded is wider than Inter, so headings in it are a size smaller. */
	static final float TEXT = 8f, SMALL = 7f, HEADING = 9f;
	static final int ROW = 16, SIDE = 104, GAP = 5;
	/** Space inside a setting's own panel: above and below its row, and on the sides. */
	static final int ROW_PAD = 4, ROW_IN = 8;
	static final String[] FEATURES = {"zoom", "toggleSprint", "toggleSneak", "freelook", "fullbright", "hitboxes", "overlays", "crosshair", "hurtCam", "lightLevels", "blockOutline", "chat", "perspective", "fovKey", "fovLock", "worldLook", "hitColor", "screens", "food", "chunkBorders", "ownName", "tntTimer", "streamer", "shulkerPreview", "mountStats", "quickMove", "effects", "wheel", "hotkeys", "packSets", "backgroundFps", "reconnect", "mapMemory", "badges", "screenshots", "heldItem", "invSearch", "tooltips", "oldAnimations", "itemPhysics", "nameTags", "tabList", "toasts", "clearGlass", "motionBlur", "worldColor", "particles", "fog", "skinLayers"};
	/** What a quick wheel slot can be (Features.WHEEL_ACTIONS). */
	static final String[] W = Features.WHEEL_ACTIONS.toArray(new String[0]);
	static final String[] SOUND_GROUPS = {"all", "recent", "block", "entity", "item", "ambient", "music", "other"};
	static final int WIN_W = 480, WIN_H = 296;
	/** The new layout's window: wider, so a module's settings fit beside the list. */
	static final int WIN_W_NEW = 600;
	/** Narrowest content where the list and the inspector go side by side. */
	static final int SPLIT_MIN = 430;
	/** Settings too wide for the inspector: they open as a page. */
	static final List<String> FULL_PAGE = List.of("hotkeys", "crosshair", "particles", "packSets");

	/** A module setting; `formats` lists {value, label} choices for a text format. */
	/** One setting of a module or feature: a switch, a choice, a slider or a colour. */
	static final class Option {
		final String key, def, unit;
		final String[] choices, labels;
		final int min, max, step;
		final boolean color;

		Option(String key, String def, String[] choices, String[] labels, int min, int max, boolean color, int step, String unit) {
			this.key = key;
			this.def = def;
			this.choices = choices;
			this.labels = labels;
			this.min = min;
			this.max = max;
			this.color = color;
			this.step = step;
			this.unit = unit;
		}

		String key() {
			return key;
		}

		String def() {
			return def;
		}

		String[] choices() {
			return choices;
		}

		String[] labels() {
			return labels;
		}

		int min() {
			return min;
		}

		int max() {
			return max;
		}

		boolean color() {
			return color;
		}

		int step() {
			return step;
		}

		String unit() {
			return unit;
		}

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
	static Option dateFormats() {
		List<String> f = Hud.DATE_FORMATS;
		String[] values = f.toArray(new String[0]), labels = new String[values.length];
		java.time.LocalDate today = java.time.LocalDate.now();
		for (int i = 0; i < values.length; i++) labels[i] = today.format(java.time.format.DateTimeFormatter.ofPattern(values[i]));
		return new Option("dateFormat", values[0], values, labels, 0, 0, false, 1, "");
	}

	static final Map<String, List<Option>> OPTIONS = Map.<String, List<Option>>ofEntries(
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
					Option.select("look", "plain", "plain", "vanilla"), Option.toggle("split", true), Option.toggle("bottles", true))),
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
			Map.entry("menus", List.of(Option.select("layout", "live", "live", "tiles", "cards", "classic"), Option.select("look", "lookTheme", "lookTheme", "lookGlass", "lookSolid", "lookBlocky", "lookNeon"), Option.number("opacity", 85, 50, 100), Option.select("sounds", "soundsSoft", "soundsOff", "soundsSoft", "soundsBlocky"), Option.number("soundVolume", 40, 0, 100), Option.toggle("panel", true), Option.toggle("pause", true), Option.select("remember", "always", "never", "min1", "min5", "always"), Option.toggle("dragHud", true), Option.toggle("onlyUsed", false), Option.toggle("background", true),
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
			Map.entry("mountStats", List.of(Option.toggle("score", true), Option.toggle("beside", false))),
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
			Map.entry("horseStats", List.of(
					Option.toggle("name", true), Option.toggle("score", true), Option.toggle("speed", true), Option.toggle("jump", true),
					Option.toggle("health", true), Option.toggle("strength", true), Option.toggle("bars", true), Option.toggle("colored", true),
					Option.toggle("ridden", true))),
			Map.entry("fpsGraph", List.of(Option.number("width", 100, 50, 200), Option.number("height", 40, 20, 80), Option.toggle("value", true), Option.toggle("low", false), Option.toggle("colored", true),
					Option.number("good", 60, 1, 360), Option.number("bad", 30, 1, 360),
					Option.colour("goodColor", "#55dd77"), Option.colour("fairColor", "#ffe25a"), Option.colour("badColor", "#ff5555"))),
			Map.entry("playerList", List.of(Option.number("max", 10, 1, 50), Option.toggle("ping", true), Option.toggle("dimension", false))),
			Map.entry("toggles", List.of(
					Option.toggle("sprint", true), Option.toggle("sneak", true), Option.toggle("fullbright", true), Option.toggle("freelook", true))));

	/** `clipTop`..`clipBottom`: the scrolled view it was made in (a column of its own may have another). */
	static final class Hit {
		final int x;
		final int y;
		final int w;
		final int h;
		final DoubleConsumer action;
		final boolean slider;
		final boolean clipped;
		final int clipTop;
		final int clipBottom;

		Hit(int x, int y, int w, int h, DoubleConsumer action, boolean slider, boolean clipped, int clipTop, int clipBottom) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
			this.action = action;
			this.slider = slider;
			this.clipped = clipped;
			this.clipTop = clipTop;
			this.clipBottom = clipBottom;
		}

		int x() {
			return x;
		}

		int y() {
			return y;
		}

		int w() {
			return w;
		}

		int h() {
			return h;
		}

		DoubleConsumer action() {
			return action;
		}

		boolean slider() {
			return slider;
		}

		boolean clipped() {
			return clipped;
		}

		int clipTop() {
			return clipTop;
		}

		int clipBottom() {
			return clipBottom;
		}

		boolean contains(double px, double py) {
			return px >= x && py >= y && px < x + w && py < y + h;
		}

		void fire(double px) {
			action.accept(Math.max(0, Math.min(1, (px - x) / Math.max(1, w - 1))));
		}
	
	}

	enum Section { START, HUD, PROFILES, FEATURES, SOUNDS, WAYPOINTS, SCHEMATICS, MIRRORS, KEYS, ADD, GAME, INVENTORY, LOOK, SKINS, CLOUD }

	enum Sub { GENERAL, LOOK, KEY }

	// Kept between openings, so the menu reopens where it was left.
	static Section section = Section.START;

	/** The tile whose settings are shown, or null for the list. */
	String detail;

	Sub sub = Sub.GENERAL;
	/** The colour row with its palette open. */
	String expanded;
	/** The key waiting for its new binding. */
	KeyMapping capturing;
	/** The last key pressed was caught for a binding, so the letter it types belongs to nothing. */
	boolean justBound;
	/** A command waiting for its key (Esc or a left click cancels). */
	pl.aerion.mod.features.CommandKeys.Bind capturingCmd;
	/** The key picked on the keyboard: the list shows only its actions (null = Aerion's keys). */
	static String pickedKey;

	final List<Hit> hits = new ArrayList<>();
	Hit sliding;
	boolean changed, clipping, gameOptionsChanged;
	/** The text field being typed in (its row key), what it holds, and where it goes on Enter. */
	String fieldKey, fieldText = "";
	Consumer<String> fieldDone;
	/** The waypoint whose name is being typed. */
	Waypoints.Point naming;
	/** The first key replaces the suggested name. */
	boolean namingFresh;
	/** Drawing units per GUI pixel: the menu has its own size, whatever the game's GUI scale. */
	float toUnits = 1f;
	int unitsW, unitsH;
	String soundGroup = "all", query = "";
	/** The particle editor's list: which group, and what was searched for. */
	String particleGroup = "all", particleFind = "";
	/** What the particle sliders change: how many there are, or (true) how big each is. */
	boolean particleSizes;
	static final String[] PARTICLE_GROUPS = {"all", "recent", "changed"};
	/** The search over all settings in the sidebar: what is typed, and whether typing goes there. */
	String find = "";
	boolean finding;
	/** Quick search: only a search bar; picking a hit grows it into the full menu on that setting. */
	boolean quick;
	/** The hit picked with the arrows (Enter opens it). */
	int findPick;
	/** A setting opened from the search glows for a moment and is scrolled into view once. */
	String flashRow;
	long flashAt;
	boolean flashScroll;
	/** Vertical position within the control being used, 0 at its top. */
	double hitY;
	/** Picker state per colour row, so the hue survives black and white. */
	final Map<String, float[]> pickers = new HashMap<>();
	String hexRow, hexText = "";
	Consumer<String> hexSet;
	static List<String> allSounds;
	int scroll, contentHeight, viewTop, viewBottom;
	/** The list beside the inspector scrolls on its own; `splitX` is where the inspector starts (-1: no split). */
	int listScroll, listHeight, splitX = -1;
	/** While drawing inside a section: cards don't repeat its heading. */
	boolean inFold;
	int x, y, colW, mouseX, mouseY;
	Gfx g;
	int text, muted, accent, accentText, surface, sidebar, tile, line, control, track;
	/** Eased values of switches and hovers. */
	final Map<String, Float> eased = new HashMap<>();
	int cardTop;
	long lastFrame;
	float dt = 0.016f;

	final long openedAt = System.nanoTime();
	/** The sidebar's highlight slides to the open section; and the page slides in when it changes. */
	float navY = -1, navTargetY = -1;
	String pageKey = "";
	long pageAt;

	/** The look last shown, and the colours it is coming from while it changes (see `lookPalette`). */
	static String shownLook;
	static int[] lookFrom, lookShown;
	static long lookAt;
	static float cornersNow = 1f;

	/**
	 * The menu's colours in a look, from the theme's (`base`: surface, sidebar, tile, control, line,
	 * track, text, muted), then its see-through amount and corner roundness (per mille).
	 */
	static int[] lookPalette(String look, int[] base, int accent) {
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

	boolean openSounded;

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

	boolean fromTitle;
	/** From the title screen's skin button: the window has skins and capes only. */
	boolean titleSkins;
	/** The whole menu from the title screen's "Aerion" button: closing goes back there. */
	boolean titleMenu;
	/** Opened from the HUD layout's button: closing goes back to the layout, not to the game. */
	boolean fromEditor;

	/** When a menu was last closed (0: not yet in this game). */
	static long closedAt;

	/**
	 * The menu as the player opens it: on the page they left, or from the start once the menu
	 * settings' "remember" time has passed since it closed.
	 */
	public static AerionMenu opened() {
		HudConfig cfg = AerionClient.hud();
		String keep = cfg == null ? "always" : HudConfig.opt(cfg.feature("menus"), "remember", "always");
		long limit = switch (keep) {
			case "never" -> 0;
			case "min1" -> 60_000;
			case "min5" -> 300_000;
			default -> Long.MAX_VALUE;
		};
		if (closedAt != 0 && System.currentTimeMillis() - closedAt > limit) {
			section = Section.START;
			liveTab = 0;
			liveWide = false;
			liveSection = null;
		}
		return new AerionMenu();
	}

	/** The whole menu, from the title screen. */
	public static AerionMenu fromTitleMenu() {
		AerionMenu m = opened();
		m.titleMenu = true;
		return m;
	}

	/** From the HUD layout: closing it goes back there. */
	static AerionMenu fromEditor() {
		AerionMenu m = opened();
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

	/** Width of the docked panel, in menu units. */
	static final int DOCK_W = 232;

	/** Docked beside the HUD layout instead of in the middle: one module, changes seen live. */
	boolean docked, dockLeft;
	Runnable onClose;
	int panelX, panelY, panelW, panelH;

	/** One module's settings in a panel at the screen's edge, over the HUD layout. */
	static AerionMenu docked(String module, Runnable onClose) {
		AerionMenu m = new AerionMenu(module);
		m.docked = true;
		m.onClose = onClose;
		return m;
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

	static final java.util.Set<String> FEATURE_SET = java.util.Set.of(FEATURES);

	public static boolean isFeature(String id) {
		return FEATURE_SET.contains(id);
	}

	static JsonObject item(HudConfig cfg, String id) {
		return isFeature(id) ? cfg.feature(id) : cfg.module(id);
	}

	/** Features that work until switched off (as the features themselves read hud.json). */
	static final java.util.Set<String> ON_BY_DEFAULT = java.util.Set.of("zoom", "mountStats", "badges", "sounds", "inventory", "food", "shulkerPreview", "quickMove", "mapMemory", "backgroundFps", "reconnect", "screenshots", "invSearch", "tooltips");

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

	/** Leaving: the panel slides away (the window shrinks and sinks), then `after` runs. */
	long closingAt;
	Runnable afterClose;
	static final float EXIT_NS = 2.2e8f;

	static String name(String id) {
		return Lang.tr((isFeature(id) ? "aerion.feature." : "aerion.module.") + id);
	}

	/** A shorter name for the small switch tiles, where the full one is cut off. */
	static String shortName(String id) {
		String s = Lang.get("aerion.short." + id);
		return s != null ? s : name(id);
	}

	// --- window ------------------------------------------------------------------------------

	/** Whether the last frame showed the live panel, and where its frame was (menu units). */
	Boolean lastPanel;
	int[] lastRect, morphFrom;
	long morphAt;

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

	/** Which cards the grid shows: everything, the HUD's modules or the game's features. Kept between openings. */
	static String cardsKind = "all";
	/** The grid's cards in name order, per kind; made again when the language changes. */
	static final Map<String, List<String>> CARDS_SORTED = new HashMap<>();
	static String cardsLang = "";
	static final java.text.Collator BY_NAME = java.text.Collator.getInstance();
	static final int TOP_BAR = 24, CARD_H = 70;
	static final int ON_GREEN = 0xFF3FB950, OFF_RED = 0xFFE5484D;

	static <T> T[] without(T[] all, int at) {
		T[] out = java.util.Arrays.copyOf(all, all.length - 1);
		System.arraycopy(all, at + 1, out, at, out.length - at);
		return out;
	}

	// --- live layout ---------------------------------------------------------------------------

	/** The live panel's width (menu units) and the height of one of its rows. */
	static final int LIVE_W = 220, LIVE_ROW = 18;
	/** The settings column the panel grows by when a module or feature is opened. */
	static final int LIVE_INSP_W = 240;
	/** The panel's width as it eases between the list alone and the list with settings (-1: not drawn yet). */
	float liveW = -1;
	/** A HUD module dragged beside the live panel, where it was grabbed, and the lines it snaps to (GUI pixels). */
	String hudDrag, hudHover;
	double hudGrabX, hudGrabY, hudPressX, hudPressY;
	boolean hudMoved;
	/** A corner of the open module being pulled (-1: none), and the module as it was then. */
	int hudCorner = -1, hudFixedX, hudFixedY, hudStartW, hudStartH;
	float hudStartScale;
	/** The module whose corner squares were drawn last frame. */
	String handlesOn;
	int guideX = -1, guideY = -1, guiW, guiH;

	/** Whether HUD modules can be dragged beside the open panel (the player's choice, on by default). */
	static boolean dragHud() {
		HudConfig cfg = AerionClient.hud();
		return cfg == null || "1".equals(HudConfig.opt(cfg.feature("menus"), "dragHud", "1"));
	}
	/** The panel's tab: HUD, game, look, more. Kept between openings. */
	static int liveTab;
	/** The live layout widened to the full window by its button (kept between openings). */
	static boolean liveWide;
	/** The panel's rows in groups: the group's name first, then what is in it. */
	static final String[][] HUD_GROUPS = {
		{"info", "text", "fps", "fpsGraph", "ping", "memory", "clock", "session", "server", "speed", "stopwatch", "packs"},
		{"combat", "cps", "keystrokes", "reach", "combo", "armor", "armorWarn", "totems", "totemWarn", "items", "potions", "cooldowns"},
		{"world", "coords", "direction", "minimap", "day", "light", "blockInfo", "horseStats", "death"},
		{"screen", "bossbar", "scoreboard", "chatbox", "title", "actionbar", "playerList", "toggles"}
	};
	static final String[][] GAME_GROUPS = {
		{"view", "zoom", "freelook", "perspective", "fovKey", "fovLock", "crosshair", "hurtCam", "overlays", "heldItem", "oldAnimations", "motionBlur", "worldColor"},
		{"move", "toggleSprint", "toggleSneak"},
		{"light", "fullbright", "lightLevels", "worldLook", "fog", "chunkBorders", "blockOutline", "effects", "particles", "clearGlass", "itemPhysics"},
		{"combat", "hitboxes", "hitColor", "tntTimer", "ownName", "nameTags", "skinLayers"},
		{"chat", "chat", "food", "shulkerPreview", "mountStats", "quickMove", "invSearch", "tooltips", "badges", "tabList", "toasts"},
		{"tools", "wheel", "hotkeys", "packSets", "streamer", "screens", "screenshots", "backgroundFps", "reconnect", "mapMemory"}
	};
	static String[][] hudGroups, gameGroups;
	/** The row under the pointer (marked on the HUD next frame); the open row's height last frame. */
	String liveHover;
	/** Scroll the panel to the open row once (it was opened from the search or another screen). */
	boolean reveal;
	boolean liveLeft;
	float liveSlide = -1;

	/** Groups with everything in `all` that no group names added to the last one. */
	static String[][] complete(String[][] groups, String[] all) {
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

	static void groups() {
		if (hudGroups == null) {
			hudGroups = complete(HUD_GROUPS, Features.MODULE_IDS);
			gameGroups = complete(GAME_GROUPS, FEATURES);
		}
	}

	/** The head shows what the open thing does (the side panel), so the page doesn't repeat it. */
	boolean headDesc;
	final List<String> descLines = new ArrayList<>();

	/** The section opened from the Look or More tab, if any (kept between openings). */
	static Section liveSection;

	/** Width of a section's column in the grown panel: keys and windows need more room. */
	static int sectionWidth(Section s) {
		return s == Section.KEYS || s == Section.MIRRORS || s == Section.ADD ? 330 : 270;
	}

	static String navIcon(Section s) {
		return switch (s) {
			case GAME -> "brush";
			case INVENTORY -> "inventory";
			case LOOK -> "look";
			case PROFILES -> "packs";
			case SOUNDS -> "sounds";
			case WAYPOINTS -> "waypoints";
			case SCHEMATICS -> "schematics";
			case MIRRORS -> "mirrors";
			case KEYS -> "keys";
			case ADD -> "addMods";
			case SKINS -> "skinLayers";
			case CLOUD -> "cloud";
			default -> "settings";
		};
	}

	/** The profile chip's list is unfolded (kept between openings of the menu). */
	static boolean liveProfilesOpen;

	/** When the list last changed (another tab, "only on"): its rows come in one after another. */
	String listKey = "";
	long listAt;
	int listRow;

	/** Groups of the module list folded shut (kept between openings of the menu). */
	static final java.util.Set<String> FOLDED = new java.util.HashSet<>();

	/** What a row shows on the right, worked out at most four times a second (a value that changes faster can't be read anyway). */
	final Map<String, String> values = new HashMap<>();
	long valuesAt;

	// --- start page (new layout) ---------------------------------------------------------------

	/** The switches on the start page: features turned on and off often. */
	static final String[] QUICK = {"fullbright", "hitboxes", "zoom", "streamer", "backgroundFps", "chunkBorders"};

	/** How long ago, in words. */
	static String ago(long at) {
		long min = Math.max(0, (System.currentTimeMillis() - at) / 60_000);
		if (min < 1) return Lang.tr("aerion.ago.now");
		if (min < 60) return Lang.tr("aerion.ago.min").replace("{}", String.valueOf(min));
		long h = min / 60;
		if (h < 24) return Lang.tr("aerion.ago.hour").replace("{}", String.valueOf(h));
		return Lang.tr("aerion.ago.days").replace("{}", String.valueOf(h / 24));
	}

	/** The window's opacity (alpha 0..255) from the "Menu opacity" setting. */
	int glass = 0xFF;

	/** The menu's own look (menus feature, `look`): from the theme, glass, solid, blocky or neon. */
	static String menuLook() {
		return pl.aerion.mod.MenuLook.look();
	}

	/** The menu's see-through amount this frame (mid-way while the look changes), or -1 before the first frame. */
	static int glassBlend = -1;

	static int glass() {
		return glassBlend >= 0 ? glassBlend : glassFor(menuLook());
	}

	static int glassFor(String look) {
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

	/** The module's preview is drawn above the scrolling settings, so it stays in sight. */
	boolean pinned;

	/** The open section's tab, kept between modules and openings. */
	static String tab = "options";
	long tabAt;
	static final int TAB_H = 16;


	/** Height of the sidebar's entries with their headings, and of the player at its foot. */
	static final int NAV_H = 272, FOOT_H = 32;
	boolean navCompact;

	static final String VERSION = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("aerion")
			.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");

	/** A hit of the settings search: what it is, where it lives, and how to get there. */
	static final class Result {
		final String title;
		final String where;
		final Runnable open;
		final String id;
		final String row;

		Result(String title, String where, Runnable open, String id, String row) {
			this.title = title;
			this.where = where;
			this.open = open;
			this.id = id;
			this.row = row;
		}

		String title() {
			return title;
		}

		String where() {
			return where;
		}

		Runnable open() {
			return open;
		}

		String id() {
			return id;
		}

		String row() {
			return row;
		}

		Result(String title, String where, Runnable open, String id) {
			this(title, where, open, id, null);
		}
	
	}

	static String plain(String s) {
		return java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace("ł", "l");
	}

	/** Whether the English name matches too ("fullbright", "full bright"): many know them by it. */
	static boolean inEnglish(String id, String q) {
		String name = Lang.english((isFeature(id) ? "aerion.feature." : "aerion.module.") + id), bare = q.replace(" ", "");
		return plain(id).contains(bare) || name != null && plain(name).replace(" ", "").contains(bare);
	}

	/** Everything that matches: sections, modules, features and the settings inside them. */
	/** The hits for the text last searched: worked out again only when it changes. */
	String resultsFor;
	List<Result> resultsMemo = List.of();

	/** Whether the empty quick search shows what was changed lately (or, before anything was, popular switches). */
	boolean suggestingRecent;

	/** What the sidebar draws over its accent block: the entries' icons and names. */
	final List<Runnable> navTop = new ArrayList<>();

	static String navKey(Section section) {
		return switch (section) {
			case START -> "start";
			case HUD -> "hud";
			case PROFILES -> "profiles";
			case FEATURES -> "features";
			case SOUNDS -> "sounds";
			case WAYPOINTS -> "waypoints";
			case SCHEMATICS -> "schematics";
			case MIRRORS -> "mirrors";
			case KEYS -> "keys";
			case ADD -> "addMods";
			case GAME -> "game";
			case INVENTORY -> "inventory";
			case LOOK -> "look";
			case SKINS -> "skins";
			case CLOUD -> "cloud";
		};
	}

	// --- tiles -------------------------------------------------------------------------------

	/** Which tiles the list shows: all, only the switched-on ones, or only the switched-off ones. */
	static String listFilter = "all";

	// --- adding mods from the game ---------------------------------------------------------------

	/** The list was asked for since the menu opened. */
	boolean addOpen;
	/** The installed ones are shown instead of the search. */
	static boolean addInstalled;
	/** The file whose removal waits for a second click. */
	String removing;
	static final int ADD_ROW = 30;

	static List<String> addKinds() {
		List<String> kinds = new ArrayList<>(List.of(GameMods.MOD, GameMods.PACK));
		if (GameMods.shaders()) kinds.add(GameMods.SHADER);
		return kinds;
	}

	/** `skin`, `cape` or `account`: the open part of the skins page. */
	static String skinTab = "skin";

	static final int SKIN_W = 66, SKIN_H = 100, SKIN_GAP = 6, PREVIEW_W = 104;

	/** How far the preview player is turned (degrees from the front), and whether it wears an elytra. */
	static float previewYaw = 28f;
	static boolean previewElytra = true;
	/** Where a drag over the preview started (NaN: none), and the turn then. */
	float previewGrab = Float.NaN, previewGrabYaw;

	/** A line of the bar under the list: its icon, colour and text. */
	static final class Say {
		final String icon;
		final int color;
		final String text;

		Say(String icon, int color, String text) {
			this.icon = icon;
			this.color = color;
			this.text = text;
		}

		String icon() {
			return icon;
		}

		int color() {
			return color;
		}

		String text() {
			return text;
		}
	}

	static final int WARN = 0xFFF2A33A;

	/** 1234567 as "1.2M", 45300 as "45k". */
	static String downloads(long n) {
		if (n >= 10_000_000) return n / 1_000_000 + "M";
		if (n >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", Math.floor(n / 100_000d) / 10);
		return n >= 1000 ? n / 1000 + "k" : String.valueOf(n);
	}

	/** The mod (or pack, or shader) whose page is open on the add page, from the search or the list. */
	static GameMods.Hit infoHit;
	static GameMods.Item infoItem;
	/** The page's tab: `about`, `gallery` or `versions`. */
	static String infoTab = "about";
	int infoBack;

	static final int INFO_SIDE = 112, INFO_GAP = 12;

	static void openLink(String url) {
		if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) return;
		try {
			pl.aerion.mod.platform.Game.openUri(java.net.URI.create(url));
		} catch (Exception e) {
			// Not an address the system can open: nothing happens.
		}
	}

	// --- the description: laid out once per page and width ---------------------------------------

	/** One thing on a line: a word (with what it looks like) or a picture. */
	static final class Piece {
		final int x;
		final int w;
		final String text;
		final float size;
		final int style;
		final String link;
		final String picture;
		final int h;

		Piece(int x, int w, String text, float size, int style, String link, String picture, int h) {
			this.x = x;
			this.w = w;
			this.text = text;
			this.size = size;
			this.style = style;
			this.link = link;
			this.picture = picture;
			this.h = h;
		}

		int x() {
			return x;
		}

		int w() {
			return w;
		}

		String text() {
			return text;
		}

		float size() {
			return size;
		}

		int style() {
			return style;
		}

		String link() {
			return link;
		}

		String picture() {
			return picture;
		}

		int h() {
			return h;
		}
	}

	static final class PageLine {
		final int y;
		final int h;
		final List<Piece> pieces;
		final boolean rule;
		final int quote;

		PageLine(int y, int h, List<Piece> pieces, boolean rule, int quote) {
			this.y = y;
			this.h = h;
			this.pieces = pieces;
			this.rule = rule;
			this.quote = quote;
		}

		int y() {
			return y;
		}

		int h() {
			return h;
		}

		List<Piece> pieces() {
			return pieces;
		}

		boolean rule() {
			return rule;
		}

		int quote() {
			return quote;
		}
	}

	List<PageLine> pageLines;
	GameMods.Info pageOf;
	int pageW, pageBlocks, pageHeight;

	static final int BODY = 0, BOLD = 1, LINK = 2, HEAD = 3, CODE = 4;

	/** One line when it fits, else split at the space that balances two lines; the second is cut if still too long. */
	static String[] twoLines(String s, int width, float size) {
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

	static String ellipsize(String s, int width) {
		return ellipsize(s, width, TEXT);
	}

	/** The end of a text that fits the width, "…" in front when cut. */
	static String tail(String s, int width, float size) {
		if (Txt.width(s, size) <= width) return s;
		int from = 0;
		while (from < s.length() - 1 && Txt.width("…" + s.substring(from), size) > width) from++;
		return "…" + s.substring(from);
	}

	/** Cut texts by text, width and size: measuring letter by letter every frame adds up. */
	static final Map<String, String> CUT = new HashMap<>();

	/** A heading cut to the width, measured in the heading font it is drawn in. */
	static String heading(String s, int width) {
		if (Txt.Display.width(s, HEADING) <= width) return s;
		String key = s + '\u0000' + width + "\u0000h";
		String cut = CUT.get(key);
		if (cut != null) return cut;
		String t = s;
		while (t.length() > 1 && Txt.Display.width(t + "…", HEADING) > width) t = t.substring(0, t.length() - 1);
		if (CUT.size() > 4000) CUT.clear();
		CUT.put(key, t + "…");
		return t + "…";
	}

	static String ellipsize(String s, int width, float size) {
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

	static boolean gameElement(String id) {
		return List.of("bossbar", "scoreboard", "chatbox", "title", "actionbar").contains(id);
	}

	static final HudConfig SHIPPED = HudConfig.defaults();

	/** A module's value as Aerion ships it (its place and size), found by which module {@code m} is. */
	static int defaultOf(JsonObject m, String key, int fallback) {
		for (var e : AerionClient.hud().modules().entrySet()) {
			if (e.getValue() == m) return HudConfig.num(SHIPPED.module(e.getKey()), key, fallback);
		}
		return fallback;
	}

	static int defaultNumber(Option o) {
		try {
			return Integer.parseInt(o.def);
		} catch (NumberFormatException e) {
			return o.min;
		}
	}

	static JsonObject optionsOf(JsonObject m) {
		return m.get("options") instanceof JsonObject o ? o : new JsonObject();
	}

	static String[] choiceLabels(String[] ids) {
		String[] out = new String[ids.length];
		for (int i = 0; i < ids.length; i++) out[i] = Lang.tr("aerion.choice." + ids[i]);
		return out;
	}

	// --- quick wheel slots ----------------------------------------------------------------------

	/** The slot whose picker is open, and what is typed to narrow it. */
	String wheelPicking;
	String wheelFind = "";
	boolean wheelReveal;

	static String wheelName(String v) {
		return "none".equals(v) ? Lang.tr("aerion.choice.none") : Features.wheelLabel(v);
	}

	static void setOption(JsonObject m, String key, String value) {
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
	final class Look {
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
	static boolean backgroundUses(JsonObject menus, String key) {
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
	static String menusCard(String key) {
		return switch (key) {
			case "layout", "look", "opacity", "sounds", "soundVolume", "panel", "pause", "remember", "dragHud", "onlyUsed" -> "aerionMenu";
			case "hotbar", "tooltips", "chat", "tabList" -> "inTheme";
			default -> "titleScreen";
		};
	}

	/** Made on first use: item stacks cannot be built while the game is still loading. */
	static net.minecraft.world.item.ItemStack[] previewItems;

	static net.minecraft.world.item.ItemStack[] previewItems() {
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

	static final String[] PRESETS = {"default", "minimal", "glass", "neon", "retro", "vanilla"};

	/** What an unset look value means. */
	static final Map<String, String> LOOK_DEFAULTS = Map.ofEntries(
			Map.entry("text", "theme"), Map.entry("background", "theme"), Map.entry("opacity", "55"), Map.entry("border", "none"),
			Map.entry("borderWidth", "1"), Map.entry("radius", "0"), Map.entry("padding", "3"), Map.entry("shadow", "true"),
			Map.entry("align", "left"), Map.entry("font", "smooth"), Map.entry("outline", "false"), Map.entry("gradient", "none"),
			Map.entry("bar", "none"), Map.entry("chromaWave", "false"));

	/** The values a preset sets; everything else it leaves at the default. */
	static Map<String, String> presetValues(String id) {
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
	static void applyPreset(JsonObject st, String id) {
		for (String k : LOOK_DEFAULTS.keySet()) st.remove(k);
		for (var e : presetValues(id).entrySet()) {
			String v = e.getValue();
			if (v.equals("true") || v.equals("false")) st.addProperty(e.getKey(), Boolean.parseBoolean(v));
			else if (v.chars().allMatch(Character::isDigit)) st.addProperty(e.getKey(), Integer.parseInt(v));
			else st.addProperty(e.getKey(), v);
		}
	}

	static boolean usesChroma(Look l) {
		for (String key : new String[] {"text", "background", "border"}) {
			if (Chroma.VALUE.equals(HudConfig.str(l.read(key), key, ""))) return true;
		}
		return false;
	}

	// --- sounds ------------------------------------------------------------------------------

	static List<String> allSounds() {
		if (allSounds == null) {
			List<String> ids = new ArrayList<>();
			for (Identifier id : BuiltInRegistries.SOUND_EVENT.keySet()) ids.add(id.toString());
			java.util.Collections.sort(ids);
			allSounds = ids;
		}
		return allSounds;
	}

	static String groupOf(String id) {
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

	/** A sound path for people: underscores to spaces, dots to separators, first letter capital. */
	static String soundName(String path) {
		String s = path.replace('_', ' ').replace(".", " · ");
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	static void preview(String id) {
		Identifier key = Identifier.tryParse(id);
		if (key != null) BuiltInRegistries.SOUND_EVENT.get(key).ifPresent(sound -> pl.aerion.mod.platform.Game.uiSound(sound, 1f));
	}

	// --- hitboxes of each kind of entity --------------------------------------------------------

	String entityGroup = "near", entityFind = "", entityOpen;
	static final String[] ENTITY_GROUPS = {"near", "all", "changed"};

	static boolean entityChanged(JsonObject f, String id) {
		return HudConfig.opt(f, pl.aerion.mod.features.Hitboxes.SHOW + id, null) != null || HudConfig.opt(f, pl.aerion.mod.features.Hitboxes.COLOR + id, null) != null;
	}

	// --- particle editor -----------------------------------------------------------------------

	// The slider's first half is 0–200 %, where small steps matter; the second goes up to the most.
	static float particleAt(int value, int max) {
		return value <= 200 ? value / 400f : 0.5f + 0.5f * (value - 200) / (max - 200);
	}

	static int particleFrom(float at, int max) {
		if (at > 0.5f) return Math.min(max, 200 + Math.round((at - 0.5f) * 2 * (max - 200) / 50) * 50);
		int v = Math.round(at * 40) * 10;
		// Close to the game's amount snaps to it.
		return Math.abs(v - 100) <= 10 ? 100 : v;
	}

	static int particleValue(JsonObject f, String key, int max) {
		return HudConfig.number(f, key, 100, 0, max);
	}

	/** Whether the player changed this particle's amount or size. */
	static boolean particleChanged(JsonObject f, String id) {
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

	/** A coordinate typed into a waypoint's field; anything but a whole number is ignored. */
	static void setCoord(Waypoints.Point w, int axis, String v) {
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

	/** A key's name as the game shows it. */
	static String keyName(String key) {
		return InputConstants.getKey(key).getDisplayName().getString();
	}

	// --- controls ----------------------------------------------------------------------------

	/** Room kept free at the end of rows for the arrow that restores a shared value. */
	int reserve;

	/** Heights of groups last frame, so a group's surface can be drawn before its rows. */
	final Map<String, Integer> cards = new HashMap<>();
	/** Set while a group is open: its rows sit flush on its surface, split by hairlines. */
	boolean inCard, foldCard;
	String cardKey;
	int cardStart, cardRows, cardSeq;
	static final int CARD_PAD = 2;

	/** Heights of setting panels last frame, so a panel can be drawn before its contents. */
	final Map<String, Integer> rows = new HashMap<>();
	/** The rows drawn so far in this frame. */
	final java.util.Set<String> rowsDrawn = new java.util.HashSet<>();
	String rowKey;
	int rowTop;

	static List<String> wrap(String s, int width) {
		return wrap(s, width, SMALL);
	}

	/** Lines of at most `width` in text of `size`; a word longer than a line is cut where it fits. */
	static List<String> wrap(String s, int width, float size) {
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

	/** A colour's everyday name (red, light blue…), so a row reads without the code. */
	static String colorName(int argb) {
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

	static String hex(int argb) {
		return String.format("#%06x", argb & 0xFFFFFF);
	}

	// --- defined in the layers above, used below them -------------------------------------
	// MenuControls
	abstract void hit(int hx, int hy, int w, int h, DoubleConsumer action, boolean slider);
	abstract boolean inside(int cx, int cy, int w, int h);
	abstract void toggle(String label, boolean on, Consumer<Boolean> set);
	// MenuModulePages
	abstract void filters(int left);
	// MenuPages
	abstract void entityList(JsonObject f);
	abstract void hotkeysBody();
	abstract void keyTab();
	abstract void moduleLook(HudConfig cfg, JsonObject m);
	abstract void packSetsBody();
	abstract void particlesBody(JsonObject f);
	// MenuMods
	abstract void drawPicture(String file, int px, int py, int w, int h, String link);
	// MenuNav
	abstract int navEntry(int nx, int ny, String key, boolean on, String icon, String label, String count, Runnable go);
	abstract int navHead(int nx, int ny, String key);
	abstract int preview(int px, int py, int pw);
	abstract void touch();
	// MenuLayouts
	abstract void mark(int[] b, String id, boolean on);
	// AerionMenu
	abstract void pageBody(int clipL, int clipR, int vTop, int vBottom, int mainX, int mainW, boolean searching, int barX);
	abstract void bind(InputConstants.Key key);
	abstract void bindCommand(InputConstants.Key key);
	public abstract void close();
	abstract boolean contains(double gx, double gy);
	abstract void leave();
	abstract boolean live();
	abstract boolean panelMode();
	abstract boolean panelSection();
	abstract void toLayout();
	abstract void go(Section s, String id);
}
