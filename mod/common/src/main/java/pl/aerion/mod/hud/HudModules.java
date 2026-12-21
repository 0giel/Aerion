package pl.aerion.mod.hud;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Lang;
import pl.aerion.mod.features.Combat;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.features.Stopwatch;
import pl.aerion.mod.features.WorldLook;
import pl.aerion.mod.platform.Game;

import static pl.aerion.mod.hud.Hud.*;

/**
 * The HUD modules by id, in menu order. The text modules are written out here; the bigger ones
 * have files of their own (Armor, Effects, Keystrokes, Minimap…). Hud runs {@link #register()} once
 * when it loads.
 */
final class HudModules {
	private HudModules() {}

	/** Fills {@link Hud#MODULES}. */
	static void register() {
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
		MODULES.put("horseStats", new HorseStats());
		MODULES.put("fpsGraph", new FpsGraph());
		MODULES.put("playerList", new PlayerList());
	}
}
