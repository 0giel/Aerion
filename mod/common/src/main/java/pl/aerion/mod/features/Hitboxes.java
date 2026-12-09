package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.hud.HudConfig;

/**
 * Entity hitboxes in the player's colours (hud.json "features.hitboxes"), separate from the game's
 * F3+B. An entity close enough to be hit can change colour; the range is the player's own.
 */
public final class Hitboxes {
	private Hitboxes() {}

	/** Called while the game collects the frame's debug shapes. */
	public static void emit(float partial) {
		Minecraft mc = Minecraft.getInstance();
		var level = mc.level;
		var player = mc.player;
		HudConfig cfg = AerionClient.hud();
		if (cfg == null || level == null || player == null) return;
		JsonObject f = cfg.feature("hitboxes");
		if (!HudConfig.bool(f, "enabled", false)) return;
		int normal = Chroma.parse(HudConfig.opt(f, "color", "#ffffff"), 0xFFFFFFFF);
		int inReach = Chroma.parse(HudConfig.opt(f, "reachColor", "#ff5555"), 0xFFFF5555);
		boolean reach = HudConfig.flag(f, "reach", true);
		boolean players = HudConfig.flag(f, "players", true), mobs = HudConfig.flag(f, "mobs", true), others = HudConfig.flag(f, "others", false);
		boolean look = HudConfig.flag(f, "look", false);
		float width = HudConfig.number(f, "width", 2, 1, 6);
		int fill = HudConfig.number(f, "fill", 0, 0, 100);
		int range = HudConfig.number(f, "range", 48, 4, 128);
		Entity camera = mc.getCameraEntity();
		boolean firstPerson = mc.options.getCameraType().isFirstPerson();
		for (Entity e : level.entitiesForRendering()) {
			if (e.isInvisible() || (e == camera && firstPerson)) continue;
			boolean shown = e instanceof Player ? players : e instanceof LivingEntity ? mobs : others;
			if (!shown || e.distanceToSqr(player) > (double) range * range) continue;
			boolean hittable = e != player && e instanceof LivingEntity && player.isWithinEntityInteractionRange(e, 0);
			int stroke = 0xFF000000 | (reach && hittable ? inReach : normal);
			// The box follows the smooth position the entity is drawn at.
			Vec3 drawn = e.getPosition(partial);
			AABB box = e.getBoundingBox().move(drawn.subtract(e.position()));
			Gizmos.cuboid(box, GizmoStyle.strokeAndFill(stroke, width, fill == 0 ? 0 : Colors.alpha(stroke, fill * 255 / 100)));
			if (look && e instanceof LivingEntity living) {
				Vec3 eye = drawn.add(0, living.getEyeHeight(), 0);
				Gizmos.line(eye, eye.add(living.getViewVector(partial).scale(2)), 0xFF5577FF, width);
			}
		}
	}
}
