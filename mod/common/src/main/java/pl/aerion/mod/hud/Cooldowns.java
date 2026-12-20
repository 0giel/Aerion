package pl.aerion.mod.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import pl.aerion.mod.platform.Gfx;

import pl.aerion.mod.hud.Hud.Module;

import static pl.aerion.mod.hud.Hud.*;

/**
 * Items waiting out their cooldown (ender pearl, chorus fruit, a disabled shield, wind charge…):
 * the item and a bar of the time left. Only items in the hotbar and the off hand are looked at.
 */
final class Cooldowns implements Module {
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
