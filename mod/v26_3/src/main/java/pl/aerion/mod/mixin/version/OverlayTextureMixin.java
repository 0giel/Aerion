package pl.aerion.mod.mixin.version;

import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.HitColor;
import pl.aerion.mod.platform.Textures;

/** The texture that tints entities when they are hit. */
@Mixin(OverlayTexture.class)
abstract class OverlayTextureMixin {
	@Shadow
	@Final
	private DynamicTexture texture;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void aerion$created(CallbackInfo ci) {
		Textures.hitOverlay(texture);
		HitColor.attach();
	}
}
