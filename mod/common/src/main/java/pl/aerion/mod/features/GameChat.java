package pl.aerion.mod.features;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Lang;

/**
 * Friends' chat from the game (menu → Friends). The launcher keeps the connection to the Aerion
 * server, the history and the unread counts; the game asks through the same files as for mods
 * ({@link GameMods}). Whenever the chat changes the launcher rewrites {@code chat.json} beside
 * them: it is looked at once a second, and only a change asks for details. A message that came
 * shows as a line in the game's chat (only the name while streamer mode is on).
 */
public final class GameChat {
	private GameChat() {}

	public record Friend(String uuid, String name, int unread, String last, boolean lastMine) {}

	public record Invite(String uuid, String name) {}

	public record Message(String id, boolean mine, String text, long sent, boolean pending) {}

	/** Why the chat can't be used here: {@code off}, {@code account}, {@code launcher}; null when it can. */
	private static String reason;
	/** The launcher said nothing yet, or it has no chat (an older one, or the server switch off). */
	private static boolean known, shown;
	private static boolean online;
	/** The account the launcher's chat runs for, when it isn't the one playing. */
	private static String chatAccount;
	private static List<Friend> friends = List.of();
	private static List<Invite> invites = List.of();
	/** The open talk and its messages (null when the list shows). */
	private static String open;
	private static List<Message> talk = List.of();
	private static boolean talkLoading;
	/** Text being written, per friend, kept when the menu closes. */
	private static final java.util.Map<String, String> DRAFTS = new java.util.HashMap<>();
	/** Friends being answered, blocked, or written to right now. */
	private static final java.util.Set<String> BUSY = new java.util.HashSet<>();
	public static String error;

	/** Text the launcher didn't take back into an empty field (see {@link #returned}). */
	private static final java.util.Map<String, String> RETURNED = new java.util.HashMap<>();
	/** When the open talk was last drawn: it counts as seen only while it is on screen. */
	private static long talkDrawnAt, pageAskedAt;
	private static long lastLook, signalTime = -1;
	private static long noticeSeq = -1;
	private static boolean asking, again;

	// --- what the menu shows ---------------------------------------------------------------------

	/** Whether the menu has a Friends page: a launcher that runs the chat (switched on there). */
	public static boolean shown() {
		return GameMods.available() && shown;
	}

	public static boolean known() {
		return known;
	}

	public static String reason() {
		return reason;
	}

	public static String chatAccount() {
		return chatAccount;
	}

	public static boolean online() {
		return online;
	}

	public static List<Friend> friends() {
		return friends;
	}

	public static List<Invite> invites() {
		return invites;
	}

	public static int unread() {
		int n = 0;
		for (Friend f : friends) n += f.unread();
		return n;
	}

	public static String open() {
		return open;
	}

	public static List<Message> talk() {
		return talk;
	}

	public static boolean talkLoading() {
		return talkLoading;
	}

	public static boolean busy(String uuid) {
		return BUSY.contains(uuid);
	}

	public static String draft(String uuid) {
		return DRAFTS.getOrDefault(uuid, "");
	}

	public static void keepDraft(String uuid, String text) {
		if (text == null || text.isEmpty()) DRAFTS.remove(uuid);
		else DRAFTS.put(uuid, text);
	}

	/** The open talk is on screen now (drawn within the last second). */
	static boolean talkVisible() {
		return open != null && System.currentTimeMillis() - talkDrawnAt < 1000;
	}

	/** The page draws the talk: when it comes back on screen, it asks again (and so reads it). */
	public static void drawingTalk() {
		long now = System.currentTimeMillis();
		if (now - talkDrawnAt > 1000) loadTalk();
		talkDrawnAt = now;
	}

	/** The page is on screen: it asks every 15 s, so a closed launcher shows. */
	public static void drawingPage() {
		long now = System.currentTimeMillis();
		if (now - pageAskedAt > 15_000) {
			pageAskedAt = now;
			refresh();
		}
	}

	/** A message that couldn't be sent, once, for an empty field to take back. */
	public static String returned(String friend) {
		return RETURNED.remove(friend);
	}

	public static String name(String uuid) {
		for (Friend f : friends) if (f.uuid().equals(uuid)) return f.name();
		return uuid.length() > 8 ? uuid.substring(0, 8) : uuid;
	}

	// --- asking the launcher ---------------------------------------------------------------------

	private static String player() {
		return Minecraft.getInstance().getUser().getProfileId().toString();
	}

	private static JsonObject op(String name) {
		JsonObject r = GameMods.op(name);
		r.addProperty("player", player());
		return r;
	}

	/** Asks for the friends and invites now (and the open talk). */
	public static void refresh() {
		if (!GameMods.available()) return;
		if (asking) {
			again = true;
			return;
		}
		asking = true;
		GameMods.ask(op("chatState"), a -> {
			asking = false;
			read(a);
			// Only a talk on screen is fetched: fetching marks it read.
			if (talkVisible() && shown && reason == null) loadTalk();
			if (again) {
				again = false;
				refresh();
			}
		});
	}

	private static void read(JsonObject a) {
		known = true;
		String code = GameMods.text(a, "error");
		if (code != null) {
			// An older launcher doesn't know the chat; one that doesn't answer is closed.
			shown = "launcher".equals(code) && shown;
			reason = "launcher";
			return;
		}
		if (!GameMods.flag(a, "available")) {
			reason = GameMods.text(a, "reason");
			shown = !"server".equals(reason);
			chatAccount = clean(GameMods.text(a, "account"));
			friends = List.of();
			invites = List.of();
			open = null;
			return;
		}
		shown = true;
		reason = null;
		online = GameMods.flag(a, "online");
		List<Friend> f = new ArrayList<>();
		for (JsonObject o : GameMods.objects(a, "friends")) {
			String uuid = GameMods.text(o, "uuid");
			if (uuid == null) continue;
			JsonObject last = o.get("last") instanceof JsonObject l ? l : null;
			f.add(new Friend(uuid, nameOf(o, uuid), GameMods.number(o, "unread"), last == null ? null : clean(GameMods.text(last, "text")), last != null && GameMods.flag(last, "mine")));
		}
		friends = f;
		List<Invite> in = new ArrayList<>();
		for (JsonObject o : GameMods.objects(a, "incoming")) {
			String uuid = GameMods.text(o, "uuid");
			if (uuid != null) in.add(new Invite(uuid, nameOf(o, uuid)));
		}
		invites = in;
		if (open != null && friends.stream().noneMatch(x -> x.uuid().equals(open))) open = null;
	}

	private static String nameOf(JsonObject o, String uuid) {
		String n = clean(GameMods.text(o, "name"));
		return n == null || n.isEmpty() ? uuid.substring(0, Math.min(8, uuid.length())) : n;
	}

	/** Opens the talk with a friend (which marks it read in the launcher too). */
	public static void openTalk(String uuid) {
		open = uuid;
		talk = List.of();
		error = null;
		talkDrawnAt = System.currentTimeMillis();
		loadTalk();
	}

	public static void closeTalk() {
		open = null;
		talk = List.of();
	}

	private static void loadTalk() {
		String friend = open;
		talkLoading = true;
		JsonObject r = op("chatTalk");
		r.addProperty("friend", friend);
		GameMods.ask(r, a -> {
			if (!friend.equals(open)) return;
			talkLoading = false;
			String code = GameMods.text(a, "error");
			if ("launcher".equals(code)) reason = "launcher";
			if (code != null) return;
			List<Message> list = new ArrayList<>();
			for (JsonObject m : GameMods.objects(a, "messages")) {
				String text = clean(GameMods.text(m, "text"));
				if (text == null) continue;
				long sent = m.get("sent") == null || m.get("sent").isJsonNull() ? 0 : m.get("sent").getAsLong();
				list.add(new Message(GameMods.text(m, "id"), GameMods.flag(m, "mine"), text, sent, GameMods.flag(m, "pending")));
			}
			talk = list;
		});
	}

	/**
	 * Sends what was written; only Enter or the Send button get here. False when it wasn't taken
	 * (empty, or the one before is still on its way): the field keeps the text then. One the
	 * launcher doesn't take comes back as the draft, or into the field ({@link #returned}).
	 */
	public static boolean send(String friend, String text) {
		String body = text == null ? "" : text.trim();
		if (body.isEmpty() || BUSY.contains(friend)) return false;
		BUSY.add(friend);
		error = null;
		DRAFTS.remove(friend);
		JsonObject r = op("chatSend");
		r.addProperty("friend", friend);
		r.addProperty("text", body);
		GameMods.ask(r, a -> {
			BUSY.remove(friend);
			String code = GameMods.text(a, "error");
			if (code != null) {
				if ("launcher".equals(code)) reason = "launcher";
				error = "aerion.chat.notSent";
				// Not over something written meanwhile.
				if (!DRAFTS.containsKey(friend)) {
					DRAFTS.put(friend, body);
					RETURNED.put(friend, body);
				}
				return;
			}
			if (friend.equals(open)) loadTalk();
		});
		return true;
	}

	/** Accepts an invite or turns it down. */
	public static void answer(String friend, boolean accept) {
		act("chatAnswer", friend, r -> r.addProperty("accept", accept));
	}

	/** Blocks a friend: the friendship ends, and the talk is forgotten here and on the server. */
	public static void block(String friend) {
		if (friend.equals(open)) closeTalk();
		DRAFTS.remove(friend);
		act("chatBlock", friend, r -> {});
	}

	private static void act(String name, String friend, java.util.function.Consumer<JsonObject> more) {
		if (BUSY.contains(friend)) return;
		BUSY.add(friend);
		error = null;
		JsonObject r = op(name);
		r.addProperty("friend", friend);
		more.accept(r);
		GameMods.ask(r, a -> {
			BUSY.remove(friend);
			if (GameMods.text(a, "error") != null) error = "aerion.chat.failed";
			refresh();
		});
	}

	// --- the launcher's signal -------------------------------------------------------------------

	/** Every client tick: once a second, whether {@code chat.json} changed. */
	public static void tick() {
		long now = System.currentTimeMillis();
		if (!GameMods.available() || now - lastLook < 1000) return;
		lastLook = now;
		Path file = GameMods.folder().resolve("chat.json");
		long time;
		try {
			time = Files.exists(file) ? Files.getLastModifiedTime(file).toMillis() : 0;
		} catch (Exception e) {
			return;
		}
		if (time == signalTime) return;
		boolean first = signalTime == -1;
		signalTime = time;
		if (time == 0) return;
		try {
			JsonObject s = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
			// Only for the account playing: the launcher's chat may run for another one.
			boolean mine = player().replace("-", "").equalsIgnoreCase(String.valueOf(GameMods.text(s, "account")));
			if (s.get("notice") instanceof JsonObject n) {
				long seq = n.get("seq").getAsLong();
				// The newest one when the game started was already there: not news.
				if (!first && mine && seq > noticeSeq) tell(n);
				noticeSeq = Math.max(noticeSeq, seq);
			}
		} catch (Exception e) {
			AerionClient.warnOnce("game-chat", e);
		}
		refresh();
	}

	/** A line in the game's chat about a message from a friend (whose talk isn't open in the menu). */
	private static void tell(JsonObject n) {
		Minecraft mc = Minecraft.getInstance();
		String friend = GameMods.text(n, "friend");
		if (mc.player == null || friend == null) return;
		// The talk is on screen: it shows the message itself.
		if (friend.equals(open) && talkVisible()) return;
		String name = clean(GameMods.text(n, "name"));
		String text = clean(GameMods.text(n, "text"));
		net.minecraft.network.chat.MutableComponent line = Component.literal("[Aerion] ").withStyle(ChatFormatting.DARK_AQUA)
				.append(Component.literal(name == null ? "?" : name).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
		if (Streamer.active() || text == null) line.append(Component.literal(": " + Lang.tr("aerion.chat.newMessage")).withStyle(ChatFormatting.GRAY));
		else line.append(Component.literal(": " + text).withStyle(ChatFormatting.WHITE));
		pl.aerion.mod.platform.Game.chat(line);
	}

	/** Without formatting codes and control characters, so a name or a message can't dress up as something else. */
	static String clean(String s) {
		if (s == null) return null;
		StringBuilder out = new StringBuilder();
		s.codePoints().forEach(c -> {
			if (c == '\u00a7') return;
			if (Character.isWhitespace(c)) out.append(' ');
			else if (!Character.isISOControl(c) && Character.getType(c) != Character.FORMAT) out.appendCodePoint(c);
		});
		return GameMods.plain(out.toString().replaceAll(" {2,}", " ").trim());
	}
}
