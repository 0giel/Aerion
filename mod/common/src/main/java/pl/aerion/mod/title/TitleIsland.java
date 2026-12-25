package pl.aerion.mod.title;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Motion;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.hud.MenuColors;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;
import pl.aerion.mod.platform.Textures;

/**
 * The title screen in the islands layout (menus feature, `title`): one piece at the left edge, as the
 * Aerion menu's in a world, with the logo, "Continue" (the world or server played last, a click away), the
 * ones before it, and the game's own buttons; the rest of the screen is left to the background and the player.
 *
 * The game's buttons stay the game's: they are only moved here and drawn as rows ({@link IslandParts}),
 * so they do what they always did, also those other mods put in the column.
 */
public final class TitleIsland {
	/** What a widget on the island is, for its drawing. */
	enum Kind { CONTINUE, RECENT, ROW }

	record Part(Kind kind, String icon, TitleIsland island, int slot) {}

	/** The space the island takes, from the screen's corner; the bottom stays clear of the version line. */
	static final int EDGE = 8, BOTTOM = 14, PAD = 8;
	private static final int MIN_W = 150, MAX_W = 196, MIN_SCREEN_W = 300, MIN_SCREEN_H = 225;
	private static final int ROW = 20, GAP = 3, CONTINUE = 36, RECENT = 20, HEADING = 13, SPLASH = 13, ICON = 20;
	private static final int SLOTS = 4;
	private static final float SLIDE_S = 0.55f;

	/** Which widgets are on an island, as long as their screen lives. */
	private static final Map<AbstractWidget, Part> PARTS = new WeakHashMap<>();
	/** The screen the island has slid in on: once each, not again after every settings page. */
	private static java.lang.ref.WeakReference<Screen> arrivedOn = new java.lang.ref.WeakReference<>(null);

	private static java.lang.ref.WeakReference<TitleIsland> latest = new java.lang.ref.WeakReference<>(null);

	private record Placed(AbstractWidget widget, int x, int y) {}

	private final Screen screen;
	private final int width, height;
	final int x = EDGE, y = EDGE, w, h;
	private final List<Button> slots = new ArrayList<>();
	private final List<AbstractWidget> rows = new ArrayList<>(), icons = new ArrayList<>();
	private AbstractWidget settings;
	private final Set<AbstractWidget> known = new HashSet<>();
	private final List<Placed> placed = new ArrayList<>();
	private List<RecentPlay.Entry> shown = List.of();
	private boolean laidOut;
	private int logoH, splashY, headingY, footY;
	private final boolean slides;
	private long slideFrom;
	private int[] realms;

	private TitleIsland(Screen screen, int width, int height) {
		this.screen = screen;
		this.width = width;
		this.height = height;
		w = widthFor(width);
		h = height - EDGE - BOTTOM;
		slides = arrivedOn.get() != screen;
		for (int i = 0; i < SLOTS; i++) {
			int slot = i;
			Button b = Button.builder(Component.empty(), p -> {
				if (slot < shown.size()) RecentPlay.open(shown.get(slot), screen);
			}).bounds(x + PAD, y, w - 2 * PAD, i == 0 ? CONTINUE : RECENT).build();
			Game.setVisible(b, false);
			slots.add(b);
			known.add(b);
			PARTS.put(b, new Part(i == 0 ? Kind.CONTINUE : Kind.RECENT, "play", this, i));
		}
		if (recentOn()) RecentPlay.refresh();
	}

	static int widthFor(int screenW) {
		return Math.max(MIN_W, Math.min(MAX_W, screenW * 27 / 100));
	}

	/** The island for this title screen, or null: another layout is picked, or there is no room for it. */
	public static TitleIsland of(Screen screen, int width, int height) {
		if (width < MIN_SCREEN_W || height < MIN_SCREEN_H || Minecraft.getInstance().isDemo()) return null;
		if (!"islands".equals(HudConfig.opt(AerionClient.feature("menus"), "title", "islands"))) return null;
		TitleIsland island = new TitleIsland(screen, width, height);
		latest = new java.lang.ref.WeakReference<>(island);
		return island;
	}

	private static boolean recentOn() {
		return HudConfig.flag(AerionClient.feature("menus"), "recent", true) || AerionClient.feature("menus") == null;
	}

	/** The buttons this adds to the screen's own. */
	public List<Button> buttons() {
		return slots;
	}

	/** A widget Aerion puts elsewhere on the screen itself. */
	public <T extends AbstractWidget> T leave(T widget) {
		known.add(widget);
		return widget;
	}

	/** Where the rest of the screen begins. */
	public int right() {
		return x + w;
	}

	static Part part(AbstractWidget b) {
		return PARTS.get(b);
	}

	RecentPlay.Entry entry(int slot) {
		return slot < shown.size() ? shown.get(slot) : null;
	}

	// --- places ---------------------------------------------------------------------------------

	private static String text(String key) {
		return Component.translatable(key).getString();
	}

	/**
	 * Sorts what stands in the game's column in the middle into rows and small icons. Again on every
	 * frame, for only what is new: other mods add their buttons after the screen is made.
	 */
	private boolean collect(List<? extends GuiEventListener> children) {
		boolean found = false;
		for (GuiEventListener child : children) {
			if (!(child instanceof AbstractWidget b) || !Game.visible(b) || known.contains(b)) continue;
			known.add(b);
			// Not the corners, nor the version and copyright lines along the bottom edge.
			if (Math.abs(b.getX() + b.getWidth() / 2 - width / 2) > 150 || b.getY() < 30 || b.getY() >= height - 20) continue;
			found = true;
			if (b.getWidth() <= 24) {
				icons.add(b);
				continue;
			}
			String label = b.getMessage().getString();
			String icon = "navMods";
			if (label.equals(text("menu.singleplayer"))) icon = "minimap";
			else if (label.equals(text("menu.multiplayer"))) icon = "server";
			else if (label.equals(text("menu.online"))) icon = "cloud";
			else if (label.equals(text("menu.options")) || label.equals(Lang.tr("aerion.menu.settings"))) icon = "settings";
			PARTS.put(b, new Part(Kind.ROW, icon, this, 0));
			if (icon.equals("settings")) settings = b;
			else rows.add(b);
		}
		return found;
	}

	private void place(AbstractWidget b, int bx, int by, int bw, int bh) {
		b.setWidth(bw);
		b.setHeight(bh);
		placed.add(new Placed(b, bx, by));
	}

	/** From the top: logo, splash, Continue, the game's rows, what was played before; at the foot settings and small icons. */
	private void layOut() {
		placed.clear();
		int left = x + PAD, inner = w - 2 * PAD, end = y + h - PAD;
		int perRow = Math.max(1, (inner + 4) / (ICON + 4)), iconRows = (icons.size() + perRow - 1) / perRow;
		boolean splash = !Minecraft.getInstance().options.hideSplashTexts().get();
		logoH = Math.min(34, (inner - 6) * 144 / 640);
		boolean resume = !shown.isEmpty();
		int foot = (settings != null ? ROW + GAP : 0) + iconRows * (ICON + 4);
		int need = 2 * PAD + logoH + 6 + (resume ? CONTINUE + 6 : 0) + rows.size() * (ROW + GAP) + foot;
		// A low window goes without the splash, then with lower rows.
		boolean splashFits = splash && need + SPLASH <= h;
		if (splashFits) need += SPLASH;
		int row = ROW;
		while (row > 15 && need > h) {
			row--;
			need -= rows.size() + (settings != null ? 1 : 0);
		}
		int at = y + PAD + logoH + 4;
		splashY = splashFits ? at + 4 : -1;
		at += (splashFits ? SPLASH : 0) + 2;
		if (resume) {
			place(slots.get(0), left, at, inner, CONTINUE);
			at += CONTINUE + 6;
		}
		for (AbstractWidget b : rows) {
			place(b, left, at, inner, row);
			at += row + GAP;
		}
		// What is left between them and the foot takes the ones played before.
		int older = Math.max(0, Math.min(Math.min(shown.size(), SLOTS) - 1, (h - need - HEADING - 6) / (RECENT + GAP)));
		headingY = older > 0 ? at + 4 + HEADING / 2 : -1;
		at += older > 0 ? HEADING + 4 : 0;
		for (int i = 1; i <= older; i++) {
			place(slots.get(i), left, at, inner, RECENT);
			at += RECENT + GAP;
		}
		for (int i = 0; i < SLOTS; i++) {
			boolean on = i == 0 ? resume : i <= older;
			Game.setVisible(slots.get(i), on);
			slots.get(i).setMessage(Component.literal(!on ? "" : i == 0 ? Lang.tr("aerion.title.continue") + ": " + IslandParts.name(shown.get(0)) : IslandParts.name(shown.get(i))));
		}
		int iy = end - iconRows * (ICON + 4) + 4;
		footY = iy - 4;
		if (settings != null) {
			footY = iy - 4 - row;
			place(settings, left, footY, inner, row);
		}
		for (int i = 0; i < icons.size(); i++) {
			int line = i / perRow, count = Math.min(perRow, icons.size() - line * perRow);
			int from = left + (inner - count * (ICON + 4) + 4) / 2;
			place(icons.get(i), from + i % perRow * (ICON + 4), iy + line * (ICON + 4), icons.get(i).getWidth(), icons.get(i).getHeight());
		}
		realms = null;
		for (AbstractWidget b : rows) {
			// The game has them right of the middle by 100 and 98 under a quarter of the height.
			if (part(b).icon.equals("cloud")) realms = new int[] {2 * (left + inner - 100), 4 * (placedY(b) - 96)};
		}
		laidOut = true;
	}

	private int placedY(AbstractWidget b) {
		for (Placed p : placed) if (p.widget == b) return p.y;
		return 0;
	}

	// --- each frame -----------------------------------------------------------------------------

	/** Draws the island under its buttons; `alpha` is the game's fade of the whole screen. */
	public void draw(Gfx g, List<? extends GuiEventListener> children, float alpha) {
		boolean changed = collect(children);
		List<RecentPlay.Entry> now = recentOn() ? RecentPlay.entries() : List.of();
		if (now != shown) {
			shown = now;
			changed = true;
		}
		if (changed || !laidOut) layOut();
		float off = slide(alpha);
		for (Placed p : placed) {
			p.widget.setX(p.x + Math.round(off));
			p.widget.setY(p.y);
		}
		for (int i = 0; i < SLOTS; i++) slots.get(i).setAlpha(alpha);
		if (alpha <= 0.02f) return;
		MenuColors c = MenuColors.now(AerionClient.theme());
		g.push();
		g.translate(Math.round(off), 0);
		IslandParts.panel(g, c, x, y, w, h, alpha);
		if (headingY >= 0) IslandParts.heading(g, c, Lang.tr("aerion.title.before"), x + PAD, headingY, w - 2 * PAD, alpha);
		if (settings != null) IslandParts.divider(g, c, x + PAD, footY - 5, w - 2 * PAD, alpha);
		g.pop();
		int logoW = Math.round(logoH * 640f / 144f);
		TitleHead.put(x + (w - logoW) / 2 + Math.round(off), y + PAD, logoW, logoH, x + w / 2 + Math.round(off), splashY, w - 2 * PAD);
	}

	/** How far left of its place the island still is: it comes in from the edge once the game's fade lets it be seen. */
	private float slide(float alpha) {
		if (!slides || !Motion.on()) return 0f;
		long now = System.nanoTime();
		if (alpha <= 0.02f) return -(w + EDGE);
		if (slideFrom == 0) {
			slideFrom = now;
			arrivedOn = new java.lang.ref.WeakReference<>(screen);
		}
		float t = Math.min(1f, (now - slideFrom) / 1e9f / SLIDE_S);
		return -(1f - Motion.spring(t)) * (w + EDGE);
	}

	/**
	 * The size of a screen on which the game would put the Realms button's icons (news, invitations) where
	 * the button is on this screen's island: the same array until that changes, null without one.
	 */
	public static int[] realmsScreen(Screen screen) {
		TitleIsland i = latest.get();
		return i == null || i.screen != screen ? null : i.realms;
	}

	// --- pictures -------------------------------------------------------------------------------

	private static final Map<int[], Identifier> PICTURES = new HashMap<>();
	private static int made;

	/** The entry's picture as a texture; those no longer on the list are let go of. */
	static Identifier picture(RecentPlay.Entry e) {
		if (e.picture() == null) return null;
		Identifier id = PICTURES.get(e.picture());
		if (id != null) return id;
		Set<int[]> used = new HashSet<>();
		for (RecentPlay.Entry o : RecentPlay.entries()) if (o.picture() != null) used.add(o.picture());
		PICTURES.entrySet().removeIf(old -> {
			if (used.contains(old.getKey())) return false;
			Textures.release(old.getValue());
			return true;
		});
		id = Identifier.fromNamespaceAndPath("aerion", "recent/" + made++);
		Textures.registerSmooth(id, RecentPlay.PICTURE, RecentPlay.PICTURE, e.picture());
		PICTURES.put(e.picture(), id);
		return id;
	}
}
