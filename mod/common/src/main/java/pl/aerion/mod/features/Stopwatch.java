package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import net.minecraft.sounds.SoundEvents;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;

/**
 * The stopwatch module's clock, worked with one key: start, stop, and from stopped a press starts
 * again from zero. As a countdown (module option {@code mode = down}) it stops by itself when the
 * set time has run out and rings.
 */
public final class Stopwatch {
	private Stopwatch() {}

	private static long startedAt, stoppedAt, finishedAt;
	private static boolean running;
	/** Bell strokes still to come after a countdown ran out, and the tick of the next one. */
	private static int rings, nextRing, ticks;

	static void press() {
		long now = System.currentTimeMillis();
		if (running) {
			stoppedAt = now;
			running = false;
		} else {
			startedAt = now;
			running = true;
			finishedAt = 0;
			rings = 0;
		}
	}

	/**
	 * Stopwatch ↔ countdown without the menu (its own key or the wheel). The clock is reset, so
	 * the new mode starts clean, and the overlay says which one is on.
	 */
	static void switchMode() {
		JsonObject m = AerionClient.hud().module("stopwatch");
		boolean down = !countdown(m);
		m.addProperty("mode", down ? "down" : "up");
		AerionClient.saveHud();
		running = false;
		startedAt = stoppedAt = finishedAt = 0;
		rings = 0;
		pl.aerion.mod.platform.Game.overlayMessage(net.minecraft.network.chat.Component.literal(
				pl.aerion.mod.Lang.tr("aerion.module.stopwatch") + ": " + pl.aerion.mod.Lang.tr(down ? "aerion.choice.down" : "aerion.choice.up")));
	}

	/** Milliseconds on the clock. */
	public static long millis() {
		if (startedAt == 0) return 0;
		return (running ? System.currentTimeMillis() : stoppedAt) - startedAt;
	}

	public static boolean running() {
		return running;
	}

	/** When the last countdown ran out (0 when it didn't), for the module's blinking. */
	public static long finishedAt() {
		return finishedAt;
	}

	/** Whether the module counts down, and from how long (milliseconds). */
	public static boolean countdown(JsonObject module) {
		return "down".equals(HudConfig.opt(module, "mode", "up"));
	}

	public static long total(JsonObject module) {
		return (HudConfig.number(module, "minutes", 5, 0, 120) * 60L + HudConfig.number(module, "seconds", 0, 0, 59)) * 1000L;
	}

	/** Each game tick: ends a countdown that has run out, and rings the bell three times. */
	static void tick() {
		int tick = ++ticks;
		JsonObject m = AerionClient.hud().module("stopwatch");
		if (running && countdown(m) && millis() >= total(m)) {
			running = false;
			stoppedAt = startedAt + total(m);
			finishedAt = System.currentTimeMillis();
			if (HudConfig.flag(m, "sound", true)) {
				rings = 3;
				nextRing = tick;
			}
		}
		if (rings > 0 && tick >= nextRing) {
			pl.aerion.mod.platform.Game.uiSound(SoundEvents.NOTE_BLOCK_BELL, 1.2f);
			rings--;
			nextRing = tick + 6;
		}
	}
}
