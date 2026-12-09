package pl.aerion.mod.mixin.version;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Options;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.aerion.mod.features.NameTags;

/** Names above heads: size and the box behind them (Name tags); the shadow is in NameTagShadowMixin. */
@Mixin(NameTagFeatureRenderer.Storage.class)
abstract class NameTagLookMixin {
	@WrapOperation(method = "add", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
	private void aerion$scale(PoseStack pose, float x, float y, float z, Operation<Void> original) {
		float k = NameTags.scale();
		if (k != 1f) pose.translate(0, NameTags.lift(k), 0);
		original.call(pose, x * k, y * k, z * k);
	}

	@WrapOperation(method = "add", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;getBackgroundOpacity(F)F"))
	private float aerion$background(Options options, float fallback, Operation<Float> original) {
		return NameTags.background(original.call(options, fallback));
	}
}
