package pl.aerion.mod.features;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.platform.Game;

/**
 * The other side of {@link Handover}: this game takes over from one that still runs. Its window
 * stays hidden while it loads and appears once the player stands in the world, in the place of
 * the old one. Anything else that wants an answer (a question on the way to the world, an error,
 * the main menu) brings the window out as well. The launcher says so with {@code AERION_TAKEOVER}.
 */
public final class Takeover {
	private Takeover() {}

	private static final String PLACE = System.getenv("AERION_TAKEOVER");
	/** Ticks: for the terrain around the player, for a screen that stays, for anything at all. */
	private static final int TERRAIN = 100, STAYS = 40, LONGEST = 900;

	private static boolean hidden, shown;
	private static int loaded, inside, settled, seen, waiting;
	private static Screen last;

	/** Asked while the window is made (or first shown): whether it is to stay out of sight. */
	public static boolean hide() {
		if (PLACE == null || shown) return false;
		hidden = true;
		return true;
	}

	public static boolean hidden() {
		return hidden;
	}

	public static void tick() {
		if (!hidden || Game.loading()) return;
		Minecraft mc = Minecraft.getInstance();
		Screen screen = Game.screen();
		loaded++;
		boolean in = mc.level != null && mc.player != null && (screen == null || screen instanceof PauseScreen);
		if (in) {
			inside++;
			int chunks = mc.level.getChunkSource().getLoadedChunksCount();
			settled = chunks == seen && mc.levelRenderer.hasRenderedAllSections() ? settled + 1 : 0;
			seen = chunks;
			// Nothing more comes and the last of it has faded in, or the player is needed now.
			if (inside > TERRAIN || settled > 25 || mc.player.hurtTime > 0) show(mc, screen);
			return;
		}
		waiting = screen != null && screen == last && !Game.passing(screen) ? waiting + 1 : 0;
		last = screen;
		if (waiting > STAYS || loaded > LONGEST) show(mc, screen);
	}

	private static void show(Minecraft mc, Screen screen) {
		hidden = false;
		shown = true;
		int x = 0, y = 0;
		boolean known = false, large = false;
		try {
			String[] p = PLACE.split(",");
			if (p.length == 3) {
				x = Integer.parseInt(p[0]);
				y = Integer.parseInt(p[1]);
				large = !p[2].equals("0");
				known = true;
			}
		} catch (NumberFormatException e) {
			// Wherever the system puts it.
		}
		Game.showWindow(known, x, y, large);
		// Paused only because a hidden window has no focus.
		if (screen instanceof PauseScreen) Game.setScreen(null);
		AerionClient.LOG.info("Aerion: took over from the other game after {} ticks", loaded);
		AerionClient.reportNow();
	}
}
