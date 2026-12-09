package pl.aerion.mod.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.HeldItem;

/** 1.7 animations: sneaking moves the camera down at once instead of gliding (features/HeldItem). */
@Mixin(Camera.class)
abstract class CameraSneakMixin {
	@Shadow
	private Entity entity;

	@Shadow
	private float eyeHeight;

	@Shadow
	private float eyeHeightOld;

	@Inject(method = "tick", at = @At("TAIL"))
	private void aerion$instantSneak(CallbackInfo ci) {
		if (entity != null && HeldItem.instantSneak()) {
			eyeHeight = entity.getEyeHeight();
			eyeHeightOld = eyeHeight;
		}
	}
}
