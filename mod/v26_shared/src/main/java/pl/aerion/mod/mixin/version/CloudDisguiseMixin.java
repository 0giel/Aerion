package pl.aerion.mod.mixin.version;

import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.aerion.mod.features.Disguise;

/** Streamer mode: the clouds are laid out around a moved camera, so their pattern gives no position. */
@Mixin(CloudRenderer.class)
abstract class CloudDisguiseMixin {
	@ModifyVariable(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V", at = @At("HEAD"), argsOnly = true)
	private Vec3 aerion$clouds(Vec3 camera) {
		return Disguise.forClouds(camera);
	}
}
