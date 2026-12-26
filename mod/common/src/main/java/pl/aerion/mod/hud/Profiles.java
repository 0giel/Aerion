package pl.aerion.mod.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Lang;
import pl.aerion.mod.platform.Game;

/**
 * HUD profiles (hud.json "profiles", "profile"): separate layouts switched in the menu, with a
 * key, or on joining a server listed in a profile. The root "modules" and "style" stay the
 * layout in use, so everything else reads them as before. Same rules as the launcher's
 * `HudConfig::switch_profile` (crates/launcher-core/src/aerion_mod/hud.rs).
 */
public final class Profiles {
	private Profiles() {}

	private static final int MAX = 16, MAX_SERVERS = 32;
	/** The profile in use before a server switched it; restored on leaving that server. */
	private static String before;
	private static String lastServer;

	static String mainName() {
		return Lang.tr("aerion.profile.main");
	}

	private static JsonArray list(JsonObject root) {
		if (root.get("profiles") instanceof JsonArray a) return a;
		JsonArray a = new JsonArray();
		root.add("profiles", a);
		return a;
	}

	private static JsonObject find(JsonObject root, String name) {
		for (JsonElement e : list(root)) {
			if (e instanceof JsonObject p && name.equals(HudConfig.str(p, "name", ""))) return p;
		}
		return null;
	}

	public static List<String> names(HudConfig cfg) {
		List<String> out = new ArrayList<>();
		for (JsonElement e : list(cfg.root)) if (e instanceof JsonObject p) out.add(HudConfig.str(p, "name", "?"));
		if (out.isEmpty()) out.add(mainName());
		return out;
	}

	/** A profile's own modules (not the one in use: its layout is the root's "modules"). */
	static JsonObject modules(HudConfig cfg, String name) {
		JsonObject p = find(cfg.root, name);
		return p != null && p.get("modules") instanceof JsonObject m ? m : null;
	}

	public static String active(HudConfig cfg) {
		return HudConfig.str(cfg.root, "profile", mainName());
	}

	/** Use `name`'s layout; the current one is kept under the active profile first. */
	public static void switchTo(HudConfig cfg, String name) {
		JsonObject root = cfg.root;
		String active = active(cfg);
		JsonObject current = find(root, active);
		if (current == null) {
			current = new JsonObject();
			current.addProperty("name", active);
			current.add("servers", new JsonArray());
			list(root).add(current);
		}
		current.add("style", root.get("style").deepCopy());
		current.add("modules", root.get("modules").deepCopy());
		JsonObject next = find(root, name);
		if (next == null) {
			if (list(root).size() >= MAX) return;
			next = new JsonObject();
			next.addProperty("name", name);
			next.add("style", root.get("style").deepCopy());
			next.add("modules", root.get("modules").deepCopy());
			next.add("servers", new JsonArray());
			list(root).add(next);
		}
		if (next.get("style") instanceof JsonObject s) root.add("style", s.deepCopy());
		if (next.get("modules") instanceof JsonObject m) root.add("modules", m.deepCopy());
		root.addProperty("profile", name);
		AerionClient.saveHud();
	}

	/** A new profile, starting as a copy of the layout in use. */
	public static void add(HudConfig cfg) {
		List<String> names = names(cfg);
		int n = names.size() + 1;
		String name;
		do name = Lang.tr("aerion.profile.new").replace("{}", String.valueOf(n++));
		while (names.contains(name));
		switchTo(cfg, name);
	}

	/**
	 * Use a ready set ({@link HudSets}): its profile when there is one already, else a new one of
	 * that name in the look in use. The player's own layout stays in its profile. False when there
	 * are too many profiles.
	 */
	static boolean useSet(HudConfig cfg, HudSets.HudSet set) {
		if (!names(cfg).contains(set.name())) {
			if (list(cfg.root).size() >= MAX - 1 && find(cfg.root, active(cfg)) == null || list(cfg.root).size() >= MAX) return false;
			saved(cfg, active(cfg));
			JsonObject p = new JsonObject();
			p.addProperty("name", set.name());
			p.add("style", cfg.root.get("style").deepCopy());
			p.add("modules", HudSets.modules(set));
			p.add("servers", new JsonArray());
			list(cfg.root).add(p);
		}
		switchTo(cfg, set.name());
		return true;
	}

	/** Puts the set's own layout back into its profile, the one in use. */
	static void restoreSet(HudConfig cfg, HudSets.HudSet set) {
		if (!set.name().equals(active(cfg))) return;
		cfg.root.add("modules", HudSets.modules(set));
		saved(cfg, set.name());
		AerionClient.saveHud();
	}

	/** Rename a profile; false when the name is empty, too long or taken. */
	public static boolean rename(HudConfig cfg, String from, String to) {
		String name = to.strip();
		if (name.isEmpty() || name.length() > 32 || name.chars().anyMatch(Character::isISOControl)) return false;
		if (name.equals(from)) return true;
		if (names(cfg).contains(name)) return false;
		if (find(cfg.root, from) == null) switchTo(cfg, from);
		find(cfg.root, from).addProperty("name", name);
		if (from.equals(active(cfg))) cfg.root.addProperty("profile", name);
		if (from.equals(before)) before = name;
		AerionClient.saveHud();
		return true;
	}

	/** A profile's servers, comma separated, for editing. */
	public static String servers(HudConfig cfg, String name) {
		JsonObject p = find(cfg.root, name);
		List<String> out = new ArrayList<>();
		if (p != null && p.get("servers") instanceof JsonArray a) for (JsonElement e : a) out.add(e.getAsString());
		return String.join(", ", out);
	}

	/**
	 * Set a profile's servers from typed text: names or addresses separated by commas or spaces.
	 * Only what the launcher accepts is kept (letters, digits, `.-_:`, an optional `*.` in front).
	 */
	public static void setServers(HudConfig cfg, String name, String text) {
		if (find(cfg.root, name) == null) switchTo(cfg, name);
		JsonArray list = new JsonArray();
		for (String part : text.toLowerCase(Locale.ROOT).split("[,;\\s]+")) {
			String s = part.strip();
			if (s.startsWith("minecraft://")) s = s.substring("minecraft://".length());
			if (s.matches("(\\*\\.)?[a-z0-9._:-]{1,250}") && list.size() < MAX_SERVERS && !list.contains(new com.google.gson.JsonPrimitive(s))) list.add(s);
		}
		find(cfg.root, name).add("servers", list);
		lastServer = null;
		AerionClient.saveHud();
	}

	/** A profile's servers, one entry each. */
	public static List<String> serverList(HudConfig cfg, String name) {
		JsonObject p = find(cfg.root, name);
		List<String> out = new ArrayList<>();
		if (p != null && p.get("servers") instanceof JsonArray a) for (JsonElement e : a) out.add(e.getAsString());
		return out;
	}

	/** Add servers typed by the player (one or more, separated by commas) to a profile. */
	public static void addServers(HudConfig cfg, String name, String text) {
		List<String> list = serverList(cfg, name);
		list.add(text);
		setServers(cfg, name, String.join(",", list));
	}

	public static void removeServer(HudConfig cfg, String name, String server) {
		List<String> list = serverList(cfg, name);
		list.remove(server);
		setServers(cfg, name, String.join(",", list));
	}

	/** Delete a profile (never the last one); the active one gives way to the first other. */
	public static void delete(HudConfig cfg, String name) {
		List<String> names = names(cfg);
		if (names.size() < 2 || find(cfg.root, name) == null) return;
		if (name.equals(active(cfg))) {
			for (String other : names) {
				if (!other.equals(name)) {
					switchTo(cfg, other);
					break;
				}
			}
		}
		JsonArray list = list(cfg.root);
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i) instanceof JsonObject o && name.equals(HudConfig.str(o, "name", ""))) {
				list.remove(i);
				break;
			}
		}
		if (name.equals(before)) before = null;
		AerionClient.saveHud();
	}

	/** The server joined right now (null in single player and menus). */
	public static String server() {
		Minecraft mc = Minecraft.getInstance();
		var joined = mc.getCurrentServer();
		if (mc.player == null || joined == null || mc.isLocalServer()) return null;
		return joined.ip.trim().toLowerCase(Locale.ROOT);
	}

	/** `hypixel.net` matches `hypixel.net`, `mc.hypixel.net` and either with a port. */
	static boolean matches(String pattern, String address) {
		String p = pattern.trim().toLowerCase(Locale.ROOT);
		if (p.startsWith("*.")) p = p.substring(2);
		if (p.isEmpty()) return false;
		// Without a port in the pattern, the address's port doesn't matter.
		String a = address;
		if (!p.contains(":") && a.lastIndexOf(':') > a.lastIndexOf(']')) a = a.substring(0, a.lastIndexOf(':'));
		return a.equals(p) || a.endsWith("." + p);
	}

	public static boolean onServer(HudConfig cfg, String name, String address) {
		JsonObject p = find(cfg.root, name);
		if (p == null || !(p.get("servers") instanceof JsonArray a)) return false;
		for (JsonElement e : a) if (matches(e.getAsString(), address)) return true;
		return false;
	}

	/** Add or remove the server joined right now from a profile's list. */
	public static void toggleServer(HudConfig cfg, String name) {
		String address = server();
		if (address == null) return;
		if (find(cfg.root, name) == null) switchTo(cfg, name);
		JsonObject p = find(cfg.root, name);
		JsonArray servers = p.get("servers") instanceof JsonArray a ? a : new JsonArray();
		JsonArray next = new JsonArray();
		boolean had = false;
		for (JsonElement e : servers) {
			if (matches(e.getAsString(), address)) had = true;
			else next.add(e);
		}
		// Only what the launcher accepts as a server name (no IPv6 brackets).
		if (!had && next.size() < MAX_SERVERS && address.matches("[a-z0-9._:-]{1,253}")) next.add(address);
		p.add("servers", next);
		AerionClient.saveHud();
	}

	/** Next profile in the list (the profile key). */
	public static void cycle(HudConfig cfg) {
		List<String> names = names(cfg);
		if (names.size() < 2) {
			Game.overlayMessage(Component.literal(Lang.tr("aerion.profile.none")));
			return;
		}
		String next = names.get((names.indexOf(active(cfg)) + 1) % names.size());
		switchTo(cfg, next);
		before = null;
		Game.overlayMessage(Component.literal(Lang.tr("aerion.profile.now").replace("{}", next)));
	}

	/** Called once a second: joining a listed server switches to its profile, leaving switches back. */
	public static void tick(HudConfig cfg) {
		String address = server();
		if (address == null ? lastServer == null : address.equals(lastServer)) return;
		lastServer = address;
		if (address == null) {
			if (before != null && names(cfg).contains(before) && !before.equals(active(cfg))) switchTo(cfg, before);
			before = null;
			return;
		}
		for (String name : names(cfg)) {
			if (!onServer(cfg, name, address)) continue;
			if (!name.equals(active(cfg))) {
				before = active(cfg);
				switchTo(cfg, name);
				Game.overlayMessage(Component.literal(Lang.tr("aerion.profile.now").replace("{}", name)));
			}
			return;
		}
	}

	// --- sharing: codes, files, clones and a key per profile ------------------------------------

	/** A profile's code: its name, look and modules as JSON, raw deflate, URL-safe base64. */
	private static final String CODE = "aerionhud1:";
	private static final int MAX_CODE = 60_000, MAX_JSON = 200_000;
	private static final String FILE_EXT = ".aerionhud";
	private static final Set<String> HELD = new HashSet<>();

	/** The saved copy of a profile, refreshed first when it is the one in use. */
	private static JsonObject saved(HudConfig cfg, String name) {
		if (name.equals(active(cfg))) {
			JsonObject root = cfg.root;
			JsonObject p = find(root, name);
			if (p == null) {
				p = new JsonObject();
				p.addProperty("name", name);
				p.add("servers", new JsonArray());
				list(root).add(p);
			}
			p.add("style", root.get("style").deepCopy());
			p.add("modules", root.get("modules").deepCopy());
			return p;
		}
		return find(cfg.root, name);
	}

	/** A name not yet taken: `base`, else `base 2`, `base 3`… */
	private static String free(HudConfig cfg, String base) {
		String b = base.strip();
		if (b.isEmpty()) b = Lang.tr("aerion.profile.new").replace("{}", "1");
		if (b.length() > 28) b = b.substring(0, 28).strip();
		List<String> names = names(cfg);
		String name = b;
		for (int n = 2; names.contains(name); n++) name = b + " " + n;
		return name;
	}

	/** A copy of a profile next to it (not switched to); false when there are too many. */
	public static boolean duplicate(HudConfig cfg, String name) {
		JsonObject from = saved(cfg, name);
		if (from == null || list(cfg.root).size() >= MAX) return false;
		JsonObject copy = from.deepCopy();
		copy.addProperty("name", free(cfg, Lang.tr("aerion.profile.copyOf").replace("{}", name)));
		copy.add("servers", new JsonArray());
		copy.remove("key");
		list(cfg.root).add(copy);
		AerionClient.saveHud();
		return true;
	}

	/** The code of a profile, to send to a friend. */
	public static String code(HudConfig cfg, String name) {
		JsonObject p = saved(cfg, name);
		JsonObject out = new JsonObject();
		out.addProperty("name", name);
		if (p != null && p.get("style") instanceof JsonObject st) out.add("style", st);
		if (p != null && p.get("modules") instanceof JsonObject m) out.add("modules", m);
		byte[] json = out.toString().getBytes(StandardCharsets.UTF_8);
		Deflater d = new Deflater(Deflater.BEST_COMPRESSION, true);
		d.setInput(json);
		d.finish();
		ByteArrayOutputStream buf = new ByteArrayOutputStream();
		byte[] chunk = new byte[8192];
		while (!d.finished()) buf.write(chunk, 0, d.deflate(chunk));
		d.end();
		return CODE + Base64.getUrlEncoder().withoutPadding().encodeToString(buf.toByteArray());
	}

	/**
	 * Adds the profile in a code (or a file holding one) under a free name; returns that name, or
	 * throws an `IllegalArgumentException` named `notCode`, `tooLong`, `damaged` or `full`.
	 */
	public static String addFromCode(HudConfig cfg, String text) {
		String s = text == null ? "" : text.strip();
		if (!s.startsWith(CODE)) throw new IllegalArgumentException("notCode");
		if (s.length() > MAX_CODE) throw new IllegalArgumentException("tooLong");
		if (list(cfg.root).size() >= MAX) throw new IllegalArgumentException("full");
		JsonObject o;
		try {
			o = JsonParser.parseString(inflate(Base64.getUrlDecoder().decode(s.substring(CODE.length())))).getAsJsonObject();
		} catch (IllegalArgumentException e) {
			throw "tooLong".equals(e.getMessage()) ? e : new IllegalArgumentException("damaged");
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("damaged");
		}
		if (!(o.get("style") instanceof JsonObject style) || !(o.get("modules") instanceof JsonObject modules)) throw new IllegalArgumentException("damaged");
		String name = o.get("name") != null && o.get("name").isJsonPrimitive() ? o.get("name").getAsString() : "";
		name = free(cfg, name.chars().anyMatch(Character::isISOControl) ? "" : name);
		// The layout in use keeps its place in the list (with no profiles yet it is only implied).
		saved(cfg, active(cfg));
		JsonObject p = new JsonObject();
		p.addProperty("name", name);
		p.add("style", style);
		p.add("modules", modules);
		p.add("servers", new JsonArray());
		list(cfg.root).add(p);
		AerionClient.saveHud();
		return name;
	}

	private static String inflate(byte[] raw) {
		Inflater inf = new Inflater(true);
		try {
			inf.setInput(Arrays.copyOf(raw, raw.length + 1));
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buf = new byte[8192];
			while (!inf.finished()) {
				int n = inf.inflate(buf);
				if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break;
				out.write(buf, 0, n);
				if (out.size() > MAX_JSON) throw new IllegalArgumentException("tooLong");
			}
			if (!inf.finished()) throw new IllegalArgumentException("damaged");
			return out.toString(StandardCharsets.UTF_8);
		} catch (DataFormatException e) {
			throw new IllegalArgumentException("damaged");
		} finally {
			inf.end();
		}
	}

	/** Where profile files go: `aerion-mod/profiles`, next to hud.json. */
	public static Path folder() {
		String hud = System.getProperty("aerion.hud");
		Path dir = hud != null && !hud.isBlank() ? Path.of(hud).getParent() : Minecraft.getInstance().gameDirectory.toPath().resolve("aerion-mod");
		return dir.resolve("profiles");
	}

	/** Saves a profile's code as a file in the profiles folder; returns the file, or null. */
	public static Path saveFile(HudConfig cfg, String name) {
		String safe = name.replaceAll("[^\\p{L}\\p{N} _-]", "_").strip();
		if (safe.isEmpty()) safe = "profile";
		try {
			Path dir = folder();
			Files.createDirectories(dir);
			Path file = dir.resolve(safe + FILE_EXT);
			Files.writeString(file, code(cfg, name), StandardCharsets.UTF_8);
			return file;
		} catch (java.io.IOException | RuntimeException e) {
			AerionClient.warnOnce("profileFile", e);
			return null;
		}
	}

	/** Profile files waiting in the folder (put there by hand or by a friend), newest first. */
	public static List<Path> files() {
		Path dir = folder();
		if (!Files.isDirectory(dir)) return List.of();
		try (Stream<Path> s = Files.list(dir)) {
			return s.filter(f -> f.getFileName().toString().endsWith(FILE_EXT) && Files.isRegularFile(f))
					.sorted((a, b) -> Long.compare(b.toFile().lastModified(), a.toFile().lastModified()))
					.limit(20).toList();
		} catch (java.io.IOException e) {
			return List.of();
		}
	}

	/** Adds the profile in a file; as `addFromCode`. */
	public static String addFromFile(HudConfig cfg, Path file) {
		try {
			if (Files.size(file) > MAX_CODE) throw new IllegalArgumentException("tooLong");
			return addFromCode(cfg, Files.readString(file, StandardCharsets.UTF_8));
		} catch (java.io.IOException e) {
			throw new IllegalArgumentException("damaged");
		}
	}

	/** The key that switches to a profile (a key name as the game writes it), or "". */
	public static String key(HudConfig cfg, String name) {
		JsonObject p = find(cfg.root, name);
		return p == null ? "" : HudConfig.str(p, "key", "");
	}

	/** Sets or (with "") clears a profile's key; another profile on the same key gives it up. */
	public static void setKey(HudConfig cfg, String name, String key) {
		JsonObject p = find(cfg.root, name);
		if (p == null) {
			saved(cfg, name);
			p = find(cfg.root, name);
		}
		for (JsonElement e : list(cfg.root)) if (e instanceof JsonObject o && !key.isEmpty() && key.equals(HudConfig.str(o, "key", ""))) o.remove("key");
		if (key.isEmpty()) p.remove("key");
		else p.addProperty("key", key);
		AerionClient.saveHud();
	}

	/** From the game's key handling: a profile's key switches to it (in a world, no screen open). */
	public static void pressed(InputConstants.Key key, boolean down) {
		if (!down) {
			HELD.remove(key.getName());
			return;
		}
		if (!HELD.add(key.getName())) return;
		HudConfig cfg = AerionClient.hud();
		if (cfg == null || Game.screen() != null || Minecraft.getInstance().player == null) return;
		String pressed = key.getName();
		for (String name : names(cfg)) {
			if (!pressed.equals(key(cfg, name))) continue;
			if (!name.equals(active(cfg))) {
				switchTo(cfg, name);
				before = null;
			}
			Game.overlayMessage(Component.literal(Lang.tr("aerion.profile.now").replace("{}", name)));
			return;
		}
	}
}
