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
import net.minecraft.core.Holder;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import java.util.Comparator;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Combat;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.features.Stopwatch;
import pl.aerion.mod.features.Overlays;
import pl.aerion.mod.features.WorldLook;
import pl.aerion.mod.platform.EditorScreen;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;

/**
 * The HUD modules and how they are laid out. Every module takes the shared style (text and
 * background colours, border, corners, padding, shadow, alignment), may override any part of
 * it, and has its own options; positions are relative so layouts survive other window sizes.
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
	static final List<String> DATE_FORMATS = List.of("dd.MM.yyyy", "dd-MM-yyyy", "dd/MM/yyyy", "MM/dd/yyyy", "yyyy-MM-dd", "d MMM yyyy", "EEE d MMM");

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
		MODULES.put("fps", new Lines() {
			List<String> lines(Ctx c) {
				String line = format(c.opt("format", "{fps} FPS"), "fps", c.mc().getFps(), "low", c.opt("format", "").contains("{low}") ? lowText() : "");
				// The slowest 1 % of the frames: the stutter the average hides.
				return List.of(c.flag("low", false) ? line + "  1% " + lowText() : line);
			}

			@Override
			public int grade(Ctx c) {
				return grading(c, c.mc().getFps(), 60, 30, true);
			}

			@Override
			int color(Ctx c, int line) {
				return c.flag("colored", false) ? gradeColor(c, grade(c)) : c.style().text();
			}
		});
		MODULES.put("cps", new Lines() {
			List<String> lines(Ctx c) {
				return List.of(format(c.opt("format", "{left} | {right} CPS"), "left", Cps.left(), "right", Cps.right()));
			}
		});
		MODULES.put("coords", new Lines() {
			List<String> lines(Ctx c) {
				LocalPlayer p = c.player();
				double x = p == null ? 128.5 : p.getX(), y = p == null ? 64 : p.getY(), z = p == null ? -32.5 : p.getZ();
				String fmt = "1".equals(c.opt("decimals", "0")) ? "%.1f" : "%.0f";
				List<String> out = new ArrayList<>();
				if (c.flag("lines", false)) {
					out.add("X " + String.format(fmt, x));
					out.add("Y " + String.format(fmt, y));
					out.add("Z " + String.format(fmt, z));
				} else {
					out.add("XYZ " + String.format(fmt + " / " + fmt + " / " + fmt, x, y, z));
				}
				if (c.flag("biome", false) && p != null) {
					p.level().getBiome(p.blockPosition()).unwrapKey().ifPresent(k -> out.add(biomeName(k.identifier().getPath())));
				}
				if (c.flag("direction", true)) out.add(Compass.label(p == null ? 0 : p.getYRot(), false));
				if (c.flag("nether", false) && p != null) {
					boolean inNether = p.level().dimension().equals(net.minecraft.world.level.Level.NETHER);
					double k = inNether ? 8 : 0.125;
					out.add((inNether ? "Overworld " : "Nether ") + String.format("%.0f / %.0f", x * k, z * k));
				}
				return out;
			}
		});
		MODULES.put("direction", new Lines() {
			private int widest = -1;
			private boolean widestDegrees, widestSmooth;

			@Override
			int minWidth(Ctx c) {
				boolean degrees = c.flag("degrees", true), smooth = c.style().smooth();
				if (widest < 0 || degrees != widestDegrees || smooth != widestSmooth) {
					int w = 0;
					for (int yaw = 0; yaw < 360; yaw += 15) w = Math.max(w, width(c, Compass.label(yaw, degrees)));
					widest = w;
					widestDegrees = degrees;
					widestSmooth = smooth;
				}
				return widest;
			}

			List<String> lines(Ctx c) {
				return List.of(Compass.label(c.player() == null ? 0 : c.player().getYRot(), c.flag("degrees", true)));
			}
		});
		MODULES.put("ping", new Lines() {
			List<String> lines(Ctx c) {
				return List.of(format(c.opt("format", "{ping} ms"), "ping", latency(c)));
			}

			private int latency(Ctx c) {
				var player = c.player();
				var connection = c.mc().getConnection();
				if (player == null || connection == null) return 0;
				PlayerInfo info = connection.getPlayerInfo(player.getUUID());
				return info == null ? 0 : info.getLatency();
			}

			@Override
			public int grade(Ctx c) {
				return grading(c, latency(c), 80, 150, false);
			}

			@Override
			int color(Ctx c, int line) {
				return c.flag("colored", false) ? gradeColor(c, grade(c)) : c.style().text();
			}
		});
		MODULES.put("clock", new Lines() {
			List<String> lines(Ctx c) {
				String pattern = (c.flag("h24", true) ? "HH:mm" : "h:mm") + (c.flag("seconds", false) ? ":ss" : "")
						+ (c.flag("h24", true) ? "" : " a");
				String time = LocalTime.now().format(formatter(pattern));
				if (!c.flag("date", false)) return List.of(time);
				String date = c.opt("dateFormat", "dd.MM.yyyy");
				if (!DATE_FORMATS.contains(date)) date = "dd.MM.yyyy";
				return List.of(time, LocalDate.now().format(formatter(date)));
			}

			/** Made once per pattern, not every frame. */
			private final java.util.Map<String, DateTimeFormatter> formats = new java.util.HashMap<>();

			private DateTimeFormatter formatter(String pattern) {
				return formats.computeIfAbsent(pattern, DateTimeFormatter::ofPattern);
			}
		});
		MODULES.put("memory", new Lines() {
			List<String> lines(Ctx c) {
				Runtime r = Runtime.getRuntime();
				long used = (r.totalMemory() - r.freeMemory()) >> 20;
				long max = r.maxMemory() >> 20;
				// Several formats can be picked at once: kept as "a|b", shown side by side.
				String pattern = String.join("  ", c.opt("format", "{used}/{max} MB").split("\\|"));
				return List.of(format(pattern, "used", used, "max", max, "percent", used * 100 / Math.max(1, max)));
			}

			@Override
			public int grade(Ctx c) {
				Runtime r = Runtime.getRuntime();
				return grading(c, (r.totalMemory() - r.freeMemory()) * 100 / Math.max(1, r.maxMemory()), 70, 90, false);
			}

			@Override
			int color(Ctx c, int line) {
				return c.flag("colored", false) ? gradeColor(c, grade(c)) : c.style().text();
			}
		});
		MODULES.put("toggles", new Lines() {
			List<String> lines(Ctx c) {
				List<String> out = new ArrayList<>();
				LocalPlayer p = c.player();
				// Toggled sprint/sneak say so; held keys show too, while the player sprints or sneaks.
				if (c.flag("sprint", true)) {
					if (Features.sprintToggled()) out.add(Lang.tr("aerion.toggle.sprint"));
					else if (p != null && p.isSprinting()) out.add(Lang.tr("aerion.toggle.sprinting"));
				}
				if (c.flag("sneak", true)) {
					if (Features.sneakToggled()) out.add(Lang.tr("aerion.toggle.sneak"));
					else if (p != null && p.isShiftKeyDown()) out.add(Lang.tr("aerion.toggle.sneaking"));
				}
				if (c.flag("fullbright", true) && Features.fullbrightOn()) out.add(Lang.tr("aerion.toggle.fullbright"));
				if (c.flag("freelook", true) && Features.freelookActive()) out.add(Lang.tr("aerion.toggle.freelook"));
				if (out.isEmpty() && c.preview()) out.add(Lang.tr("aerion.toggle.sprint"));
				return out;
			}
		});
		MODULES.put("potions", new Effects());
		MODULES.put("speed", new Lines() {
			@Override
			int minWidth(Ctx c) {
				// As wide as the widest speed one is likely to reach (elytra and boats: two digits).
				return width(c, format(c.opt("format", "{speed} m/s"), "speed", c.flag("decimals", true) ? "88.88" : "88"));
			}

			List<String> lines(Ctx c) {
				LocalPlayer p = c.player();
				double dx = p == null ? 0.2 : p.getX() - p.xo, dy = p == null ? 0 : p.getY() - p.yo, dz = p == null ? 0.1 : p.getZ() - p.zo;
				double sq = dx * dx + dz * dz + (c.flag("vertical", false) ? dy * dy : 0);
				String value = String.format(c.flag("decimals", true) ? "%.2f" : "%.0f", Math.sqrt(sq) * 20);
				return List.of(format(c.opt("format", "{speed} m/s"), "speed", value));
			}
		});
		MODULES.put("death", new Lines() {
			List<String> lines(Ctx c) {
				LocalPlayer p = c.player();
				var last = p == null ? java.util.Optional.<net.minecraft.core.GlobalPos>empty() : p.getLastDeathLocation();
				if (last.isEmpty()) return c.preview() ? List.of(Lang.tr("aerion.hud.death") + " 128 / 64 / -32") : List.of();
				var pos = last.get().pos();
				String line = Lang.tr("aerion.hud.death") + " " + pos.getX() + " / " + pos.getY() + " / " + pos.getZ();
				if (p != null && c.flag("distance", true) && last.get().dimension().equals(p.level().dimension())) {
					line += String.format("  %.0f m", Math.sqrt(p.distanceToSqr(pos.getX(), pos.getY(), pos.getZ())));
				}
				return List.of(line);
			}
		});
		MODULES.put("session", new Lines() {
			List<String> lines(Ctx c) {
				long s = Features.sessionMillis() / 1000;
				String time = s / 3600 + ":" + String.format("%02d:%02d", s / 60 % 60, s % 60);
				return List.of(c.flag("label", true) ? Lang.tr("aerion.hud.session") + " " + time : time);
			}
		});
		MODULES.put("day", new Lines() {
			List<String> lines(Ctx c) {
				var level = c.mc().level;
				if (level == null) return List.of(Lang.tr("aerion.hud.day") + " 12");
				long t = WorldLook.actual(() -> Game.dayTime(level));
				// Days the world has been running (as other day counters show; /time set doesn't reset it).
				long days = level.getGameTime() / 24000;
				String day = Lang.tr("aerion.hud.day") + " " + days;
				if (!c.flag("time", true)) return List.of(day);
				long ofDay = (t + 6000) % 24000;
				return List.of(day + "  " + String.format("%02d:%02d", ofDay / 1000, ofDay % 1000 * 60 / 1000));
			}
		});
		MODULES.put("light", new Lines() {
			private int block(Ctx c) {
				var player = c.player();
				var level = c.mc().level;
				return player == null || level == null ? 12 : level.getBrightness(LightLayer.BLOCK, player.blockPosition());
			}

			private int sky(Ctx c) {
				var player = c.player();
				var level = c.mc().level;
				if (player == null || level == null) return 15;
				return Math.max(0, level.getBrightness(LightLayer.SKY, player.blockPosition()) - level.getSkyDarken());
			}

			List<String> lines(Ctx c) {
				String line = Lang.tr("aerion.hud.light") + " " + block(c);
				return List.of(c.flag("sky", false) ? line + "  " + Lang.tr("aerion.hud.sky") + " " + sky(c) : line);
			}

			@Override
			public int grade(Ctx c) {
				int l = block(c);
				return l > 7 ? 0 : l > 0 ? 1 : 2;
			}

			@Override
			int color(Ctx c, int line) {
				return c.flag("colored", true) ? gradeColor(c, grade(c)) : c.style().text();
			}
		});
		MODULES.put("packs", new Lines() {
			List<String> lines(Ctx c) {
				List<String> out = new ArrayList<>();
				for (var pack : c.mc().getResourcePackRepository().getSelectedPacks()) {
					if (pack.isRequired()) continue;
					out.add(pack.getTitle().getString());
				}
				if (out.isEmpty()) return c.flag("hideEmpty", true) && !c.preview() ? List.of() : List.of(Lang.tr("aerion.hud.noPacks"));
				java.util.Collections.reverse(out);
				return c.flag("all", false) ? out : List.of(out.get(0));
			}
		});
		MODULES.put("reach", new Lines() {
			List<String> lines(Ctx c) {
				double r = Combat.reach();
				// Hidden a while after the last hit, when asked to.
				if (!c.preview() && c.flag("hideIdle", false) && Combat.sinceReach() > 10_000) return List.of();
				String value = r < 0 ? (c.preview() ? "3.12" : "-") : String.format("%.2f", r);
				return List.of(format(c.opt("format", "{reach} m"), "reach", value));
			}
		});
		MODULES.put("combo", new Lines() {
			List<String> lines(Ctx c) {
				int n = c.preview() ? 3 : Combat.combo();
				if (n == 0 && c.flag("hideZero", true)) return List.of();
				return List.of(format(c.opt("format", "{combo} Combo"), "combo", n));
			}
		});
		MODULES.put("stopwatch", new Lines() {
			List<String> lines(Ctx c) {
				long ms;
				if ("down".equals(c.opt("mode", "up"))) {
					// A countdown shows what is left: the whole time before it starts, 0 once it ran out.
					long total = (Math.max(0, Math.min(120, c.num("minutes", 5))) * 60L + Math.max(0, Math.min(59, c.num("seconds", 0)))) * 1000L;
					ms = Math.max(0, total - Stopwatch.millis());
				} else {
					ms = c.preview() && Stopwatch.millis() == 0 ? 83_400 : Stopwatch.millis();
				}
				return List.of(String.format("%d:%02d.%d", ms / 60_000, ms / 1000 % 60, ms / 100 % 10));
			}

			@Override
			int color(Ctx c, int line) {
				// A countdown that just ran out blinks red for five seconds.
				long since = System.currentTimeMillis() - Stopwatch.finishedAt();
				if (Stopwatch.finishedAt() > 0 && since < 5000 && "down".equals(c.opt("mode", "up"))) {
					return Colors.alpha(0xFFFF5555, (int) (150 + 105 * Math.sin(since / 120.0)));
				}
				return c.style().text();
			}

			@Override
			int minWidth(Ctx c) {
				return Hud.width(c, "00:00.0");
			}
		});
		MODULES.put("server", new Lines() {
			List<String> lines(Ctx c) {
				var server = c.mc().getCurrentServer();
				if (server != null && !c.mc().isLocalServer()) return List.of(server.ip);
				if (c.flag("hideSingle", false) && !c.preview()) return List.of();
				return List.of(c.preview() && server == null ? "play.example.net" : Lang.tr("aerion.hud.singleplayer"));
			}
		});
		MODULES.put("cooldowns", new Cooldowns());
		MODULES.put("armorWarn", new Lines() {
			private boolean warned;

			private int threshold(Ctx c) {
				try {
					return Integer.parseInt(c.opt("threshold", "15"));
				} catch (NumberFormatException e) {
					return 15;
				}
			}

			List<String> lines(Ctx c) {
				List<String> out = new ArrayList<>();
				if (c.player() != null) {
					List<ItemStack> items = new ArrayList<>();
					for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
						items.add(c.player().getItemBySlot(slot));
					}
					if (c.flag("held", true)) items.add(c.player().getMainHandItem());
					for (ItemStack i : items) {
						if (i.isEmpty() || !i.isDamageableItem()) continue;
						int percent = (i.getMaxDamage() - i.getDamageValue()) * 100 / i.getMaxDamage();
						if (percent <= threshold(c)) out.add(i.getHoverName().getString() + " " + percent + "%");
					}
				}
				if (!c.preview()) {
					if (!out.isEmpty() && !warned && c.flag("sound", true)) {
						pl.aerion.mod.platform.Game.uiSound(SoundEvents.NOTE_BLOCK_PLING, 1.2f);
					}
					warned = !out.isEmpty();
				}
				if (out.isEmpty() && c.preview()) out.add(Lang.tr("aerion.module.armorWarn") + " 12%");
				return out;
			}

			@Override
			String icon(Ctx c, int line) {
				return "armorWarn";
			}

			@Override
			int color(Ctx c, int line) {
				if (!c.flag("blink", true)) return 0xFFFF5555;
				return Colors.alpha(0xFFFF5555, (int) (170 + 85 * Math.sin(System.currentTimeMillis() / 200.0)));
			}
		});
		MODULES.put("totemWarn", new Lines() {
			private boolean warned;
			private LocalPlayer seen;
			/** The tick when the off hand last held a totem (or when the counting started). */
			private int since;

			List<String> lines(Ctx c) {
				if (c.preview()) return List.of(message(c));
				LocalPlayer p = c.player();
				boolean warn = false;
				if (p != null && p.isAlive() && !p.isCreative() && !p.isSpectator()) {
					// A new player object (joining, respawning) starts the counting again.
					if (p != seen || p.tickCount < since) {
						seen = p;
						since = p.tickCount;
					}
					if (p.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || (c.flag("owned", true) && !hasTotem(p))) since = p.tickCount;
					else warn = p.tickCount - since >= Math.max(0, Math.min(300, c.num("seconds", 30))) * 20;
				}
				if (warn && !warned && c.flag("sound", true)) pl.aerion.mod.platform.Game.uiSound(SoundEvents.NOTE_BLOCK_PLING, 0.8f);
				warned = warn;
				return warn ? List.of(message(c)) : List.of();
			}

			/** The player's own text (placeholders filled in, as in the custom text module) or the default one. */
			private static String message(Ctx c) {
				String own = c.opt("text", "").trim();
				return own.isEmpty() ? Lang.tr("aerion.hud.noTotem") : fill(c, own);
			}

			@Override
			String icon(Ctx c, int line) {
				return "armorWarn";
			}

			private static boolean hasTotem(LocalPlayer p) {
				var inv = p.getInventory();
				for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) return true;
				return false;
			}

			@Override
			int color(Ctx c, int line) {
				if (!c.flag("blink", true)) return 0xFFFF5555;
				return Colors.alpha(0xFFFF5555, (int) (170 + 85 * Math.sin(System.currentTimeMillis() / 200.0)));
			}
		});
		MODULES.put("text", new Lines() {
			List<String> lines(Ctx c) {
				String pattern = c.opt("text", DEFAULT_TEXT);
				if (pattern.isBlank()) return c.preview() ? List.of(Lang.tr("aerion.module.text")) : List.of();
				List<String> out = new ArrayList<>();
				// "\n" typed in the text starts a new line.
				for (String line : pattern.split("\\\\n", -1)) out.add(fill(c, line));
				return out;
			}
		});
		MODULES.put("bossbar", new GameElement("bossbar", 182, 20));
		MODULES.put("scoreboard", new GameElement("scoreboard", 90, 100));
		MODULES.put("chatbox", new GameElement("chatbox", 320, 90));
		MODULES.put("title", new GameElement("title", 260, 68));
		MODULES.put("actionbar", new GameElement("actionbar", 200, 12));
		MODULES.put("totems", new Counter(false, new Counter.Row("totem", Items.TOTEM_OF_UNDYING)));
		MODULES.put("items", new Counter(true,
				new Counter.Row("arrow", Items.ARROW),
				new Counter.Row("pearl", Items.ENDER_PEARL),
				new Counter.Row("gapple", Items.GOLDEN_APPLE),
				new Counter.Row("rocket", Items.FIREWORK_ROCKET),
				new Counter.Row("xp", Items.EXPERIENCE_BOTTLE)));
		MODULES.put("armor", new Armor());
		MODULES.put("keystrokes", new Keystrokes());
		MODULES.put("minimap", new Minimap());
		MODULES.put("blockInfo", new BlockInfo());
		MODULES.put("fpsGraph", new FpsGraph());
		MODULES.put("playerList", new PlayerList());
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

	/** Active effects: the game's icon, name, level and time, each optional. */
	static final class Effects implements Module {
		private record Row(Holder<MobEffect> effect, String text, int ticks) {}

		private static int iconSize(Ctx c) {
			try {
				return Math.max(9, Math.min(18, Integer.parseInt(c.opt("iconSize", "12"))));
			} catch (NumberFormatException e) {
				return 12;
			}
		}

		private static String text(Ctx c, String name, int level, String time) {
			StringBuilder out = new StringBuilder();
			if (c.flag("name", true)) out.append(name);
			if (level > 1 && c.flag("level", true)) out.append(out.isEmpty() ? "" : " ").append(roman(level));
			if (c.flag("duration", true)) out.append(out.isEmpty() ? "" : "  ").append(time);
			return out.toString();
		}

		private static List<Row> rows(Ctx c) {
			List<Row> out = new ArrayList<>();
			if (c.player() != null) {
				for (MobEffectInstance e : c.player().getActiveEffects()) {
					String time = e.isInfiniteDuration() ? "∞" : time(e.getDuration());
					out.add(new Row(e.getEffect(), text(c, e.getEffect().value().getDisplayName().getString(), e.getAmplifier() + 1, time),
							e.isInfiniteDuration() ? Integer.MAX_VALUE : e.getDuration()));
				}
			}
			if (out.isEmpty() && c.preview()) {
				out.add(new Row(MobEffects.SPEED, text(c, MobEffects.SPEED.value().getDisplayName().getString(), 2, "1:30"), 1800));
			}
			return out;
		}

		/** Room before the text: the icon (with a colour strip before it), or a colour swatch without one. */
		private static int lead(Ctx c) {
			boolean colors = c.flag("colors", true);
			return c.flag("icon", true) ? iconSize(c) + 3 + (colors ? 4 : 0) : colors ? 7 : 0;
		}

		private static int rowHeight(Ctx c) {
			return c.flag("icon", true) ? Math.max(LINE, iconSize(c) + 1) : LINE;
		}

		@Override
		public int[] size(Ctx c) {
			List<Row> list = rows(c);
			if (list.isEmpty()) return new int[] {0, 0};
			int w = 0;
			for (Row r : list) w = Math.max(w, Hud.width(c, r.text));
			int p = c.style().padding();
			return new int[] {lead(c) + w + 2 * p, list.size() * rowHeight(c) - 1 + 2 * p};
		}

		@Override
		public void draw(Ctx c, Gfx g) {
			int p = c.style().padding(), h = rowHeight(c), y = p, lead = lead(c);
			boolean icon = c.flag("icon", true);
			for (Row r : rows(c)) {
				int tint = 0xFF000000 | r.effect.value().getColor();
				if (icon) {
					int size = iconSize(c), ix = p;
					if (c.flag("colors", true)) {
						g.fill(p, y + 1, p + 2, y + h - 2, tint);
						ix += 4;
					}
					g.sprite(Game.effectSprite(r.effect), ix, y, size, size);
				} else if (c.flag("colors", true)) {
					g.fill(p, y + (h - 5) / 2, p + 5, y + (h - 5) / 2 + 5, tint);
				}
				int color = c.flag("tintText", false) ? tint : c.style().text();
				// Fading in and out in the last ten seconds.
				if (c.flag("blink", false) && r.ticks < 200) {
					color = Colors.alpha(color, (int) (130 + 125 * Math.sin(System.currentTimeMillis() / 150.0)));
				}
				Hud.text(c, g, r.text, p + lead, y + (h - 9) / 2, color, c.style().shadow());
				y += h;
			}
		}
	}

	/** Whether the module replaces the icons the game draws in the corner. */
	public static boolean hidesGameEffects() {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null || !cfg.enabled()) return false;
		JsonObject m = cfg.module("potions");
		return HudConfig.bool(m, "enabled", false) && "1".equals(HudConfig.opt(m, "hideVanilla", "1"));
	}

	/** How many of some items the player carries, each with its icon or name. */
	static final class Counter implements Module {
		record Row(String key, Item item) {}

		private final boolean hideZero;
		private final List<Row> rows;

		Counter(boolean hideZero, Row... rows) {
			this.hideZero = hideZero;
			this.rows = List.of(rows);
		}

		private static int count(Ctx c, Item item) {
			if (c.player() == null) return 0;
			var inv = c.player().getInventory();
			int n = 0;
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack s = inv.getItem(i);
				if (s.is(item)) n += s.getCount();
			}
			return n;
		}

		private List<Row> shown(Ctx c) {
			List<Row> out = new ArrayList<>();
			for (Row r : rows) {
				if (rows.size() > 1 && !c.flag(r.key, true)) continue;
				if (!c.preview() && c.flag("hideZero", hideZero) && count(c, r.item) == 0) continue;
				out.add(r);
			}
			return out;
		}

		private String label(Ctx c, Row r) {
			String n = format(c.opt("format", "{count}"), "count", count(c, r.item));
			return c.flag("icon", true) ? n : new ItemStack(r.item).getHoverName().getString() + ": " + n;
		}

		@Override
		public int[] size(Ctx c) {
			List<Row> list = shown(c);
			if (list.isEmpty()) return new int[] {0, 0};
			int p = c.style().padding(), w = 0;
			for (Row r : list) w = Math.max(w, Hud.width(c, label(c, r)));
			boolean icon = c.flag("icon", true);
			return new int[] {(icon ? 19 : 0) + w + 2 * p, list.size() * (icon ? 17 : LINE) - 1 + 2 * p};
		}

		@Override
		public void draw(Ctx c, Gfx g) {
			int p = c.style().padding(), y = p;
			boolean icon = c.flag("icon", true);
			for (Row r : shown(c)) {
				int color = c.flag("warn", true) && count(c, r.item) == 0 ? 0xFFFF5555 : c.style().text();
				if (icon) g.item(new ItemStack(r.item), p, y);
				Hud.text(c, g, label(c, r), p + (icon ? 19 : 0), icon ? y + 4 : y, color, c.style().shadow());
				y += icon ? 17 : LINE;
			}
		}
	}

	/**
	 * Items waiting out their cooldown (ender pearl, chorus fruit, a disabled shield, wind charge…):
	 * the item and a bar of the time left. Only items in the hotbar and the off hand are looked at.
	 */
	static final class Cooldowns implements Module {
		private static final int BAR = 34;

		private List<ItemStack> waiting(Ctx c) {
			List<ItemStack> out = new ArrayList<>();
			if (c.preview() && (c.player() == null || !any(c))) {
				out.add(new ItemStack(Items.ENDER_PEARL));
				out.add(new ItemStack(Items.SHIELD));
				return out;
			}
			if (c.player() == null) return out;
			var cd = c.player().getCooldowns();
			if (c.flag("attack", false) && c.player().getAttackStrengthScale(0f) < 1f && !c.player().getMainHandItem().isEmpty()) {
				out.add(c.player().getMainHandItem());
			}
			List<net.minecraft.world.item.Item> seen = new ArrayList<>();
			for (int i = 0; i <= 9; i++) {
				ItemStack s = i < 9 ? c.player().getInventory().getItem(i) : c.player().getOffhandItem();
				if (s.isEmpty() || seen.contains(s.getItem()) || !cd.isOnCooldown(s) || !c.flag(kind(s), true)) continue;
				seen.add(s.getItem());
				out.add(s);
			}
			return out;
		}

		/** Which switch an item's cooldown answers to. */
		private static String kind(ItemStack s) {
			if (s.is(Items.ENDER_PEARL)) return "pearl";
			if (s.is(Items.CHORUS_FRUIT)) return "chorus";
			if (s.is(Items.SHIELD)) return "shield";
			if (s.is(Items.WIND_CHARGE)) return "windCharge";
			if (s.is(net.minecraft.tags.ItemTags.SWORDS) || s.is(net.minecraft.tags.ItemTags.AXES) || s.is(Items.MACE) || s.is(Items.TRIDENT)) return "weapons";
			return "other";
		}

		private boolean any(Ctx c) {
			var cd = c.player().getCooldowns();
			for (int i = 0; i < 9; i++) if (cd.isOnCooldown(c.player().getInventory().getItem(i))) return true;
			return cd.isOnCooldown(c.player().getOffhandItem());
		}

		private float left(Ctx c, ItemStack s, int index) {
			if (c.player() != null && index == 0 && c.flag("attack", false) && s == c.player().getMainHandItem() && c.player().getAttackStrengthScale(0f) < 1f) {
				return 1f - c.player().getAttackStrengthScale(0f);
			}
			if (c.player() == null || !c.player().getCooldowns().isOnCooldown(s)) return index == 0 ? 0.6f : 0.3f;
			return c.player().getCooldowns().getCooldownPercent(s, 0f);
		}

		@Override
		public int[] size(Ctx c) {
			List<ItemStack> list = waiting(c);
			if (list.isEmpty()) return new int[] {0, 0};
			int p = c.style().padding();
			return new int[] {19 + BAR + 2 * p, list.size() * 17 - 1 + 2 * p};
		}

		@Override
		public void draw(Ctx c, Gfx g) {
			int p = c.style().padding(), y = p;
			int accent = c.theme() != null ? c.theme().accent : 0xFFFFE25A;
			List<ItemStack> list = waiting(c);
			for (int i = 0; i < list.size(); i++) {
				g.item(list.get(i), p, y);
				float k = Math.max(0, Math.min(1, left(c, list.get(i), i)));
				int bx = p + 19, by = y + 7;
				g.fill(bx, by, bx + BAR, by + 3, 0x60000000);
				g.fill(bx, by, bx + Math.round(BAR * k), by + 3, 0xFF000000 | accent);
				y += 17;
			}
		}
	}

	/** Armour pieces (and optionally the held item) with their durability. */
	static final class Armor implements Module {
		/** The pieces worn, then (counted by `hands`) the held items. */
		private record Worn(List<ItemStack> items, int armor) {}

		private Worn worn(Ctx c) {
			List<ItemStack> out = new ArrayList<>();
			if (c.player() == null) return new Worn(out, 0);
			for (EquipmentSlot s : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
				ItemStack i = c.player().getItemBySlot(s);
				if (!i.isEmpty()) out.add(i);
			}
			int armor = out.size();
			if (c.flag("hand", true) && !c.player().getMainHandItem().isEmpty()) out.add(c.player().getMainHandItem());
			if (c.flag("offhand", false) && !c.player().getOffhandItem().isEmpty()) out.add(c.player().getOffhandItem());
			return new Worn(out, armor);
		}

		private String label(Ctx c, ItemStack i) {
			String mode = c.opt("durability", "percent");
			if (!i.isDamageableItem() || mode.equals("none")) return i.getCount() > 1 ? String.valueOf(i.getCount()) : "";
			int left = i.getMaxDamage() - i.getDamageValue();
			return mode.equals("value") ? String.valueOf(left) : (left * 100 / i.getMaxDamage()) + "%";
		}

		private boolean vertical(Ctx c) {
			return !c.opt("layout", "vertical").equals("horizontal");
		}

		/** Slots like the inventory's behind each item. */
		private static boolean slots(Ctx c) {
			return "vanilla".equals(c.opt("look", "plain"));
		}

		/** With the game's look the hotbar's frame (3 px) is the padding. */
		private static int pad(Ctx c) {
			return slots(c) ? 3 : c.style().padding();
		}

		/** The game's look draws its own hotbar frame instead of the style's box. */
		@Override
		public boolean boxed(Ctx c) {
			return !slots(c);
		}

		/** How opaque the module is now (it fades in and out with the HUD). */
		private static float shown(Ctx c) {
			return ((c.style().text() >>> 24) & 0xFF) / 255f;
		}

		/**
		 * The hotbar's frame around the slots: its edge, then grey everywhere but the slots, which
		 * stay see-through like the game's.
		 */
		private void frame(Ctx c, Gfx g, List<int[]> cells) {
			int[] s = size(c);
			int w = s[0], h = s[1];
			float k = shown(c);
			Draw.vanillaEdge(g, 0, 0, w, h, k);
			int mid = Colors.alpha(Draw.V_MID, Math.round(255 * k));
			// Grey row by row: in each pixel row, between the slots crossing it.
			for (int y = 2; y < h - 2; y++) {
				int from = 2;
				List<int[]> row = new ArrayList<>();
				for (int[] r : cells) if (y >= r[1] && y < r[1] + 18) row.add(r);
				row.sort((u, v) -> Integer.compare(u[0], v[0]));
				for (int[] r : row) {
					if (r[0] > from) g.fill(from, y, r[0], y + 1, mid);
					from = Math.max(from, r[0] + 18);
				}
				if (from < w - 2) g.fill(from, y, w - 2, y + 1, mid);
			}
			for (int[] r : cells) Draw.vanillaCell(g, r[0], r[1], 18, 18, k);
		}

		/** Room between the armour and the held items. */
		private static int split(Ctx c, Worn w) {
			return c.flag("split", true) && w.armor > 0 && w.items.size() > w.armor ? 5 : 0;
		}

		@Override
		public int[] size(Ctx c) {
			Worn w = worn(c);
			List<ItemStack> list = w.items;
			int n = list.isEmpty() && c.preview() ? 4 : list.size();
			if (n == 0) return new int[] {0, 0};
			int p = pad(c), cell = slots(c) ? 18 : 16, step = slots(c) ? 19 : 17;
			int text = 0;
			for (ItemStack i : list) text = Math.max(text, Hud.width(c, label(c, i)));
			if (list.isEmpty()) text = Hud.width(c, "100%");
			int gap = split(c, w);
			return vertical(c)
					? new int[] {cell + (text > 0 ? text + 3 : 0) + 2 * p, n * step - 1 + gap + 2 * p}
					: new int[] {n * Math.max(cell + 2, text + 2) + gap + 2 * p, cell + (text > 0 ? LINE : 0) + 2 * p};
		}

		/** The game's own durability colour: green when whole, through yellow, red when nearly broken. */
		private static int wear(ItemStack i) {
			return 0xFF000000 | i.getBarColor();
		}

		@Override
		public void draw(Ctx c, Gfx g) {
			Worn w = worn(c);
			List<ItemStack> list = w.items;
			int p = pad(c);
			boolean slots = slots(c);
			int cell = slots ? 18 : 16, step = slots ? 19 : 17, inset = slots ? 1 : 0;
			int text = 0;
			for (ItemStack i : list) text = Math.max(text, Hud.width(c, label(c, i)));
			int across = Math.max(cell + 2, text + 2);
			int gap = split(c, w);
			if (slots) {
				List<int[]> cells = new ArrayList<>();
				int n = list.isEmpty() && c.preview() ? 4 : list.size();
				for (int k = 0; k < n; k++) {
					int shift = k >= w.armor && !list.isEmpty() ? gap : 0;
					cells.add(vertical(c) ? new int[] {p, p + k * step + shift} : new int[] {p + k * across + shift + (across - cell) / 2, p});
				}
				frame(c, g, cells);
			}
			for (int k = 0; k < list.size(); k++) {
				ItemStack i = list.get(k);
				boolean held = k >= w.armor;
				int shift = held ? gap : 0;
				String l = label(c, i);
				int color = c.style().text();
				if (i.isDamageableItem() && c.flag("colored", true)) color = wear(i);
				if (vertical(c)) {
					int y = p + k * step + shift;
					g.item(i, p + inset, y + inset);
					Hud.text(c, g, l, p + cell + 3, y + (cell - 8) / 2, color, c.style().shadow());
				} else {
					int x = p + k * across + shift;
					g.item(i, x + (across - 16) / 2, p + inset);
					Hud.text(c, g, l, x + (across - Hud.width(c, l)) / 2, p + cell + 1, color, c.style().shadow());
				}
			}
			if (list.isEmpty() && c.preview()) {
				for (int k = 0; k < 4; k++) {
					if (!slots) g.fill(p + 2, p + 2 + k * 17, p + 14, p + 14 + k * 17, 0x55FFFFFF);
				}
			}
		}
	}

	/** Movement keys and mouse buttons, lit while held; CPS under the mouse buttons. */
	static final class Keystrokes implements Module {
		static final int GAP = 2;
		private static final Map<String, Float> PRESS = new HashMap<>();

		private static int keySize(Ctx c) {
			try {
				return Math.max(12, Math.min(30, Integer.parseInt(c.opt("keySize", "18"))));
			} catch (NumberFormatException e) {
				return 18;
			}
		}

		@Override
		public int[] size(Ctx c) {
			int p = c.style().padding(), k = keySize(c);
			int full = (c.flag("wasd", true) ? 2 : 0) + (c.flag("mouse", true) ? 1 : 0);
			int h = full * k + Math.max(0, full - 1) * GAP;
			if (c.flag("space", true)) h += (full > 0 ? GAP : 0) + k / 2;
			return new int[] {3 * k + 2 * GAP + 2 * p, Math.max(k / 2, h) + 2 * p};
		}

		private void key(Ctx c, Gfx g, int x, int y, int w, int h, String label, boolean down) {
			Style s = c.style();
			String pressed = c.opt("pressed", "accent");
			int accent = Chroma.parse(pressed, 0xFF7AA2FF);
			int body = down ? Colors.alpha(accent, 0xCC) : (s.background() != 0 ? s.background() : 0x66000000);
			// Presses fade in and out and sink a pixel, rather than switching.
			String id = x + "," + y + label;
			float t = c.flag("animate", true) && AerionMenu.animationsOn() ? PRESS.merge(id, 0f, (old, z) -> old) : down ? 1f : 0f;
			t += ((down ? 1f : 0f) - t) * Math.min(1f, Hud.dt * 18f);
			if (Math.abs((down ? 1f : 0f) - t) < 0.02f) t = down ? 1f : 0f;
			PRESS.put(id, t);
			int idle = s.background() != 0 ? s.background() : 0x66000000;
			body = Colors.mix(idle, Colors.alpha(accent, 0xCC), t);
			int dy = Math.round(t);
			Draw.rounded(g, x, y + dy, w, h - dy, s.radius(), body);
			int color = Colors.mix(s.text(), 0xFF111111, t);
			Hud.text(c, g, label, x + (w - Hud.width(c, label)) / 2, y + dy + (h - 8) / 2, color, s.shadow() && t < 0.5f);
		}

		@Override
		public void draw(Ctx c, Gfx g) {
			var o = c.mc().options;
			int p = c.style().padding(), k = keySize(c);
			int col = k + GAP;
			int y = p;
			if (c.flag("wasd", true)) {
				key(c, g, p + col, y, k, k, o.keyUp.getTranslatedKeyMessage().getString(), o.keyUp.isDown());
				y += col;
				key(c, g, p, y, k, k, o.keyLeft.getTranslatedKeyMessage().getString(), o.keyLeft.isDown());
				key(c, g, p + col, y, k, k, o.keyDown.getTranslatedKeyMessage().getString(), o.keyDown.isDown());
				key(c, g, p + 2 * col, y, k, k, o.keyRight.getTranslatedKeyMessage().getString(), o.keyRight.isDown());
				y += col;
			}
			if (c.flag("mouse", true)) {
				int w = (3 * k + GAP) / 2;
				boolean cps = c.flag("cps", true);
				key(c, g, p, y, w, k, cps ? Cps.left() + " CPS" : "LMB", o.keyAttack.isDown());
				key(c, g, p + w + GAP, y, w, k, cps ? Cps.right() + " CPS" : "RMB", o.keyUse.isDown());
				y += col;
			}
			if (c.flag("space", true)) {
				key(c, g, p, y, 3 * k + 2 * GAP, k / 2, "", o.keyJump.isDown());
			}
		}
	}

	/** The block under the crosshair: its item, name and, if wanted, how long the held tool takes to break it. */
	static final class BlockInfo implements Module {
		/** `ticks`: how long the held tool takes to break it (-1: it can't). */
		private record Seen(ItemStack item, String name, int ticks) {}

		private static Seen seen(Ctx c) {
			var level = c.mc().level;
			if (level != null && c.mc().hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
				BlockState state = level.getBlockState(hit.getBlockPos());
				if (!state.isAir()) {
					int ticks = -1;
					if (c.player() != null && state.getDestroySpeed(level, hit.getBlockPos()) >= 0) {
						float perTick = state.getDestroyProgress(c.player(), level, hit.getBlockPos());
						ticks = perTick <= 0 ? -1 : perTick >= 1 ? 0 : (int) Math.ceil(1 / perTick);
					}
					return new Seen(new ItemStack(state.getBlock().asItem()), state.getBlock().getName().getString(), ticks);
				}
			}
			if (!c.preview()) return null;
			ItemStack ore = new ItemStack(Items.DIAMOND_ORE);
			return new Seen(ore, ore.getHoverName().getString(), 15);
		}

		private static String detailLine(Ctx c, Seen s) {
			if (!c.flag("state", false)) return "";
			if (s.ticks < 0) return Lang.tr("aerion.hud.unbreakable");
			if (s.ticks == 0) return Lang.tr("aerion.hud.mineInstant");
			return Lang.tr("aerion.hud.mineTime").replace("{n}", String.format(Locale.ROOT, "%.2f", s.ticks / 20f));
		}

		@Override
		public int[] size(Ctx c) {
			Seen s = seen(c);
			if (s == null) return new int[] {0, 0};
			int p = c.style().padding();
			int w = Math.max(Hud.width(c, s.name), Hud.width(c, detailLine(c, s)));
			return new int[] {(s.item.isEmpty() ? 0 : 19) + w + 2 * p, 16 + 2 * p};
		}

		@Override
		public void draw(Ctx c, Gfx g) {
			Seen s = seen(c);
			if (s == null) return;
			int p = c.style().padding(), x = p;
			if (!s.item.isEmpty()) {
				g.item(s.item, p, p);
				x += 19;
			}
			String d = detailLine(c, s);
			if (d.isEmpty()) {
				Hud.text(c, g, s.name, x, p + 4, c.style().text(), c.style().shadow());
			} else {
				Hud.text(c, g, s.name, x, p, c.style().text(), c.style().shadow());
				Hud.text(c, g, d, x, p + 9, Colors.alpha(c.style().text(), 0xAA), c.style().shadow());
			}
		}
	}

	/** FPS over the last seconds, one sample every quarter second, the current value on top. */
	static final class FpsGraph implements Module {
		private static final int SAMPLES = 100;
		private static final int[] HISTORY = new int[SAMPLES];
		private static int next, count;
		private static long lastSample;

		private static void sample(Minecraft mc) {
			long now = System.currentTimeMillis();
			if (now - lastSample < 250) return;
			lastSample = now;
			HISTORY[next] = mc.getFps();
			next = (next + 1) % SAMPLES;
			count = Math.min(SAMPLES, count + 1);
		}

		private static int graphW(Ctx c) {
			return Math.max(50, Math.min(200, c.num("width", 100)));
		}

		private static int graphH(Ctx c) {
			return Math.max(20, Math.min(80, c.num("height", 40)));
		}

		@Override
		public int[] size(Ctx c) {
			int p = c.style().padding();
			return new int[] {graphW(c) + 2 * p, (c.flag("value", true) ? LINE + 2 : 0) + graphH(c) + 2 * p};
		}

		@Override
		public void draw(Ctx c, Gfx g) {
			Minecraft mc = c.mc();
			sample(mc);
			int p = c.style().padding(), w = graphW(c), h = graphH(c), y = p;
			boolean colored = c.flag("colored", true);
			boolean showLow = c.flag("low", false);
			if (c.flag("value", true)) {
				int fps = mc.getFps();
				String value = fps + " FPS" + (showLow ? "  1% " + lowText() : "");
				Hud.text(c, g, value, p, y, colored ? gradeColor(c, grading(c, fps, 60, 30, true)) : c.style().text(), c.style().shadow());
				y += LINE + 2;
			}
			int top = y, bottom = y + h;
			g.fill(p, bottom - 1, p + w, bottom, Colors.alpha(c.style().text(), 0x40));
			int peak = 60;
			for (int i = 0; i < count; i++) peak = Math.max(peak, HISTORY[i]);
			// A faint line at 60 FPS, the usual target.
			int line60 = bottom - Math.round(h * 60f / peak);
			if (line60 > top) g.fill(p, line60, p + w, line60 + 1, Colors.alpha(c.style().text(), 0x22));
			int cols = Math.min(count, w / 2);
			for (int i = 0; i < cols; i++) {
				int v = HISTORY[Math.floorMod(next - 1 - i, SAMPLES)];
				int bh = Math.max(1, Math.round(h * Math.min(1f, (float) v / peak)));
				int bx = p + w - (i + 1) * 2;
				int color = colored ? gradeColor(c, grading(c, v, 60, 30, true)) : c.style().text();
				g.fill(bx, bottom - bh, bx + 1, bottom, Colors.alpha(color, 0xCC));
			}
			// A line at the "1% low": how far the slowest frames drop.
			int low = showLow ? FrameTimes.low1() : 0;
			if (low > 0) {
				int ly = bottom - Math.max(1, Math.round(h * Math.min(1f, (float) low / peak)));
				int lc = colored ? gradeColor(c, grading(c, low, 60, 30, true)) : c.style().text();
				for (int lx = p; lx < p + w; lx += 4) g.fill(lx, ly, Math.min(p + w, lx + 2), ly + 1, Colors.alpha(lc, 0xEE));
			}
		}
	}

	/** Players on the server, sorted by name, with their ping and game mode if wanted. */
	static final class PlayerList extends Lines {
		@Override
		List<String> lines(Ctx c) {
			List<String> out = new ArrayList<>();
			var connection = c.mc().getConnection();
			if (connection == null) {
				if (c.preview()) {
					out.add("Alex  32 ms");
					out.add("Steve  45 ms");
				}
				return out;
			}
			int max = Math.max(1, Math.min(50, c.num("max", 10)));
			boolean ping = c.flag("ping", true), mode = c.flag("dimension", false);
			List<PlayerInfo> players = new ArrayList<>(connection.getOnlinePlayers());
			players.sort(Comparator.comparing(pi -> pi.getProfile().name().toLowerCase(Locale.ROOT)));
			for (PlayerInfo pi : players) {
				if (out.size() >= max) break;
				String line = pl.aerion.mod.features.Streamer.name(pi.getProfile().name());
				if (ping) line += "  " + pi.getLatency() + " ms";
				if (mode && pi.getGameMode() != null) line += "  " + pi.getGameMode().getShortDisplayName().getString();
				out.add(line);
			}
			return out;
		}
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
		// "vanilla": a box like the game's hotbar (see `paintBox`); its colour only says it is there.
		boolean vanilla = "vanilla".equals(bg);
		int background = switch (bg) {
			case "none" -> 0;
			case "vanilla" -> 0x78000000;
			case "theme" -> Colors.alpha(surface, opacity * 255 / 100);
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
		int radius = HudConfig.num(own.has("radius") ? own : base, "radius", 0);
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
			if (!(mod instanceof GameElement) && !NO_PREVIEW.contains(id)) {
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
