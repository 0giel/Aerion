package pl.aerion.mod.features;

import java.util.ArrayList;
import java.util.List;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;

/**
 * Playing with another of the launcher's accounts from the game. Minecraft keeps the account it
 * started with, so the launcher makes the other one its choice and the game starts again with it,
 * back in the same world or server ({@link Handover}). The account's sign-in stays in the launcher.
 */
public final class GameAccounts {
	private GameAccounts() {}

	/** An account: its skin to show (file, size, variant), and whether it can play now. */
	public record Account(String id, String name, boolean microsoft, boolean usable, boolean relogin, String file, int w, int h, String variant) {}

	public static List<Account> accounts = List.of();
	public static boolean listed, loading;
	/** The account picked to switch to, waiting for the player to agree; or null. */
	public static String picked;
	/** The switch was asked for and the launcher is answering. */
	public static boolean switching;
	/** A text key for what went wrong, or null. */
	public static String error;

	private static long askedAt;

	public static boolean available() {
		return GameMods.available() && AerionClient.canRelaunch();
	}

	/** The account this game plays with, as the launcher names it (the UUID without dashes). */
	public static boolean playing(Account a) {
		return a.id().equalsIgnoreCase(Minecraft.getInstance().getUser().getProfileId().toString().replace("-", ""));
	}

	/** Asks for the list when the page opens (and again after a while). */
	public static void opened() {
		long now = System.currentTimeMillis();
		if (!available() || loading || now - askedAt < 30_000 && listed) return;
		askedAt = now;
		loading = true;
		GameMods.ask(GameMods.op("accounts"), a -> {
			loading = false;
			String code = GameMods.text(a, "error");
			if (code != null) {
				error = code.equals("launcher") || code.startsWith("net.") ? "aerion.add.error.net" : "aerion.skins.error.other";
				return;
			}
			error = null;
			listed = true;
			List<Account> out = new ArrayList<>();
			for (JsonObject o : GameMods.objects(a, "accounts")) {
				JsonObject s = o.get("skin") instanceof JsonObject j ? j : new JsonObject();
				String variant = GameMods.text(s, "variant");
				out.add(new Account(GameMods.text(o, "id"), GameMods.text(o, "name"), GameMods.flag(o, "microsoft"), GameMods.flag(o, "usable"),
						GameMods.flag(o, "relogin"), GameMods.text(s, "file"), GameMods.number(s, "w"), GameMods.number(s, "h"),
						variant == null ? "classic" : variant.toLowerCase(java.util.Locale.ROOT)));
			}
			accounts = out;
		});
	}

	/** Makes the picked account the launcher's and starts the game again with it. */
	public static void switchNow(Runnable closeMenu) {
		String id = picked;
		if (id == null || switching) return;
		switching = true;
		JsonObject r = GameMods.op("useAccount");
		r.addProperty("account", id);
		GameMods.ask(r, a -> {
			switching = false;
			String code = GameMods.text(a, "error");
			if (code != null) {
				error = code.equals("launcher") ? "aerion.add.error.net" : "aerion.skins.error.other";
				return;
			}
			picked = null;
			closeMenu.run();
			AerionClient.restartAndReturn(true);
		});
	}
}
