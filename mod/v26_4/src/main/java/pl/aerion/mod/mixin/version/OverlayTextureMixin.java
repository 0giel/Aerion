package pl.aerion.mod.mixin.version;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.aerion.mod.features.HitColor;
import pl.aerion.mod.platform.Textures;

/**
 * The texture that tints entities when they are hit. 26.4 lets go of the texture once its pixels
 * are written (only a view stays): it is kept, so the hit colour can be written into it later.
 */
@Mixin(OverlayTexture.class)
abstract class OverlayTextureMixin {
	@WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/textures/GpuTexture;close()V"))
	private void aerion$keep(GpuTexture texture, Operation<Void> original) {
		Textures.hitOverlay(texture);
		HitColor.attach();
	}
}
