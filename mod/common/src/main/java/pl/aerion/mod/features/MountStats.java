package pl.aerion.mod.features;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Llama;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Containers;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Txt;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Gfx;

/**
 * A horse's stats (and a donkey's, mule's, llama's or camel's), for the HUD module "Horse stats"
 * and for the animal's own inventory screen (hud.json "features.mountStats", on unless switched
 * off). Speed in blocks a second, jump as the height it clears, health in hearts, a llama's
 * strength (how many chest rows it carries); each with a bar from the worst to the best a horse can
 * be born with (other animals are measured against a horse too: a donkey's 53 health on 26.4 fills
 * the bar), and for a horse, the one players breed, the mean of those bars as a score.
 *
 * <p>In the inventory the stats fill the empty space beside the animal's picture, where a chest's
 * slots would be (as in the game's screen with no chest), and the score sits at the end of the
 * title. An animal with a chest has its slots there: the stats go on a card beside the window.
 */
public final class MountStats {
	private MountStats() {}

	public static final Identifier HEART = Identifier.withDefaultNamespace("hud/heart/full");

	/** One row: its label, value, how good it is (0 to 1), its bar's colour and a heart after the value. */
	public record Row(String label, String value, float part, int color, boolean heart) {}

	/** `score`: 0–100 for a horse, -1 for other animals or when no row counts. */
	public record Stats(String name, List<Row> rows, int score) {}

	/**
	 * The height a jump clears, in blocks: the Minecraft Wiki's fit to heights measured in game
	 * (1.1 at the lowest strength, 0.4, to 5.3 at the highest, 1.0), the numbers players know.
	 */
	public static double jumpHeight(double strength) {
		double j = strength;
		return -0.1817584952 * j * j * j + 3.689713992 * j * j + 2.128599134 * j - 0.343930367;
	}

	/** Blocks a second from the movement speed attribute (20 ticks, and the game's ground friction). */
	public static double blocksPerSecond(double speed) {
		return speed * 43.17;
	}

	private static float part(double v, double min, double max) {
		return (float) Math.max(0, Math.min(1, (v - min) / (max - min)));
	}

	/** An animal's stats; `on` says which rows are wanted ("speed", "jump", "strength", "health"). */
	public static Stats of(AbstractHorse h, Predicate<String> on, boolean colored) {
		return of(h.getName().getString(), h.getAttributeValue(Attributes.MOVEMENT_SPEED),
				h instanceof Camel || h instanceof Llama ? -1 : h.getAttributeValue(Attributes.JUMP_STRENGTH),
				h.getHealth(), h.getMaxHealth(), h instanceof Llama l ? l.getStrength() : 0, h instanceof Horse, on, colored);
	}

	/** `jump` below 0: the animal doesn't jump when ridden (camels dash, llamas can't be steered). */
	public static Stats of(String name, double speed, double jump, float health, float maxHealth, int strength, boolean horse,
			Predicate<String> on, boolean colored) {
		int accent = Chroma.parse("accent", 0xFF7AA2FF);
		List<Row> rows = new ArrayList<>();
		float sum = 0;
		int n = 0;
		if (on.test("speed")) {
			float k = part(speed, 0.1125, 0.3375);
			rows.add(new Row(Lang.tr("aerion.horse.speed"), String.format(Locale.ROOT, "%.1f m/s", blocksPerSecond(speed)), k, colored ? 0xFF5AA9FF : accent, false));
			sum += k;
			n++;
		}
		if (jump >= 0 && on.test("jump")) {
			double m = jumpHeight(jump);
			float k = part(m, jumpHeight(0.4), jumpHeight(1.0));
			rows.add(new Row(Lang.tr("aerion.horse.jump"), Lang.tr("aerion.horse.blocks").replace("{n}", String.format(Locale.ROOT, "%.1f", m)), k, colored ? 0xFF55DD77 : accent, false));
			sum += k;
			n++;
		}
		if (strength > 0 && on.test("strength")) {
			float k = part(strength, 1, 5);
			rows.add(new Row(Lang.tr("aerion.horse.strength"), strength + "/5", k, colored ? 0xFFFFB347 : accent, false));
			sum += k;
			n++;
		}
		if (on.test("health")) {
			float k = part(maxHealth, 15, 30);
			String value = String.format(Locale.ROOT, "%.1f", maxHealth / 2f);
			// Hurt: what is left first.
			if (health < maxHealth - 0.01f) value = String.format(Locale.ROOT, "%.1f/", health / 2f) + value;
			rows.add(new Row(Lang.tr("aerion.horse.health"), value, k, colored ? 0xFFFF5555 : accent, true));
			sum += k;
			n++;
		}
		int score = n == 0 || !horse ? -1 : Math.round(sum / n * 100);
		return new Stats(name, rows, score);
	}

	// --- The animal's inventory ---

	private static boolean enabled() {
		HudConfig cfg = AerionClient.hud();
		return cfg != null && HudConfig.bool(cfg.feature("mountStats"), "enabled", true);
	}

	private static boolean option(String key) {
		HudConfig cfg = AerionClient.hud();
		return cfg == null || !"0".equals(HudConfig.opt(cfg.feature("mountStats"), key, key.equals("beside") ? "0" : "1"));
	}

	/** The game's inventories are 176 by 166 and centred. */
	private static final int W = 176, H = 166;
	/** Where a chest's slots are in the animal's inventory: 5 by 3 slots. */
	private static final int AREA_X = 79, AREA_Y = 17, AREA_W = 90, AREA_H = 54;
	private static final float SIZE = 7f;

	/**
	 * Score colours that read on the inventory's light grey (and on dark theme panels): green from
	 * 70%, amber from 40%, red below.
	 */
	private static int scoreColor(int score) {
		return score >= 70 ? 0xFF2E9E4A : score >= 40 ? 0xFFC98A0B : 0xFFD03A2E;
	}

	/**
	 * Drawn after the inventory's background (the slots and items come after): the stats in the
	 * chest's place or on a card beside the window, and the score at the end of the title.
	 */
	public static void drawInventory(Gfx g, int screenW, int screenH, LivingEntity mount, int chestColumns) {
		if (!(mount instanceof AbstractHorse h) || !enabled()) return;
		Stats s = of(h, MountStats::option, true);
		if (s.rows.isEmpty() && s.score < 0) return;
		int left = (screenW - W) / 2, top = (screenH - H) / 2;
		int[] ramp = Containers.previewRamp();
		int text = Containers.previewText();
		boolean beside = chestColumns > 0 || option("beside");
		if (s.score >= 0 && option("score") && !beside) {
			// A coloured tag at the end of the title: readable on the game's grey and any theme.
			String score = Lang.tr("aerion.opt.horseStats.score") + " " + s.score + "%";
			int tw = Math.round(Txt.width(score, SIZE)), x1 = left + W - 7, x0 = x1 - tw - 8;
			g.fill(x0 + 1, top + 4, x1 - 1, top + 15, scoreColor(s.score));
			g.fill(x0, top + 5, x1, top + 14, scoreColor(s.score));
			Txt.draw(g, score, x0 + 4, top + 9.5f, SIZE, 0xFFFFFFFF);
		}
		if (!beside) {
			if (s.rows.isEmpty()) return;
			inset(g, ramp, left + AREA_X, top + AREA_Y, AREA_W, AREA_H);
			int rowH = Math.min(17, (AREA_H - 4) / s.rows.size());
			int y = top + AREA_Y + 2 + Math.max(0, (AREA_H - 4 - rowH * s.rows.size()) / 2);
			for (Row r : s.rows) {
				row(g, r, left + AREA_X + 4, y, AREA_W - 8, rowH, text, ramp);
				y += rowH;
			}
			return;
		}
		// Beside the window: right of it, or left when the screen is too narrow.
		int cw = 104, rowH = 15;
		boolean header = s.score >= 0 && option("score");
		int ch = 8 + (header ? 12 : 0) + s.rows.size() * rowH;
		int x = left + W + 4;
		if (x + cw > screenW - 2) x = left - 4 - cw;
		if (x < 2) return;
		panel(g, ramp, x, top, cw, ch);
		int y = top + 5;
		if (header) {
			Txt.draw(g, Lang.tr("aerion.opt.horseStats.score"), x + 6, y + 4, SIZE, text);
			String score = s.score + "%";
			int tw = Math.round(Txt.width(score, SIZE)), x1 = x + cw - 6, x0 = x1 - tw - 8;
			g.fill(x0, y - 1, x1, y + 9, scoreColor(s.score));
			Txt.draw(g, score, x0 + 4, y + 4, SIZE, 0xFFFFFFFF);
			y += 12;
		}
		for (Row r : s.rows) {
			row(g, r, x + 6, y, cw - 12, rowH, text, ramp);
			y += rowH;
		}
	}

	/** One stat: its label, the value at the right (with a heart for health) and its bar below. */
	private static void row(Gfx g, Row r, int x, int y, int w, int h, int text, int[] ramp) {
		int cy = y + (h - 4) / 2;
		Txt.draw(g, r.label, x, cy, SIZE, Colors.alpha(text, 0xC0));
		int heart = r.heart ? 8 : 0;
		Txt.draw(g, r.value, x + w - heart - Txt.width(r.value, SIZE), cy, SIZE, text);
		if (r.heart) g.sprite(HEART, x + w - 7, cy - 3, 7, 7);
		int by = y + h - 4;
		g.fill(x, by, x + w, by + 2, Colors.alpha(ramp[2], 0x90));
		int fill = Math.round(w * r.part);
		if (fill > 0) g.fill(x, by, x + fill, by + 2, r.color);
	}

	/** A sunken box like the game's slots and picture frame: dark edge above and left, light below and right. */
	private static void inset(Gfx g, int[] ramp, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, ramp[5]);
		g.fill(x, y, x + w - 1, y + h - 1, ramp[1]);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, Colors.mix(ramp[3], ramp[4], 0.55f));
	}

	/** A raised panel like the inventory's own: black outline, light edge above and left, dark below and right. */
	private static void panel(Gfx g, int[] ramp, int x, int y, int w, int h) {
		g.fill(x + 1, y, x + w - 1, y + h, ramp[0]);
		g.fill(x, y + 1, x + w, y + h - 1, ramp[0]);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, ramp[2]);
		g.fill(x + 1, y + 1, x + w - 2, y + h - 2, ramp[5]);
		g.fill(x + 2, y + 2, x + w - 2, y + h - 2, ramp[4]);
	}
}
