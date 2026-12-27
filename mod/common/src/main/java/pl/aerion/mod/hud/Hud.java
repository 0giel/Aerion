package pl.aerion.mod.hud;

import com.google.gson.JsonObject;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Combat;
import pl.aerion.mod.features.Overlays;
import pl.aerion.mod.platform.EditorScreen;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;

/**
 * The HUD modules and how they are laid out. Every module takes the shared style (text and
 * background colours, border, corners, padding, shadow, alignment), may override any part of
 * it, and has its own options; positions are relative so layouts survive other window sizes.
 *
 * <p>This file is the HUD's engine: the shared types ({@link Style}, {@link Ctx}, {@link Module},
 * {@code Lines}), text and grade helpers, the custom text's placeholders, the game's own elements,
 * and measuring, placing and drawing every module. The modules themselves live beside it:
 * {@code HudModules} lists them all and holds the text ones; the bigger ones have a file each
 * ({@code Armor}, {@code Effects}, {@code Counter}, {@code Cooldowns}, {@code Keystrokes},
 * {@code BlockInfo}, {@code FpsGraph}, {@code PlayerList}, {@code Minimap}).
 */
public final class Hud {
	private Hud() {}

	/** Resolved look of one module. */
	public record Style(int text, int background, int border, int borderWidth, int radius, int padding, boolean shadow, String align, boolean smooth, boolean wave, int chromaSpeed,
			boolean outline, int gradient, String bar, int barColor, int outlineColor, boolean vanilla) {
		/** The same look with every colour made `k` times as opaque (fading in and out). */
		Style faded(float k) {
			if (k >= 0.999f) return this;
			return new Style(fade(text, k), fade(background, k), fade(border, k), borderWidth, radius, padding, shadow, align, smooth, wave, chromaSpeed, outline,
					fade(gradient, k), bar, fade(barColor, k), outlineColor, vanilla);
		}
	}

	private static int fade(int color, float k) {
		return color == 0 ? 0 : Colors.alpha(color, Math.round(((color >>> 24) & 0xFF) * k));
	}

	/** Everything a module needs while measuring and drawing. */
	public record Ctx(Minecraft mc, LocalPlayer player, JsonObject cfg, Style style, Theme theme, boolean preview) {
		String opt(String key, String fallback) {
			return HudConfig.opt(cfg, key, fallback);
		}

		boolean flag(String key, boolean fallback) {
			return "1".equals(opt(key, fallback ? "1" : "0")) || "true".equals(opt(key, ""));
		}

		/** A number option as the menu stores it (text in "options"). */
		int num(String key, int fallback) {
			try {
				return Integer.parseInt(opt(key, String.valueOf(fallback)).trim());
			} catch (NumberFormatException e) {
				return fallback;
			}
		}
	}

	interface Module {
		/** Width and height at scale 1, padding included; {0, 0} hides the module. */
		int[] size(Ctx c);

		/** 0 good, 1 fair, 2 bad: a module that turns worse pulses once. */
		default int grade(Ctx c) {
			return 0;
		}

		void draw(Ctx c, Gfx g);

		/** False when the module draws its own shape and the style's box would show around it. */
		default boolean boxed(Ctx c) {
			return true;
		}
	}

	static final int LINE = 10;
	private static final float SMOOTH_SIZE = 8.5f;

	/** Width of text in the module's font. */
	static int width(Ctx c, String s) {
		return c.style().smooth() ? (int) Math.ceil(Txt.width(s, SMOOTH_SIZE)) : Gfx.textWidth(s);
	}

	/** Text in the module's font: the game's, or smooth with its shadow drawn as a second layer. */
	static void text(Ctx c, Gfx g, String s, int x, int y, int color, boolean shadow) {
		// Chroma as a wave: every letter a little further along the hue circle.
		if (c.style().wave() && color == c.style().text()) {
			int pen = x;
			for (int cp : s.codePoints().toArray()) {
				String ch = new String(Character.toChars(cp));
				plain(c, g, ch, pen, y, Chroma.color(-pen / 150f + 1f, c.style().chromaSpeed()), shadow);
				pen += width(c, ch);
			}
			return;
		}
		plain(c, g, s, x, y, color, shadow);
	}

	private static void plain(Ctx c, Gfx g, String s, int x, int y, int color, boolean shadow) {
		if (c.style().outline()) {
			int edge = Colors.alpha(c.style().outlineColor(), ((color >>> 24) & 0xFF) * ((c.style().outlineColor() >>> 24) & 0xFF) / 255);
			if (!c.style().smooth()) {
				for (int[] d : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) g.text(s, x + d[0], y + d[1], edge, false);
				g.text(s, x, y, color, false);
			} else {
				for (float[] d : new float[][] {{-0.8f, 0}, {0.8f, 0}, {0, -0.8f}, {0, 0.8f}, {-0.6f, -0.6f}, {0.6f, 0.6f}, {-0.6f, 0.6f}, {0.6f, -0.6f}}) {
					Txt.draw(g, s, x + d[0], y + 4f + d[1], SMOOTH_SIZE, edge);
				}
				Txt.draw(g, s, x, y + 4f, SMOOTH_SIZE, color);
			}
			return;
		}
		if (!c.style().smooth()) {
			g.text(s, x, y, color, shadow);
			return;
		}
		if (shadow) Txt.draw(g, s, x + 0.6f, y + 4.6f, SMOOTH_SIZE, Colors.alpha(0xFF000000, 0x90));
		Txt.draw(g, s, x, y + 4f, SMOOTH_SIZE, color);
	}

	/** Green, yellow or red by how good a value is, when the module asks for it. */
	static int graded(boolean good, boolean fair) {
		return good ? 0xFF55DD77 : fair ? 0xFFFFE25A : 0xFFFF5555;
	}

	/**
	 * 0 good, 1 fair, 2 bad: `v` against the module's own thresholds (`options.good`,
	 * `options.bad`, defaulting to the given ones); `up` when more is better (FPS), else less is
	 * (ping, memory).
	 */
	static int grading(Ctx c, double v, int good, int bad, boolean up) {
		int gd = c.num("good", good), bd = c.num("bad", bad);
		return up ? (v >= gd ? 0 : v >= bd ? 1 : 2) : (v < gd ? 0 : v < bd ? 1 : 2);
	}

	/** A grade's colour: the module's own (`goodColor`, `fairColor`, `badColor`) or green, yellow, red. */
	static int gradeColor(Ctx c, int grade) {
		return switch (grade) {
			case 0 -> Chroma.parse(c.opt("goodColor", "#55dd77"), 0xFF55DD77);
			case 1 -> Chroma.parse(c.opt("fairColor", "#ffe25a"), 0xFFFFE25A);
			default -> Chroma.parse(c.opt("badColor", "#ff5555"), 0xFFFF5555);
		};
	}

	/** False while a graded module waits for its value to turn worse (`options.show`: "warn", "bad"). */
	private static boolean byValue(Module mod, Ctx c) {
		String show = c.opt("show", "always");
		if ("always".equals(show)) return true;
		int grade = mod.grade(c);
		return "bad".equals(show) ? grade >= 2 : grade >= 1;
	}

	/** Modules made of text lines. */
	abstract static class Lines implements Module {
		abstract List<String> lines(Ctx c);

		/** Optional colour swatch before a line (e.g. potion colour); 0 for none. */
		int swatch(Ctx c, int line) {
			return 0;
		}

		/** Colour of a line's text. */
		int color(Ctx c, int line) {
			return c.style().text();
		}

		/** Optional icon (from the menu's icons) before a line, drawn in the line's colour; null for none. */
		String icon(Ctx c, int line) {
			return null;
		}

		@Override
		public int grade(Ctx c) {
			int col = color(c, 0);
			return col == graded(false, false) ? 2 : col == graded(false, true) ? 1 : 0;
		}

		private int swatchSpace(Ctx c, List<String> lines) {
			for (int i = 0; i < lines.size(); i++) if (icon(c, i) != null) return 11;
			for (int i = 0; i < lines.size(); i++) if (swatch(c, i) != 0) return 7;
			return 0;
		}

		/** Width the text never goes under, so a value that changes length doesn't resize the box. */
		int minWidth(Ctx c) {
			return 0;
		}

		private int stableW;
		private double stableAt;
		/** A frame asks for the lines and the size more than once: made once per frame (per Ctx). */
		private Ctx linesFor, sizeFor;
		private List<String> linesMemo;
		private int[] sizeMemo;

		final List<String> linesOf(Ctx c) {
			if (c != linesFor) {
				linesMemo = lines(c);
				linesFor = c;
			}
			return linesMemo;
		}

		@Override
		public int[] size(Ctx c) {
			if (c == sizeFor) return sizeMemo;
			sizeMemo = measure(c);
			sizeFor = c;
			return sizeMemo;
		}

		private int[] measure(Ctx c) {
			List<String> l = linesOf(c);
			if (l.isEmpty()) return new int[] {0, 0};
			int w = minWidth(c);
			for (String s : l) w = Math.max(w, Hud.width(c, s));
			// A box only grows while a value is changing (and shrinks back after a while), so the
			// neighbour placed against it keeps its gap instead of being overlapped now and again.
			// Not for a preview (the menu's tiles, the layout editor): it would widen the real box.
			if (!c.preview()) {
				double now = seconds();
				if (w >= stableW || now - stableAt > 30) {
					stableW = w;
					stableAt = now;
				}
				w = stableW;
			}
			int p = c.style().padding();
			return new int[] {w + swatchSpace(c, l) + 2 * p, l.size() * LINE - 1 + 2 * p};
		}

		@Override
		public void draw(Ctx c, Gfx g) {
			List<String> l = linesOf(c);
			int[] s = size(c);
			int p = c.style().padding();
			int sw = swatchSpace(c, l);
			for (int i = 0; i < l.size(); i++) {
				String text = l.get(i);
				int tw = Hud.width(c, text);
				int inner = s[0] - 2 * p - sw;
				int x = p + sw + switch (c.style().align()) {
					case "center" -> (inner - tw) / 2;
					case "right" -> inner - tw;
					default -> 0;
				};
				int y = p + i * LINE;
				int color = swatch(c, i);
				String icon = icon(c, i);
				if (icon != null) pl.aerion.mod.Icons.draw(g, icon, p, y - 0.5f, 9, color(c, i));
				else if (color != 0) g.fill(p, y + 1, p + 5, y + 6, color);
				Hud.text(c, g, text, x, y, color(c, i), c.style().shadow());
			}
		}
	}

	/** A biome's id as a name: "dark_forest" → "Dark Forest". */
	static String biomeName(String id) {
		StringBuilder out = new StringBuilder(id.length());
		boolean start = true;
		for (char ch : id.toCharArray()) {
			if (ch == '_') {
				out.append(' ');
				start = true;
			} else {
				out.append(start ? Character.toUpperCase(ch) : ch);
				start = false;
			}
		}
		return out.toString();
	}

	/** The "1% low" FPS as shown: a dash until there are enough frames. */
	static String lowText() {
		int low = FrameTimes.low1();
		return low > 0 ? String.valueOf(low) : "\u2013";
	}

	static String format(String pattern, Object... pairs) {
		String out = pattern;
		for (int i = 0; i + 1 < pairs.length; i += 2) out = out.replace("{" + pairs[i] + "}", String.valueOf(pairs[i + 1]));
		return out;
	}

	/** The custom text module's text until one is typed. */
	static final String DEFAULT_TEXT = "{fps} FPS  {ping} ms";

	/** Placeholders the custom text module fills in, as typed (shown in its settings). */
	static final String PLACEHOLDERS = "{fps} {low} {ping} {cps} {rcps} {x} {y} {z} {dir} {biome} {speed} {time} {date} {day} {health} {food} {armor} {mem} {light} {server} {players} {totems} {combo} {reach}";

	private static final DateTimeFormatter HOURS = DateTimeFormatter.ofPattern("HH:mm"), DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");

	/** The clock's date formats (the option holds the pattern itself). */
	static final List<String> DATE_FORMATS = Modules.DATE_FORMATS;

	/** The custom text with its placeholders filled in; only those it uses are worked out. */
	static String fill(Ctx c, String line) {
		if (line.indexOf('{') < 0) return line;
		Minecraft mc = c.mc();
		LocalPlayer p = c.player();
		StringBuilder out = new StringBuilder(line.length() + 16);
		int i = 0;
		while (i < line.length()) {
			int open = line.indexOf('{', i), close = open < 0 ? -1 : line.indexOf('}', open);
			if (open < 0 || close < 0) {
				out.append(line, i, line.length());
				break;
			}
			out.append(line, i, open);
			String key = line.substring(open + 1, close);
			String value = placeholder(key, c, mc, p);
			out.append(value != null ? value : line.substring(open, close + 1));
			i = close + 1;
		}
		return out.toString();
	}

	private static String placeholder(String key, Ctx c, Minecraft mc, LocalPlayer p) {
		if (pl.aerion.mod.features.Streamer.hidesText(key)) return "•••";
		return switch (key) {
			case "fps" -> String.valueOf(mc.getFps());
			case "low" -> lowText();
			case "ping" -> String.valueOf(latencyOf(mc, p));
			case "cps" -> String.valueOf(Cps.left());
			case "rcps" -> String.valueOf(Cps.right());
			case "x" -> p == null ? "128" : String.valueOf(p.getBlockX());
			case "y" -> p == null ? "64" : String.valueOf(p.getBlockY());
			case "z" -> p == null ? "-32" : String.valueOf(p.getBlockZ());
			case "dir" -> Compass.label(p == null ? 0 : p.getYRot(), false);
			case "biome" -> p == null ? "Plains" : p.level().getBiome(p.blockPosition()).unwrapKey().map(k -> biomeName(k.identifier().getPath())).orElse("");
			case "speed" -> {
				double dx = p == null ? 0.2 : p.getX() - p.xo, dz = p == null ? 0.1 : p.getZ() - p.zo;
				yield String.format(Locale.ROOT, "%.2f", Math.sqrt(dx * dx + dz * dz) * 20);
			}
			case "time" -> LocalTime.now().format(HOURS);
			case "date" -> LocalDate.now().format(DAY);
			case "day" -> mc.level == null ? "12" : String.valueOf(mc.level.getGameTime() / 24000);
			case "health" -> p == null ? "20" : String.valueOf((int) Math.ceil(p.getHealth()));
			case "food" -> p == null ? "20" : String.valueOf(p.getFoodData().getFoodLevel());
			case "armor" -> p == null ? "20" : String.valueOf(p.getArmorValue());
			case "mem" -> {
				Runtime r = Runtime.getRuntime();
				yield String.valueOf((r.totalMemory() - r.freeMemory()) * 100 / Math.max(1, r.maxMemory()));
			}
			case "light" -> p == null || mc.level == null ? "12" : String.valueOf(mc.level.getBrightness(LightLayer.BLOCK, p.blockPosition()));
			case "server" -> mc.getCurrentServer() != null && !mc.isLocalServer() ? mc.getCurrentServer().ip : Lang.tr("aerion.hud.singleplayer");
			case "players" -> mc.getConnection() == null ? "1" : String.valueOf(mc.getConnection().getOnlinePlayers().size());
			case "totems" -> {
				if (p == null) yield "2";
				int n = 0;
				var inv = p.getInventory();
				for (int k = 0; k < inv.getContainerSize(); k++) if (inv.getItem(k).is(Items.TOTEM_OF_UNDYING)) n += inv.getItem(k).getCount();
				yield String.valueOf(n);
			}
			case "combo" -> String.valueOf(c.preview() ? 3 : Combat.combo());
			case "reach" -> Combat.reach() < 0 ? "-" : String.format(Locale.ROOT, "%.2f", Combat.reach());
			default -> null;
		};
	}

	/** The player's ping as the server reports it (0 alone). */
	static int latencyOf(Minecraft mc, LocalPlayer player) {
		var connection = mc.getConnection();
		if (player == null || connection == null) return 0;
		PlayerInfo info = connection.getPlayerInfo(player.getUUID());
		return info == null ? 0 : info.getLatency();
	}

	static final Map<String, Module> MODULES = new LinkedHashMap<>();

	static {
		HudModules.register();
	}

	static String roman(int n) {
		return switch (n) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			default -> String.valueOf(n);
		};
	}

	static String time(int ticks) {
		int s = ticks / 20;
		return s >= 3600 ? (s / 3600) + ":" + String.format("%02d:%02d", s / 60 % 60, s % 60) : (s / 60) + ":" + String.format("%02d", s % 60);
	}

	/** A part of the game's own HUD; only its place shows in the layout, the game draws the rest. */
	static final class GameElement implements Module {
		final String id;
		final int w, h;

		GameElement(String id, int w, int h) {
			this.id = id;
			this.w = w;
			this.h = h;
		}

		@Override
		public int[] size(Ctx c) {
			return new int[] {w, h};
		}

		@Override
		public void draw(Ctx c, Gfx g) {
			// In the HUD layout only the one under the pointer or picked is named: the names lay
			// over each other and over modules (owner's review, 2026-12-20). The outline stays.
			if (namedElements != null && !namedElements.contains(id)) return;
			Txt.center(g, Lang.tr("aerion.module." + id), w / 2f, h / 2f, 8f, 0xFFFFFFFF);
		}
	}

	/** While the HUD layout draws: the game elements whose names show (null: all of them). */
	static java.util.Set<String> namedElements;

	/** Where the game draws an element by itself, in GUI pixels: {x, y, w, h}. */
	private static int[] gameBox(String id, int width, int height) {
		return switch (id) {
			case "bossbar" -> new int[] {(width - 182) / 2, 12, 182, 20};
			case "scoreboard" -> new int[] {width - 90, (height - 100) / 2, 90, 100};
			// The big title (4×) and subtitle (2×) around the middle; the action bar over the hotbar.
			case "title" -> new int[] {width / 2 - 130, height / 2 - 40, 260, 68};
			case "actionbar" -> new int[] {width / 2 - 100, height - 72, 200, 12};
			default -> new int[] {0, height - 130, 320, 90};
		};
	}

	/** Before the game draws an element: moves it where the player put it; false hides it. */
	public static boolean beginElement(Gfx g, String id) {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return true;
		JsonObject m = cfg.module(id);
		if ("1".equals(HudConfig.opt(m, "hide", "0"))) return false;
		if (!HudConfig.bool(m, "enabled", false)) return true;
		float k = scaleOf(m);
		int[] b = gameBox(id, g.width(), g.height());
		int[] at = position(m, g.width(), g.height(), Math.round(b[2] * k), Math.round(b[3] * k));
		float x = at[0], y = at[1];
		g.push();
		g.translate(x - b[0] * k, y - b[1] * k);
		g.scale(k);
		return true;
	}

	public static void endElement(Gfx g, String id) {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return;
		JsonObject m = cfg.module(id);
		if (HudConfig.bool(m, "enabled", false) && !"1".equals(HudConfig.opt(m, "hide", "0"))) g.pop();
	}

	/** Whether the module replaces the icons the game draws in the corner. */
	public static boolean hidesGameEffects() {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null || !cfg.enabled()) return false;
		JsonObject m = cfg.module("potions");
		return HudConfig.bool(m, "enabled", false) && "1".equals(HudConfig.opt(m, "hideVanilla", "1"));
	}

	/** Last drawn bounds (x, y, w, h in GUI pixels) for the editor. */
	static final Map<String, int[]> BOUNDS = new HashMap<>();

	public static Style style(HudConfig cfg, JsonObject module, Theme t) {
		JsonObject base = cfg.style();
		JsonObject own = module.get("style") instanceof JsonObject o ? o : new JsonObject();
		String bg = pick(own, base, "background", "theme");
		String txt = pick(own, base, "text", "theme");
		String border = pick(own, base, "border", "none");
		int opacity = Math.max(0, Math.min(100, HudConfig.num(own.has("opacity") ? own : base, "opacity", 55)));
		int surface = t != null ? t.surface : 0xFF000000;
		int speed = HudConfig.num(own.has("chromaSpeed") ? own : base, "chromaSpeed", Chroma.DEFAULT_SPEED);
		// The theme's background follows the menu's look (glass, solid, vanilla, neon), so the HUD
		// and the menu look alike; a colour picked for the HUD stays as it is.
		String look = "theme".equals(bg) ? pl.aerion.mod.MenuLook.look() : "lookTheme";
		if ("lookBlocky".equals(look)) bg = "vanilla";
		// "vanilla": a box like the game's hotbar (see `paintBox`); its colour only says it is there.
		boolean vanilla = "vanilla".equals(bg);
		int background = switch (bg) {
			case "none" -> 0;
			case "vanilla" -> 0x78000000;
			case "theme" -> switch (look) {
				case "lookSolid" -> 0xFF000000 | surface;
				case "lookNeon" -> Colors.alpha(Colors.mix(surface, 0xFF000000, 0.45f), opacity * 255 / 100);
				default -> Colors.alpha(surface, opacity * 255 / 100);
			};
			case Chroma.VALUE -> Colors.alpha(Chroma.color(0, speed), opacity * 255 / 100);
			default -> Colors.alpha(Theme.color(bg, surface), opacity * 255 / 100);
		};
		// Theme text on the theme surface; plain white over the world without a background.
		int text = switch (txt) {
			case "theme" -> background != 0 && t != null && !vanilla ? t.text : 0xFFFFFFFF;
			case Chroma.VALUE -> Chroma.color(0, speed);
			default -> Theme.color(txt, 0xFFFFFFFF);
		};
		int borderColor = switch (border) {
			case "none" -> 0;
			case "accent" -> t != null ? t.accent : 0xFF7AA2FF;
			case Chroma.VALUE -> Chroma.color(0.5f, speed);
			default -> Theme.color(border, 0);
		};
		// The look's own edge where the HUD has none: light on glass, the accent on neon (as the menu's lines).
		if ("none".equals(border) && t != null && background != 0) {
			if ("lookGlass".equals(look)) borderColor = Colors.alpha(Colors.mix(t.surface, t.text, 0.35f), 0x90);
			else if ("lookNeon".equals(look)) borderColor = Colors.alpha(t.accent, 0xB0);
		}
		int radius = HudConfig.num(own.has("radius") ? own : base, "radius", 0);
		// Square boxes take the look's rounded corners, as the menu has them.
		if (radius == 0 && t != null && !"lookTheme".equals(look)) radius = Math.min(4, t.radius);
		int padding = HudConfig.num(own.has("padding") ? own : base, "padding", 3);
		boolean shadow = HudConfig.bool(own.has("shadow") ? own : base, "shadow", true);
		String align = pick(own, base, "align", "left");
		int borderWidth = HudConfig.num(own.has("borderWidth") ? own : base, "borderWidth", 1);
		boolean smooth = pick(own, base, "font", "smooth").equals("smooth");
		boolean outline = HudConfig.bool(own.has("outline") ? own : base, "outline", false);
		String edge = pick(own, base, "outlineColor", "#000000");
		int outlineColor = switch (edge) {
			case "accent" -> t != null ? t.accent : 0xFF7AA2FF;
			case Chroma.VALUE -> Chroma.color(0.25f, speed);
			default -> Theme.color(edge, 0xFF000000);
		};
		String grad = pick(own, base, "gradient", "none");
		int gradient = switch (grad) {
			case "none" -> 0;
			case "accent" -> Colors.alpha(t != null ? t.accent : 0xFF7AA2FF, opacity * 255 / 100);
			default -> Colors.alpha(Theme.color(grad, surface), opacity * 255 / 100);
		};
		String bar = pick(own, base, "bar", "none");
		int barColor = borderColor != 0 ? borderColor : t != null ? t.accent : 0xFF7AA2FF;
		return new Style(text, background, borderColor, Math.max(1, Math.min(4, borderWidth)), Math.max(0, Math.min(8, radius)), Math.max(0, Math.min(10, padding)), shadow, align, smooth,
				txt.equals(Chroma.VALUE) && HudConfig.bool(own.has("chromaWave") ? own : base, "chromaWave", false), speed,
				outline, background == 0 || vanilla ? 0 : gradient, bar, barColor, outlineColor, vanilla);
	}

	private static String pick(JsonObject own, JsonObject base, String key, String fallback) {
		String v = HudConfig.str(own, key, null);
		return v != null ? v : HudConfig.str(base, key, fallback);
	}

	public static float scaleOf(JsonObject module) {
		return Math.max(25, Math.min(400, HudConfig.num(module, "scale", 100))) / 100f;
	}

	/** Seconds since the last frame, for the animations. */
	static float dt = 0.016f;
	private static long lastFrame;

	/** Fade, pop and pulse state of one module. */
	private static final class Anim {
		float vis, pulse;
		int grade = -1;
		/** When the situation last began and last held, in seconds of game time (-1: never). */
		double since = -1, lastTrue = -1;
		boolean cond;
		/** The timing settings last used: changing them starts the count again. */
		String timing;
		/** Its size on screen when last shown, so a hidden module still marks its column's place. */
		int lastW, lastH;
	}

	private static double seconds() {
		return System.nanoTime() / 1e9;
	}

	/** A module's number option in seconds or milliseconds, clamped. */
	private static int numOpt(JsonObject m, String key, int fallback, int min, int max) {
		try {
			return Math.max(min, Math.min(max, Integer.parseInt(HudConfig.opt(m, key, String.valueOf(fallback)).trim())));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	/**
	 * Whether the module should be on screen now: from `delay` seconds after its situation began, for
	 * `showFor` seconds whether or not it still holds (0: for as long as it holds), and `linger`
	 * seconds past its end.
	 */
	private static boolean wanted(Anim a, JsonObject m, Minecraft mc) {
		boolean cond = Situations.condition(m, mc);
		double now = seconds();
		if (cond && !a.cond) a.since = now;
		// New timing (a slider just moved): counted from now, or "show for 60 s" on a situation that
		// began long ago (always, for one) would end at once.
		String timing = HudConfig.opt(m, "showWhen", "always") + "|" + HudConfig.opt(m, "showAll", "0") + "|" + HudConfig.opt(m, "hideWhen", "never") + "|" + HudConfig.opt(m, "delay", "0") + "|"
				+ HudConfig.opt(m, "showFor", "0");
		if (!timing.equals(a.timing)) {
			if (a.timing != null && cond) a.since = now;
			a.timing = timing;
		}
		if (cond) a.lastTrue = now;
		a.cond = cond;
		int delay = numOpt(m, "delay", 0, 0, 10), showFor = numOpt(m, "showFor", 0, 0, 60), linger = numOpt(m, "linger", 0, 0, 30);
		boolean after = !cond && linger > 0 && a.lastTrue >= 0 && now - a.lastTrue < linger;
		// A time set: on screen that long from when the situation began, also when it is over
		// sooner (moving, then standing still); each new start counts again.
		if (showFor > 0) {
			double elapsed = a.since < 0 ? -1 : now - a.since;
			return after || (elapsed >= delay && elapsed < delay + showFor);
		}
		if (!cond) return after;
		return now - a.since >= delay;
	}

	private static final Map<String, Anim> ANIMS = new HashMap<>();

	/** A module's top-left corner: from its anchor and margin, or from the free x/y it was dragged to. */
	static int[] position(JsonObject m, int screenW, int screenH, int w, int h) {
		String a = HudConfig.opt(m, "anchor", "free");
		if (!"free".equals(a) && a.length() <= 2) {
			int margin;
			try {
				margin = Math.max(0, Math.min(40, Integer.parseInt(HudConfig.opt(m, "margin", "4").trim())));
			} catch (NumberFormatException e) {
				margin = 4;
			}
			int x = a.contains("l") ? margin : a.contains("r") ? screenW - w - margin : (screenW - w) / 2;
			int y = a.contains("t") ? margin : a.contains("b") ? screenH - h - margin : (screenH - h) / 2;
			return new int[] {Math.max(0, x), Math.max(0, y)};
		}
		return new int[] {Math.round(HudConfig.num(m, "x", 0) / 1000f * Math.max(0, screenW - w)),
				Math.round(HudConfig.num(m, "y", 0) / 1000f * Math.max(0, screenH - h))};
	}

	/** Overshoots a little before settling: the "springy" pop. */
	static float spring(float t) {
		t = Math.max(0, Math.min(1, t));
		float c1 = 1.70158f, c3 = c1 + 1;
		return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
	}

	/** Draw every enabled module; `preview` fills empty ones with samples (editor). */
	public static void render(Gfx g, boolean preview) {
		render(g, preview, true);
	}

	/** As above; without `elements` the game's own elements (chat, boss bar…) get no stand-ins. */
	public static void render(Gfx g, boolean preview, boolean elements) {
		RegistryDump.maybeDump();
		Minecraft mc = Minecraft.getInstance();
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return;
		long now = System.nanoTime();
		if (lastFrame != 0) dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
		lastFrame = now;
		if (!preview && mc.player == null) ANIMS.clear();
		if (!preview && mc.level != null) {
			pl.aerion.mod.Cost.frame();
			FrameTimes.frame(now);
		} else if (!preview) {
			FrameTimes.reset();
		}
		if (!preview && !Game.hudHidden() && mc.player != null) Overlays.draw(g);
		// The editor draws the modules itself, also while the whole HUD is switched off.
		if (!preview && (!cfg.enabled() || Game.hudHidden() || mc.player == null || Game.screen() instanceof EditorScreen && !pl.aerion.mod.features.Handover.picturing())) return;
		if (!preview) pl.aerion.mod.Cost.hudFrame();
		Theme t = AerionClient.theme();
		BOUNDS.clear();
		COLUMN_UP.clear();
		// First every module is measured (shown or not, how big), then placed (a module in a column
		// needs its leader's place first, whatever the order), then drawn.
		List<Shown> items = new ArrayList<>();
		Map<String, Shown> shown = new HashMap<>();
		for (var e : MODULES.entrySet()) {
			String id = e.getKey();
			Module mod = e.getValue();
			JsonObject m = cfg.module(id);
			if (!HudConfig.bool(m, "enabled", false)) continue;
			if ((!preview || !elements) && mod instanceof GameElement) continue;
			// Streamer mode hides them also under the live menu (it is played over, not an editor).
			if ((!preview || !elements) && pl.aerion.mod.features.Streamer.hides(id)) continue;
			Ctx c = new Ctx(mc, mc.player, m, style(cfg, m, t), t, preview);
			long started = System.nanoTime();
			try {
				// Fades in and out when a situation shows or hides it (the editor always shows it).
				Anim a = ANIMS.computeIfAbsent(id, k -> new Anim());
				boolean want = preview || (wanted(a, m, mc) && byValue(mod, c));
				boolean animate = c.flag("animate", true) && AerionMenu.animationsOn();
				// How long a fade takes (ms): 50 to 1500.
				float rate = 1000f / numOpt(m, "fade", 170, 50, 1500);
				if (a.grade < 0 && a.vis == 0 && want) a.vis = 1;
				a.vis = !animate || preview ? (want ? 1 : 0) : Math.max(0, Math.min(1, a.vis + (want ? 1 : -1) * dt * rate));
				if (a.vis <= 0.001f) continue;
				int[] s = mod.size(c);
				if (s[0] <= 0 || s[1] <= 0) continue;
				float k = scaleOf(m);
				int w = Math.round(s[0] * k), h = Math.round(s[1] * k);
				a.lastW = w;
				a.lastH = h;
				Shown it = new Shown(id, mod, m, c, a, s, k, w, h, animate);
				items.add(it);
				shown.put(id, it);
			} catch (RuntimeException ex) {
				AerionClient.warnOnce("hud." + id, ex);
			} finally {
				if (!preview) pl.aerion.mod.Cost.module(id).add(started);
			}
		}
		Map<String, Box> placed = new HashMap<>();
		for (Shown it : items) {
			long started = System.nanoTime();
			try {
				Box b = place(it.id(), shown, placed, cfg, g.width(), g.height(), 0);
				draw(g, it, b, mc, t, preview);
			} catch (RuntimeException ex) {
				// One broken module must not take the whole HUD (or the frame) down.
				AerionClient.warnOnce("hud." + it.id(), ex);
			} finally {
				if (!preview) pl.aerion.mod.Cost.module(it.id()).add(started);
			}
		}
	}

	/** A module measured for this frame, not placed yet. */
	private record Shown(String id, Module mod, JsonObject m, Ctx c, Anim a, int[] s, float k, int w, int h, boolean animate) {}

	/**
	 * A placed module: its box, how much of it shows (fading), and its column's way: `align` 0 left,
	 * 1 centre, 2 right edges, `up` when the column grows upwards (it starts low on the screen).
	 */
	private record Box(int x, int y, int w, int h, float vis, int align, boolean up) {}

	/** Columns growing upwards this frame, by module (for the editor's "attach" hint). */
	static final Map<String, Boolean> COLUMN_UP = new HashMap<>();

	/** Longest chain of modules followed; a loop in hud.json ends there instead of overflowing. */
	private static final int MAX_CHAIN = 12;

	/**
	 * The module this one sits under in a column (`options.attach`), or null when it stands on its
	 * own: unknown ids, itself, and the game's own elements don't count.
	 */
	static String leader(HudConfig cfg, String id) {
		String lead = HudConfig.opt(cfg.module(id), "attach", "");
		if (lead.isEmpty() || lead.equals(id) || MODULES.get(id) instanceof GameElement) return null;
		Module mod = MODULES.get(lead);
		return mod == null || mod instanceof GameElement ? null : lead;
	}

	/** True when `id` is `other` or sits (maybe further down) in `other`'s column. */
	static boolean inColumnOf(HudConfig cfg, String id, String other) {
		String cur = id;
		for (int i = 0; cur != null && i <= MAX_CHAIN; i++) {
			if (cur.equals(other)) return true;
			cur = leader(cfg, cur);
		}
		return false;
	}

	/**
	 * Where a module goes. On its own: its anchor or free place. In a column: right under its leader
	 * (above it in a column low on the screen), lined up by the edge nearest the screen's side. A
	 * hidden or fading leader gives up its room bit by bit, so the ones below slide up into it.
	 */
	private static Box place(String id, Map<String, Shown> shown, Map<String, Box> placed, HudConfig cfg, int sw, int sh, int depth) {
		Box done = placed.get(id);
		if (done != null) return done;
		Shown it = shown.get(id);
		JsonObject m = cfg.module(id);
		Anim a = ANIMS.get(id);
		// A hidden or switched-off module takes no room but still holds its column's place.
		int w = it != null ? it.w() : a != null ? a.lastW : 0, h = it != null ? it.h() : a != null ? a.lastH : 0;
		float vis = it != null ? it.a().vis : 0;
		String lead = depth < MAX_CHAIN ? leader(cfg, id) : null;
		Box b;
		if (lead == null) {
			int[] p = position(m, sw, sh, w, h);
			int cx = p[0] + w / 2, cy = p[1] + h / 2;
			b = new Box(p[0], p[1], w, h, vis, cx > sw * 0.6f ? 2 : cx > sw * 0.4f ? 1 : 0, cy > sh * 2 / 3f);
		} else {
			Box lb = place(lead, shown, placed, cfg, sw, sh, depth + 1);
			int gap = numOpt(m, "gap", 2, 0, 20);
			float room = (lb.h() + gap) * lb.vis();
			int x = lb.align() == 0 ? lb.x() : lb.align() == 2 ? lb.x() + lb.w() - w : lb.x() + (lb.w() - w) / 2;
			int y = lb.up() ? Math.round(lb.y() + lb.h() - room) - h : Math.round(lb.y() + room);
			x = Math.max(0, Math.min(Math.max(0, sw - w), x));
			y = Math.max(0, Math.min(Math.max(0, sh - h), y));
			b = new Box(x, y, w, h, vis, lb.align(), lb.up());
		}
		placed.put(id, b);
		COLUMN_UP.put(id, b.up());
		return b;
	}

	/** One measured module drawn at its place, with its pop, pulse and box. */
	/** Set around drawing by a menu whose pieces lie over the HUD: a module (its id; x, y, w, h) it answers true for isn't drawn. */
	static java.util.function.BiPredicate<String, int[]> covered;

	private static boolean isCovered(String id, int x, int y, int w, int h) {
		return covered != null && covered.test(id, new int[] {x, y, w, h});
	}

	private static void draw(Gfx g, Shown it, Box b, Minecraft mc, Theme t, boolean preview) {
		Ctx c = it.c();
		Anim a = it.a();
		Module mod = it.mod();
		// A module that turns worse (green to yellow to red) pulses once.
		if (!preview && c.flag("pulse", true)) {
			int grade = mod.grade(c);
			if (a.grade >= 0 && grade > a.grade) a.pulse = 1;
			a.grade = grade;
		} else {
			a.grade = Math.max(a.grade, 0);
		}
		a.pulse = Math.max(0, a.pulse - dt * 2.2f);
		int x = b.x(), y = b.y(), w = it.w(), h = it.h();
		int[] s = it.s();
		BOUNDS.put(it.id(), new int[] {x, y, w, h});
		if (isCovered(it.id(), x, y, w, h)) return;
		float pop = it.animate() ? 0.88f + 0.12f * spring(a.vis) : 1f;
		float bump = 1f + 0.12f * a.pulse * a.pulse;
		g.push();
		g.translate(x + w / 2f, y + h / 2f);
		g.scale(pop * bump);
		g.translate(-w / 2f, -h / 2f);
		g.scale(it.k());
		Style st = c.style().faded(a.vis);
		if (st != c.style()) c = new Ctx(mc, mc.player, it.m(), st, t, preview);
		if (mod.boxed(c)) paintBox(g, st, s[0], s[1]);
		if (a.pulse > 0) {
			int flash = mod.grade(c) >= 2 ? 0xFF5555 : 0xFFE25A;
			Draw.rounded(g, 0, 0, s[0], s[1], st.radius(), Colors.alpha(flash, Math.round(0x66 * a.pulse)));
		}
		mod.draw(c, g);
		g.pop();
	}

	/**
	 * One module drawn as it looks in game, fitted into a box (the menu's tiles and inspector):
	 * centred, never enlarged past `maxScale`. Writes nothing shared (no bounds, fades, costs).
	 * False when it has nothing to show this way (then the caller draws its icon): switched off
	 * things that are empty now, the game's own elements, and modules that keep state of their own.
	 */
	public static boolean drawPreview(Gfx g, String id, float x, float y, float maxW, float maxH, float maxScale) {
		return drawPreview(g, id, x, y, maxW, maxH, maxScale, 0);
	}

	/**
	 * As above, but never smaller than `minScale`: a module too big for the box at that size shows
	 * its top (and left) part, cut at the box, so it stays readable instead of tiny.
	 */
	public static boolean drawPreview(Gfx g, String id, float x, float y, float maxW, float maxH, float maxScale, float minScale) {
		Module mod = MODULES.get(id);
		HudConfig cfg = AerionClient.hud();
		if (mod == null || cfg == null || mod instanceof GameElement || NO_PREVIEW.contains(id)) return false;
		Minecraft mc = Minecraft.getInstance();
		JsonObject m = cfg.module(id);
		Theme t = AerionClient.theme();
		try {
			Ctx c = new Ctx(mc, mc.player, m, style(cfg, m, t), t, true);
			int[] s = mod.size(c);
			if (s[0] <= 0 || s[1] <= 0) return false;
			float k = Math.max(Math.min(minScale, maxScale), Math.min(maxScale, Math.min(maxW / s[0], maxH / s[1])));
			float w = s[0] * k, h = s[1] * k;
			boolean cut = w > maxW + 0.5f || h > maxH + 0.5f;
			if (cut) g.scissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + maxW), (int) Math.ceil(y + maxH));
			g.push();
			g.translate(x + (w > maxW ? 0 : (maxW - w) / 2f), y + (h > maxH ? 0 : (maxH - h) / 2f));
			g.scale(k);
			if (mod.boxed(c)) paintBox(g, c.style(), s[0], s[1]);
			mod.draw(c, g);
			g.pop();
			if (cut) g.endScissor();
			return true;
		} catch (RuntimeException e) {
			AerionClient.warnOnce("preview." + id, e);
			return false;
		}
	}

	/** A module's size as it would be drawn now (GUI pixels), or null when it has no preview. */
	static int[] previewSize(String id) {
		Module mod = MODULES.get(id);
		HudConfig cfg = AerionClient.hud();
		if (mod == null || cfg == null || mod instanceof GameElement || NO_PREVIEW.contains(id)) return null;
		Minecraft mc = Minecraft.getInstance();
		JsonObject m = cfg.module(id);
		Theme t = AerionClient.theme();
		try {
			int[] s = mod.size(new Ctx(mc, mc.player, m, style(cfg, m, t), t, true));
			return s[0] <= 0 || s[1] <= 0 ? null : s;
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** A text module's first line as it reads now (the menu's rows show it); null for the others. */
	static String valueText(String id) {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null || !(MODULES.get(id) instanceof Lines l)) return null;
		Minecraft mc = Minecraft.getInstance();
		try {
			JsonObject m = cfg.module(id);
			List<String> lines = l.lines(new Ctx(mc, mc.player, m, style(cfg, m, AerionClient.theme()), AerionClient.theme(), mc.player == null));
			return lines == null || lines.isEmpty() ? null : lines.get(0);
		} catch (RuntimeException e) {
			return null;
		}
	}

	/**
	 * A switched-off module drawn faintly where it would be (GUI pixels), so the menu can show where
	 * it goes before it is switched on; its bounds, or null. Modules that can't be previewed only
	 * give their bounds.
	 */
	static int[] drawGhost(Gfx g, String id) {
		Module mod = MODULES.get(id);
		HudConfig cfg = AerionClient.hud();
		if (mod == null || cfg == null) return null;
		Minecraft mc = Minecraft.getInstance();
		JsonObject m = cfg.module(id);
		Theme t = AerionClient.theme();
		try {
			Ctx c = new Ctx(mc, mc.player, m, style(cfg, m, t).faded(0.45f), t, true);
			int[] s = mod.size(c);
			if (s[0] <= 0 || s[1] <= 0) return null;
			float k = scaleOf(m);
			int w = Math.round(s[0] * k), h = Math.round(s[1] * k);
			int[] pos = ghostPlace(cfg, id, m, g.width(), g.height(), w, h);
			if (!(mod instanceof GameElement) && !NO_PREVIEW.contains(id) && !isCovered(id, pos[0], pos[1], w, h)) {
				g.push();
				g.translate(pos[0], pos[1]);
				g.scale(k);
				if (mod.boxed(c)) paintBox(g, c.style(), s[0], s[1]);
				mod.draw(c, g);
				g.pop();
			}
			return new int[] {pos[0], pos[1], w, h};
		} catch (RuntimeException e) {
			AerionClient.warnOnce("ghost." + id, e);
			return null;
		}
	}

	/** Where a switched-off module would go: under (or over) its leader when it is in a column. */
	private static int[] ghostPlace(HudConfig cfg, String id, JsonObject m, int sw, int sh, int w, int h) {
		String lead = leader(cfg, id);
		int[] lb = lead == null ? null : BOUNDS.get(lead);
		if (lb == null) return position(m, sw, sh, w, h);
		int gap = numOpt(m, "gap", 2, 0, 20), cx = lb[0] + lb[2] / 2;
		int x = cx > sw * 0.6f ? lb[0] + lb[2] - w : cx > sw * 0.4f ? cx - w / 2 : lb[0];
		int y = Boolean.TRUE.equals(COLUMN_UP.get(lead)) ? lb[1] - gap - h : lb[1] + lb[3] + gap;
		return new int[] {Math.max(0, Math.min(Math.max(0, sw - w), x)), Math.max(0, Math.min(Math.max(0, sh - h), y))};
	}

	/** Modules with state of their own (terrain sampled for the live HUD, a frame history). */
	private static final java.util.Set<String> NO_PREVIEW = java.util.Set.of("minimap", "fpsGraph");

	/** Background (flat or shaded), border and accent bar of a module box. */
	private static void paintBox(Gfx g, Style st, int w, int h) {
		if (st.vanilla()) {
			Draw.vanillaBox(g, 0, 0, w, h, ((st.text() >>> 24) & 0xFF) / 255f);
			return;
		}
		if (st.gradient() != 0) {
			Draw.roundedGradient(g, 0, 0, w, h, st.radius(), st.background(), st.gradient());
			if (st.border() != 0) Draw.control(g, 0, 0, w, h, st.radius(), st.border(), 0, st.borderWidth());
		} else if (st.border() != 0) {
			Draw.control(g, 0, 0, w, h, st.radius(), st.border(), st.background(), st.borderWidth());
		} else if (st.background() != 0) {
			Draw.rounded(g, 0, 0, w, h, st.radius(), st.background());
		}
		if ("none".equals(st.bar())) return;
		int r = Math.min(st.radius(), Math.min(w, h) / 2), t = 2;
		switch (st.bar()) {
			case "left" -> g.fill(0, r, t, h - r, st.barColor());
			case "right" -> g.fill(w - t, r, w, h - r, st.barColor());
			case "top" -> g.fill(r, 0, w - r, t, st.barColor());
			case "bottom" -> g.fill(r, h - t, w - r, h, st.barColor());
			default -> {
			}
		}
	}
}
