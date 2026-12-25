package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.title.RecentPlay;

/**
 * Back onto the server after being disconnected (a restart, a lost connection): a button on the
 * game's disconnect screen and, if chosen, a countdown that tries by itself. At most three tries
 * by itself in a row, so a kick never turns into a loop; staying in for half a minute resets that.
 */
public final class Reconnect {
	private Reconnect() {}

	private static final int MAX_AUTO = 3;
	private static ServerData last;
	private static long joinedAt;
	private static int autoTries;

	private static JsonObject feature() {
		return AerionClient.feature("reconnect");
	}

	/** Every client tick: which server the player is on, and since when. */
	public static void tick(Minecraft mc) {
		ServerData now = mc.player != null && !mc.isLocalServer() ? mc.getCurrentServer() : null;
		if (now == null) {
			if (joinedAt != 0) RecentPlay.played(last);
			joinedAt = 0;
			return;
		}
		if (now != last) last = now;
		if (joinedAt == 0) {
			joinedAt = System.currentTimeMillis();
			RecentPlay.played(now);
		}
		else if (System.currentTimeMillis() - joinedAt > 30_000) autoTries = 0;
	}

	/** Whether the disconnect screen gets the button: a server to go back to, and the feature on. */
	public static boolean available() {
		return last != null && HudConfig.bool(feature(), "enabled", true);
	}

	public static String serverName() {
		return last == null ? "" : last.ip;
	}

	/** Seconds before trying by itself, or 0 when it doesn't (off, or out of tries). */
	public static int autoSeconds() {
		JsonObject f = feature();
		int s;
		try {
			s = Integer.parseInt(HudConfig.opt(f, "auto", "0").trim());
		} catch (NumberFormatException e) {
			s = 0;
		}
		return s <= 0 || autoTries >= MAX_AUTO ? 0 : Math.min(60, Math.max(3, s));
	}

	/** Whether the player is on a server (not in their own world). */
	public static boolean onServer() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.getCurrentServer() != null && !mc.isLocalServer();
	}

	/** Leaves the server and joins it again at once (others then get the player's new look). */
	public static void rejoin() {
		Minecraft mc = Minecraft.getInstance();
		if (!onServer()) return;
		ServerData server = mc.getCurrentServer();
		mc.level.disconnect(net.minecraft.network.chat.Component.translatable("multiplayer.status.quitting"));
		Screen parent = new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(new net.minecraft.client.gui.screens.TitleScreen());
		mc.disconnect(parent, false);
		ConnectScreen.startConnecting(parent, mc, ServerAddress.parseString(server.ip), server, false, null);
	}

	public static void connect(Screen parent, boolean byItself) {
		if (last == null) return;
		if (byItself) autoTries++;
		Minecraft mc = Minecraft.getInstance();
		ConnectScreen.startConnecting(parent, mc, ServerAddress.parseString(last.ip), last, false, null);
	}
}
