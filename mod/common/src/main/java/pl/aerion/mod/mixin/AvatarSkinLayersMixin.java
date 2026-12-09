package pl.aerion.mod.mixin;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.SkinLayers;

/** 3D skin layers: the outer parts drawn as blocks are hidden from the flat model. */
@Mixin(AvatarRenderer.class)
abstract class AvatarSkinLayersMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void aerion$skinLayers(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		SkinLayers.extract(state);
	}
}
