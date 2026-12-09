package pl.aerion.mod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.aerion.mod.features.Fog;

/** The fog editor: the fog at the edge of the render distance, set after each place's fog. */
@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
	@WrapOperation(method = "setupFog", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/fog/FogData;renderDistanceStart:F", opcode = Opcodes.PUTFIELD))
	private void aerion$start(FogData data, float value, Operation<Void> original) {
		original.call(data, Fog.renderDistance(value));
	}

	@WrapOperation(method = "setupFog", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/fog/FogData;renderDistanceEnd:F", opcode = Opcodes.PUTFIELD))
	private void aerion$end(FogData data, float value, Operation<Void> original) {
		original.call(data, Fog.renderDistance(value));
	}
}
