package pl.aerion.mod.mixin;

import java.util.List;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.SkinLayerRender;

/** 3D skin layers: one more layer on every player renderer, drawing the outer skin as blocks. */
@Mixin(LivingEntityRenderer.class)
abstract class SkinLayersRendererMixin {
	@Shadow
	@Final
	protected List<RenderLayer<?, ?>> layers;

	@SuppressWarnings({"unchecked", "rawtypes"})
	@Inject(method = "<init>", at = @At("RETURN"))
	private void aerion$skinLayers(EntityRendererProvider.Context context, net.minecraft.client.model.EntityModel<?> model, float shadow, CallbackInfo ci) {
		if ((Object) this instanceof AvatarRenderer<?> avatar) ((List) layers).add(new SkinLayerRender((AvatarRenderer) avatar));
	}
}
