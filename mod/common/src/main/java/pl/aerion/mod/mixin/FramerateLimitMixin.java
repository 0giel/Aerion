package pl.aerion.mod.mixin;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.aerion.mod.features.BackgroundFps;
import pl.aerion.mod.features.FrameLimit;

/** Fewer frames while the game window isn't in front (features/BackgroundFps), and a note of slowed frames (features/FrameLimit). */
@Mixin(FramerateLimitTracker.class)
abstract class FramerateLimitMixin {
	@Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
	private void aerion$background(CallbackInfoReturnable<Integer> cir) {
		int cap = BackgroundFps.cap();
		if (cap > 0 && cap < cir.getReturnValueI()) cir.setReturnValue(cap);
		FrameLimit.used(cir.getReturnValueI());
	}
}
