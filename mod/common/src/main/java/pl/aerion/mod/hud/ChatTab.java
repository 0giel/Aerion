package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuData.*;
import static pl.aerion.mod.hud.MenuBase.*;

import java.util.List;
import java.util.UUID;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.GameChat;

/**
 * The Friends page (You → Friends): invites to answer, friends with their newest message and
 * unread count, and the talk with one of them. The launcher does the work ({@link GameChat});
 * inviting, removing and reporting stay in the launcher's Friends page.
 */
final class ChatTab implements MenuPage {
	private final AerionMenu m;

	ChatTab(AerionMenu m) {
		this.m = m;
	}

	private static final int ERROR = 0xFFFF6B6B, AWAY = 0xFFF5C451;
	/** Messages shown at first; "Older" shows this many more each time. */
	private static final int PAGE = 15;
	/** Messages this close (seconds) share one time under the last. */
	private static final long RUN_SECONDS = 300;
	/** A friend's face in the list. */
	private static final int FACE = 18;
	/** Longest message typed in the game (the launcher allows more). */
	static final int MAX_TEXT = 500;

	private int shownCount = PAGE;
	/** The friend whose Block was pressed once (a second press blocks). */
	private String blocking;
	private long blockingAt;
	/** The friend and newest message the talk was last scrolled down for. */
	private String atEnd;

	/** One page: the friends, or in their place the open talk. */
	@Override
	public void draw() {
		if (!talking()) {
			drawFriends();
			return;
		}
		GameChat.drawingPage();
		status();
		String friend = GameChat.open();
		m.beginCard(null);
		talkHead(friend, false);
		talkMessages(friend);
		m.y += 4;
		talkField(friend);
		m.endCard();
		error();
	}

	/** A talk is open and can be shown (the chat works and is this player's). */
	static boolean talking() {
		return GameChat.known() && GameChat.reason() == null && GameChat.open() != null;
	}

	/** Invites and friends, or why there is no chat. */
	void drawFriends() {
		// Asks again every 15 s while shown, so a launcher closed or back shows here.
		GameChat.drawingPage();
		if (!GameChat.known()) {
			m.note(Lang.tr("aerion.chat.loading"));
			return;
		}
		String why = GameChat.reason();
		if (why != null) {
			keepWhatWasTyped();
			m.beginCard(null);
			String text = switch (why) {
				case "off" -> Lang.tr("aerion.chat.off");
				case "server" -> Lang.tr("aerion.chat.serverOff");
				case "account" -> GameChat.chatAccount() == null ? Lang.tr("aerion.chat.noAccount") : Lang.tr("aerion.chat.otherAccount").replace("{}", GameChat.chatAccount());
				default -> Lang.tr("aerion.chat.noLauncher");
			};
			m.description(text);
			m.endCard();
			return;
		}
		status();
		if (!talking()) atEnd = null;
		invites();
		friends();
		m.note(Lang.tr("aerion.chat.inLauncher"));
		error();
	}

	/** Back to the friends; what was typed stays as the draft. */
	void closeTalk() {
		m.commitField();
		GameChat.closeTalk();
	}

	/** Why the last thing asked for didn't work, if it didn't. */
	void error() {
		if (GameChat.error == null) return;
		for (String row : wrap(Lang.tr(GameChat.error), m.colW)) {
			Txt.draw(m.g, row, m.x, m.y + 5, SMALL, ERROR);
			m.y += 10;
		}
	}

	/** The field can't be seen now: what it holds, or what didn't go out, stays as the draft. */
	private void keepWhatWasTyped() {
		if (m.fieldKey == null || !m.fieldKey.startsWith("chat:")) return;
		String friend = m.fieldKey.substring("chat:".length());
		if (m.fieldText.isEmpty()) {
			String back = GameChat.returned(friend);
			if (back != null) m.fieldText = back;
		}
		m.commitField();
	}

	/** "Connecting", when not connected (what is written then waits and goes later). */
	private void status() {
		if (GameChat.online()) return;
		Draw.rounded(m.g, m.x + 1, m.y + 3, 5, 5, 2, AWAY);
		Txt.draw(m.g, Lang.tr("aerion.chat.connecting"), m.x + 10, m.y + 5.5f, SMALL, m.muted);
		m.y += 14;
	}

	private void invites() {
		List<GameChat.Invite> list = GameChat.invites();
		if (list.isEmpty()) return;
		m.beginCard(Lang.tr("aerion.chat.invites"));
		for (GameChat.Invite i : list) {
			m.beginRow("chatInvite:" + i.uuid());
			int right = m.x + m.colW, rowY = m.y;
			String yes = Lang.tr("aerion.chat.accept"), no = Lang.tr("aerion.chat.decline");
			int yw = Math.round(Txt.width(yes, SMALL)) + 14, nw = Math.round(Txt.width(no, SMALL)) + 14;
			String line = Lang.tr("aerion.chat.wantsFriend").replace("{}", i.name());
			face(i.uuid(), m.x, rowY + (ROW - 12) / 2, 12);
			int room = m.colW - yw - nw - 29;
			// Under "Invites" the name alone says enough where the sentence doesn't fit.
			if (Txt.width(line, TEXT) > room) line = i.name();
			Txt.draw(m.g, ellipsize(line, room, TEXT), m.x + 17, rowY + ROW / 2f, TEXT, m.text);
			if (!GameChat.busy(i.uuid())) {
				m.smallButton(right - yw - nw - 4, rowY + 1, yw, 14, yes, true, () -> GameChat.answer(i.uuid(), true));
				m.smallButton(right - nw, rowY + 1, nw, 14, no, false, () -> GameChat.answer(i.uuid(), false));
			}
			m.y += ROW;
			m.endRow();
		}
		m.endCard();
	}

	private void friends() {
		List<GameChat.Friend> list = GameChat.friends();
		m.beginCard(Lang.tr("aerion.chat.friends"));
		if (list.isEmpty()) m.note(Lang.tr("aerion.chat.noFriends"));
		for (GameChat.Friend f : list) friendRow(f);
		m.endCard();
	}

	private void friendRow(GameChat.Friend f) {
		m.beginRow("chatFriend:" + f.uuid());
		int right = m.x + m.colW, rowY = m.y, rh = ROW + 10;
		if (m.inside(m.x - ROW_IN, rowY, m.colW + 2 * ROW_IN, rh)) Draw.rounded(m.g, m.x - 4, rowY + 1, m.colW + 8, rh - 2, 4, m.control);
		if (f.uuid().equals(GameChat.open())) {
			// Its talk is beside the list.
			Draw.rounded(m.g, m.x - 4, rowY + 1, m.colW + 8, rh - 2, 4, m.picked());
			m.openMark(m.x - 4, rowY + 1, rh - 2);
		}
		int badge = 0;
		if (f.unread() > 0) {
			String n = String.valueOf(f.unread());
			badge = Math.max(12, Math.round(Txt.width(n, SMALL)) + 8);
			Draw.rounded(m.g, right - badge, rowY + (rh - 12) / 2, badge, 12, 6, m.accent);
			Txt.center(m.g, n, right - badge / 2f, rowY + rh / 2f, SMALL, m.accentText);
		}
		face(f.uuid(), m.x, rowY + (rh - FACE) / 2, FACE);
		int tx = m.x + FACE + 7, textW = right - tx - badge - 6;
		Txt.draw(m.g, ellipsize(f.name(), textW, TEXT), tx, rowY + rh / 2f - 5, TEXT, m.text);
		String last = f.last() == null ? Lang.tr("aerion.chat.noMessages") : (f.lastMine() ? Lang.tr("aerion.chat.you") + " " : "") + f.last();
		Txt.draw(m.g, ellipsize(last, textW, SMALL), tx, rowY + rh / 2f + 6, SMALL, f.unread() > 0 ? m.text : m.muted);
		m.hit(m.x - ROW_IN, rowY, m.colW + 2 * ROW_IN, rh, x -> open(f.uuid()), false);
		m.y += rh;
		m.endRow();
	}

	/** A player's face; the id comes without dashes. */
	private void face(String uuid, int x, int y, int size) {
		try {
			long high = Long.parseUnsignedLong(uuid.substring(0, 16), 16), low = Long.parseUnsignedLong(uuid.substring(16), 16);
			m.g.playerFace(new UUID(high, low), x, y, size);
		} catch (NumberFormatException | IndexOutOfBoundsException e) {
			Draw.rounded(m.g, x, y, size, size, 2, m.control);
		}
	}

	private void open(String uuid) {
		m.commitField();
		shownCount = PAGE;
		blocking = null;
		GameChat.openTalk(uuid);
	}

	/** The talk's top: back (`beside` the list of friends: close), the name and Block (pressed twice). */
	void talkHead(String friend, boolean beside) {
		GameChat.drawingTalk();
		String name = GameChat.name(friend);
		int right = m.x + m.colW - (beside ? 18 : 0), top = m.y;
		int faceX = beside ? m.x : m.x + 16;
		m.iconButton(beside ? right + 4 : m.x - 2, top, 14, beside ? "close" : "back", this::closeTalk);
		face(friend, faceX, top, 14);
		Txt.draw(m.g, ellipsize(name, m.colW - 118, TEXT), faceX + 19, top + 7, TEXT, m.text);
		boolean sure = friend.equals(blocking) && System.currentTimeMillis() - blockingAt < 4000;
		String label = Lang.tr(sure ? "aerion.chat.blockSure" : "aerion.chat.block");
		int bw = Math.round(Txt.width(label, SMALL)) + 22;
		boolean over = m.inside(right - bw, top, bw, 14);
		Draw.rounded(m.g, right - bw, top, bw, 14, 3, sure ? Colors.alpha(ERROR, 0x40) : over ? m.control : m.tile);
		Icons.draw(m.g, "blockUser", right - bw + 4, top + 3, 8, sure ? ERROR : m.muted);
		Txt.draw(m.g, label, right - bw + 15, top + 7, SMALL, sure ? ERROR : m.muted);
		m.hit(right - bw, top, bw, 14, x -> {
			if (sure) {
				blocking = null;
				m.commitField();
				GameChat.block(friend);
			} else {
				blocking = friend;
				blockingAt = System.currentTimeMillis();
			}
		}, false);
		m.g.fill(m.x, top + 19, m.x + m.colW, top + 20, m.line);
		m.y += 26;
		if (sure) m.note(Lang.tr("aerion.chat.blockHint").replace("{}", name));
	}

	/** The newest messages, with a button for the older ones. */
	void talkMessages(String friend) {
		List<GameChat.Message> all = GameChat.talk();
		int from = Math.max(0, all.size() - shownCount);
		if (from > 0) {
			String older = Lang.tr("aerion.chat.older");
			int ow = Math.round(Txt.width(older, SMALL)) + 14;
			m.smallButton(m.x + (m.colW - ow) / 2, m.y, ow, 13, older, false, () -> shownCount += PAGE);
			m.y += 18;
		}
		if (all.isEmpty()) m.note(Lang.tr(GameChat.talkLoading() ? "aerion.chat.loading" : "aerion.chat.empty"));
		for (int i = from; i < all.size(); i++) bubble(all.get(i), i + 1 == all.size() || !sameRun(all.get(i), all.get(i + 1)));
		follow(friend, all);
	}

	/**
	 * Opens a talk at its newest message and follows new ones, the field in view. The menu keeps
	 * the number within the page's height; scrolled up by hand, it stays until something new.
	 */
	private void follow(String friend, List<GameChat.Message> all) {
		if (all.isEmpty()) return;
		String newest = friend + "/" + all.get(all.size() - 1).id();
		if (newest.equals(atEnd)) return;
		atEnd = newest;
		m.scroll = Integer.MAX_VALUE / 2;
	}

	/** Messages of one person written close together: they read as one run, with one time. */
	private static boolean sameRun(GameChat.Message a, GameChat.Message b) {
		return a.mine() == b.mine() && a.pending() == b.pending() && Math.abs(b.sent() - a.sent()) <= RUN_SECONDS;
	}

	/** One message: mine on the right in the accent's tint, theirs on the left. */
	private void bubble(GameChat.Message msg, boolean lastOfRun) {
		int maxW = Math.round(m.colW * 0.78f), pad = 6;
		List<String> rows = wrap(msg.text(), maxW - 2 * pad, TEXT);
		int w = 0;
		for (String r : rows) w = Math.max(w, Math.round(Txt.width(r, TEXT)));
		w += 2 * pad;
		int h = rows.size() * 10 + 6, bx = msg.mine() ? m.x + m.colW - w : m.x;
		Draw.rounded(m.g, bx, m.y, w, h, 5, msg.mine() ? Colors.mix(m.control, m.accent, 0.35f) : m.control);
		int ty = m.y + 8;
		for (String r : rows) {
			Txt.draw(m.g, r, bx + pad, ty, TEXT, m.text);
			ty += 10;
		}
		m.y += h + 2;
		if (!lastOfRun) return;
		String meta = msg.pending() ? Lang.tr("aerion.chat.waiting") : pl.aerion.mod.features.GameCloud.ago(msg.sent() * 1000);
		float mw = Txt.width(meta, SMALL);
		Txt.draw(m.g, meta, msg.mine() ? m.x + m.colW - mw : m.x + 1, m.y + 4, SMALL, m.muted);
		m.y += 13;
	}

	/** The field: Enter or Send sends; a click elsewhere only keeps what was written. */
	void talkField(String friend) {
		String name = GameChat.name(friend);
		String key = "chat:" + friend;
		boolean typing = key.equals(m.fieldKey);
		// A message that didn't go out comes back into the empty field (else it waits as the draft).
		if (typing && m.fieldText.isEmpty()) {
			String back = GameChat.returned(friend);
			if (back != null) m.fieldText = back;
		}
		String value = typing ? m.fieldText : GameChat.draft(friend);
		String send = Lang.tr("aerion.chat.send");
		int sw = Math.round(Txt.width(send, TEXT)) + 24, fw = m.colW - sw - 4, fh = 16;
		boolean over = m.inside(m.x, m.y, fw, fh);
		Draw.control(m.g, m.x, m.y, fw, fh, 3, typing ? m.accent : over ? m.track : m.line, typing ? m.tile : m.control);
		boolean empty = value.isEmpty() && !typing;
		String shown = typing ? value + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : value;
		String fit = typing ? tail(shown, fw - 10, SMALL) : ellipsize(empty ? Lang.tr("aerion.chat.placeholder").replace("{}", name) : shown, fw - 10);
		Txt.draw(m.g, fit, m.x + 5, m.y + fh / 2f, SMALL, empty ? m.muted : m.text);
		m.hit(m.x, m.y, fw, fh, x -> {
			// Letters and Enter go to the message, not to the menu's search.
			m.finding = false;
			m.fieldKey = key;
			m.fieldText = GameChat.draft(friend);
			m.fieldDone = text -> GameChat.keepDraft(friend, text);
			m.fieldEnter = text -> {
				if (GameChat.send(friend, text)) m.fieldText = "";
			};
		}, false);
		boolean busy = GameChat.busy(friend);
		Runnable go = () -> {
			boolean inField = key.equals(m.fieldKey);
			String text = inField ? m.fieldText : GameChat.draft(friend);
			if (GameChat.send(friend, text) && inField) m.fieldText = "";
		};
		boolean canSend = !busy && !value.isBlank();
		int bx = m.x + m.colW - sw;
		if (canSend) m.button(bx, m.y, sw, fh, send, true, go);
		else {
			Draw.rounded(m.g, bx, m.y, sw, fh, 3, m.control);
			Txt.center(m.g, send, bx + sw / 2f, m.y + fh / 2f, TEXT, m.muted);
		}
		m.y += fh + 4;
	}
}
