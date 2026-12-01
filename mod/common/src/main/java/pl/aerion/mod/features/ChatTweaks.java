package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;

/** Chat options (hud.json "features.chat"): times, counting repeats, history across disconnects. */
public final class ChatTweaks {
	private ChatTweaks() {}

	private static String last;
	private static int repeats;

	private static boolean flag(String key, boolean fallback) {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return false;
		JsonObject f = cfg.feature("chat");
		return HudConfig.bool(f, "enabled", false) && "1".equals(HudConfig.opt(f, key, fallback ? "1" : "0"));
	}

	public static boolean keepHistory() {
		return flag("history", true);
	}

	/** Comma-separated words of an option, trimmed, lower case, the empty ones left out. */
	private static java.util.List<String> words(String key) {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return java.util.List.of();
		java.util.List<String> out = new java.util.ArrayList<>();
		for (String w : HudConfig.opt(cfg.feature("chat"), key, "").split(",")) {
			String t = w.trim().toLowerCase(java.util.Locale.ROOT);
			if (!t.isEmpty()) out.add(t);
		}
		return out;
	}

	/** A message the player chose not to see: it has one of their hidden words. */
	public static boolean hidden(Component message) {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null || !HudConfig.bool(cfg.feature("chat"), "enabled", false)) return false;
		java.util.List<String> hide = words("hide");
		if (hide.isEmpty()) return false;
		String plain = message.getString().toLowerCase(java.util.Locale.ROOT);
		for (String w : hide) if (plain.contains(w)) return true;
		return false;
	}

	/**
	 * Whether a message is about the player: their name (as streamer mode shows it) or one of their
	 * words, in someone else's message (not in their own "<name> ...").
	 */
	private static boolean mentions(String plain) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		String name = Streamer.name(mc.getUser().getName());
		String lower = plain.toLowerCase(java.util.Locale.ROOT);
		if (name != null && !name.isEmpty()) {
			String n = name.toLowerCase(java.util.Locale.ROOT);
			if (lower.startsWith("<" + n + ">") || lower.startsWith("[" + n + "]")) return false;
			if (flag("highlight", true) && java.util.regex.Pattern.compile("(?<![a-z0-9_])" + java.util.regex.Pattern.quote(n) + "(?![a-z0-9_])").matcher(lower).find()) return true;
		}
		for (String w : words("words")) if (lower.contains(w)) return true;
		return false;
	}

	/** The message as shown; `removeLast` takes the previous copy away when a repeat is counted. */
	public static Component process(Component message, Runnable removeLast) {
		message = WaypointCodes.decorate(message);
		String plain = message.getString();
		Component shown = message;
		if (flag("stack", true) && plain.equals(last)) {
			repeats++;
			removeLast.run();
			shown = message.copy().append(Component.literal(" (x" + repeats + ")").withStyle(ChatFormatting.GRAY));
		} else {
			repeats = 1;
		}
		last = plain;
		if (mentions(plain)) {
			// A gold mark before the message, and a short sound if wanted.
			shown = Component.empty().append(Component.literal("\u258C ").withStyle(ChatFormatting.GOLD)).append(shown);
			if (flag("ding", true)) {
				net.minecraft.client.Minecraft.getInstance().getSoundManager()
						.play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING, 1.6f));
			}
		}
		if (flag("time", true)) {
			String pattern = flag("seconds", false) ? "HH:mm:ss" : "HH:mm";
			String time = LocalTime.now().format(DateTimeFormatter.ofPattern(pattern));
			return Component.literal("[" + time + "] ").withStyle(ChatFormatting.GRAY).append(shown);
		}
		return shown;
	}
}
