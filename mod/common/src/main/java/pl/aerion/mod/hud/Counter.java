package pl.aerion.mod.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import pl.aerion.mod.platform.Gfx;

import pl.aerion.mod.hud.Hud.Module;

import static pl.aerion.mod.hud.Hud.*;

/** How many of some items the player carries, each with its icon or name. */
final class Counter implements Module {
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
