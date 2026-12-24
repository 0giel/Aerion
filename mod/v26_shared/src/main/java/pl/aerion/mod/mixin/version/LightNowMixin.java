package pl.aerion.mod.mixin.version;

import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.Features;

/** The game works out the light only on ticks, so while a menu pauses it fullbright would change nothing until the menu closes. */
@Mixin(LightmapRenderStateExtractor.class)
abstract class LightNowMixin {
	@Shadow private boolean needsUpdate;

	@Inject(method = "extract", at = @At("HEAD"))
	private void aerion$lightChanged(CallbackInfo ci) {
		if (Features.takeLightChanged()) needsUpdate = true;
	}
}
