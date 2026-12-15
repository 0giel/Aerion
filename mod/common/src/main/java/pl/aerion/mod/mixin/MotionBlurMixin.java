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
import pl.aerion.mod.features.WorldColor;

/** Picture effects over the world (colour saturation, then motion blur), before the HUD is drawn. */
@Mixin(GameRenderer.class)
abstract class MotionBlurMixin {
	@Shadow
	@Final
	private CrossFrameResourcePool resourcePool;

	@Inject(method = "renderLevel", at = @At("TAIL"))
	private void aerion$motionBlur(CallbackInfo ci) {
		WorldColor.apply(resourcePool);
		// The sides of a panorama follow each other without moving.
		if (!pl.aerion.mod.MenuShots.turning()) MotionBlur.apply(resourcePool);
	}
}
