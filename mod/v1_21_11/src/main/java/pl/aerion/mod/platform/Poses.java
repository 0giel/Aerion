package pl.aerion.mod.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/** Pose stack calls whose names differ between game versions. */
public final class Poses {
	private Poses() {}

	public static void rotate(PoseStack pose, Axis axis, float degrees) {
		pose.mulPose(axis.rotationDegrees(degrees));
	}
}
