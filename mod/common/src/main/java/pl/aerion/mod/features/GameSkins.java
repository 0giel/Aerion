package pl.aerion.mod.features;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.platform.Textures;

/**
 * Skins and capes from the game's menu. The launcher that started the game does the work (its
 * skin library, the account on Minecraft services), asked through the same files as for mods
 * ({@link GameMods}). The player's own look changes in this game at once ({@link #look}); others
 * on a server see it after the player joins it again.
 */
public final class GameSkins {
	private GameSkins() {}

	/** A skin or cape picture: a PNG file of `w` x `h` pixels. */
	public record Look(String id, String name, String variant, String file, int w, int h, boolean on) {}

	public static boolean microsoft;
	public static Look current;
	public static List<Look> skins = List.of(), capes = List.of();
	/** The first answer came. */
	public static boolean listed;
	public static boolean loading;
	/** What is being changed now (a skin's or cape's id, `default`, `none`), or null. */
	public static String busy;
	/** A text key for what went wrong, or null. */
	public static String error;
	/** Something was changed while this game runs. */
	public static boolean changed;
	/** What this game shows on the player since a change: the skin, and whether the cape is ours. */
	private static volatile Look wornSkin;
	private static volatile boolean capeSet;
	private static volatile Look wornCape;

	public static boolean available() {
		return GameMods.available();
	}

	private static String player() {
		return Minecraft.getInstance().getUser().getProfileId().toString();
	}

	/** Asks for the list when the page opens (and again after a while). */
	private static long askedAt;

	public static void opened() {
		long now = System.currentTimeMillis();
		if (!available() || loading || now - askedAt < 30_000 && listed) return;
		askedAt = now;
		loading = true;
		JsonObject r = GameMods.op("skins");
		r.addProperty("player", player());
		GameMods.ask(r, a -> {
			loading = false;
			take(a);
		});
	}

	public static void applySkin(String id) {
		if (busy != null) return;
		busy = id == null ? "default" : id;
		JsonObject r = GameMods.op("applySkin");
		r.addProperty("player", player());
		if (id != null) r.addProperty("skin", id);
		GameMods.ask(r, a -> {
			busy = null;
			if (take(a)) {
				changed = true;
				wornSkin = current;
			}
		});
	}

	public static void setCape(String id) {
		if (busy != null) return;
		busy = id == null ? "none" : id;
		JsonObject r = GameMods.op("setCape");
		r.addProperty("player", player());
		if (id != null) r.addProperty("cape", id);
		GameMods.ask(r, a -> {
			busy = null;
			if (take(a)) {
				changed = true;
				capeSet = true;
				wornCape = capes.stream().filter(Look::on).findFirst().orElse(null);
			}
		});
	}

	/** Whether a skin lookup is the player's own. */
	public static boolean own(java.util.UUID id) {
		return id != null && id.equals(Minecraft.getInstance().getUser().getProfileId());
	}

	/** The player's look with what was changed from the menu put on it. */
	public static net.minecraft.world.entity.player.PlayerSkin look(net.minecraft.world.entity.player.PlayerSkin base) {
		Look s = wornSkin, c = wornCape;
		boolean cape = capeSet;
		if (s == null && !cape) return base;
		var body = base.body();
		var model = base.model();
		// An old 64 x 32 skin would need the game's conversion: it keeps the look it had.
		Identifier skin = s != null && s.h() == s.w() ? texture(s.file()) : null;
		if (skin != null) {
			body = new net.minecraft.core.ClientAsset.ResourceTexture(skin, skin);
			model = "slim".equals(s.variant()) ? net.minecraft.world.entity.player.PlayerModelType.SLIM : net.minecraft.world.entity.player.PlayerModelType.WIDE;
		}
		var capeTex = base.cape();
		var elytra = base.elytra();
		if (cape) {
			Identifier t = c == null ? null : texture(c.file());
			capeTex = t == null ? null : new net.minecraft.core.ClientAsset.ResourceTexture(t, t);
			elytra = null;
		}
		return new net.minecraft.world.entity.player.PlayerSkin(body, capeTex, elytra, model, base.secure());
	}

	private static boolean take(JsonObject a) {
		String code = GameMods.text(a, "error");
		if (code != null) {
			error = code.startsWith("auth.") ? "aerion.skins.error.account" : code.startsWith("net.") || code.equals("launcher") ? "aerion.add.error.net" : "aerion.skins.error.other";
			return false;
		}
		error = null;
		listed = true;
		microsoft = GameMods.flag(a, "microsoft");
		current = a.get("current") instanceof JsonObject c ? look(c, "variant", false) : null;
		List<Look> s = new ArrayList<>();
		for (JsonObject o : GameMods.objects(a, "skins")) s.add(look(o, "current", true));
		skins = s;
		List<Look> c = new ArrayList<>();
		for (JsonObject o : GameMods.objects(a, "capes")) c.add(look(o, "active", true));
		capes = c;
		return true;
	}

	private static Look look(JsonObject o, String flag, boolean isFlag) {
		String variant = GameMods.text(o, "variant");
		return new Look(GameMods.text(o, "id"), GameMods.text(o, "name"), variant == null ? "classic" : variant.toLowerCase(java.util.Locale.ROOT), GameMods.text(o, "file"),
				GameMods.number(o, "w"), GameMods.number(o, "h"), isFlag && GameMods.flag(o, flag));
	}

	public static boolean capeOn() {
		return capes.stream().anyMatch(Look::on);
	}

	private static final Map<String, Identifier> TEXTURES = new HashMap<>();
	private static int made;

	/** A skin or cape file as a pixel-sharp texture (loaded once). */
	public static Identifier texture(String file) {
		if (file == null) return null;
		if (TEXTURES.containsKey(file)) return TEXTURES.get(file);
		Identifier id = Identifier.fromNamespaceAndPath("aerion", "game_skin/" + made++);
		try (InputStream in = Files.newInputStream(Path.of(file))) {
			Textures.registerPixels(id, in);
			TEXTURES.put(file, id);
		} catch (Exception e) {
			TEXTURES.put(file, null);
			id = null;
		}
		return id;
	}

}
