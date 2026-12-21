package pl.aerion.mod.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Lang;
import pl.aerion.mod.platform.Gfx;

import pl.aerion.mod.hud.Hud.Module;

import static pl.aerion.mod.hud.Hud.*;

/**
 * A horse's stats (and a donkey's, mule's, llama's or camel's): the one looked at, up to 16 blocks
 * away, or the one ridden. Speed in blocks a second, jump as the height it clears, health in
 * hearts, a llama's strength (how many chest rows it carries); each with a bar from the worst to
 * the best a horse can be born with (other animals are measured against a horse too: a donkey's
 * 53 health on 26.4 fills the bar), and for a horse, the one players breed, the mean of those bars
 * as a score.
 */
final class HorseStats implements Module {
	/** How far a looked-at animal is found (the game's own pick reaches only a few blocks). */
	private static final double REACH = 16;
	private static final Identifier HEART = Identifier.withDefaultNamespace("hud/heart/full");

	/** One row: its label, value, how good it is (0 to 1), its bar's colour and a heart after the value. */
	private record Row(String label, String value, float part, int color, boolean heart) {}

	private record Seen(String name, List<Row> rows, int score) {}

	private static Seen cached;
	private static long cachedAt;
	private static boolean cachedPreview;

	/**
	 * The height a jump clears, in blocks: the Minecraft Wiki's fit to heights measured in game
	 * (1.1 at the lowest strength, 0.4, to 5.3 at the highest, 1.0), the numbers players know.
	 */
	static double jumpHeight(double strength) {
		double j = strength;
		return -0.1817584952 * j * j * j + 3.689713992 * j * j + 2.128599134 * j - 0.343930367;
	}

	/** Blocks a second from the movement speed attribute (20 ticks, and the game's ground friction). */
	static double blocksPerSecond(double speed) {
		return speed * 43.17;
	}

	private static float part(double v, double min, double max) {
		return (float) Math.max(0, Math.min(1, (v - min) / (max - min)));
	}

	/** The ridden animal, or the one under the crosshair (blocks in the way hide it). */
	private static AbstractHorse target(Ctx c) {
		var p = c.player();
		if (p == null || c.mc().level == null) return null;
		if (c.flag("ridden", true) && p.getVehicle() instanceof AbstractHorse h) return h;
		if (c.mc().hitResult instanceof EntityHitResult e && e.getEntity() instanceof AbstractHorse h) return h;
		Vec3 eye = p.getEyePosition(1f), dir = p.getViewVector(1f);
		double reach = REACH;
		HitResult block = p.pick(REACH, 1f, false);
		if (block.getType() != HitResult.Type.MISS) reach = block.getLocation().distanceTo(eye);
		Vec3 end = eye.add(dir.scale(reach));
		AbstractHorse best = null;
		double bestDist = Double.MAX_VALUE;
		for (AbstractHorse h : c.mc().level.getEntitiesOfClass(AbstractHorse.class, p.getBoundingBox().expandTowards(dir.scale(reach)).inflate(1))) {
			if (h == p.getVehicle() || h.isInvisible()) continue;
			var hit = h.getBoundingBox().inflate(h.getPickRadius()).clip(eye, end);
			if (hit.isPresent()) {
				double d = hit.get().distanceToSqr(eye);
				if (d < bestDist) {
					bestDist = d;
					best = h;
				}
			}
		}
		return best;
	}

	private static Seen seen(Ctx c) {
		long now = System.nanoTime();
		// size() and draw() both ask every frame: looking around once in 50 ms is enough.
		if (cachedPreview == c.preview() && now - cachedAt < 50_000_000L) return cached;
		cachedAt = now;
		cachedPreview = c.preview();
		AbstractHorse h = target(c);
		if (h != null) cached = of(c, h.getName().getString(), h.getAttributeValue(Attributes.MOVEMENT_SPEED),
				h instanceof Camel || h instanceof Llama ? -1 : h.getAttributeValue(Attributes.JUMP_STRENGTH),
				h.getHealth(), h.getMaxHealth(), h instanceof Llama l ? l.getStrength() : 0, h instanceof Horse);
		else cached = c.preview() ? of(c, Lang.tr("aerion.horse.sample"), 0.2475, 0.85, 26, 26, 0, true) : null;
		return cached;
	}

	private static Seen of(Ctx c, String name, double speed, double jump, float health, float maxHealth, int strength, boolean horse) {
		boolean colored = c.flag("colored", true);
		int accent = Chroma.parse("accent", 0xFF7AA2FF);
		List<Row> rows = new ArrayList<>();
		float sum = 0;
		int n = 0;
		if (c.flag("speed", true)) {
			float k = part(speed, 0.1125, 0.3375);
			rows.add(new Row(Lang.tr("aerion.horse.speed"), String.format(Locale.ROOT, "%.1f m/s", blocksPerSecond(speed)), k, colored ? 0xFF5AA9FF : accent, false));
			sum += k;
			n++;
		}
		if (jump >= 0 && c.flag("jump", true)) {
			double m = jumpHeight(jump);
			float k = part(m, jumpHeight(0.4), jumpHeight(1.0));
			rows.add(new Row(Lang.tr("aerion.horse.jump"), Lang.tr("aerion.horse.blocks").replace("{n}", String.format(Locale.ROOT, "%.1f", m)), k, colored ? 0xFF55DD77 : accent, false));
			sum += k;
			n++;
		}
		if (strength > 0 && c.flag("strength", true)) {
			float k = part(strength, 1, 5);
			rows.add(new Row(Lang.tr("aerion.horse.strength"), strength + "/5", k, colored ? 0xFFFFB347 : accent, false));
			sum += k;
			n++;
		}
		if (c.flag("health", true)) {
			float k = part(maxHealth, 15, 30);
			String value = String.format(Locale.ROOT, "%.1f", maxHealth / 2f);
			// Hurt: what is left first.
			if (health < maxHealth - 0.01f) value = String.format(Locale.ROOT, "%.1f/", health / 2f) + value;
			rows.add(new Row(Lang.tr("aerion.horse.health"), value, k, colored ? 0xFFFF5555 : accent, true));
			sum += k;
			n++;
		}
		if (rows.isEmpty() && !c.flag("name", true)) return null;
		int score = n == 0 || !horse ? -1 : Math.round(sum / n * 100);
		return new Seen(name, rows, score);
	}

	private static boolean bars(Ctx c) {
		return c.flag("bars", true);
	}

	private static int rowH(Ctx c) {
		return LINE + (bars(c) ? 4 : 0);
	}

	private static String scoreText(Ctx c, Seen s) {
		return s.score >= 0 && c.flag("score", true) ? s.score + "%" : "";
	}

	private static int valueWidth(Ctx c, Row r) {
		return Hud.width(c, r.value) + (r.heart ? 9 : 0);
	}

	@Override
	public int[] size(Ctx c) {
		Seen s = seen(c);
		if (s == null) return new int[] {0, 0};
		int p = c.style().padding();
		int w = 0, h = 0;
		if (c.flag("name", true)) {
			String score = scoreText(c, s);
			w = Hud.width(c, s.name) + (score.isEmpty() ? 0 : 8 + Hud.width(c, score));
			h = LINE + 2;
		}
		for (Row r : s.rows) w = Math.max(w, Hud.width(c, r.label) + 8 + valueWidth(c, r));
		w = Math.max(w, bars(c) && !s.rows.isEmpty() ? 80 : 0);
		h += s.rows.size() * rowH(c) - (bars(c) || s.rows.isEmpty() ? 0 : 1);
		return new int[] {w + 2 * p, h + 2 * p - 1};
	}

	@Override
	public void draw(Ctx c, Gfx g) {
		Seen s = seen(c);
		if (s == null) return;
		int p = c.style().padding(), w = size(c)[0] - 2 * p, y = p;
		int text = c.style().text(), muted = Colors.alpha(text, Math.round(((text >>> 24) & 0xFF) * 0.67f));
		boolean shadow = c.style().shadow();
		if (c.flag("name", true)) {
			Hud.text(c, g, s.name, p, y, text, shadow);
			String score = scoreText(c, s);
			if (!score.isEmpty()) {
				// Above 70%: green, above 40%: yellow, below: red (the module's own colours if set).
				int color = c.flag("colored", true) ? Hud.gradeColor(c, s.score >= 70 ? 0 : s.score >= 40 ? 1 : 2) : text;
				Hud.text(c, g, score, p + w - Hud.width(c, score), y, Colors.alpha(color, (text >>> 24) & 0xFF), shadow);
			}
			y += LINE + 2;
		}
		for (Row r : s.rows) {
			Hud.text(c, g, r.label, p, y, muted, shadow);
			int vx = p + w - valueWidth(c, r);
			Hud.text(c, g, r.value, vx, y, text, shadow);
			if (r.heart) g.sprite(HEART, p + w - 8, y - 1, 9, 9);
			if (bars(c)) {
				int by = y + LINE - 1;
				g.fill(p, by, p + w, by + 2, Colors.alpha(text, Math.round(((text >>> 24) & 0xFF) * 0.18f)));
				int fill = Math.round(w * r.part);
				if (fill > 0) g.fill(p, by, p + fill, by + 2, Colors.alpha(r.color, (text >>> 24) & 0xFF));
			}
			y += rowH(c);
		}
	}
}
