package pl.aerion.mod.features;

import java.util.HashSet;
import java.util.Set;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import pl.aerion.mod.Lang;

/**
 * World backups on Google Drive, from the game's world list: the launcher keeps the connection and
 * the list of chosen worlds; a chosen world goes up when the game closes (not now: the game may be
 * about to open it).
 */
public final class GameCloud {
	private GameCloud() {}

	private static boolean known, available, connected, reconnect, loading, connecting;
	private static Set<String> worlds = new HashSet<>();
	/** The world whose choice is on its way to the launcher, or null. */
	private static String changing;

	/** A launcher that answers mod requests; the button shows once it said the cloud exists. */
	public static boolean usable() {
		return GameMods.available();
	}

	public static boolean shown() {
		return known && available;
	}

	/** The world list opened: ask again (the choice may have changed in the launcher). */
	public static void opened() {
		if (!usable() || loading) return;
		loading = true;
		GameMods.ask(GameMods.op("cloudWorlds"), GameCloud::read);
	}

	private static void read(JsonObject a) {
		loading = false;
		connecting = false;
		changing = null;
		if (GameMods.text(a, "error") != null) return;
		known = true;
		available = GameMods.flag(a, "available");
		connected = GameMods.flag(a, "connected");
		reconnect = GameMods.flag(a, "needsReconnect");
		Set<String> out = new HashSet<>();
		if (a.get("worlds") instanceof JsonArray list) for (JsonElement e : list) out.add(e.getAsString());
		worlds = out;
	}

	private static boolean needsConnect() {
		return !connected || reconnect;
	}

	public static String label(String folder) {
		if (connecting) return Lang.tr("aerion.cloud.connecting");
		if (needsConnect()) return Lang.tr(reconnect ? "aerion.cloud.reconnect" : "aerion.cloud.connect");
		if (folder == null) return Lang.tr("aerion.cloud.button");
		return Lang.tr(worlds.contains(folder) ? "aerion.cloud.on" : "aerion.cloud.off");
	}

	public static String tip(String folder) {
		if (connecting) return Lang.tr("aerion.cloud.tipConnecting");
		if (needsConnect()) return Lang.tr("aerion.cloud.tipConnect");
		if (folder == null) return Lang.tr("aerion.cloud.tipPick");
		return Lang.tr(worlds.contains(folder) ? "aerion.cloud.tipOn" : "aerion.cloud.tipOff");
	}

	public static boolean active(String folder) {
		return !connecting && changing == null && (needsConnect() || folder != null);
	}

	public static void press(String folder) {
		if (!active(folder)) return;
		if (needsConnect()) {
			// The sign-in opens in the browser; the answer comes when it is done.
			connecting = true;
			GameMods.ask(GameMods.op("cloudConnect"), GameCloud::read);
			return;
		}
		changing = folder;
		JsonObject r = GameMods.op("cloudSetWorld");
		r.addProperty("folder", folder);
		r.addProperty("on", !worlds.contains(folder));
		GameMods.ask(r, GameCloud::read);
	}
}
