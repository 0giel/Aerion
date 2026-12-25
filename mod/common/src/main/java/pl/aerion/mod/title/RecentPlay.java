package pl.aerion.mod.title;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.platform.Game;

/**
 * What was played last, worlds and servers together, newest first: the title screen's "Continue".
 * Worlds say it themselves; the game keeps no such time for servers, so Aerion notes it in
 * {@code aerion-recent.json} in the game's folder. Everything is read off the game's thread, and of the
 * worlds only the few newest are opened.
 */
public final class RecentPlay {
	private RecentPlay() {}

	/**
	 * One to go back to; `detail` is a world's game mode. For its picture: `shot`, a file of how it looked last
	 * ({@link LastSeen}), and `icon`, the game's own small PNG; either may be null.
	 */
	public record Entry(boolean server, String id, String name, String detail, long at, Path shot, byte[] icon, long pictureAt) {
		/** Changes when the picture does. */
		String pictureKey() {
			return server + id + " " + pictureAt + (shot != null);
		}
	}

	static final int MAX = 5;
	private static final int MAX_SERVERS = 8;
	private static final long AGAIN_MS = 1_000;

	static final ExecutorService READER = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Aerion recent worlds");
		t.setDaemon(true);
		return t;
	});

	private static volatile List<Entry> entries = List.of();
	private static volatile boolean ready;
	private static long asked;

	public static List<Entry> entries() {
		return entries;
	}

	/** Whether the list was read at all: before that an empty one says nothing. */
	static boolean ready() {
		return ready;
	}

	/** Reads the list again; the earlier one stays until the new one is there. */
	static void refresh() {
		long now = System.currentTimeMillis();
		// The title screen is laid out again and again while its window is being resized.
		if (now - asked < AGAIN_MS) return;
		asked = now;
		Minecraft mc = Minecraft.getInstance();
		LevelStorageSource saves = mc.getLevelSource();
		boolean servers = mc.allowsMultiplayer();
		READER.execute(() -> {
			List<Entry> all = new ArrayList<>();
			try {
				worlds(saves, all);
			} catch (Exception e) {
				AerionClient.warnOnce("recent-worlds", e);
			}
			try {
				if (servers) servers(mc, all);
			} catch (Exception e) {
				AerionClient.warnOnce("recent-servers", e);
			}
			entries = newest(all, MAX);
			ready = true;
		});
	}

	static List<Entry> newest(List<Entry> all, int max) {
		return all.stream().sorted(Comparator.comparingLong(Entry::at).reversed()).limit(max).toList();
	}

	private static void worlds(LevelStorageSource saves, List<Entry> out) throws Exception {
		List<LevelStorageSource.LevelDirectory> dirs = new ArrayList<>();
		for (LevelStorageSource.LevelDirectory d : saves.findLevelCandidates()) dirs.add(d);
		dirs.sort(Comparator.comparingLong((LevelStorageSource.LevelDirectory d) -> d.dataFile().toFile().lastModified()).reversed());
		var newest = new LevelStorageSource.LevelCandidates(List.copyOf(dirs.subList(0, Math.min(MAX, dirs.size()))));
		for (LevelSummary s : saves.loadLevelSummaries(newest).get()) {
			if (s.isDisabled() || !s.primaryActionActive()) continue;
			String mode = (s.isHardcore() ? net.minecraft.network.chat.Component.translatable("gameMode.hardcore") : s.getGameMode().getShortDisplayName()).getString();
			byte[] icon = Files.isRegularFile(s.getIcon()) ? Files.readAllBytes(s.getIcon()) : null;
			out.add(entry(false, s.getLevelId(), s.getLevelName(), mode, s.getLastPlayed(), icon, icon == null ? 0 : s.getIcon().toFile().lastModified()));
		}
	}

	private static void servers(Minecraft mc, List<Entry> out) throws IOException {
		List<JsonObject> noted = read(file(mc));
		if (noted.isEmpty()) return;
		ServerList list = new ServerList(mc);
		list.load();
		for (JsonObject o : noted) {
			String ip = o.get("ip").getAsString();
			ServerData saved = list.get(ip);
			// The name and picture as they are in the player's list now.
			String name = saved != null ? saved.name : o.get("name").getAsString();
			byte[] icon = saved == null ? null : saved.getIconBytes();
			out.add(entry(true, ip, name, "", o.get("at").getAsLong(), icon, icon == null ? 0 : java.util.Arrays.hashCode(icon)));
		}
	}

	private static Entry entry(boolean server, String id, String name, String detail, long at, byte[] icon, long iconAt) {
		Path shot = LastSeen.file(server, id);
		boolean seen = Files.isRegularFile(shot);
		return new Entry(server, id, name, detail, at, seen ? shot : null, icon, seen ? shot.toFile().lastModified() : iconAt);
	}

	// --- servers --------------------------------------------------------------------------------

	private static Path file(Minecraft mc) {
		return mc.gameDirectory.toPath().resolve("aerion-recent.json");
	}

	private static List<JsonObject> read(Path file) {
		List<JsonObject> out = new ArrayList<>();
		if (!Files.isRegularFile(file)) return out;
		try {
			JsonElement root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
			for (JsonElement e : root.getAsJsonObject().getAsJsonArray("servers")) {
				JsonObject o = e.getAsJsonObject();
				if (o.has("ip") && o.has("name") && o.has("at")) out.add(o);
			}
		} catch (IOException | RuntimeException e) {
			AerionClient.warnOnce("recent-servers-file", e);
		}
		return out;
	}

	/** Notes that the player is, or just was, on a server. */
	public static void played(ServerData server) {
		if (!worthNoting(server)) return;
		String name = server.name, ip = server.ip;
		Path file = file(Minecraft.getInstance());
		long now = System.currentTimeMillis();
		READER.execute(() -> {
			try {
				Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
				Files.writeString(tmp, noted(read(file), name, ip, now).toString(), StandardCharsets.UTF_8);
				Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException e) {
				AerionClient.warnOnce("recent-servers-file", e);
			}
		});
	}

	/** Worlds opened to friends have another address each time, and Realms their own page. */
	static boolean worthNoting(ServerData s) {
		return s != null && s.ip != null && !s.ip.isBlank() && !s.isLan() && !s.isRealm() && !s.ip.toLowerCase(java.util.Locale.ROOT).contains(".e4mc.link");
	}

	/** The file with this server first and once. */
	static JsonObject noted(List<JsonObject> before, String name, String ip, long at) {
		JsonArray servers = new JsonArray();
		JsonObject now = new JsonObject();
		now.addProperty("name", name);
		now.addProperty("ip", ip);
		now.addProperty("at", at);
		servers.add(now);
		for (JsonObject o : before) if (servers.size() < MAX_SERVERS && !o.get("ip").getAsString().equalsIgnoreCase(ip)) servers.add(o);
		JsonObject root = new JsonObject();
		root.add("servers", servers);
		return root;
	}

	// --- going there -----------------------------------------------------------------------------

	static void open(Entry e, Screen from) {
		Minecraft mc = Minecraft.getInstance();
		if (!e.server()) {
			mc.createWorldOpenFlows().openWorld(e.id(), () -> Game.setScreen(from));
			return;
		}
		ServerList list = new ServerList(mc);
		list.load();
		ServerData data = list.get(e.id());
		if (data == null) data = new ServerData(e.name(), e.id(), ServerData.Type.OTHER);
		// Back from there is the list of servers, as the game's own button says.
		ConnectScreen.startConnecting(new JoinMultiplayerScreen(from), mc, ServerAddress.parseString(e.id()), data, false, null);
	}
}
