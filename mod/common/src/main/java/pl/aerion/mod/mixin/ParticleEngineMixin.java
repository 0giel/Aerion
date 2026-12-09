package pl.aerion.mod.mixin;

import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.Effects;

/** Fewer particles (Effects): only the chosen share of new ones is let in; more hit sparks. */
@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {
	@Shadow
	public abstract void createTrackingEmitter(Entity entity, ParticleOptions type);

	@Shadow
	public abstract void createTrackingEmitter(Entity entity, ParticleOptions type, int lifetime);

	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void aerion$fewer(Particle particle, CallbackInfo ci) {
		// Items flying into the inventory are not effects: they always show.
		if (!(particle instanceof ItemPickupParticle) && !Effects.keepParticle()) ci.cancel();
	}

	/** Crit and sharpness bursts, made several times (the multiplier). */
	@Inject(method = "createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;)V", at = @At("HEAD"))
	private void aerion$moreHits(Entity entity, ParticleOptions type, CallbackInfo ci) {
		int copies = Effects.hitCopies(type);
		if (copies > 1) Effects.moreHits(() -> createTrackingEmitter(entity, type), copies);
	}

	@Inject(method = "createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;I)V", at = @At("HEAD"))
	private void aerion$moreHitsFor(Entity entity, ParticleOptions type, int lifetime, CallbackInfo ci) {
		int copies = Effects.hitCopies(type);
		if (copies > 1) Effects.moreHits(() -> createTrackingEmitter(entity, type, lifetime), copies);
	}
}
