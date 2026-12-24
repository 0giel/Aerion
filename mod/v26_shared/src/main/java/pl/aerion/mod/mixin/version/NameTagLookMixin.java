package pl.aerion.mod.mixin.version;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.state.OptionsRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import pl.aerion.mod.features.NameTags;

/** Names above heads: size, the box behind them and a shadow (Name tags). */
@Mixin(SubmitNodeCollection.class)
abstract class NameTagLookMixin {
	@WrapOperation(method = "submitNameTag", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
	private void aerion$scale(PoseStack pose, float x, float y, float z, Operation<Void> original) {
		float k = NameTags.scale();
		if (k != 1f) pose.translate(0, NameTags.lift(k), 0);
		original.call(pose, x * k, y * k, z * k);
	}

	@WrapOperation(method = "submitNameTag", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/state/OptionsRenderState;getBackgroundOpacity(F)F"))
	private float aerion$background(OptionsRenderState options, float fallback, Operation<Float> original) {
		return NameTags.background(original.call(options, fallback));
	}

	@ModifyArg(method = "nameTag", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/TextFeatureRenderer$Content$Text;<init>(FFLnet/minecraft/util/FormattedCharSequence;ZIII)V"), index = 3)
	private static boolean aerion$shadow(boolean shadow) {
		return shadow || NameTags.shadow();
	}

	@ModifyArg(method = "nameTag", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/TextFeatureRenderer$Content$Text;<init>(FFLnet/minecraft/util/FormattedCharSequence;ZIII)V"), index = 5)
	private static int aerion$box(int color) {
		return NameTags.boxColor(color);
	}
}
