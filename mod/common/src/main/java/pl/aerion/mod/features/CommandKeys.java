package pl.aerion.mod.features;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.util.StringUtil;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.platform.Game;

/**
 * Commands and chat messages on keys and mouse buttons: one press sends one message (or puts it
 * into the chat to finish). Kept in aerion-mod/commands.json, shared by the game versions.
 * Pressing is caught where the game itself learns about keys (KeyMapping.set), only in a world
 * with no screen open; holding a key sends nothing more.
 */
public final class CommandKeys {
	private CommandKeys() {}

	public static final int MAX = 20, MAX_TEXT = 256;
	private static final long COOLDOWN_MS = 500;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** One key and what it sends. */
	public static final class Bind {
		public String key = "";
		public String text = "";
		/** True: sent at once; false: put into the chat, to be finished and sent by hand. */
		public boolean send = true;
		/** Only on this server (its address, lower case); empty: everywhere. */
		public String server = "";
		transient long last;

		/** Whether it works where the player is now. */
		public boolean here() {
			if (server == null || server.isEmpty()) return true;
			return server.equals(pl.aerion.mod.hud.Profiles.server());
		}
	}

	private static List<Bind> binds;
	private static boolean enabled = true;
	private static final Set<String> HELD = new HashSet<>();
	private static final List<Bind> QUEUE = new ArrayList<>();

	private static Path file() {
		String hud = System.getProperty("aerion.hud");
		Path dir = hud != null && !hud.isBlank() ? Path.of(hud).getParent() : Minecraft.getInstance().gameDirectory.toPath().resolve("aerion-mod");
		return dir.resolve("commands.json");
	}

	public static List<Bind> binds() {
		if (binds == null) {
			binds = new ArrayList<>();
			try {
				Path f = file();
				if (Files.exists(f)) {
					JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
					if (o.has("enabled")) enabled = o.get("enabled").getAsBoolean();
					if (o.get("binds") instanceof JsonArray a) {
						for (var e : a) {
							Bind b = GSON.fromJson(e, Bind.class);
							if (b != null && binds.size() < MAX) {
								if (b.key == null) b.key = "";
								if (b.server == null) b.server = "";
								b.text = clean(b.text == null ? "" : b.text);
								binds.add(b);
							}
						}
					}
				}
			} catch (Exception e) {
				AerionClient.warnOnce("commands", e);
			}
		}
		return binds;
	}

	public static boolean enabled() {
		binds();
		return enabled;
	}

	public static void setEnabled(boolean on) {
		binds();
		enabled = on;
		save();
	}

	public static Bind add() {
		if (binds().size() >= MAX) return null;
		Bind b = new Bind();
		binds.add(b);
		save();
		return b;
	}

	public static void remove(Bind b) {
		binds().remove(b);
		save();
	}

	public static void save() {
		try {
			JsonObject o = new JsonObject();
			o.addProperty("enabled", enabled);
			o.add("binds", GSON.toJsonTree(binds()));
			Path f = file();
			Files.createDirectories(f.getParent());
			Path tmp = f.resolveSibling("commands.json.tmp");
			Files.writeString(tmp, GSON.toJson(o), StandardCharsets.UTF_8);
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (Exception e) {
			AerionClient.warnOnce("commands", e);
		}
	}

	/**
	 * What a server accepts: no colour codes (§ and the letter after it) or other disallowed
	 * characters, at most 256 of them. A space at the end stays: "/msg Steve " in the chat is
	 * ready for the message.
	 */
	public static String clean(String s) {
		StringBuilder out = new StringBuilder();
		s.replaceAll("\u00A7.?", "").codePoints().filter(StringUtil::isAllowedChatCharacter).forEach(out::appendCodePoint);
		String t = out.toString().stripLeading();
		return t.length() > MAX_TEXT ? t.substring(0, MAX_TEXT) : t;
	}

	/**
	 * The text with its variables: {x} {y} {z} the player's block, {player} (or {gracz}) the name of
	 * the player under the crosshair. Null when it needs a player and none is looked at.
	 */
	static String fill(String text, Minecraft mc) {
		var player = mc.player;
		if (player == null) return text;
		String out = text.replace("{x}", String.valueOf(player.getBlockX()))
				.replace("{y}", String.valueOf(player.getBlockY()))
				.replace("{z}", String.valueOf(player.getBlockZ()));
		if (out.contains("{player}") || out.contains("{gracz}")) {
			if (!(mc.crosshairPickEntity instanceof net.minecraft.world.entity.player.Player p)) return null;
			String name = p.getScoreboardName();
			out = out.replace("{player}", name).replace("{gracz}", name);
		}
		return out;
	}

	/** From the game's key handling: a key or mouse button went down or up. */
	public static void key(InputConstants.Key key, boolean down) {
		if (!down) {
			HELD.remove(key.getName());
			return;
		}
		// Held keys repeat: only the first press counts.
		if (!HELD.add(key.getName())) return;
		Minecraft mc = Minecraft.getInstance();
		if (Game.screen() != null || mc.player == null || !enabled() || binds.isEmpty()) return;
		String name = key.getName();
		for (Bind b : binds()) if (name.equals(b.key) && !b.text.isEmpty() && b.here()) QUEUE.add(b);
	}

	/** Every client tick: what was pressed is sent here, after the key's own event is over. */
	/** Sends a text now, as a hotkey would (a quick wheel slot): "/…" as a command, else to the chat. */
	public static void send(String raw) {
		Minecraft mc = Minecraft.getInstance();
		var conn = mc.getConnection();
		if (conn == null || mc.player == null) return;
		String text = fill(clean(raw), mc);
		if (text == null) {
			Game.overlayMessage(net.minecraft.network.chat.Component.literal(pl.aerion.mod.Lang.tr("aerion.cmd.noPlayer")));
			return;
		}
		text = clean(text).strip();
		if (text.isEmpty()) return;
		if (text.startsWith("/")) conn.sendCommand(text.substring(1));
		else conn.sendChat(text);
	}

	public static void tick(Minecraft mc) {
		if (Game.screen() != null) HELD.clear();
		if (QUEUE.isEmpty()) return;
		List<Bind> now = new ArrayList<>(QUEUE);
		QUEUE.clear();
		var conn = mc.getConnection();
		if (conn == null || mc.player == null || Game.screen() != null) return;
		long t = System.currentTimeMillis();
		for (Bind b : now) {
			if (t - b.last < COOLDOWN_MS) continue;
			b.last = t;
			String text = fill(clean(b.text), mc);
			if (text == null) {
				Game.overlayMessage(net.minecraft.network.chat.Component.literal(pl.aerion.mod.Lang.tr("aerion.cmd.noPlayer")));
				continue;
			}
			text = clean(text);
			if (text.isBlank()) continue;
			if (!b.send) {
				Game.setScreen(new ChatScreen(text, false));
				return;
			}
			text = text.strip();
			if (text.startsWith("/")) conn.sendCommand(text.substring(1));
			else conn.sendChat(text);
		}
	}
}
