package pl.aerion.mod.mixin;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.MotionBlur;

/** Motion blur over the world, before the HUD is drawn. */
@Mixin(GameRenderer.class)
abstract class MotionBlurMixin {
	@Shadow
	@Final
	private CrossFrameResourcePool resourcePool;

	@Inject(method = "renderLevel", at = @At("TAIL"))
	private void aerion$motionBlur(CallbackInfo ci) {
		MotionBlur.apply(resourcePool);
	}
}
