package pl.aerion.mod.features;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
	public record Backup(String id, String world, String worldName, String instanceId, String instanceName, long created) {}

	/** Where a chosen world's copy stands (the launcher's `WorldSync`). */
	public enum Sync { SYNCED, PENDING, NEVER, UPLOADING }

	private static boolean known, available, connected, reconnect, loading, connecting, listing;
	private static Set<String> worlds = new HashSet<>();
	private static Map<String, String> states = new HashMap<>();
	private static boolean autoUpload = true, listed, every;
	/** This instance's id in the launcher (to find its own copies on the Drive). */
	private static String instance;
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
						GameMods.text(o, "instanceId"), GameMods.text(o, "instanceName"), o.has("created") ? o.get("created").getAsLong() : 0));
			}
			backups = out;
			listed = true;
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
		Map<String, String> st = new HashMap<>();
		if (a.get("states") instanceof JsonObject o) for (var e : o.entrySet()) st.put(e.getKey(), e.getValue().getAsString());
		states = st;
		autoUpload = !a.has("autoUpload") || GameMods.flag(a, "autoUpload");
		every = GameMods.flag(a, "every");
		String id = GameMods.text(a, "instance");
		if (id != null) instance = id;
	}

	/** The launcher answered at least once (so `shown` means something). */
	public static boolean known() {
		return known;
	}

	/** This instance's worlds chosen for the cloud. */
	public static Set<String> chosen() {
		return Set.copyOf(worlds);
	}

	public static boolean autoUpload() {
		return autoUpload;
	}

	public static boolean listed() {
		return listed;
	}

	// --- the menu's cloud page ---------------------------------------------------------------

	/** One of this instance's worlds on this computer. */
	public record Local(String folder, String name, long size) {}

	/**
	 * What the cloud page shows beside the chosen worlds: every world here, each one's copies on
	 * the Drive (`copies`: count and bytes; null when the list couldn't be read) and the Drive's
	 * space (`used` -1: unknown; `limit` -1: none).
	 */
	public record Overview(String email, List<Local> local, Map<String, long[]> copies, long used, long limit, long aerion) {}

	private static Overview overview;
	private static boolean overviewLoading, overviewFailed, settingEvery;

	public static Overview overview() {
		return overview;
	}

	/** The launcher couldn't answer (an older one, without the page's question). */
	public static boolean overviewFailed() {
		return overviewFailed;
	}

	public static boolean overviewLoading() {
		return overviewLoading;
	}

	/** Asks again for the page: the chosen worlds and their state, then the overview. */
	public static void refresh() {
		opened();
		if (!usable() || overviewLoading) return;
		overviewLoading = true;
		GameMods.ask(GameMods.op("cloudOverview"), a -> {
			overviewLoading = false;
			if (GameMods.text(a, "error") != null) {
				overviewFailed = true;
				return;
			}
			overviewFailed = false;
			List<Local> local = new ArrayList<>();
			for (JsonObject o : GameMods.objects(a, "local")) {
				String folder = GameMods.text(o, "folder"), name = GameMods.text(o, "name");
				if (folder != null) local.add(new Local(folder, name == null ? folder : name, num(o, "sizeBytes")));
			}
			Map<String, long[]> copies = null;
			if (a.get("copies") instanceof JsonObject c) {
				copies = new HashMap<>();
				for (var e : c.entrySet())
					if (e.getValue() instanceof JsonObject o) copies.put(e.getKey(), new long[] {num(o, "count"), num(o, "bytes")});
			}
			long used = -1, limit = -1, aerion = 0;
			if (a.get("space") instanceof JsonObject sp) {
				used = num(sp, "used");
				limit = sp.has("limit") && !sp.get("limit").isJsonNull() ? num(sp, "limit") : -1;
				aerion = num(sp, "aerion");
			}
			if (a.has("every")) every = GameMods.flag(a, "every");
			overview = new Overview(GameMods.text(a, "email"), local, copies, used, limit, aerion);
		});
	}

	private static long num(JsonObject o, String key) {
		try {
			return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsLong() : 0;
		} catch (RuntimeException e) {
			return 0;
		}
	}

	/** Every world of this instance goes up, new ones too. */
	public static boolean every() {
		return every;
	}

	public static boolean settingEvery() {
		return settingEvery;
	}

	/** Every world of this instance to the cloud, or none (copies on the Drive stay). */
	public static void setEvery(boolean on) {
		if (!ready() || settingEvery) return;
		settingEvery = true;
		JsonObject r = GameMods.op("cloudSetEvery");
		r.addProperty("on", on);
		GameMods.ask(r, a -> {
			settingEvery = false;
			if (GameMods.text(a, "error") != null) {
				error = "aerion.cloud.updateLauncher";
				return;
			}
			read(a);
			refresh();
		});
	}

	public static boolean on(String folder) {
		return worlds.contains(folder);
	}

	public static boolean changing(String folder) {
		return CHANGING.contains(folder);
	}

	/** The newest copy of this instance's world on the Drive, or null. */
	public static Backup copy(String folder) {
		if (instance == null) return null;
		for (Backup b : backups) if (instance.equals(b.instanceId()) && folder.equals(b.world())) return b;
		return null;
	}

	/** A chosen world's state; one with no copy left on the Drive counts as not sent. */
	public static Sync sync(String folder) {
		Sync s = switch (states.getOrDefault(folder, "never")) {
			case "synced" -> Sync.SYNCED;
			case "pending" -> Sync.PENDING;
			case "uploading" -> Sync.UPLOADING;
			default -> Sync.NEVER;
		};
		if ((s == Sync.SYNCED || s == Sync.PENDING) && listed && copy(folder) == null) return Sync.NEVER;
		return s;
	}

	public static String tip(String folder) {
		if (!on(folder)) return Lang.tr("aerion.cloud.tipOff");
		Backup b = copy(folder);
		String when = b == null ? "" : ago(b.created());
		String later = Lang.tr(autoUpload ? "aerion.cloud.goesAfter" : "aerion.cloud.sendInLauncher");
		String state = switch (sync(folder)) {
			case SYNCED -> Lang.tr("aerion.cloud.saved").replace("{}", when);
			case PENDING -> Lang.tr("aerion.cloud.pending").replace("{}", when) + " " + later;
			case UPLOADING -> Lang.tr("aerion.cloud.uploading");
			case NEVER -> Lang.tr("aerion.cloud.never") + " " + later;
		};
		return state + " " + Lang.tr("aerion.cloud.clickOff");
	}

	/** How long ago, in words. */
	public static String ago(long at) {
		long min = Math.max(0, (System.currentTimeMillis() - at) / 60_000);
		if (min < 1) return Lang.tr("aerion.ago.now");
		if (min < 60) return Lang.tr("aerion.ago.min").replace("{}", String.valueOf(min));
		long h = min / 60;
		if (h < 24) return Lang.tr("aerion.ago.hour").replace("{}", String.valueOf(h));
		if (h < 48) return Lang.tr("aerion.ago.yesterday");
		return Lang.tr("aerion.ago.days").replace("{}", String.valueOf(h / 24));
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

	/** One copy of a world on the Drive. */
	public record Copy(String id, long created, long size) {}

	/** Whether this instance's world has copies on the Drive (so their history can open). */
	public static boolean hasCopies(String folder) {
		return ready() && copy(folder) != null;
	}

	/** Every copy of this instance's world, newest first; `done` gets null when that failed. */
	public static void history(String folder, java.util.function.Consumer<List<Copy>> done) {
		JsonObject r = GameMods.op("cloudHistory");
		r.addProperty("folder", folder);
		GameMods.ask(r, a -> {
			if (GameMods.text(a, "error") != null) {
				done.accept(null);
				return;
			}
			List<Copy> out = new ArrayList<>();
			for (JsonObject o : GameMods.objects(a, "backups"))
				out.add(new Copy(GameMods.text(o, "id"), o.has("created") ? o.get("created").getAsLong() : 0, o.has("sizeBytes") ? o.get("sizeBytes").getAsLong() : 0));
			done.accept(out);
		});
	}

	/** Brings a copy in beside the world as a new one; `done` gets whether it worked. */
	public static void restoreCopy(Copy c, java.util.function.Consumer<Boolean> done) {
		if (busy()) return;
		downloading = c.id();
		JsonObject r = GameMods.op("cloudRestore");
		r.addProperty("backup", c.id());
		r.addProperty("copy", true);
		GameMods.ask(r, a -> {
			downloading = null;
			done.accept(GameMods.text(a, "error") == null);
		});
	}

	public static boolean downloading(String id) {
		return id.equals(downloading);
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
