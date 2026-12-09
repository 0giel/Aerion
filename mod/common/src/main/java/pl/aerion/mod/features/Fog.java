package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import net.minecraft.client.renderer.fog.environment.PowderedSnowFogEnvironment;
import net.minecraft.client.renderer.fog.environment.WaterFogEnvironment;
import net.minecraft.world.level.Level;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;

/**
 * The fog editor: the fog at the edge of the render distance, the Nether's thick fog, how far you
 * see under water, in lava and in powder snow. Changed right after the game works it out, so it
 * follows the switches at once.
 */
public final class Fog {
	private Fog() {}

	/** Far enough that the fog never starts. */
	private static final float FAR = 1.0e6f;

	/** After the game set the fog of the place the camera is in. */
	public static void environment(Object env, FogData d, ClientLevel level) {
		JsonObject f = AerionClient.featureOn("fog");
		if (f == null) return;
		if (env instanceof AtmosphericFogEnvironment) {
			if (!HudConfig.flag(f, "nether", false) && level != null && level.dimension() == Level.NETHER) {
				d.environmentalStart = FAR;
				d.environmentalEnd = FAR;
			}
		} else if (env instanceof WaterFogEnvironment) {
			float k = HudConfig.number(f, "water", 200, 100, 400) / 100f;
			d.environmentalEnd *= k;
			d.skyEnd = d.environmentalEnd;
			d.cloudEnd = d.environmentalEnd;
		} else if (env instanceof LavaFogEnvironment) {
			if (HudConfig.flag(f, "lava", false)) clear(d, 8);
		} else if (env instanceof PowderedSnowFogEnvironment) {
			if (HudConfig.flag(f, "snow", false)) clear(d, 8);
		}
	}

	private static void clear(FogData d, float blocks) {
		d.environmentalStart = 0;
		d.environmentalEnd = Math.max(d.environmentalEnd, blocks);
		d.skyEnd = d.environmentalEnd;
		d.cloudEnd = d.environmentalEnd;
	}

	/** The fog at the edge of the render distance: the game's, or none. */
	public static float renderDistance(float value) {
		JsonObject f = AerionClient.featureOn("fog");
		return f != null && !HudConfig.flag(f, "distance", true) ? FAR : value;
	}
}
