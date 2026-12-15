package pl.aerion.mod.features;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HandoverPage;
import pl.aerion.mod.platform.EditorScreen;
import pl.aerion.mod.platform.Game;

/**
 * Other mods without the game closing first. Minecraft loads mods only while it starts, so the
 * launcher starts a second game with them: this one saves and leaves the world, waits in a menu
 * and closes once the other one is in that world. If the other one fails, this one is still here
 * and says so. The launcher reports in {@code <status>.handover} about once a second; where it
 * can't do this (Windows, too little memory), the game restarts as before.
 */
public final class Handover {
	private Handover() {}

	public enum State { ASKING, LOADING, READY, FAILED }

	/** The launcher writes its file at least this often, or it is gone. */
	private static final long SILENT = 30_000;

	private static State state;
	/** What to say after a failure: a text key, and the mod it names (or null). */
	private static String reason, mod;
	private static long heard, stamp;
	private static int ticks;

	public static State state() {
		return state;
	}

	public static String reason() {
		return reason;
	}

	public static String mod() {
		return mod;
	}

	/** Another game is taking over: this one no longer speaks for the instance. */
	public static boolean waiting() {
		return state == State.LOADING || state == State.READY;
	}

	public static void begin() {
		if (state == State.ASKING || waiting()) return;
		state = State.ASKING;
		mod = null;
		Game.setScreen(new EditorScreen(new HandoverPage(), null));
		GameMods.ask(GameMods.op("canHandOver"), a -> {
			if ("launcher".equals(GameMods.text(a, "error"))) {
				// Closing now would leave the player with no game at all.
				fail("aerion.add.error.launcher", null);
			} else if (GameMods.flag(a, "can")) {
				// Not in the middle of a tick: this takes the world apart.
				Minecraft.getInstance().schedule(Handover::leave);
			} else {
				AerionClient.closeAndReturn();
			}
		});
	}

	private static void leave() {
		Minecraft mc = Minecraft.getInstance();
		try {
			AerionClient.notePlace();
			// News of an earlier try.
			Files.deleteIfExists(AerionClient.statusSibling("handover"));
		} catch (java.io.IOException e) {
			AerionClient.warnOnce("handover-place", e);
			fail("aerion.add.error.other", null);
			return;
		}
		JsonObject r = GameMods.op("handOver");
		if (!mc.options.fullscreen().get()) {
			r.addProperty("width", mc.getWindow().getScreenWidth());
			r.addProperty("height", mc.getWindow().getScreenHeight());
		}
		if (mc.level != null) {
			mc.level.disconnect(Component.translatable("multiplayer.status.quitting"));
			// Comes back once the world is saved and let go of.
			mc.disconnect(new EditorScreen(new HandoverPage(), null), false);
		}
		state = State.LOADING;
		heard = System.currentTimeMillis();
		stamp = 0;
		GameMods.ask(r, a -> {
			if (!waiting()) return;
			String error = GameMods.text(a, "error");
			if (error != null) fail("launcher".equals(error) ? "aerion.add.error.launcher" : "aerion.add.error.other", null);
		});
	}

	private static void fail(String key, String name) {
		state = State.FAILED;
		reason = key;
		mod = name;
	}

	/** The page was left after a failure. */
	public static void over() {
		if (state == State.FAILED) state = null;
	}

	/** Every client tick; does nothing unless another game is taking over. */
	public static void tick() {
		if (state != State.LOADING || ++ticks % 5 != 0) return;
		Minecraft mc = Minecraft.getInstance();
		if (ticks % 20 == 0) {
			// The other game has the sound now.
			mc.getMusicManager().stopPlaying();
			mc.getSoundManager().stop();
		}
		Path file = AerionClient.statusSibling("handover");
		long now = System.currentTimeMillis();
		try {
			long m = Files.getLastModifiedTime(file).toMillis();
			if (m != stamp) {
				JsonObject o = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
				stamp = m;
				heard = now;
				switch (String.valueOf(GameMods.text(o, "state"))) {
					case "ready" -> {
						state = State.READY;
						AerionClient.LOG.info("Aerion: the game with the new mods is ready, closing this one");
						mc.stop();
					}
					case "failed" -> {
						String name = GameMods.text(o, "name");
						fail(GameMods.flag(o, "closed") ? "aerion.handover.closed" : name != null ? "aerion.handover.mod" : "aerion.handover.failed", name);
					}
					default -> {}
				}
			}
		} catch (java.io.IOException | RuntimeException e) {
			// Not there yet; the time below decides.
		}
		if (state == State.LOADING && now - heard > SILENT) fail("aerion.add.error.launcher", null);
	}
}
