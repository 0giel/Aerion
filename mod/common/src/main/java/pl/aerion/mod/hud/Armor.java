package pl.aerion.mod.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.platform.Gfx;

import pl.aerion.mod.hud.Hud.Module;

import static pl.aerion.mod.hud.Hud.*;

/** Armour pieces (and optionally the held item) with their durability. */
final class Armor implements Module {
	/**
	 * The pieces worn, then (counted by `hands`) the held items; with `bottles` at 0 or more the
	 * last one is the XP bottle showing how many it takes to mend them.
	 */
	private record Worn(List<ItemStack> items, int armor, int bottles) {}

	private static final EquipmentSlot[] EQUIPPED = {
		EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
	};

	/**
	 * Bottles o' enchanting to mend everything worn and held with Mending to full. Mending gives
	 * 2 durability per XP point and spreads the XP over all of those items at random, so they all
	 * count; a bottle gives 3 to 11 XP, 7 on average.
	 */
	static int bottles(Player p) {
		int damage = 0;
		for (EquipmentSlot s : EQUIPPED) {
			ItemStack i = p.getItemBySlot(s);
			if (i.isDamaged() && EnchantmentHelper.has(i, EnchantmentEffectComponents.REPAIR_WITH_XP)) damage += i.getDamageValue();
		}
		int xp = (damage + 1) / 2;
		return (xp + 6) / 7;
	}

	/** Made on first use: on 26.x items can't be made before the game has loaded its data. */
	private static ItemStack bottle;

	private static ItemStack bottle() {
		if (bottle == null) {
			try {
				bottle = new ItemStack(Items.EXPERIENCE_BOTTLE);
			} catch (RuntimeException e) {
				return ItemStack.EMPTY;
			}
		}
		return bottle;
	}

	private Worn worn(Ctx c) {
		List<ItemStack> out = new ArrayList<>();
		if (c.player() == null) return new Worn(out, 0, -1);
		for (EquipmentSlot s : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack i = c.player().getItemBySlot(s);
			if (!i.isEmpty()) out.add(i);
		}
		int armor = out.size();
		if (c.flag("hand", true) && !c.player().getMainHandItem().isEmpty()) out.add(c.player().getMainHandItem());
		if (c.flag("offhand", false) && !c.player().getOffhandItem().isEmpty()) out.add(c.player().getOffhandItem());
		// Shown while something needs mending (in the editor also at 0, to see where it goes).
		int bottles = -1;
		if (c.flag("bottles", true)) {
			int n = bottles(c.player());
			if ((n > 0 || (c.preview() && !out.isEmpty())) && !bottle().isEmpty()) {
				out.add(bottle());
				bottles = n;
			}
		}
		return new Worn(out, armor, bottles);
	}

	private String label(Ctx c, Worn w, ItemStack i) {
		if (w.bottles >= 0 && i == w.items.get(w.items.size() - 1)) return "x" + w.bottles;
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
		for (ItemStack i : list) text = Math.max(text, Hud.width(c, label(c, w, i)));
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
		for (ItemStack i : list) text = Math.max(text, Hud.width(c, label(c, w, i)));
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
			String l = label(c, w, i);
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
