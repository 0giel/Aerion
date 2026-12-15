package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.joml.Vector2i;
import org.joml.Vector2ic;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Lang;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Gfx;
import pl.aerion.mod.platform.Textures;

/**
 * More in item tooltips: durability as numbers (the game shows it only with F3+H), a filled
 * map's picture, and the pages of a book, turned with the mouse wheel.
 */
public final class Tooltips {
	private Tooltips() {}

	/** The map picture's side in the tooltip, in GUI units (the map is 128 pixels). */
	public static final int MAP_SIZE = 72;
	private static final Identifier MAP_TEXTURE = Identifier.fromNamespaceAndPath("aerion", "tooltip_map");
	private static final int BOOK_WIDTH = 34;
	private static final int[] PIXELS = new int[128 * 128];
	private static MapItemSavedData shownMap;
	private static long shownAt;

	/** A filled map to draw in a tooltip. */
	public record MapImage(MapItemSavedData data) implements TooltipComponent {}

	private static boolean flag(String key) {
		JsonObject f = AerionClient.feature("tooltips");
		return HudConfig.enabled(f, true) && HudConfig.flag(f, key, true);
	}

	// --- tooltips taller than the screen: start at the top, the mouse wheel moves them -----------

	/** Where the top of a tall tooltip sits; how far it is scrolled; how far it can go. */
	private static final int TOP = 4, STEP = 20;
	private static int scroll, overflow, mouseX = Integer.MIN_VALUE, mouseY;
	private static long tallAt;

	/**
	 * The game puts a tall tooltip's bottom on the screen's edge, so its top (the item's name) is
	 * cut off. Here it starts at the top and the wheel scrolls it; a new spot under the mouse starts
	 * from the top again.
	 */
	public static Vector2ic place(Vector2ic at, int x, int y, int h) {
		placedAt = System.currentTimeMillis();
		if (at == null || at.y() >= TOP || !flag("scroll")) return at;
		if (x != mouseX || y != mouseY) {
			mouseX = x;
			mouseY = y;
			scroll = 0;
		}
		overflow = TOP - at.y();
		scroll = Math.max(0, Math.min(overflow, scroll));
		tallAt = System.currentTimeMillis();
		return new Vector2i(at.x(), TOP - scroll);
	}

	/** The book in the tooltip: what it is, the page shown, how many there are, and when it was drawn. */
	private static Object book;
	private static int page, pages;
	private static long bookAt, placedAt;

	/** The mouse wheel over a book turns its pages; over a tall tooltip it scrolls it (then true). */
	public static boolean scrolled(double amount) {
		long now = System.currentTimeMillis();
		if (amount != 0 && pages > 1 && now - bookAt < 150 && now - placedAt < 150 && flag("bookPages")) {
			page = Math.max(0, Math.min(pages - 1, page + (amount < 0 ? 1 : -1)));
			scroll = 0;
			return true;
		}
		if (amount == 0 || System.currentTimeMillis() - tallAt > 150 || !flag("scroll")) return false;
		scroll = Math.max(0, Math.min(overflow, scroll + (amount < 0 ? STEP : -STEP)));
		return true;
	}

	/** Lines added at the end of an item's tooltip. */
	public static void lines(ItemStack stack, TooltipFlag flag, List<Component> lines) {
		if (stack.isEmpty() || lines == null) return;
		try {
			if (flag("durability") && stack.isDamageableItem() && !flag.isAdvanced()) {
				int max = stack.getMaxDamage(), left = max - stack.getDamageValue();
				float share = max > 0 ? left / (float) max : 1f;
				ChatFormatting color = share > 0.5f ? ChatFormatting.GREEN : share > 0.2f ? ChatFormatting.YELLOW : ChatFormatting.RED;
				lines.add(Component.literal(Lang.tr("aerion.tooltip.durability") + ": ").withStyle(ChatFormatting.GRAY)
						.append(Component.literal(left + " / " + max).withStyle(color)));
			}
			if (flag("books")) book(stack, lines);
		} catch (RuntimeException e) {
			// An item with odd data: the game's own tooltip is enough.
		}
	}

	private static void book(ItemStack stack, List<Component> lines) {
		boolean filtered = Minecraft.getInstance().isTextFilteringEnabled();
		WrittenBookContent written = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
		WritableBookContent writable = stack.get(DataComponents.WRITABLE_BOOK_CONTENT);
		Object content = written != null && !written.pages().isEmpty() ? written : writable != null && !writable.pages().isEmpty() ? writable : null;
		if (content == null) return;
		if (!content.equals(book)) {
			book = content;
			page = 0;
		}
		pages = content == written ? written.pages().size() : writable.pages().size();
		page = Math.min(page, pages - 1);
		bookAt = System.currentTimeMillis();
		String text = content == written ? written.getPages(filtered).get(page).getString() : writable.pages().get(page).get(filtered);
		int most = HudConfig.number(AerionClient.feature("tooltips"), "bookLines", 14, 3, 14);
		List<String> rows = wrap(text.strip(), most);
		for (int i = 0; i < Math.min(most, rows.size()); i++) {
			String row = rows.get(i) + (i == most - 1 && rows.size() > most ? "…" : "");
			lines.add(Component.literal(row).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
		}
		if (pages < 2) return;
		lines.add(Component.literal(Lang.tr(flag("bookPages") ? "aerion.tooltip.page" : "aerion.tooltip.pages").replace("{p}", String.valueOf(page + 1)).replace("{n}", String.valueOf(pages)))
				.withStyle(ChatFormatting.DARK_GRAY));
	}

	private static List<String> wrap(String text, int most) {
		List<String> rows = new ArrayList<>();
		for (String paragraph : text.split("\n")) {
			StringBuilder row = new StringBuilder();
			for (String word : paragraph.split(" ")) {
				if (row.length() > 0 && row.length() + 1 + word.length() > BOOK_WIDTH) {
					rows.add(row.toString());
					row.setLength(0);
				}
				if (row.length() > 0) row.append(' ');
				row.append(word.length() > BOOK_WIDTH ? word.substring(0, BOOK_WIDTH) : word);
			}
			if (row.length() > 0) rows.add(row.toString());
			if (rows.size() > most) break;
		}
		return rows;
	}

	/** A filled map's picture for its tooltip, when the game knows the map. */
	public static Optional<TooltipComponent> image(ItemStack stack) {
		if (stack.isEmpty() || !stack.has(DataComponents.MAP_ID) || !flag("maps")) return Optional.empty();
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return Optional.empty();
		MapItemSavedData data = MapItem.getSavedData(stack, mc.level);
		return data == null ? Optional.empty() : Optional.of(new MapImage(data));
	}

	/** Draws the map; its picture is refreshed at most twice a second (one texture, reused). */
	public static void drawMap(Gfx g, MapImage map, int x, int y) {
		long now = System.currentTimeMillis();
		if (map.data() != shownMap || now - shownAt > 500) {
			byte[] colors = map.data().colors;
			for (int i = 0; i < PIXELS.length && i < colors.length; i++) PIXELS[i] = MapColor.getColorFromPackedId(colors[i] & 0xFF);
			Textures.update(MAP_TEXTURE, 128, 128, PIXELS);
			shownMap = map.data();
			shownAt = now;
		}
		g.fill(x - 1, y - 1, x + MAP_SIZE + 1, y + MAP_SIZE + 1, 0xFF6B5A3E);
		g.texture(MAP_TEXTURE, x, y, MAP_SIZE, MAP_SIZE, 128, 128, 0xFFFFFFFF);
	}
}
