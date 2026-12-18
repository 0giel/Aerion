package pl.aerion.mod.hud;

import net.minecraft.sounds.SoundEvents;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.platform.Game;

/**
 * Small sounds for Aerion's menus: a click, a tick while a slider moves, and the menu opening and
 * closing. Two sets (soft notes, or the game's own button click) or none, at the player's volume
 * (menus feature: `sounds`, `soundVolume`).
 */
public final class MenuSounds {
	private static long lastTick;
	private static int lastPos = Integer.MIN_VALUE;

	private MenuSounds() {}

	private static String set() {
		HudConfig cfg = AerionClient.hud();
		return cfg == null ? "soundsSoft" : HudConfig.opt(cfg.feature("menus"), "sounds", "soundsSoft");
	}

	private static float volume() {
		HudConfig cfg = AerionClient.hud();
		int pct = 40;
		try {
			if (cfg != null) pct = Integer.parseInt(HudConfig.opt(cfg.feature("menus"), "soundVolume", "40"));
		} catch (NumberFormatException e) {
			// a hand-edited value: the default
		}
		return Math.max(0, Math.min(100, pct)) / 100f;
	}

	private static void play(boolean blocky, float pitch, float loud) {
		float v = volume() * loud;
		if (v <= 0.001f) return;
		try {
			Game.uiSound(blocky ? SoundEvents.UI_BUTTON_CLICK : SoundEvents.NOTE_BLOCK_HAT, pitch, v);
		} catch (RuntimeException e) {
			// no sound system (e.g. while the game starts): silence
		}
	}

	private static void chime(float pitch, float loud) {
		float v = volume() * loud;
		if (v <= 0.001f) return;
		try {
			Game.uiSound(SoundEvents.NOTE_BLOCK_CHIME, pitch, v);
		} catch (RuntimeException e) {
			// silence
		}
	}

	public static void click() {
		switch (set()) {
			case "soundsSoft" -> play(false, 1.7f, 0.55f);
			case "soundsBlocky" -> play(true, 1f, 0.5f);
			default -> {}
		}
	}

	/** A slider moved to `pos` (menu units): a tick every few units, not more often than ~25 a second. */
	public static void tick(int pos) {
		long now = System.currentTimeMillis();
		if (Math.abs(pos - lastPos) < 4 || now - lastTick < 40) return;
		lastPos = pos;
		lastTick = now;
		switch (set()) {
			case "soundsSoft" -> play(false, 2f, 0.25f);
			case "soundsBlocky" -> play(true, 1.8f, 0.15f);
			default -> {}
		}
	}

	public static void open() {
		lastPos = Integer.MIN_VALUE;
		switch (set()) {
			case "soundsSoft" -> chime(2f, 0.18f);
			case "soundsBlocky" -> play(true, 1.2f, 0.4f);
			default -> {}
		}
	}

	public static void close() {
		switch (set()) {
			case "soundsSoft" -> chime(1.5f, 0.14f);
			case "soundsBlocky" -> play(true, 0.8f, 0.4f);
			default -> {}
		}
	}
}
