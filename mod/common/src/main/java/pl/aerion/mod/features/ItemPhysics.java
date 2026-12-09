package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.phys.AABB;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Poses;

/**
 * Item physics: dropped items lie flat on the ground (blocks stand on it) instead of floating
 * and spinning, and tumble while they fly. Looks only; where an item is stays the game's.
 */
public final class ItemPhysics {
	private ItemPhysics() {}

	/** What the item renderer needs from the entity: kept on its render state. */
	public interface State {
		boolean aerion$onGround();

		void aerion$onGround(boolean onGround);
	}

	/** The settings while the feature is on, or null. */
	private static JsonObject on() {
		return AerionClient.featureOn("itemPhysics");
	}

	/**
	 * Replaces the game's bobbing and spinning: the pose is back at the entity's feet (the
	 * renderer's own push is undone and made again) and placed here; false keeps the game's.
	 */
	public static boolean place(PoseStack pose, AABB box, boolean onGround, float age, float bobOffset) {
		JsonObject f = on();
		if (f == null) return false;
		pose.popPose();
		pose.pushPose();
		// Each item keeps its own turn (bobOffset is random per item and fixed).
		float turn = bobOffset * (180f / (float) Math.PI) * 2f;
		boolean flat = box.getZsize() < 0.1;
		if (onGround) {
			if (flat) {
				pose.translate(0, (float) Math.max(-box.minZ, box.maxZ) + 0.002f, 0);
				Poses.rotate(pose, Axis.YP, turn);
				Poses.rotate(pose, Axis.XP, 90);
			} else {
				pose.translate(0, (float) -box.minY, 0);
				Poses.rotate(pose, Axis.YP, turn);
			}
		} else {
			// In the air: turning over, at the chosen speed.
			float speed = HudConfig.number(f, "spin", 100, 0, 300) / 100f;
			pose.translate(0, (float) -box.minY + 0.0625f, 0);
			Poses.rotate(pose, Axis.YP, turn + age * 8f * speed);
			if (flat) Poses.rotate(pose, Axis.XP, age * 18f * speed);
		}
		return true;
	}
}
