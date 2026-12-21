package pl.aerion.mod.hud;

import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Lang;
import pl.aerion.mod.features.MountStats;
import pl.aerion.mod.features.MountStats.Row;
import pl.aerion.mod.features.MountStats.Stats;
import pl.aerion.mod.platform.Gfx;

import pl.aerion.mod.hud.Hud.Module;

import static pl.aerion.mod.hud.Hud.*;

/**
 * A horse's stats (and a donkey's, mule's, llama's or camel's) on the HUD: the one looked at, up to
 * 16 blocks away, or the one ridden. The numbers, bars and score come from {@link MountStats},
 * which also shows them in the animal's inventory.
 */
final class HorseStats implements Module {
	/** How far a looked-at animal is found (the game's own pick reaches only a few blocks). */
	private static final double REACH = 16;

	private static Stats cached;
	private static long cachedAt;
	private static boolean cachedPreview;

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

	private static Stats seen(Ctx c) {
		long now = System.nanoTime();
		// size() and draw() both ask every frame: looking around once in 50 ms is enough.
		if (cachedPreview == c.preview() && now - cachedAt < 50_000_000L) return cached;
		cachedAt = now;
		cachedPreview = c.preview();
		AbstractHorse h = target(c);
		Stats s = h != null ? MountStats.of(h, k -> c.flag(k, true), c.flag("colored", true))
				: c.preview() ? MountStats.of(Lang.tr("aerion.horse.sample"), 0.2475, 0.85, 26, 26, 0, true, k -> c.flag(k, true), c.flag("colored", true)) : null;
		cached = s == null || (s.rows().isEmpty() && !c.flag("name", true)) ? null : s;
		return cached;
	}

	private static boolean bars(Ctx c) {
		return c.flag("bars", true);
	}

	private static int rowH(Ctx c) {
		return LINE + (bars(c) ? 4 : 0);
	}

	private static String scoreText(Ctx c, Stats s) {
		return s.score() >= 0 && c.flag("score", true) ? s.score() + "%" : "";
	}

	private static int valueWidth(Ctx c, Row r) {
		return Hud.width(c, r.value()) + (r.heart() ? 9 : 0);
	}

	@Override
	public int[] size(Ctx c) {
		Stats s = seen(c);
		if (s == null) return new int[] {0, 0};
		int p = c.style().padding();
		int w = 0, h = 0;
		if (c.flag("name", true)) {
			String score = scoreText(c, s);
			w = Hud.width(c, s.name()) + (score.isEmpty() ? 0 : 8 + Hud.width(c, score));
			h = LINE + 2;
		}
		for (Row r : s.rows()) w = Math.max(w, Hud.width(c, r.label()) + 8 + valueWidth(c, r));
		w = Math.max(w, bars(c) && !s.rows().isEmpty() ? 80 : 0);
		h += s.rows().size() * rowH(c) - (bars(c) || s.rows().isEmpty() ? 0 : 1);
		return new int[] {w + 2 * p, h + 2 * p - 1};
	}

	@Override
	public void draw(Ctx c, Gfx g) {
		Stats s = seen(c);
		if (s == null) return;
		int p = c.style().padding(), w = size(c)[0] - 2 * p, y = p;
		int text = c.style().text(), muted = Colors.alpha(text, Math.round(((text >>> 24) & 0xFF) * 0.67f));
		boolean shadow = c.style().shadow();
		if (c.flag("name", true)) {
			Hud.text(c, g, s.name(), p, y, text, shadow);
			String score = scoreText(c, s);
			if (!score.isEmpty()) {
				// Above 70%: green, above 40%: yellow, below: red (the module's own colours if set).
				int color = c.flag("colored", true) ? Hud.gradeColor(c, s.score() >= 70 ? 0 : s.score() >= 40 ? 1 : 2) : text;
				Hud.text(c, g, score, p + w - Hud.width(c, score), y, Colors.alpha(color, (text >>> 24) & 0xFF), shadow);
			}
			y += LINE + 2;
		}
		for (Row r : s.rows()) {
			Hud.text(c, g, r.label(), p, y, muted, shadow);
			int vx = p + w - valueWidth(c, r);
			Hud.text(c, g, r.value(), vx, y, text, shadow);
			if (r.heart()) g.sprite(MountStats.HEART, p + w - 8, y - 1, 9, 9);
			if (bars(c)) {
				int by = y + LINE - 1;
				g.fill(p, by, p + w, by + 2, Colors.alpha(text, Math.round(((text >>> 24) & 0xFF) * 0.18f)));
				int fill = Math.round(w * r.part());
				if (fill > 0) g.fill(p, by, p + fill, by + 2, Colors.alpha(r.color(), (text >>> 24) & 0xFF));
			}
			y += rowH(c);
		}
	}
}
