package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Game;

/**
 * World colour saturation: the world's picture made more or less colourful (0–200 % in steps of
 * 10, the game's own picture effects `aerionpack/assets/aerion/post_effect/saturation_<n>.json`).
 * The HUD is drawn after it, so it keeps its colours. Off unless chosen; 100 % costs nothing.
 */
public final class WorldColor {
	private WorldColor() {}

	private static final Identifier[] CHAINS = new Identifier[21];

	static {
		for (int i = 0; i < CHAINS.length; i++) CHAINS[i] = Identifier.fromNamespaceAndPath("aerion", "saturation_" + (i * 10));
	}

	/** After the world is drawn, before the HUD. */
	public static void apply(GraphicsResourceAllocator pool) {
		JsonObject f = AerionClient.featureOn("worldColor");
		if (f == null) return;
		int step = Math.round(HudConfig.number(f, "level", 130, 0, 200) / 10f);
		if (step == 10) return;
		try {
			Minecraft mc = Minecraft.getInstance();
			PostChain chain = mc.getShaderManager().getPostChain(CHAINS[step], LevelTargetBundle.MAIN_TARGETS);
			if (chain != null) chain.process(Game.mainTarget(), pool);
		} catch (Exception e) {
			AerionClient.warnOnce("worldColor", e);
		}
	}
}
