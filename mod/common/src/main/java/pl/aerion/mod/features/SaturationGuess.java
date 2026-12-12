package pl.aerion.mod.features;

import net.minecraft.client.Minecraft;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;

/**
 * Saturation on a server that doesn't send it as it drains (any server without Aerion Screens):
 * the game sends it only with a change of hunger or health, so between those the client's copy
 * stands still. This follows the game's own rules on the client (sprinting, swimming, jumping,
 * healing, the hunger effect, taking damage, Peaceful's refill), and starts again from the server's value each time
 * one arrives. Attacks and breaking blocks are left out, so it may run a little high.
 */
public final class SaturationGuess {
	private SaturationGuess() {}

	private static float guess = Float.NaN, exhaustion, lastSent = Float.NaN;
	private static int lastFood = -1, regenTimer;
	private static float lastHealth = -1;
	private static double lastX, lastY, lastZ;
	private static boolean wasOnGround;
	private static Player tracked;
	private static int ticks;

	/** The guessed saturation, or the client's copy when there is nothing to guess from yet. */
	public static float get(FoodData food) {
		return Float.isNaN(guess) ? food.getSaturationLevel() : guess;
	}

	/** Each client tick. */
	public static void tick(Minecraft mc) {
		Player p = mc.player;
		if (p == null || mc.level == null || mc.getSingleplayerServer() != null) {
			tracked = null;
			guess = Float.NaN;
			return;
		}
		if (mc.isPaused()) return;
		FoodData food = p.getFoodData();
		float sent = food.getSaturationLevel();
		int level = food.getFoodLevel();
		float health = p.getHealth();
		if (p != tracked || sent != lastSent || level != lastFood) {
			// A new value from the server (it comes with each change of hunger or health).
			guess = sent;
			exhaustion = 0;
			regenTimer = 0;
			if (p != tracked) remember(p);
			tracked = p;
		}
		boolean hurtNow = lastHealth >= 0 && health < lastHealth;
		lastSent = sent;
		lastFood = level;
		lastHealth = health;
		if (p.getAbilities().invulnerable || p.isSpectator()) {
			remember(p);
			return;
		}

		// Moving (Player.checkMovementStatistics): only sprinting and water cost anything.
		double dx = p.getX() - lastX, dy = p.getY() - lastY, dz = p.getZ() - lastZ;
		double flat = Math.sqrt(dx * dx + dz * dz);
		if (!p.isPassenger() && flat < 10) {
			if (p.isSwimming() || p.isEyeInFluid(FluidTags.WATER)) {
				exhaustion += 0.01f * (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
			} else if (p.isInWater()) {
				exhaustion += 0.01f * (float) flat;
			} else if (!p.onClimbable() && p.onGround() && p.isSprinting()) {
				exhaustion += 0.1f * (float) flat;
			}
		}
		// A jump leaves the ground going up fast (a step up a block doesn't).
		if (wasOnGround && !p.onGround() && p.getDeltaMovement().y > 0.3 && !p.isInWater()) {
			exhaustion += p.isSprinting() ? 0.2f : 0.05f;
		}
		if (hurtNow) exhaustion += 0.1f;
		MobEffectInstance hunger = p.getEffect(MobEffects.HUNGER);
		if (hunger != null) exhaustion += 0.005f * (hunger.getAmplifier() + 1);
		remember(p);

		// Healing (FoodData.tick), assuming natural healing is on.
		boolean hurt = health > 0 && health < p.getMaxHealth();
		if (guess > 0 && hurt && level >= 20) {
			if (++regenTimer >= 10) {
				exhaustion += Math.min(guess, 6f);
				regenTimer = 0;
			}
		} else if (level >= 18 && hurt) {
			if (++regenTimer >= 80) {
				exhaustion += 6f;
				regenTimer = 0;
			}
		} else {
			regenTimer = 0;
		}

		// On Peaceful the server gives a point back each second (ServerPlayer.tickRegeneration).
		if (mc.level.getDifficulty() == Difficulty.PEACEFUL && ++ticks % 20 == 0 && guess < 20) guess = Math.min(20, guess + 1);

		while (exhaustion > 4f) {
			exhaustion -= 4f;
			if (guess > 0) guess = Math.max(0, guess - 1);
			else break;
		}
	}

	private static void remember(Player p) {
		lastX = p.getX();
		lastY = p.getY();
		lastZ = p.getZ();
		wasOnGround = p.onGround();
	}
}
