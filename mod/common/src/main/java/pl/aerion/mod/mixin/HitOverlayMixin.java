package pl.aerion.mod.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.aerion.mod.features.HitColor;

/** Hit colour: players, monsters and the rest read their own row of the tint. */
@Mixin(LivingEntityRenderer.class)
abstract class HitOverlayMixin {
	@ModifyReturnValue(method = "getOverlayCoords", at = @At("RETURN"))
	private static int aerion$kind(int packed, LivingEntityRenderState state) {
		return HitColor.overlay(packed, state.entityType);
	}
}
