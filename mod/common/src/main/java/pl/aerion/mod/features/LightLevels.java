package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.hud.HudConfig;

/**
 * Light level numbers just above the floor around the player (hud.json "features.lightLevels"):
 * red where it is dark enough for monsters, yellow in dim light, green in good light. The blocks
 * are scanned a few times a second and the found numbers drawn every frame.
 */
public final class LightLevels {
	private LightLevels() {}

	private static final int ABOVE = 3, BELOW = 5, MAX_LABELS = 600;
	private static final long SCAN_MILLIS = 300;

	/** Any ordinary monster will do: they all stand where a zombie can. */
	private static final EntityType<?> MONSTER = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("zombie"));

	private record Label(Vec3 pos, int level) {}

	private static List<Label> labels = List.of();
	private static long scanned;

	private static List<Label> scan(ClientLevel level, BlockPos center, int radius, int maxLevel, boolean withSky, boolean spawnable) {
		List<Label> out = new ArrayList<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(), below = new BlockPos.MutableBlockPos(), above = new BlockPos.MutableBlockPos();
		int skyDarken = level.getSkyDarken();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				int x = center.getX() + dx, z = center.getZ() + dz;
				// The column's chunk once, not a lookup per block (nothing to stand on where it isn't loaded).
				if (!level.hasChunk(x >> 4, z >> 4)) continue;
				net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunk(x >> 4, z >> 4);
				for (int dy = ABOVE; dy >= -BELOW; dy--) {
					pos.set(x, center.getY() + dy, z);
					below.set(x, pos.getY() - 1, z);
					BlockState state = chunk.getBlockState(pos);
					if (!state.getCollisionShape(level, pos).isEmpty() || !state.getFluidState().isEmpty()) continue;
					BlockState floor = chunk.getBlockState(below);
					if (spawnable) {
						// Where the game itself would let a monster stand: not on leaves, glass or slabs'
						// lower halves, not in rails or plates, and with room for the head.
						if (!floor.isValidSpawn(level, below, MONSTER)) continue;
						if (!NaturalSpawner.isValidEmptySpawnBlock(level, pos, state, state.getFluidState(), MONSTER)) continue;
						above.set(x, pos.getY() + 1, z);
						BlockState head = chunk.getBlockState(above);
						if (!NaturalSpawner.isValidEmptySpawnBlock(level, above, head, head.getFluidState(), MONSTER)) continue;
					} else if (!floor.isFaceSturdy(level, below, Direction.UP)) {
						continue;
					}
					int light = level.getBrightness(LightLayer.BLOCK, pos);
					if (withSky) light = Math.max(light, level.getBrightness(LightLayer.SKY, pos) - skyDarken);
					if (light > maxLevel) continue;
					out.add(new Label(new Vec3(pos.getX() + 0.5, pos.getY() + 0.12, pos.getZ() + 0.5), light));
					if (out.size() >= MAX_LABELS) return out;
				}
			}
		}
		return out;
	}

	/** Called while the game collects the frame's debug shapes. */
	public static void emit() {
		HudConfig cfg = AerionClient.hud();
		Minecraft mc = Minecraft.getInstance();
		var level = mc.level;
		var player = mc.player;
		if (cfg == null || level == null || player == null) return;
		JsonObject f = cfg.feature("lightLevels");
		if (!HudConfig.bool(f, "enabled", false)) return;
		long now = System.currentTimeMillis();
		if (now - scanned > SCAN_MILLIS) {
			scanned = now;
			labels = scan(level, player.blockPosition(), HudConfig.number(f, "radius", 8, 2, 16), HudConfig.number(f, "maxLevel", 15, 0, 15),
					"combined".equals(HudConfig.opt(f, "mode", "block")), HudConfig.flag(f, "spawnable", true));
		}
		int low = 0xFF000000 | Chroma.parse(HudConfig.opt(f, "lowColor", "#ff5555"), 0xFFFF5555);
		int mid = 0xFF000000 | Chroma.parse(HudConfig.opt(f, "midColor", "#ffe25a"), 0xFFFFE25A);
		int high = 0xFF000000 | Chroma.parse(HudConfig.opt(f, "highColor", "#55dd77"), 0xFF55DD77);
		float scale = TextGizmo.Style.DEFAULT_SCALE * HudConfig.number(f, "scale", 100, 40, 300) / 100f;
		for (Label l : labels) {
			int color = l.level == 0 ? low : l.level < 8 ? mid : high;
			Gizmos.billboardText(String.valueOf(l.level), l.pos, TextGizmo.Style.forColorAndCentered(color).withScale(scale));
		}
	}
}
