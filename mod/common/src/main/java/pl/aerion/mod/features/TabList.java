package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Gfx;

/** The player list (Tab): ping as a number instead of bars, the server's header and footer hidden. */
public final class TabList {
	private TabList() {}

	/** Room the number needs beyond the bars' column. */
	private static final int EXTRA = 12;

	private static JsonObject on() {
		return AerionClient.featureOn("tabList");
	}

	private static boolean numbers() {
		JsonObject f = on();
		return f != null && HudConfig.flag(f, "ping", true);
	}

	/** The ping column's width (the game's is 13). */
	public static int pingColumn(int game) {
		return numbers() ? game + EXTRA : game;
	}

	/** Draws the ping as a number where the bars go; false leaves the bars. */
	public static boolean drawPing(Gfx g, int width, int x, int y, int ping) {
		if (!numbers()) return false;
		String text = ping < 0 ? "?" : String.valueOf(Math.min(ping, 9999));
		g.text(text, x + width - 1 - Gfx.textWidth(text), y, colour(ping), true);
		return true;
	}

	private static int colour(int ping) {
		if (ping < 0) return 0xFFAAAAAA;
		if (ping < 60) return 0xFF55FF55;
		if (ping < 120) return 0xFFA8E05F;
		if (ping < 200) return 0xFFFFE25A;
		if (ping < 350) return 0xFFFFAA33;
		return 0xFFFF5555;
	}

	public static Component header(Component header) {
		JsonObject f = on();
		return f != null && HudConfig.flag(f, "hideHeader", false) ? null : header;
	}

	public static Component footer(Component footer) {
		JsonObject f = on();
		return f != null && HudConfig.flag(f, "hideFooter", false) ? null : footer;
	}
}
