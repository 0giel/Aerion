package pl.aerion.mod.title;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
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
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Motion;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;

/**
 * Aerion's layouts of the title screen (menus feature, `title`): {@link CardsLayout} and {@link CenterLayout};
 * "classic" leaves the game's own. Each adds what was played last ({@link RecentPlay}) to the game's buttons.
 *
 * The game's buttons stay the game's: a layout only moves them, and {@link TitleParts} draws them, so they do
 * what they always did, also those other mods put among them.
 */
public abstract class TitleMenu {
	/** What a widget is here, for its drawing: a card with a picture, "Continue" in one line, a button with an icon. */
	enum Kind { CARD, CONTINUE, BUTTON }

	/** A widget's part in the layout, and how far the pointer's light on it has come. */
	static final class Part {
		final Kind kind;
		final String icon;
		final TitleMenu menu;
		final int slot;
		/** Room kept at the button's right end for the icons the game draws there. */
		int badges;
		float lit;
		long last;

		Part(Kind kind, String icon, TitleMenu menu, int slot) {
			this.kind = kind;
			this.icon = icon;
			this.menu = menu;
			this.slot = slot;
		}
	}

	private record Placed(AbstractWidget widget, int x, int y) {}

	static final int ICON = 20, GAP = 4;
	/** From one of the game's icons on the Realms button to the next. */
	private static final int REALMS_ICON = 16;
	/** Under these the game's own layout stays, as in the demo. */
	private static final int MIN_W = 300, MIN_H = 225;
	private static final float ARRIVE_S = 0.5f, ARRIVE_FROM = 18;

	/** Which widgets are in a layout, as long as their screen lives. */
	private static final Map<AbstractWidget, Part> PARTS = new WeakHashMap<>();
	/** The screen a layout has arrived on: once each, not again after every settings page. */
	private static WeakReference<Screen> arrivedOn = new WeakReference<>(null);
	private static WeakReference<TitleMenu> latest = new WeakReference<>(null);

	private final Screen screen;
	final int width, height;
	private final List<Button> slots = new ArrayList<>();
	/** The game's buttons by what they are; `others` are of other mods. */
	AbstractWidget single, multi, realms, mods, settings;
	final List<AbstractWidget> others = new ArrayList<>(), icons = new ArrayList<>();
	private final Set<AbstractWidget> known = new HashSet<>();
	private final List<Placed> placed = new ArrayList<>();
	private List<RecentPlay.Entry> shown = List.of();
	/** A player without a world yet: the first slot makes one. */
	boolean fresh;
	private boolean laidOut;
	private final boolean arrives;
	private long arriveFrom;
	private int[] realmsScreen;

	TitleMenu(Screen screen, int width, int height, int slotCount, Kind slotKind) {
		this.screen = screen;
		this.width = width;
		this.height = height;
		arrives = arrivedOn.get() != screen;
		for (int i = 0; i < slotCount; i++) {
			int slot = i;
			Button b = Button.builder(Component.empty(), p -> open(slot)).bounds(0, 0, ICON, ICON).build();
			Game.setVisible(b, false);
			slots.add(b);
			known.add(b);
			PARTS.put(b, new Part(slotKind, "play", this, i));
		}
		if (recentOn()) RecentPlay.refresh();
	}

	/** The layout picked: "cards", "center" or "classic". */
	public static String layout() {
		String l = HudConfig.opt(AerionClient.feature("menus"), "title", "cards");
		return l.equals("center") || l.equals("classic") ? l : "cards";
	}

	/** The layout for this title screen, or null for the game's own. */
	public static TitleMenu of(Screen screen, int width, int height) {
		if (width < MIN_W || height < MIN_H || Minecraft.getInstance().isDemo()) return null;
		TitleMenu menu = switch (layout()) {
			case "classic" -> null;
			case "center" -> new CenterLayout(screen, width, height);
			default -> new CardsLayout(screen, width, height);
		};
		if (menu != null) latest = new WeakReference<>(menu);
		return menu;
	}

	private static boolean recentOn() {
		return !"0".equals(HudConfig.opt(AerionClient.feature("menus"), "recent", "1"));
	}

	private void open(int slot) {
		if (slot < shown.size()) RecentPlay.open(shown.get(slot), screen);
		else Game.setScreen(new SelectWorldScreen(screen));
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

	/** Where the player's part of the screen begins, at the right. */
	public abstract int playerFrom();

	/** The game's icons stand left of the Realms button instead of on it (no room for both there). */
	boolean realmsIconsBeside() {
		return false;
	}

	/** Puts every widget in its place with {@link #place}. */
	abstract void layOut();

	/** What is drawn under the buttons. */
	abstract void paint(Gfx g, float alpha);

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
	 * Finds what stands in the game's column in the middle. Again on every frame, for only what is
	 * new: other mods add their buttons after the screen is made.
	 */
	private boolean collect(List<? extends GuiEventListener> children) {
		boolean found = false;
		for (GuiEventListener child : children) {
			if (!(child instanceof AbstractWidget b) || !Game.visible(b) || !known.add(b)) continue;
			// Not the corners, nor the version and copyright lines along the bottom edge.
			if (Math.abs(b.getX() + b.getWidth() / 2 - width / 2) > 150 || b.getY() < 30 || b.getY() >= height - 20) continue;
			found = true;
			if (b.getWidth() <= 24) {
				icons.add(b);
				continue;
			}
			String label = b.getMessage().getString(), icon = "navMods";
			if (label.equals(text("menu.singleplayer"))) {
				single = b;
				icon = "minimap";
			} else if (label.equals(text("menu.multiplayer"))) {
				multi = b;
				icon = "server";
			} else if (label.equals(text("menu.online"))) {
				realms = b;
				// That alone is enough beside the others, and fits.
				b.setMessage(Component.literal("Realms"));
				icon = "cloud";
			} else if (label.equals(text("menu.options")) || label.equals(Lang.tr("aerion.menu.settings"))) {
				settings = b;
				icon = "settings";
			} else if (label.equals(Lang.tr("aerion.menu.mods"))) mods = b;
			else others.add(b);
			PARTS.put(b, new Part(Kind.BUTTON, icon, this, 0));
		}
		return found;
	}

	/** Those of the buttons that are there, in this order. */
	static List<AbstractWidget> there(AbstractWidget... buttons) {
		List<AbstractWidget> out = new ArrayList<>();
		for (AbstractWidget b : buttons) if (b != null) out.add(b);
		return out;
	}

	void place(AbstractWidget b, int x, int y, int w, int h) {
		b.setWidth(w);
		b.setHeight(h);
		placed.add(new Placed(b, x, y));
		// The game has the news and invitations at the button's right end, 100 right of the middle and 98
		// under a quarter of the height: the size of a screen on which that would be here.
		int right = realmsIconsBeside() ? x : x + w;
		if (b == realms) realmsScreen = new int[] {2 * (right - 100), 4 * (y - 96 + (h - 20) / 2)};
	}

	/** How many slots there is something for. */
	int filled() {
		return fresh ? 1 : Math.min(shown.size(), slots.size());
	}

	void placeSlot(int slot, int x, int y, int w, int h) {
		Button b = slots.get(slot);
		Game.setVisible(b, true);
		RecentPlay.Entry e = entry(slot);
		b.setMessage(Component.literal(e == null ? Lang.tr("aerion.title.first") : slot == 0 ? Lang.tr("aerion.title.continue") + ": " + TitleParts.name(e) : TitleParts.name(e)));
		place(b, x, y, w, h);
	}

	/** Buttons next to each other over a whole width, each as wide as the others. */
	void row(List<AbstractWidget> buttons, int x, int y, int w, int h) {
		int n = buttons.size();
		for (int i = 0; i < n; i++) {
			int from = x + i * (w + GAP) / n;
			place(buttons.get(i), from, y, x + (i + 1) * (w + GAP) / n - GAP - from, h);
		}
	}

	// --- each frame -----------------------------------------------------------------------------

	/** Draws the layout under its buttons; `alpha` is the game's fade of the whole screen. */
	public void draw(Gfx g, List<? extends GuiEventListener> children, float alpha) {
		boolean changed = collect(children);
		List<RecentPlay.Entry> now = recentOn() ? RecentPlay.entries() : List.of();
		boolean none = recentOn() && RecentPlay.ready() && now.isEmpty();
		if (now != shown || none != fresh) {
			shown = now;
			fresh = none;
			changed = true;
		}
		if (changed || !laidOut) {
			placed.clear();
			for (Button b : slots) Game.setVisible(b, false);
			layOut();
			laidOut = true;
		}
		int off = Math.round(arriving(alpha));
		for (Placed p : placed) {
			p.widget.setX(p.x);
			p.widget.setY(p.y + off);
		}
		for (Button b : slots) b.setAlpha(alpha);
		if (alpha > 0.02f) paint(g, alpha);
	}

	/** How far under its place everything still is: it comes up once the game's fade lets it be seen. */
	private float arriving(float alpha) {
		if (!arrives || !Motion.on() || alpha <= 0.02f) return 0f;
		long now = System.nanoTime();
		if (arriveFrom == 0) {
			arriveFrom = now;
			arrivedOn = new WeakReference<>(screen);
		}
		return (1f - Motion.spring(Math.min(1f, (now - arriveFrom) / 1e9f / ARRIVE_S))) * ARRIVE_FROM;
	}

	/** The game draws this many icons on the Realms button: it gets wider by their room. */
	public static void realmsIcons(Screen screen, int count) {
		TitleMenu m = latest.get();
		Part part = m == null || m.screen != screen || m.realms == null || m.realmsIconsBeside() ? null : part(m.realms);
		int room = count * REALMS_ICON;
		if (part == null || part.badges == room) return;
		part.badges = room;
		m.laidOut = false;
	}

	/**
	 * The size of a screen on which the game would put the Realms button's icons (news, invitations)
	 * where that button is on this one: the same array until that changes, null without a layout.
	 */
	public static int[] realmsScreen(Screen screen) {
		TitleMenu m = latest.get();
		return m == null || m.screen != screen ? null : m.realmsScreen;
	}
}
