package pl.aerion.mod.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import pl.aerion.mod.Colors;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;

import pl.aerion.mod.hud.Hud.Module;

import static pl.aerion.mod.hud.Hud.*;

/** Active effects: the game's icon, name, level and time, each optional. */
final class Effects implements Module {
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
