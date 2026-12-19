package pl.aerion.mod.features;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import pl.aerion.mod.Lang;

/**
 * World backups on Google Drive, from the game's world list: a cloud beside each world turns its
 * backup on or off (it goes up when the game closes, not now: the game may be about to open it),
 * and worlds on the Drive that this instance doesn't have can be brought in. The launcher keeps
 * the connection and the list of chosen worlds.
 */
public final class GameCloud {
	private GameCloud() {}

	/** A world on the Drive. */
	public record Backup(String id, String world, String worldName, String instanceName, long created) {}

	private static boolean known, available, connected, reconnect, loading, connecting, listing;
	private static Set<String> worlds = new HashSet<>();
	private static List<Backup> backups = List.of();
	/** Worlds whose choice is on its way to the launcher. */
	private static final Set<String> CHANGING = new HashSet<>();
	/** The backup being brought in, or null. */
	private static String downloading;
	/** A text key for what went wrong last, or null. */
	public static String error;

	/** A launcher that answers mod requests; nothing shows until it said the cloud exists. */
	public static boolean usable() {
		return GameMods.available();
	}

	public static boolean shown() {
		return known && available;
	}

	public static boolean ready() {
		return shown() && connected && !reconnect;
	}

	public static boolean needsConnect() {
		return shown() && (!connected || reconnect);
	}

	public static boolean connecting() {
		return connecting;
	}

	/** The world list opened: ask again (the choice may have changed in the launcher). */
	public static void opened() {
		if (!usable() || loading) return;
		loading = true;
		error = null;
		GameMods.ask(GameMods.op("cloudWorlds"), a -> {
			read(a);
			if (ready()) list();
		});
	}

	private static void list() {
		if (listing) return;
		listing = true;
		GameMods.ask(GameMods.op("cloudBackups"), a -> {
			listing = false;
			if (GameMods.text(a, "error") != null) return;
			List<Backup> out = new ArrayList<>();
			for (JsonObject o : GameMods.objects(a, "backups")) {
				String name = GameMods.text(o, "worldName");
				out.add(new Backup(GameMods.text(o, "id"), GameMods.text(o, "world"), name == null ? GameMods.text(o, "world") : name,
						GameMods.text(o, "instanceName"), o.has("created") ? o.get("created").getAsLong() : 0));
			}
			backups = out;
		});
	}

	private static void read(JsonObject a) {
		loading = false;
		connecting = false;
		CHANGING.clear();
		if (GameMods.text(a, "error") != null) return;
		known = true;
		available = GameMods.flag(a, "available");
		connected = GameMods.flag(a, "connected");
		reconnect = GameMods.flag(a, "needsReconnect");
		Set<String> out = new HashSet<>();
		if (a.get("worlds") instanceof JsonArray list) for (JsonElement e : list) out.add(e.getAsString());
		worlds = out;
	}

	public static boolean on(String folder) {
		return worlds.contains(folder);
	}

	public static boolean changing(String folder) {
		return CHANGING.contains(folder);
	}

	public static String tip(String folder) {
		return Lang.tr(on(folder) ? "aerion.cloud.tipOn" : "aerion.cloud.tipOff");
	}

	public static void toggle(String folder) {
		if (!ready() || folder == null || !CHANGING.add(folder)) return;
		JsonObject r = GameMods.op("cloudSetWorld");
		r.addProperty("folder", folder);
		r.addProperty("on", !on(folder));
		GameMods.ask(r, GameCloud::read);
	}

	/** The sign-in opens in the browser; the answer comes when it is done. */
	public static void connect() {
		if (connecting || !needsConnect()) return;
		connecting = true;
		GameMods.ask(GameMods.op("cloudConnect"), a -> {
			read(a);
			if (ready()) list();
		});
	}

	/** The world folders the list shows. */
	public static Set<String> here(net.minecraft.client.gui.screens.worldselection.WorldSelectionList list) {
		Set<String> here = new HashSet<>();
		for (var e : list.children())
			if (e instanceof net.minecraft.client.gui.screens.worldselection.WorldSelectionList.WorldListEntry w) here.add(w.getLevelSummary().getLevelId());
		return here;
	}

	/** Room the worlds from the Drive take under the list's own (for its scrolling). */
	public static int extraHeight(net.minecraft.client.gui.screens.worldselection.WorldSelectionList list) {
		int n = elsewhere(here(list)).size();
		return n == 0 ? 0 : 16 + n * 36 + (error != null ? 14 : 4);
	}

	/** Worlds on the Drive this instance doesn't have (by folder name), newest first. */
	public static List<Backup> elsewhere(Set<String> here) {
		if (!ready()) return List.of();
		List<Backup> out = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		for (Backup b : backups) if (!here.contains(b.world()) && seen.add(b.world())) out.add(b);
		return out;
	}

	public static boolean downloading(Backup b) {
		return b.id().equals(downloading);
	}

	public static boolean busy() {
		return downloading != null;
	}

	/** Brings a world in; `done` runs once it is there (the list is opened again to show it). */
	public static void download(Backup b, Runnable done) {
		if (busy()) return;
		downloading = b.id();
		error = null;
		JsonObject r = GameMods.op("cloudRestore");
		r.addProperty("backup", b.id());
		GameMods.ask(r, a -> {
			downloading = null;
			if (GameMods.text(a, "error") != null) {
				error = "aerion.cloud.failed";
				return;
			}
			done.run();
		});
	}
}
