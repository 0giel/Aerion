package pl.aerion.mod.hud;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Logo;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.features.GameChat;
import pl.aerion.mod.features.GameCloud;
import pl.aerion.mod.features.GameMods;

/**
 * Part of {@link AerionMenu}: the "Islands" layout. Separate pieces float at the screen's edge over
 * the game and its HUD: the menu ({@link Place}: a few places instead of every section), the page,
 * and beside a list the sheet with the chosen module's settings. Everything opens in the same spot,
 * so there is no small panel and big window to change between, and the HUD stays in view and can be
 * dragged. The pages themselves are the ones every layout shares, drawn flat (hairlines, no boxes).
 */
abstract class MenuIslands extends MenuLayouts {
	/** The menu with names under its icons, and with icons alone where the screen is narrow. */
	private static final int RAIL_W = 56, RAIL_SMALL_W = 28, RAIL_NAMES_FROM = 560;
	private static final int LIST_W = 214, SHEET_W = 250, SHEET_WIDE_W = 330;
	/** Space between the pieces, from the screen's edge, and inside a piece. */
	private static final int BETWEEN = 5, EDGE = 6, PAD = 10;
	/** A page without a list is as wide as the list and the sheet together. */
	private static final int PAGE_W = LIST_W + BETWEEN + SHEET_W;
	private static final int SHEET_MIN_H = 130, HEAD_H = 36;
	/** Under a talk's messages: the field to write in. */
	private static final int TALK_FOOT = 25;
	/** Pieces come in one after another, this long apart. */
	private static final float APART_NS = 5.5e7f, ARRIVE_NS = 3.2e8f;

	private record Rect(int x, int y, int w, int h) {
		boolean has(double px, double py) {
			return px >= x && py >= y && px < x + w && py < y + h;
		}
	}

	/** The pieces as last drawn, and the one with the list (the wheel scrolls it apart from the sheet). */
	private List<Rect> pieces = new ArrayList<>();
	private Rect listPiece;
	/** When each piece came in; one that was away comes in again. */
	private final Map<String, Long> arrived = new HashMap<>();
	private Set<String> shown = new HashSet<>(), drawn = new HashSet<>();
	/** How far the menu is gone while leaving (0 to 1), set by {@link AerionMenu#render}. */
	float leaving;
	/** The edge the pieces are at, and how far out they are on the way to the other one (0 to 1). */
	private final IslandSide edge = new IslandSide();
	private float crossing;
	/** The height the sheet's content asks for. */
	private int sheetWant = SHEET_MIN_H;
	/** Each group's icon in the strip over the list; favourites and hidden ones are groups too. */
	private static final Map<String, String> GROUP_ICONS = Map.ofEntries(Map.entry("favs", "star"), Map.entry("hidden", "hide"),
			Map.entry("perf", "fps"), Map.entry("time", "clock"), Map.entry("combat", "reach"), Map.entry("gear", "armor"), Map.entry("world", "coords"), Map.entry("screen", "title"),
			Map.entry("view", "freelook"), Map.entry("control", "keystrokes"), Map.entry("light", "fullbright"), Map.entry("effects", "effects"), Map.entry("players", "friends"),
			Map.entry("inventory", "inventory"), Map.entry("talk", "chat"), Map.entry("tools", "settings"));
	/** The group picked in the strip, until the list is scrolled, and the scroll it last put the list at (-1: not yet). */
	private String jumpTo;
	private int jumpedTo = -1;
	/** The tab each place was left on (kept between openings). */
	private static final Map<Section, Section> LAST_TAB = new EnumMap<>(Section.class);

	boolean islands() {
		return !docked && !fromTitle && !quick && islandLayout();
	}

	/** The pieces float over the game and its HUD (from the title screen there is neither). */
	boolean islandsOverHud() {
		return islands() && Minecraft.getInstance().level != null;
	}

	@Override
	boolean onPanel(double ux, double uy) {
		if (!islands()) return super.onPanel(ux, uy);
		for (Rect r : pieces) if (r.has(ux, uy)) return true;
		return false;
	}

	/** Whether a HUD module (GUI pixels) is mostly under the pieces: its text would show through theirs. */
	boolean covers(int[] b) {
		float x0 = b[0] * toUnits, y0 = b[1] * toUnits, x1 = x0 + b[2] * toUnits, y1 = y0 + b[3] * toUnits, under = 0;
		for (Rect r : pieces) {
			float w = Math.min(x1, r.x + r.w) - Math.max(x0, r.x), h = Math.min(y1, r.y + r.h) - Math.max(y0, r.y);
			if (w > 0 && h > 0) under += w * h;
		}
		return under > 0.6f * (x1 - x0) * (y1 - y0);
	}

	/** Whether the wheel at this point (menu units) scrolls the list rather than the page or the sheet. */
	boolean wheelOnList(double ux, double uy) {
		return islands() ? listPiece != null && listPiece.has(ux, uy) : splitX >= 0 && ux < splitX;
	}

	/**
	 * Left to choose its edge, the menu goes to the one that leaves the edited module in view. Not
	 * while something is dragged or a slider is held: it would jump away from under the pointer.
	 */
	void islandsMakeWay(String focusId, int[] focus) {
		if (!sideOption().equals("auto") || section != Section.HUD || detail == null) return;
		if (hudDrag != null || sliding != null || leaving > 0f) return;
		int[] b = detail.equals(focusId) ? focus : Hud.BOUNDS.get(detail);
		if (b != null) edge.show(b[0] * toUnits, (b[0] + b[2]) * toUnits, unitsW, EDGE + railW() + BETWEEN + (sheetBeside() ? LIST_W + BETWEEN + sheetW() : sheetW()));
	}

	private static String sideOption() {
		HudConfig cfg = AerionClient.hud();
		return cfg == null ? "auto" : HudConfig.opt(cfg.feature("menus"), "side", "auto");
	}

	private int railW() {
		return unitsW >= RAIL_NAMES_FROM ? RAIL_W : RAIL_SMALL_W;
	}

	/** The width left beside the menu's own piece. */
	private int room() {
		return unitsW - 2 * EDGE - railW() - BETWEEN;
	}

	private int sheetW() {
		boolean wide = section == Section.FRIENDS || detail != null && FULL_PAGE.contains(detail);
		return Math.min(room(), wide ? SHEET_WIDE_W : SHEET_W);
	}

	/** Whether the list and the sheet both fit; else the sheet takes the list's place, with a way back. */
	private boolean sheetBeside() {
		return room() >= LIST_W + BETWEEN + sheetW();
	}

	void islandsWindow() {
		String side = sideOption();
		if (!side.equals("auto")) edge.set(side.equals("right"));
		crossing = edge.out(animationsOn() && !openAnim().equals("none"), () -> shown = new HashSet<>());
		if (section == Section.START) section = Section.HUD;
		HudConfig cfg = AerionClient.hud();
		groups();
		if (section == Section.HUD) liveTab = 0;
		else if (section == Section.FEATURES) liveTab = 1;
		Place place = Place.with(section);
		LAST_TAB.put(place.sections().get(0), section);
		pieces = new ArrayList<>();
		listPiece = null;
		splitX = -1;
		liveHover = null;
		drawn = new HashSet<>();
		glass = glass();

		boolean searching = !find.isEmpty(), friends = section == Section.FRIENDS;
		boolean listed = friends || section == Section.HUD || section == Section.FEATURES;
		boolean sheet = listed && !searching && (friends ? ChatTab.talking() : detail != null);
		int top = EDGE, h = unitsH - 2 * EDGE, railW = railW();
		int sheetW = sheetW();
		boolean beside = sheetBeside();
		int mainW = Math.min(room(), listed ? LIST_W : PAGE_W);
		int start = islandsOverHud() ? EDGE : Math.max(EDGE, (unitsW - railW - BETWEEN - PAGE_W) / 2);
		int mainX = start + railW + BETWEEN;

		piece("menu", 0, start, top, railW, h, r -> rail(place, r));
		if (!listed) {
			piece("page/" + place.label(), 1, mainX, top, mainW, h, r -> page(place, r, searching));
		} else {
			if (!sheet || beside) {
				piece("list/" + section, 1, mainX, top, mainW, h, r -> {
					listPiece = r;
					if (friends) friendList(place, r, searching);
					else list(cfg, place, r, searching);
				});
			}
			if (sheet) {
				int max = h, want = Math.round(glide("sheetH", Math.max(SHEET_MIN_H, Math.min(max, sheetWant))));
				piece("sheet", 2, beside ? mainX + mainW + BETWEEN : mainX, top, sheetW, want, r -> {
					if (friends) talkSheet(r, max, beside);
					else sheet(cfg, r, max, beside);
				});
			}
		}
		shown = drawn;
		// The frame other layouts grow from.
		Rect first = pieces.get(0), last = pieces.get(pieces.size() - 1);
		panelX = Math.min(first.x, last.x);
		panelY = top;
		panelW = Math.max(first.x + first.w, last.x + last.w) - panelX;
		panelH = h;
	}

	/** One piece: it slides in from the menu's side when it wasn't there, and out again on leaving. */
	private void piece(String key, int order, int left, int top, int w, int h, java.util.function.Consumer<Rect> body) {
		boolean right = edge.right();
		Rect r = new Rect(right ? unitsW - left - w : left, top, w, h);
		pieces.add(r);
		drawn.add(key);
		long now = System.nanoTime();
		// Only when the menu opens do they follow each other; a page picked later is there at once.
		if (!shown.contains(key)) arrived.put(key, now + (shown.isEmpty() ? (long) (order * APART_NS * animTime()) : 0));
		boolean moves = animationsOn() && !openAnim().equals("none");
		float t = moves ? Math.max(0f, Math.min(1f, (now - arrived.get(key)) / (ARRIVE_NS * animTime()))) : 1f;
		if (t <= 0f) return;
		float away = (1f - Hud.spring(t)) * 22f + Math.max(leaving, crossing) * (left + w + 12f);
		g.push();
		g.translate(right ? away : -away, 0);
		surface(r.x, r.y, w, h);
		Draw.control(g, r.x, r.y, w, h, 6, line, 0);
		try {
			body.accept(r);
		} finally {
			g.pop();
		}
	}

	// --- the menu ----------------------------------------------------------------------------

	private static boolean available(Section s) {
		return switch (s) {
			case ADD, SKINS -> GameMods.available();
			case CLOUD -> GameCloud.usable();
			case FRIENDS -> GameChat.shown();
			default -> true;
		};
	}

	private static List<Section> tabsOf(Place place) {
		return place.sections().stream().filter(MenuIslands::available).toList();
	}

	/** The places from top to bottom, and at the foot the way back to the game. */
	private void rail(Place open, Rect r) {
		List<Place> places = Place.ALL.stream().filter(p -> !tabsOf(p).isEmpty()).toList();
		boolean wide = r.w >= RAIL_W;
		int head = wide ? 26 : 8, foot = 32;
		if (wide) Logo.draw(g, AerionClient.theme(), Math.round(r.x + (r.w - Logo.width(10)) / 2f), r.y + 9, 10);
		int step = Math.min(36, (r.h - head - foot) / places.size());
		boolean named = wide && step >= 28;
		int blockH = Math.min(18, step - 2), blockW = wide ? 26 : 20, bx = r.x + (r.w - blockW) / 2;
		float at = glide("railAt", places.indexOf(open));
		block(bx, Math.round(r.y + head + at * step) + 1, blockW, blockH, accent);
		for (int i = 0; i < places.size(); i++) {
			Place p = places.get(i);
			int ty = r.y + head + i * step;
			boolean over = inside(r.x + 3, ty, r.w - 6, step);
			float cover = Math.max(0f, 1f - Math.abs(at - i));
			if (over && p != open) Draw.rounded(g, bx, ty + 1, blockW, blockH, 3, control);
			Icons.draw(g, p.icon(), r.x + r.w / 2f - 5.5f, ty + 1 + (blockH - 1) / 2f - 5.5f, 11, Colors.mix(over ? text : muted, accentText, cover));
			String label = Lang.tr(p.label());
			if (named) Txt.center(g, ellipsize(label, r.w - 4, SMALL), r.x + r.w / 2f, ty + blockH + 7, SMALL, p == open || over ? text : muted);
			else if (over) tip(label, r.x + r.w / 2, ty + step);
			if (p.sections().contains(Section.FRIENDS)) unread(bx + blockW - 3, ty);
			hit(r.x + 3, ty, r.w - 6, step, f -> openPlace(p), false);
		}
		int fy = r.y + r.h - foot;
		Draw.hline(g, r.x + 8, fy, r.w - 16, line);
		boolean over = inside(r.x + 3, fy + 2, r.w - 6, foot - 5);
		if (over) Draw.rounded(g, r.x + 4, fy + 4, r.w - 8, foot - 8, 4, control);
		String out = Lang.tr(titleMenu || fromEditor ? "aerion.islands.back" : "aerion.islands.toGame");
		Icons.draw(g, "back", r.x + r.w / 2f - 5, fy + (wide ? 6 : 11), 10, over ? text : muted);
		if (wide) Txt.center(g, ellipsize(out, r.w - 6, SMALL), r.x + r.w / 2f, fy + 22, SMALL, over ? text : muted);
		else if (over) tip(out, r.x + r.w / 2, fy - 12);
		hit(r.x + 3, fy + 2, r.w - 6, foot - 5, f -> leave(), false);
	}

	private void tip(String label, int cx, int ty) {
		hoverTip = label;
		hoverTipX = cx;
		hoverTipY = ty;
	}

	/** How many messages wait, on the corner of the friends' icon. */
	private void unread(int bx, int by) {
		int n = GameChat.unread();
		if (n <= 0) return;
		String count = n > 9 ? "9+" : String.valueOf(n);
		int w = Math.max(9, Math.round(Txt.width(count, 6f)) + 5);
		Draw.rounded(g, bx - 1, by - 1, w + 2, 11, 5, surface);
		Draw.rounded(g, bx, by, w, 9, 4, accent);
		Txt.center(g, count, bx + w / 2f, by + 4.5f, 6f, accentText);
	}

	/** A place opens on the tab it was left on; clicked while open, back on its first one. */
	private void openPlace(Place p) {
		List<Section> tabs = tabsOf(p);
		Section last = p.sections().contains(section) ? tabs.get(0) : LAST_TAB.getOrDefault(p.sections().get(0), tabs.get(0));
		listScroll = 0;
		go(tabs.contains(last) ? last : tabs.get(0), null);
	}

	// --- pages -------------------------------------------------------------------------------

	/** A page's head, the same on every page: its name, its tabs, and the search. */
	private void head(Place place, Rect r, boolean searching) {
		int px = r.x + PAD, right = r.x + r.w - PAD;
		if (r.w < PAGE_W && (finding || searching)) {
			// No room for both: the search over the whole width.
			liveSearch(px, r.y + 10, right - px);
			Draw.hline(g, px, r.y + HEAD_H, right - px, line);
			return;
		}
		String name = Lang.tr(searching ? "aerion.find.title" : place.label());
		Txt.Display.draw(g, name, px, r.y + 14, HEADING, text);
		Txt.draw(g, ellipsize(Lang.tr(searching ? "aerion.find.hint" : "aerion.hint." + navKey(section)), r.w - 2 * PAD, SMALL), px, r.y + 27, SMALL, muted);
		Draw.hline(g, r.x + PAD, r.y + HEAD_H, r.w - 2 * PAD, line);
		if (finding || searching) {
			int w = Math.min(190, r.w / 2);
			liveSearch(right - w, r.y + 5, w);
			return;
		}
		iconButton(right - 14, r.y + 6, 14, "search", () -> finding = true);
		List<Section> tabs = tabsOf(place);
		if (tabs.size() < 2) return;
		List<String> names = tabs.stream().map(s -> Lang.tr("aerion.nav." + navKey(s))).toList();
		int widest = 0;
		for (String s : names) widest = Math.max(widest, Math.round(Txt.width(s, SMALL)) + 18);
		int from = px + Math.round(Txt.Display.width(name, HEADING)) + 14, end = right - 20;
		int w = Math.min(end - from, widest * names.size());
		tabStrip("place:" + place.label(), end - w, r.y + 5, w, names, tabs.indexOf(section), i -> go(tabs.get(i), null));
	}

	/** A section that is not a list: its page, over the width of the list and the sheet. */
	private void page(Place place, Rect r, boolean searching) {
		head(place, r, searching);
		int from = r.y + HEAD_H + 4, to = r.y + r.h - 5;
		scroll = clamp(scroll, contentHeight - (to - from));
		contentHeight = scrolled(r, from, to, scroll, "islands/" + section, () -> {
			if (searching) resultsPage();
			else pages.get(section).draw();
		});
	}

	/** The friends, with the open talk in the sheet beside them. */
	private void friendList(Place place, Rect r, boolean searching) {
		head(place, r, searching);
		int from = r.y + HEAD_H + 4, to = r.y + r.h - 5;
		listScroll = clamp(listScroll, listHeight - (to - from));
		listHeight = scrolled(r, from, to, listScroll, "islands/friends", () -> {
			if (searching) resultsPage();
			else chatTab.drawFriends();
		});
	}

	/** The talk with one friend, as tall as it is long: the name stays on top and the field at the foot. */
	private void talkSheet(Rect r, int maxH, boolean beside) {
		String friend = GameChat.open();
		if (friend == null) return;
		x = r.x + PAD;
		colW = r.w - 2 * PAD;
		y = r.y + 9;
		chatTab.talkHead(friend, beside);
		sheetBody(r, maxH, y - 5, TALK_FOOT, null, () -> {
			chatTab.talkMessages(friend);
			// Beside the list of friends the list says it.
			if (!beside) chatTab.error();
		});
		x = r.x + PAD;
		colW = r.w - 2 * PAD;
		y = r.y + r.h - TALK_FOOT;
		chatTab.talkField(friend);
	}

	/** The modules or the game's features, with the search over everything on top. */
	private void list(HudConfig cfg, Place place, Rect r, boolean searching) {
		boolean hud = section == Section.HUD;
		int px = r.x + PAD, pw = r.w - 2 * PAD;
		Txt.Display.draw(g, Lang.tr(place.label()), px, r.y + 14, HEADING, text);
		int on = 0;
		String[] ids = hud ? Features.MODULE_IDS : FEATURES;
		for (String id : ids) if (enabled(cfg, id)) on++;
		String count = Lang.tr("aerion.islands.count").replace("{on}", String.valueOf(on)).replace("{all}", String.valueOf(ids.length));
		Txt.draw(g, count, px + pw - Txt.width(count, SMALL), r.y + 14, SMALL, muted);
		liveSearch(px, r.y + 25, pw);
		int from = r.y + 49, to = listBottom(r);
		if (!searching) from = liveChips(cfg, px, from);
		if (!searching && listSort().equals("groups")) from = groupStrip(r, from);
		if (hud && islandsOverHud()) {
			editHudButton(px, to + 6, pw);
		}
		if (searching) {
			scroll = clamp(scroll, contentHeight - (to - from));
			contentHeight = scrolled(r, from, to, scroll, "islands/find", this::resultsPage);
		} else {
			listScroll = clamp(listScroll, listHeight - (to - from));
			listHeight = scrolled(r, from, to, listScroll, null, () -> liveList(cfg, hud ? hudGroups : gameGroups));
		}
	}

	/**
	 * The list's groups as a row of icons: the one in view is lifted, a click goes to another. The
	 * long lists (almost fifty game features) are a click away instead of a scroll.
	 */
	private int groupStrip(Rect r, int top) {
		int px = r.x + PAD, pw = r.w - 2 * PAD, h = 15, from = top + h + 5;
		if (groupTops.size() < 2) return from;
		String here = null;
		for (var e : groupTops.entrySet()) if (here == null || e.getValue() <= from + 20) here = e.getKey();
		// At the very end the last groups can't come up to the top: the last one is in view.
		if (listScroll > 0 && listScroll >= listHeight - (listBottom(r) - from)) here = new ArrayList<>(groupTops.keySet()).get(groupTops.size() - 1);
		if (jumpTo != null && groupTops.containsKey(jumpTo)) here = jumpTo;
		float step = pw / (float) groupTops.size();
		int i = 0, at = new ArrayList<>(groupTops.keySet()).indexOf(here);
		Draw.rounded(g, px, top, pw, h, 3, tile);
		Draw.rounded(g, Math.round(px + glide("groupAt" + section, at) * step) + 1, top + 1, Math.round(step) - 2, h - 2, 3, picked());
		for (String group : groupTops.keySet()) {
			int bx = Math.round(px + i++ * step), w = Math.round(step);
			boolean over = inside(bx, top, w, h);
			Icons.draw(g, GROUP_ICONS.getOrDefault(group, "layout"), bx + w / 2f - 4.5f, top + 3, 9, group.equals(here) ? accent : over ? text : muted);
			if (over) tip(Lang.tr("aerion.live.group." + group), bx + w / 2, top + h);
			hit(bx, top, w, h, f -> {
				FOLDED.remove(group);
				jumpTo = group;
				jumpedTo = -1;
				eased.put("listJump", (float) listScroll);
			}, false);
		}
		jump(from, listBottom(r));
		return from;
	}

	/** Slides the list to the group picked in the strip, which stays the lifted one until the list is scrolled. */
	private void jump(int from, int to) {
		Integer head = jumpTo == null ? null : groupTops.get(jumpTo);
		if (head == null || jumpedTo >= 0 && jumpedTo != listScroll) {
			jumpTo = null;
			jumpedTo = -1;
			return;
		}
		int goal = clamp(head - (from + 2) + listScroll, listHeight - (to - from));
		listScroll = Math.round(glide("listJump", goal));
		jumpedTo = listScroll;
	}

	/** Where the list ends: over the HUD the button to its layout is under it. */
	private int listBottom(Rect r) {
		return r.y + r.h - (section == Section.HUD && islandsOverHud() ? 32 : 5);
	}

	/** The chosen module's or feature's settings, only as tall as they need to be: the HUD shows under it. */
	private void sheet(HudConfig cfg, Rect r, int maxH, boolean beside) {
		int px = r.x + PAD, pw = r.w - 2 * PAD;
		int headH = detailHead(cfg, detail, px, r.y, pw, 44);
		iconButton(px + pw - 14, r.y + 7, 14, beside ? "close" : "back", () -> {
			detail = null;
			expanded = null;
			capturing = null;
			scroll = 0;
		});
		if (detail == null) return;
		Draw.hline(g, px, r.y + headH, pw, line);
		int from = pinPreview(px, r.y + headH + 6, pw);
		headDesc = true;
		try {
			sheetBody(r, maxH, from, 5, "islands/" + detail, this::inspector);
		} finally {
			headDesc = false;
		}
	}

	/** The sheet's scrolling part from `from` down to `foot` above its end; the sheet grows and shrinks to fit it, up to `maxH`. */
	private void sheetBody(Rect r, int maxH, int from, int foot, String key, Runnable body) {
		// The scroll goes by the height it is growing to, so no bar flashes while it grows.
		int view = Math.min(maxH, Math.max(r.h, sheetWant)) - (from - r.y) - foot;
		scroll = clamp(scroll, contentHeight - view);
		contentHeight = scrolled(r, from, r.y + r.h - foot, scroll, key, body);
		sheetWant = from - r.y + contentHeight + foot;
	}

	private static int clamp(int at, int max) {
		return Math.max(0, Math.min(Math.max(0, max), at));
	}

	/**
	 * Draws a scrolling body in a piece between `from` and `to`, scrolled by `off`, and returns its
	 * height. A new `key` slides the body in a little (null: it moves by itself).
	 */
	private int scrolled(Rect r, int from, int to, int off, String key, Runnable body) {
		viewTop = from;
		viewBottom = to;
		clipping = true;
		g.scissor(r.x + 1, from, r.x + r.w - 1, to);
		x = r.x + PAD;
		colW = r.w - 2 * PAD;
		y = from + 2 - off;
		int start = y;
		if (key != null && !key.equals(pageKey)) {
			pageKey = key;
			pageAt = System.nanoTime();
		}
		float in = key != null && animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
		g.push();
		g.translate((1f - in) * 10f, 0);
		flatCards = true;
		try {
			body.run();
		} finally {
			flatCards = false;
			g.pop();
			g.endScissor();
			clipping = false;
		}
		int height = y - start + 6;
		if (height - off > to - from + 1 || off > 0) bar(r.x + r.w - 5, off, Math.max(0, height - (to - from)), height);
		return height;
	}
}
