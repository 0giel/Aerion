package pl.aerion.mod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.TerrainParticle;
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
		if (!(particle instanceof ItemPickupParticle) && !Effects.keepParticle()) {
			ci.cancel();
			return;
		}
		// The bits of a block have no type: they are made outright and only pass through here.
		float k = particle instanceof TerrainParticle ? ParticleEditor.bitsSize() : 1f;
		if (k != 1f) particle.scale(k);
	}

	/** The particle editor: none, or several of this particle. */
	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
	private void aerion$editor(ParticleOptions options, double x, double y, double z, double dx, double dy, double dz, CallbackInfoReturnable<Particle> cir) {
		int copies = ParticleEditor.copies(options.getType());
		if (copies == 0) cir.setReturnValue(null);
		else if (copies > 1) ParticleEditor.again(() -> createParticle(options, x, y, z, dx, dy, dz), copies);
	}

	/** The particle editor: bigger or smaller, before the particle joins the others. */
	@ModifyExpressionValue(method = "createParticle", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;makeParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;"))
	private Particle aerion$size(Particle made, ParticleOptions options) {
		if (made == null) return null;
		float k = ParticleEditor.size(options.getType());
		return k == 1f ? made : made.scale(k);
	}
}
