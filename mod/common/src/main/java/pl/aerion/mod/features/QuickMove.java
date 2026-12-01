package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;

/**
 * Quicker moving in inventories: Shift + drag moves every stack passed over to the other side,
 * and the mouse wheel over a stack moves one item at a time (down: away, up: here). Every move is
 * made of the game's own clicks, so servers see ordinary clicks and nothing gets out of step.
 */
public final class QuickMove {
	private QuickMove() {}

	/** What the version's container screen mixin gives: its clicks and the slot under the mouse. */
	public interface Screen {
		/** A left (0) or right (1) click on a slot, or a Shift-click (quick move) when `quick`. */
		void aerion$click(Slot slot, int button, boolean quick);

		Slot aerion$slotAt(double x, double y);

		AbstractContainerMenu aerion$menu();

		boolean aerion$quickCrafting();

		/** The creative inventory has clicks of its own: left alone. */
		boolean aerion$creative();
	}

	private static final Set<Slot> PASSED = Collections.newSetFromMap(new IdentityHashMap<>());
	private static boolean dragging;
	private static Boolean otherMod;

	private static JsonObject settings() {
		// Mods that do the same: both together would move every item twice.
		if (otherMod == null) {
			FabricLoader l = FabricLoader.getInstance();
			otherMod = l.isModLoaded("mousetweaks") || l.isModLoaded("itemscroller") || l.isModLoaded("inventoryprofilesnext") || l.isModLoaded("mousewheelie");
		}
		if (otherMod) return null;
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return null;
		JsonObject f = cfg.feature("quickMove");
		return HudConfig.bool(f, "enabled", true) ? f : null;
	}

	private static boolean on(JsonObject f, String option) {
		return f != null && "1".equals(HudConfig.opt(f, option, "1"));
	}

	/** Shift held now (the event's own flag isn't always set, e.g. for synthetic input). */
	private static boolean shift(MouseButtonEvent e) {
		return e.hasShiftDown() || pl.aerion.mod.platform.Game.keyDown(InputConstants.KEY_LSHIFT) || pl.aerion.mod.platform.Game.keyDown(InputConstants.KEY_RSHIFT);
	}

	public static void pressed(Screen s, MouseButtonEvent e) {
		dragging = false;
		PASSED.clear();
		JsonObject f = settings();
		if (!on(f, "drag") || s.aerion$creative() || e.button() != InputConstants.MOUSE_BUTTON_LEFT || !shift(e)) return;
		if (!s.aerion$menu().getCarried().isEmpty()) return;
		dragging = true;
		// The game moves the stack under the mouse itself on this click.
		Slot first = s.aerion$slotAt(e.x(), e.y());
		if (first != null) PASSED.add(first);
	}

	public static void dragged(Screen s, MouseButtonEvent e) {
		if (!dragging || e.button() != InputConstants.MOUSE_BUTTON_LEFT || !shift(e) || s.aerion$quickCrafting()) return;
		if (!s.aerion$menu().getCarried().isEmpty()) return;
		Slot slot = s.aerion$slotAt(e.x(), e.y());
		if (slot == null || !slot.hasItem() || !PASSED.add(slot)) return;
		Player player = Minecraft.getInstance().player;
		if (player == null || !slot.mayPickup(player)) return;
		s.aerion$click(slot, 0, true);
	}

	public static void released() {
		dragging = false;
		PASSED.clear();
	}

	/** After the game's own use of the wheel (bundles) found nothing to do; true when handled. */
	public static boolean scrolled(Screen s, double x, double y, double amount) {
		JsonObject f = settings();
		if (!on(f, "wheel") || s.aerion$creative() || amount == 0) return false;
		AbstractContainerMenu menu = s.aerion$menu();
		Player player = Minecraft.getInstance().player;
		if (player == null || !menu.getCarried().isEmpty()) return false;
		Slot here = s.aerion$slotAt(x, y);
		if (here == null || !here.hasItem() || !usable(here, player)) return false;
		boolean away = amount < 0;
		if ("1".equals(HudConfig.opt(f, "wheelInvert", "0"))) away = !away;
		ItemStack item = here.getItem();
		List<Slot> others = otherSide(menu, here, player);
		if (away) {
			Slot to = target(others, item);
			if (to == null) return true;
			// Take the stack, drop one where it goes, put the rest back.
			s.aerion$click(here, 0, false);
			s.aerion$click(to, 1, false);
			s.aerion$click(here, 0, false);
		} else {
			if (item.getCount() >= here.getMaxStackSize(item)) return true;
			Slot from = null;
			for (Slot o : others) {
				if (o.hasItem() && ItemStack.isSameItemSameComponents(o.getItem(), item) && o.mayPickup(player)) {
					from = o;
					break;
				}
			}
			if (from == null) return true;
			s.aerion$click(from, 0, false);
			s.aerion$click(here, 1, false);
			s.aerion$click(from, 0, false);
		}
		return true;
	}

	/** A slot items may be taken from and put back into (not a crafting or furnace result). */
	private static boolean usable(Slot slot, Player player) {
		return slot.isActive() && slot.mayPickup(player) && slot.mayPlace(slot.getItem());
	}

	/**
	 * Where items go from this slot: the player's inventory for a chest's slot and the chest for
	 * the player's; in the plain inventory, the hotbar for the rest and the rest for the hotbar.
	 */
	private static List<Slot> otherSide(AbstractContainerMenu menu, Slot here, Player player) {
		List<Slot> out = new ArrayList<>();
		boolean mine = here.container instanceof Inventory;
		boolean plain = menu instanceof InventoryMenu || menu.slots.stream().noneMatch(sl -> !(sl.container instanceof Inventory) && sl.mayPlace(here.getItem()));
		for (Slot o : menu.slots) {
			if (o == here || !o.isActive()) continue;
			if (plain) {
				if (!(o.container instanceof Inventory) || !mine) continue;
				int a = here.getContainerSlot(), b = o.getContainerSlot();
				if (a > 35 || b > 35) continue; // armour and the second hand
				if ((a < 9) == (b < 9)) continue;
			} else if ((o.container instanceof Inventory) == mine) {
				continue;
			}
			out.add(o);
		}
		return out;
	}

	/** Where one item goes: a stack of it with room first, else an empty slot that takes it. */
	private static Slot target(List<Slot> others, ItemStack item) {
		for (Slot o : others) {
			if (o.hasItem() && ItemStack.isSameItemSameComponents(o.getItem(), item) && o.getItem().getCount() < o.getMaxStackSize(o.getItem()) && o.mayPlace(item)) return o;
		}
		for (Slot o : others) if (!o.hasItem() && o.mayPlace(item)) return o;
		return null;
	}
}
