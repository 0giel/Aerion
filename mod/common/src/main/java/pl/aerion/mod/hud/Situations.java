package pl.aerion.mod.hud;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;
import pl.aerion.mod.features.WorldLook;
import pl.aerion.mod.platform.Game;

/** What is going on in the game, for modules that show or hide themselves by situation. */
final class Situations {
	private Situations() {}

	/** Situations a module can be shown or hidden in ("always" and "never" are the plain cases). */
	static final List<String> IDS = List.of("combat", "underground", "underwater", "lowHealth", "hungry", "lowArmor", "moving", "sprinting", "sneaking", "flying", "riding",
			"falling", "holdingSword", "holdingBow", "holdingFood", "inventory", "survival", "creative", "night", "raining", "overworld", "nether", "end", "multiplayer", "singleplayer");

	/** Whether the situation holds right now. */
	static boolean holds(String id, Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null) return false;
		return switch (id) {
			case "always" -> true;
			case "combat" -> p.hurtTime > 0 || p.tickCount - p.getLastHurtMobTimestamp() < 200 || p.tickCount - p.getLastHurtByMobTimestamp() < 200;
			case "underground" -> mc.level != null && !mc.level.canSeeSky(p.blockPosition()) && p.getY() < 60;
			case "underwater" -> p.isUnderWater();
			case "lowHealth" -> p.getHealth() <= 6f;
			case "moving" -> p.getDeltaMovement().horizontalDistanceSqr() > 0.0004;
			case "sprinting" -> p.isSprinting();
			case "hungry" -> p.getFoodData().getFoodLevel() <= 6;
			case "lowArmor" -> lowArmor(p);
			case "sneaking" -> p.isShiftKeyDown();
			case "flying" -> p.getAbilities().flying || p.isFallFlying();
			case "riding" -> p.isPassenger();
			case "falling" -> !p.onGround() && !p.getAbilities().flying && !p.isFallFlying() && !p.isInWater() && p.getDeltaMovement().y < -0.5;
			case "holdingSword" -> p.getMainHandItem().is(ItemTags.SWORDS) || p.getMainHandItem().is(ItemTags.AXES);
			case "holdingBow" -> p.getMainHandItem().getItem() instanceof ProjectileWeaponItem || p.getOffhandItem().getItem() instanceof ProjectileWeaponItem;
			case "holdingFood" -> p.getMainHandItem().has(DataComponents.FOOD) || p.getOffhandItem().has(DataComponents.FOOD);
			case "inventory" -> Game.screen() instanceof AbstractContainerScreen<?>;
			case "survival" -> !p.isCreative() && !p.isSpectator();
			case "creative" -> p.isCreative();
			case "night" -> mc.level != null && WorldLook.actual(() -> Game.dayTime(mc.level)) % 24000 >= 13000;
			case "raining" -> mc.level != null && mc.level.isRaining();
			case "overworld" -> p.level().dimension().equals(Level.OVERWORLD);
			case "nether" -> p.level().dimension().equals(Level.NETHER);
			case "end" -> p.level().dimension().equals(Level.END);
			case "multiplayer" -> mc.getCurrentServer() != null;
			case "singleplayer" -> mc.getCurrentServer() == null;
			default -> false;
		};
	}

	private static boolean lowArmor(LocalPlayer p) {
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack i = p.getItemBySlot(slot);
			if (!i.isEmpty() && i.isDamageableItem() && i.getMaxDamage() > 0 && (i.getMaxDamage() - i.getDamageValue()) * 100 / i.getMaxDamage() < 15) return true;
		}
		return false;
	}

	/** True when the module's `showWhen`/`hideWhen` options allow it to be on screen. */
	static boolean visible(JsonObject module, Minecraft mc) {
		return condition(module, mc);
	}

	/**
	 * The situations picked in one option: a comma list ("combat,lowHealth"); "always" and "never"
	 * (or nothing) mean none.
	 */
	static List<String> picked(String value) {
		List<String> out = new ArrayList<>();
		for (String part : value.split(",")) {
			String id = part.trim();
			if (!id.isEmpty() && !id.equals("always") && !id.equals("never") && !out.contains(id)) out.add(id);
		}
		return out;
	}

	/**
	 * The situation options alone, without any timing: shown when any picked "show" situation holds
	 * (all of them with `showAll`), hidden when any picked "hide" one does.
	 */
	static boolean condition(JsonObject module, Minecraft mc) {
		List<String> show = picked(HudConfig.opt(module, "showWhen", "always"));
		if (!show.isEmpty()) {
			boolean all = "1".equals(HudConfig.opt(module, "showAll", "0"));
			boolean ok = all;
			for (String id : show) {
				boolean h = holds(id, mc);
				if (all && !h) {
					ok = false;
					break;
				}
				if (!all && h) {
					ok = true;
					break;
				}
			}
			if (!ok) return false;
		}
		for (String id : picked(HudConfig.opt(module, "hideWhen", "never"))) if (holds(id, mc)) return false;
		return true;
	}
}
