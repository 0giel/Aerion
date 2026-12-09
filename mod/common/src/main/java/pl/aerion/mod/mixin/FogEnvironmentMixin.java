package pl.aerion.mod.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import net.minecraft.client.renderer.fog.environment.PowderedSnowFogEnvironment;
import net.minecraft.client.renderer.fog.environment.WaterFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.Fog;

/** The fog editor: each place's fog, right after the game set it. */
@Mixin({AtmosphericFogEnvironment.class, WaterFogEnvironment.class, LavaFogEnvironment.class, PowderedSnowFogEnvironment.class})
abstract class FogEnvironmentMixin {
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void aerion$fog(FogData data, Camera camera, ClientLevel level, float renderDistance, DeltaTracker delta, CallbackInfo ci) {
		Fog.environment(this, data, level);
	}
}
