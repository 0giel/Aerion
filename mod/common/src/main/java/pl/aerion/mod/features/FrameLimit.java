package pl.aerion.mod.features;

import net.minecraft.client.Minecraft;
import pl.aerion.mod.platform.Game;

/**
 * What holds the frame rate down on purpose, for the launcher's after-game summary. The game slows
 * itself when nobody touches it for a while, in a window that isn't in front, and when minimized:
 * those seconds say nothing about how well it runs, so they must not count as stutter. And a frame
 * rate that sits at the player's own limit (or the monitor's, with VSync) can't go any higher.
 */
public final class FrameLimit {
	private FrameLimit() {}

	/** The reported FPS counts the second before, so a slowed frame marks a little longer. */
	private static final long MARK_MS = 2_500;
	/** From this value on the game's own slider says "unlimited". */
	private static final int UNLIMITED = 260;

	private static volatile long heldAt;

	/** The limit the game uses for this frame (mixin/FramerateLimitMixin). */
	public static void used(int limit) {
		if (limit < chosen()) heldAt = System.currentTimeMillis();
	}

	/** The game was slowed on purpose within the last moment. */
	public static boolean held() {
		return System.currentTimeMillis() - heldAt < MARK_MS;
	}

	/** The most frames a second the video settings allow, or 0 when nothing limits them. */
	public static int ceiling() {
		int max = chosen() >= UNLIMITED ? 0 : chosen();
		if (!Minecraft.getInstance().options.enableVsync().get()) return max;
		int hz = Game.refreshRate();
		if (hz <= 0) return max;
		return max == 0 ? hz : Math.min(max, hz);
	}

	/** The player's own limit in the video settings. */
	private static int chosen() {
		return Minecraft.getInstance().options.framerateLimit().get();
	}
}
