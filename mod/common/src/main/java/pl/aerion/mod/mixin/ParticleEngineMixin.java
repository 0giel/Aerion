package pl.aerion.mod.mixin;

import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.aerion.mod.features.Effects;
import pl.aerion.mod.features.ParticleEditor;

/** Fewer particles (Effects): only the chosen share of new ones is let in; the particle editor. */
@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {
	@Shadow
	public abstract Particle createParticle(ParticleOptions options, double x, double y, double z, double dx, double dy, double dz);

	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void aerion$fewer(Particle particle, CallbackInfo ci) {
		// Items flying into the inventory are not effects: they always show.
		if (!(particle instanceof ItemPickupParticle) && !Effects.keepParticle()) ci.cancel();
	}

	/** The particle editor: none, or several of this particle. */
	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
	private void aerion$editor(ParticleOptions options, double x, double y, double z, double dx, double dy, double dz, CallbackInfoReturnable<Particle> cir) {
		int copies = ParticleEditor.copies(options.getType());
		if (copies == 0) cir.setReturnValue(null);
		else if (copies > 1) ParticleEditor.again(() -> createParticle(options, x, y, z, dx, dy, dz), copies);
	}
}
