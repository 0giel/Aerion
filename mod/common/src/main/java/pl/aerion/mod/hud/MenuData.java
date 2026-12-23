package pl.aerion.mod.hud;

import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;
import pl.aerion.mod.features.Features;

/**
 * Bottom layer of {@link AerionMenu}: fixed data the pages read: sizes, the feature list, every
 * module's and feature's options ({@link Option}) and the clickable places ({@link Hit}).
 */
abstract class MenuData {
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
	static final String[] SOUND_GROUPS = {"categories", "all", "recent", "hostile", "friendly", "player", "block", "item", "ambient", "music", "other"};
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
			Map.entry("menus", List.of(Option.select("layout", "live", "live", "tiles", "cards", "classic"), Option.select("look", "lookTheme", "lookTheme", "lookGlass", "lookSolid", "lookBlocky", "lookNeon"), Option.number("opacity", 85, 50, 100), Option.percent("scale", 100, 70, 150, 10), Option.select("openAnim", "pop", "pop", "slide", "none"), Option.percent("animSpeed", 100, 50, 200, 25), Option.select("sounds", "soundsSoft", "soundsOff", "soundsSoft", "soundsBlocky"), Option.number("soundVolume", 40, 0, 100), Option.toggle("panel", true), Option.toggle("pause", true), Option.select("remember", "always", "never", "min1", "min5", "always"), Option.toggle("dragHud", true), Option.toggle("onlyUsed", false), Option.toggle("background", true),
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
}
