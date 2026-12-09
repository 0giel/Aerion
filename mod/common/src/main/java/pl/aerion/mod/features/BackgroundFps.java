package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;

/**
 * Fewer frames while the game isn't in front: the game itself slows down only when minimized, so
 * a window left open next to a browser or Discord kept drawing at full speed. Saves power, heat
 * and the other programs' share of the computer. Not while the keyboard is handed to a window in
 * the world (another program has the focus then, but the player still looks at the game).
 */
public final class BackgroundFps {
	private BackgroundFps() {}

	/** The highest frame rate allowed now, or 0 for no cap. */
	public static int cap() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getWindow() == null) return 0;
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return 0;
		JsonObject f = cfg.feature("backgroundFps");
		if (!HudConfig.bool(f, "enabled", true)) return 0;
		if (mc.getWindow().isIconified()) return HudConfig.number(f, "minimized", 5, 1, 10);
		if (mc.isWindowActive() || typingIntoWindow()) return 0;
		return HudConfig.number(f, "unfocused", 30, 5, 120);
	}

	private static boolean typingIntoWindow() {
		try {
			return pl.aerion.screens.client.Mirrors.keyboardHeld;
		} catch (LinkageError e) {
			return false;
		}
	}

}
