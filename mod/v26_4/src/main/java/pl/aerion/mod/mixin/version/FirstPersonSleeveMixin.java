package pl.aerion.mod.mixin.version;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.SkinLayers;

/** 3D skins in first person: the arm's flat sleeve gives way to its blocks (or comes back, see SkinLayers). */
@Mixin(AvatarRenderer.class)
abstract class FirstPersonSleeveMixin {
	@Unique
	private boolean aerion$sleeve3d;

	@ModifyVariable(method = "submitHand", at = @At("HEAD"), argsOnly = true)
	private boolean aerion$flatSleeve(boolean hasSleeve, @Local(argsOnly = true) ModelPart arm) {
		int sleeve = SkinLayers.firstPersonSleeve(((AvatarRenderer<?>) (Object) this).getModel(), arm);
		aerion$sleeve3d = sleeve == 2;
		return sleeve < 0 ? hasSleeve : sleeve == 1;
	}

	@Inject(method = "submitHand", at = @At("TAIL"))
	private void aerion$sleeveBlocks(PoseStack pose, SubmitNodeCollector out, int light, Identifier texture, ModelPart arm, boolean hasSleeve, CallbackInfo ci) {
		if (!aerion$sleeve3d) return;
		aerion$sleeve3d = false;
		SkinLayers.drawFirstPersonSleeve(((AvatarRenderer<?>) (Object) this).getModel(), arm, pose, out, light, texture);
	}
}
