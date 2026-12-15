package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.hud.HudConfig;

/** Seconds left above lit TNT nearby, changing colour as it runs out. */
public final class TntTimer {
	private TntTimer() {}

	private static final double RANGE = 48;

	/** Called while the game collects the frame's debug shapes. */
	public static void emit(float partial) {
		HudConfig cfg = AerionClient.hud();
		Minecraft mc = Minecraft.getInstance();
		var level = mc.level;
		LocalPlayer p = mc.player;
		if (cfg == null || p == null || level == null) return;
		JsonObject f = cfg.feature("tntTimer");
		if (!HudConfig.bool(f, "enabled", false)) return;
		int start = Chroma.parse(HudConfig.opt(f, "startColor", "#55ff55"), 0xFF55FF55), middle = Chroma.parse(HudConfig.opt(f, "midColor", "#ffe25a"), 0xFFFFE25A),
				end = Chroma.parse(HudConfig.opt(f, "endColor", "#ff4040"), 0xFFFF4040);
		boolean fade = HudConfig.flag(f, "fade", true);
		float scale = TextGizmo.Style.DEFAULT_SCALE * 1.4f * HudConfig.number(f, "scale", 100, 50, 300) / 100f;
		for (Entity e : level.entitiesForRendering()) {
			if (!(e instanceof PrimedTnt tnt) || e.distanceToSqr(p) > RANGE * RANGE) continue;
			float left = Math.max(0, tnt.getFuse() - partial) / 20f;
			// A fresh fuse is 4 seconds: the first colour; the last one when none is left.
			float k = Math.min(1f, left / 4f);
			int color = 0xFF000000 | (!fade ? start : k > 0.5f ? Colors.mix(middle, start, k * 2 - 1) : Colors.mix(end, middle, k * 2));
			Vec3 at = e.getPosition(partial).add(0, 1.4, 0);
			Gizmos.billboardText(String.format("%.1f s", left), at, TextGizmo.Style.forColorAndCentered(color).withScale(scale));
		}
	}
}
