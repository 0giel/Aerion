package pl.aerion.mod.mixin.version;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.Takeover;

/** A game that takes over from another loads out of sight (features/Takeover). */
@Mixin(Window.class)
abstract class TakeoverWindowMixin {
	/** The game makes its window hidden and shows it here. */
	@Inject(method = "show", at = @At("HEAD"), cancellable = true)
	private void aerion$stayHidden(CallbackInfo ci) {
		if (Takeover.hide()) ci.cancel();
	}
}
