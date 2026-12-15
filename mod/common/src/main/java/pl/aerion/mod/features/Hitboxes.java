package pl.aerion.mod.features;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.hud.HudConfig;

/**
 * Entity hitboxes in the player's colours (hud.json "features.hitboxes"): boxes of Aerion's own on
 * top of the world, a hair bigger than the game's F3+B ones, which stay as they are. An entity
 * close enough to be hit, or aimed at, can change colour; any kind of entity can be shown, hidden
 * or coloured on its own ("show:<id>", "color:<id>").
 */
public final class Hitboxes {
	private Hitboxes() {}

	/** Options of one kind of entity: shown or hidden whatever its group, and its colour. */
	public static final String SHOW = "show:", COLOR = "color:";
	/** How far the boxes reach, at most and unless chosen (the server sends entities up to its own limit). */
	public static final int RANGE = 128, MAX_RANGE = 512;
	/** Aerion's box is this much bigger on every side, so it never mixes with the game's. */
	private static final double GAP = 0.01;

	private record Own(Boolean shown, String color) {}

	private static Map<EntityType<?>, Own> own = Map.of();
	private static JsonObject readFrom;
	private static long readAt;

	/** The kinds with settings of their own, read a few times a second. */
	private static Map<EntityType<?>, Own> own(JsonObject f) {
		long now = System.currentTimeMillis();
		if (f == readFrom && now - readAt < 250) return own;
		readFrom = f;
		readAt = now;
		Map<EntityType<?>, Own> out = new IdentityHashMap<>();
		if (f.get("options") instanceof JsonObject o) {
			for (Map.Entry<String, JsonElement> e : o.entrySet()) {
				boolean show = e.getKey().startsWith(SHOW);
				if (!show && !e.getKey().startsWith(COLOR) || !e.getValue().isJsonPrimitive()) continue;
				Identifier id = Identifier.tryParse(e.getKey().substring((show ? SHOW : COLOR).length()));
				EntityType<?> type = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
				if (type == null) continue;
				Own was = out.getOrDefault(type, new Own(null, null));
				String v = e.getValue().getAsString();
				out.put(type, show ? new Own("1".equals(v), was.color) : new Own(was.shown, v));
			}
		}
		own = out;
		return out;
	}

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
		int aimed = Chroma.parse(HudConfig.opt(f, "aimColor", "#ffe25a"), 0xFFFFE25A);
		boolean reach = HudConfig.flag(f, "reach", true), aim = HudConfig.flag(f, "aim", false);
		boolean players = HudConfig.flag(f, "players", true), mobs = HudConfig.flag(f, "mobs", true), others = HudConfig.flag(f, "others", false);
		boolean look = HudConfig.flag(f, "look", false);
		float width = HudConfig.number(f, "width", 2, 1, 6);
		int fill = HudConfig.number(f, "fill", 0, 0, 100);
		int range = HudConfig.number(f, "range", RANGE, 4, MAX_RANGE);
		Map<EntityType<?>, Own> own = own(f);
		Entity camera = mc.getCameraEntity();
		boolean firstPerson = mc.options.getCameraType().isFirstPerson();
		List<Entity> shown = new ArrayList<>();
		for (Entity e : level.entitiesForRendering()) {
			if (e.isInvisible() || (e == camera && firstPerson)) continue;
			Own o = own.get(e.getType());
			boolean group = e instanceof Player ? players : e instanceof LivingEntity ? mobs : others;
			if (!(o != null && o.shown != null ? o.shown : group) || e.distanceToSqr(player) > (double) range * range) continue;
			shown.add(e);
		}
		Entity target = aim && camera != null ? target(shown, camera, partial, range) : null;
		for (Entity e : shown) {
			boolean hittable = e != player && e instanceof LivingEntity && player.isWithinEntityInteractionRange(e, 0);
			Own o = own.get(e.getType());
			int usual = o != null && o.color != null ? Chroma.parse(o.color, normal) : normal;
			int stroke = 0xFF000000 | (e == target ? aimed : reach && hittable ? inReach : usual);
			Gizmos.cuboid(box(e, partial).inflate(GAP), GizmoStyle.strokeAndFill(stroke, width, fill == 0 ? 0 : Colors.alpha(stroke, fill * 255 / 100)));
			if (look && e instanceof LivingEntity living) {
				Vec3 eye = e.getPosition(partial).add(0, living.getEyeHeight(), 0);
				Gizmos.line(eye, eye.add(living.getViewVector(partial).scale(2)), 0xFF5577FF, width);
			}
		}
	}

	/** The box follows the smooth position the entity is drawn at. */
	private static AABB box(Entity e, float partial) {
		return e.getBoundingBox().move(e.getPosition(partial).subtract(e.position()));
	}

	/** The nearest of these in the middle of the view, at any distance, unless a block is in front. */
	private static Entity target(List<Entity> shown, Entity camera, float partial, int range) {
		Vec3 eye = camera.getEyePosition(partial), way = camera.getViewVector(partial), end = eye.add(way.scale(range));
		Entity best = null;
		double bestD = Double.MAX_VALUE;
		for (Entity e : shown) {
			if (e == camera) continue;
			AABB box = box(e, partial);
			double d = box.contains(eye) ? 0 : box.clip(eye, end).map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
			if (d < bestD) {
				bestD = d;
				best = e;
			}
		}
		if (best == null) return null;
		HitResult wall = camera.pick(Math.sqrt(bestD) + 0.1, partial, false);
		return wall.getType() != HitResult.Type.MISS && wall.getLocation().distanceToSqr(eye) < bestD ? null : best;
	}

	/** Every kind of entity that can be in the world, by id. */
	public static List<String> all() {
		List<String> out = new ArrayList<>();
		for (Identifier id : BuiltInRegistries.ENTITY_TYPE.keySet()) out.add(id.toString());
		return out;
	}

	/** The kinds around the player now, the nearest first. */
	public static List<String> near() {
		Minecraft mc = Minecraft.getInstance();
		List<String> out = new ArrayList<>();
		if (mc.level == null || mc.player == null) return out;
		List<Entity> around = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) if (e != mc.player) around.add(e);
		around.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(mc.player)));
		for (Entity e : around) {
			String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
			if (!out.contains(id)) out.add(id);
		}
		return out;
	}

	/** An entity kind's name in the game's language. */
	public static String name(String id) {
		Identifier key = Identifier.tryParse(id);
		return key == null ? id : BuiltInRegistries.ENTITY_TYPE.getOptional(key).map(t -> t.getDescription().getString()).orElse(id);
	}

	/** Whether this kind is shown unless it has a setting of its own: what its group says. */
	public static boolean groupShown(JsonObject f, String id) {
		if (id.equals("minecraft:player")) return HudConfig.flag(f, "players", true);
		Identifier key = Identifier.tryParse(id);
		EntityType<?> type = key == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(key).orElse(null);
		boolean living = type != null && net.minecraft.world.entity.ai.attributes.DefaultAttributes.hasSupplier(type);
		return living ? HudConfig.flag(f, "mobs", true) : HudConfig.flag(f, "others", false);
	}
}
