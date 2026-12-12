package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Poses;

/**
 * First person, looks only: the held item's size and place ("heldItem") and 1.7-style animations
 * ("oldAnimations": the sword held as a block while the shield in the other hand is raised, no
 * dip of the item after a hit, the camera down at once when sneaking). Called by the version
 * mixins of the game's first-person hand renderer and of the camera.
 */
public final class HeldItem {
	private HeldItem() {}

	private static boolean on(String feature) {
		return HudConfig.enabled(AerionClient.feature(feature), false);
	}

	private static int number(String feature, String key, int fallback, int min, int max) {
		return HudConfig.number(AerionClient.feature(feature), key, fallback, min, max);
	}

	private static boolean old(String key) {
		return AerionClient.featureOn("oldAnimations") instanceof JsonObject f && HudConfig.flag(f, key, true);
	}

	private static HumanoidArm arm(LocalPlayer p, InteractionHand hand) {
		return hand == InteractionHand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
	}

	/** The item lowered after a hit (the attack cooldown) stays up. */
	public static boolean noDip() {
		return old("noDip");
	}

	/** Sneaking moves the camera down at once, as before 1.9's smoothing. */
	public static boolean instantSneak() {
		return old("instantSneak");
	}

	/** A sword in the main hand while the shield in the other hand is raised. */
	public static boolean swordBlocking() {
		if (!old("swordBlock")) return false;
		LocalPlayer p = Minecraft.getInstance().player;
		return p != null && p.isUsingItem() && p.getUsedItemHand() == InteractionHand.OFF_HAND
				&& p.getOffhandItem().is(Items.SHIELD) && p.getMainHandItem().is(ItemTags.SWORDS);
	}

	/** The raised shield isn't drawn in first person while the sword shows the block. */
	public static boolean hide(InteractionHand hand) {
		return hand == InteractionHand.OFF_HAND && swordBlocking();
	}

	/**
	 * Each hand set on its own ("split"): the other hand then has offScale/offX/offY/offZ; without
	 * it both hands follow the main hand's numbers. Older settings with only a different size for
	 * the other hand count as split.
	 */
	public static boolean split() {
		JsonObject f = AerionClient.feature("heldItem");
		return HudConfig.flag(f, "split", HudConfig.number(f, "offScale", 100) != 100);
	}

	/** The setting for this hand: the main hand's `key`, or the other hand's `off` + Key when split. */
	private static int handNumber(InteractionHand hand, String key, int fallback, int min, int max) {
		if (hand == InteractionHand.OFF_HAND && split()) key = "off" + Character.toUpperCase(key.charAt(0)) + key.substring(1);
		return number("heldItem", key, fallback, min, max);
	}

	/** Where the hand is moved to, at the start of drawing it (x to the side of its arm). */
	public static float[] offset(InteractionHand hand) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null || !on("heldItem")) return null;
		float side = arm(p, hand) == HumanoidArm.RIGHT ? 1f : -1f;
		float x = handNumber(hand, "x", 0, -100, 100) / 200f * side;
		float y = handNumber(hand, "y", 0, -100, 100) / 200f;
		float z = handNumber(hand, "z", 0, -100, 100) / 200f;
		if (x == 0 && y == 0 && z == 0) return null;
		return new float[] {x, y, z};
	}

	public static void begin(PoseStack pose, float[] offset) {
		if (offset != null) pose.translate(offset[0], offset[1], offset[2]);
	}

	public static void end(PoseStack pose, float[] offset) {
		if (offset != null) pose.translate(-offset[0], -offset[1], -offset[2]);
	}

	/**
	 * Just before the item itself is drawn (already in its place in the hand): its size, and the
	 * sword's block pose. Pushes the pose; {@link #afterItem} pops it.
	 */
	public static void beforeItem(PoseStack pose, InteractionHand hand, ItemStack stack) {
		pose.pushPose();
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null || stack.isEmpty()) return;
		if (hand == InteractionHand.MAIN_HAND && swordBlocking()) {
			float side = arm(p, hand) == HumanoidArm.RIGHT ? 1f : -1f;
			pose.translate(side * -0.14142136f, 0.08f, 0.14142136f);
			Poses.rotate(pose, Axis.XP, -102.25f);
			Poses.rotate(pose, Axis.YP, side * 13.365f);
			Poses.rotate(pose, Axis.ZP, side * 78.05f);
		}
		if (on("heldItem")) {
			int percent = handNumber(hand, "scale", 100, 30, 150);
			if (percent != 100) pose.scale(percent / 100f, percent / 100f, percent / 100f);
		}
	}

	public static void afterItem(PoseStack pose) {
		pose.popPose();
	}
}
