package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import java.util.Arrays;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Textures;

/**
 * The tint of entities that were just hit (hud.json "features.hitColor"); the game's is red. Each
 * kind (players, monsters, the rest) can have a colour of its own: the game keeps the tint in the
 * upper eight rows of a tiny texture and reads one of them, so each kind gets its own row.
 */
public final class HitColor {
	private HitColor() {}

	private static final int GAME_COLOR = 0xB2FF0000, ROWS = 8;
	/** The row the game itself reads; the others are Aerion's. */
	private static final int GAME_ROW = 3, MONSTER_ROW = 1, OTHER_ROW = 5;
	private static int[] shown = rows(GAME_COLOR, GAME_COLOR, GAME_COLOR);
	private static boolean split;
	private static final EntityType<?> PLAYER = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("player"));

	private static int[] rows(int player, int monster, int other) {
		int[] out = new int[ROWS];
		for (int i = 0; i < ROWS; i++) out[i] = i <= MONSTER_ROW ? monster : i >= OTHER_ROW ? other : player;
		return out;
	}

	/** The game made its hit overlay texture (once, at start): it shows the game's colour. */
	public static void attach() {
		shown = rows(GAME_COLOR, GAME_COLOR, GAME_COLOR);
	}

	/** The overlay an entity was given, moved to its kind's row when it was just hit. */
	public static int overlay(int packed, EntityType<?> type) {
		if (!split || type == null || packed >>> 16 != GAME_ROW || type == PLAYER) return packed;
		return OverlayTexture.pack(packed & 0xFFFF, type.getCategory() == MobCategory.MONSTER ? MONSTER_ROW : OTHER_ROW);
	}

	private static int colour(JsonObject f, String key, int fallback, int alpha) {
		return Colors.alpha(Chroma.parse(HudConfig.opt(f, key, ""), fallback), alpha);
	}

	/** Called every tick; the small texture is written only when a colour changes. */
	public static void tick() {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return;
		JsonObject f = cfg.feature("hitColor");
		int[] wanted = rows(GAME_COLOR, GAME_COLOR, GAME_COLOR);
		split = false;
		if (HudConfig.bool(f, "enabled", false)) {
			// The game's shader keeps this much of the entity's own colour (mix(tint, own, alpha)), so
			// the strength is the opposite of the alpha: the game's red is strength 30, alpha 178.
			int alpha = 255 - HudConfig.number(f, "opacity", 30, 0, 100) * 255 / 100;
			int all = colour(f, "color", 0xFF55AAFF, alpha);
			split = HudConfig.flag(f, "split", false);
			wanted = split ? rows(colour(f, "playerColor", 0xFFFF5555, alpha), colour(f, "monsterColor", 0xFFFFAA33, alpha), colour(f, "otherColor", 0xFF55AAFF, alpha)) : rows(all, all, all);
		}
		if (Arrays.equals(wanted, shown)) return;
		if (Textures.hitTint(wanted)) shown = wanted;
	}
}
