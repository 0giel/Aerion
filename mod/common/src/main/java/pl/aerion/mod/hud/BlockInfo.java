package pl.aerion.mod.hud;

import java.util.Locale;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Lang;
import pl.aerion.mod.platform.Gfx;

import pl.aerion.mod.hud.Hud.Module;

import static pl.aerion.mod.hud.Hud.*;

/** The block under the crosshair: its item, name and, if wanted, how long the held tool takes to break it. */
final class BlockInfo implements Module {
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
