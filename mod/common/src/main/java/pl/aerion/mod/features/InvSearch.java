package pl.aerion.mod.features;

import java.text.Normalizer;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;

/**
 * A search box above chests and the inventory (not the creative one, which has its own): what
 * matches the text lights up, the rest is dimmed. Click the box or press Ctrl+F to type; Enter or
 * Esc ends typing. Looks only: no clicks are sent to the server.
 */
public final class InvSearch {
	private InvSearch() {}

	private static final int W = 100, H = 12;
	/**
	 * What a key does here; the version mixins turn their game's key codes into these (26.3 and
	 * 1.21.11 number keys differently).
	 */
	public static final int OTHER = 0, END = 1, BACK = 2, CLEAR = 3, FOCUS = 4;
	private static String query = "";
	private static boolean focused;
	private static Object lastScreen;
	private static String normalized = "";
	private static final Pattern MARKS = Pattern.compile("\\p{M}+");
	/**
	 * Whether a stack matches the current text, by stack: the slots are drawn every frame and the
	 * names need not be worked out again. Emptied when the text or the screen changes.
	 */
	private static final Map<ItemStack, Boolean> MATCHED = new IdentityHashMap<>();
	/** Where the box was drawn last (screen coordinates), for clicks. */
	private static int boxX, boxY;

	public static boolean on() {
		return HudConfig.enabled(AerionClient.feature("invSearch"), true);
	}

	private static boolean flag(String key, boolean fallback) {
		return HudConfig.flag(AerionClient.feature("invSearch"), key, fallback);
	}

	/** A new screen: typing ends; the text stays only when "remember" is on. */
	private static void track(Object screen) {
		if (screen == lastScreen) return;
		lastScreen = screen;
		focus(false);
		MATCHED.clear();
		if (!flag("remember", true)) set("");
	}

	/** Typing on or off; the game hands typed characters to the screen only while it is on. */
	private static void focus(boolean on) {
		if (focused == on) return;
		focused = on;
		Game.textInput(InvSearch.class, on);
	}

	/** The container screen closed. */
	public static void closed() {
		focus(false);
		MATCHED.clear();
	}

	private static void set(String text) {
		query = text;
		normalized = normalize(text.trim());
		MATCHED.clear();
	}

	private static String normalize(String s) {
		String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
		n = MARKS.matcher(n).replaceAll("");
		return n.replace('ł', 'l');
	}

	private static boolean matches(ItemStack stack) {
		if (stack.isEmpty()) return false;
		if (MATCHED.size() > 1024) MATCHED.clear();
		return MATCHED.computeIfAbsent(stack, InvSearch::matchesNow);
	}

	private static boolean matchesNow(ItemStack stack) {
		if (normalize(stack.getHoverName().getString()).contains(normalized)) return true;
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().replace('_', ' ').contains(normalized);
	}

	/** Over the slots (drawn where the slots are, inside the container's own coordinates). */
	public static void drawSlots(Gfx g, Object screen, List<Slot> slots) {
		track(screen);
		if (normalized.isEmpty()) return;
		Theme t = AerionClient.theme();
		boolean dim = flag("dim", true);
		int shade = Colors.alpha(t.bg, 0xB4);
		int glow = Colors.alpha(t.accent, 0x50);
		for (Slot slot : slots) {
			if (!slot.isActive()) continue;
			if (matches(slot.getItem())) {
				g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, glow);
				Draw.outline(g, slot.x - 1, slot.y - 1, 18, 18, t.accent);
			} else if (dim) {
				g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, shade);
			}
		}
	}

	/** The box, right-aligned above the container (screen coordinates). */
	public static void drawBox(Gfx g, int left, int top, int width) {
		Theme t = AerionClient.theme();
		boxX = left + width - W;
		boxY = Math.max(2, top - H - 3);
		Draw.rounded(g, boxX, boxY, W, H, 3, Colors.alpha(t.surface, 0xE6));
		if (focused) Draw.outline(g, boxX, boxY, W, H, t.accent);
		Icons.draw(g, "search", boxX + 3, boxY + 2, 8, t.textMuted);
		float cy = boxY + H / 2f;
		if (query.isEmpty() && !focused) {
			Txt.draw(g, Lang.tr("aerion.invSearch.placeholder"), boxX + 14, cy, 7f, t.textMuted);
		} else {
			String shown = query;
			while (!shown.isEmpty() && Txt.width(shown, 7f) > W - 26) shown = shown.substring(1);
			Txt.draw(g, shown, boxX + 14, cy, 7f, t.text);
			if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
				int cx = boxX + 14 + Math.round(Txt.width(shown, 7f)) + 1;
				g.fill(cx, boxY + 2, cx + 1, boxY + H - 2, t.text);
			}
		}
		if (!query.isEmpty()) Txt.center(g, "×", boxX + W - 6, cy, 8f, t.textMuted);
	}

	/** A click: true when it was on the box (then the screen doesn't see it). */
	public static boolean clicked(double x, double y) {
		boolean inside = x >= boxX && x < boxX + W && y >= boxY && y < boxY + H;
		if (!inside) {
			focus(false);
			return false;
		}
		if (!query.isEmpty() && x >= boxX + W - 12) set("");
		else focus(true);
		return true;
	}

	/** A key (one of {@link #OTHER} … {@link #FOCUS}): true when the box took it (it takes every key while typing). */
	public static boolean key(int action) {
		if (!focused) {
			if (action != FOCUS) return false;
			focus(true);
			return true;
		}
		switch (action) {
			case END -> focus(false);
			case BACK -> {
				if (!query.isEmpty()) set(query.substring(0, query.offsetByCodePoints(query.length(), -1)));
			}
			case CLEAR -> set("");
			default -> {
			}
		}
		return true;
	}

	/**
	 * A typed character: true when the box took it. One typed with Ctrl held (not AltGr) belongs to
	 * a shortcut such as Ctrl+F, so it is swallowed instead of added.
	 */
	public static boolean typed(int codepoint, boolean shortcut) {
		if (!focused) return false;
		if (shortcut) return true;
		if (query.length() < 40 && Character.isValidCodePoint(codepoint) && !Character.isISOControl(codepoint)) set(query + new String(Character.toChars(codepoint)));
		return true;
	}
}
