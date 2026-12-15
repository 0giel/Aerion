package pl.aerion.mod.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.MenuShots;

/** No hand in the pictures taken for the menu. */
@Mixin(GameRenderer.class)
abstract class ShotHandMixin {
	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void aerion$noHand(CallbackInfo ci) {
		if (MenuShots.framing()) ci.cancel();
	}
}
