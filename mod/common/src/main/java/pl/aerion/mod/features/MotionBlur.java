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
 * Motion blur: each frame of the world is mixed with the previous one (the game's own picture
 * effects, `aerionpack/assets/aerion/post_effect/motion_blur_<1..5>.json`). The HUD is drawn
 * after it, so it stays sharp. Off unless chosen.
 */
public final class MotionBlur {
	private MotionBlur() {}

	private static final Identifier[] CHAINS = new Identifier[5];

	static {
		for (int i = 0; i < CHAINS.length; i++) CHAINS[i] = Identifier.fromNamespaceAndPath("aerion", "motion_blur_" + (i + 1));
	}

	/** After the world is drawn, before the HUD. */
	public static void apply(GraphicsResourceAllocator pool) {
		JsonObject f = AerionClient.featureOn("motionBlur");
		if (f == null) return;
		try {
			Minecraft mc = Minecraft.getInstance();
			PostChain chain = mc.getShaderManager().getPostChain(CHAINS[HudConfig.number(f, "strength", 3, 1, 5) - 1], LevelTargetBundle.MAIN_TARGETS);
			if (chain != null) chain.process(Game.mainTarget(), pool);
		} catch (Exception e) {
			AerionClient.warnOnce("motion-blur", e);
		}
	}
}
