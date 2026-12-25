package pl.aerion.mod.title;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Logo;
import pl.aerion.mod.MenuLook;
import pl.aerion.mod.platform.Gfx;

/**
 * The title screen like a console's: what was played last as cards with pictures, the newest one large, and
 * all the buttons in a row under them. The logo is small in the corner; the background is seen whole.
 */
final class CardsLayout extends TitleMenu {
	private static final int CARDS = 5, CARD_GAP = 8, LOW = 300;

	private final boolean low;
	private final int margin, logoY, logoH;
	private int cardsTop = -1;

	CardsLayout(Screen screen, int width, int height) {
		super(screen, width, height, CARDS, Kind.CARD);
		low = height < LOW;
		margin = width < 600 ? 12 : 28;
		logoY = low ? 9 : 15;
		logoH = low ? 24 : 31;
	}

	@Override
	public int playerFrom() {
		return width - 4 - Math.max(98, Math.min(190, width * 22 / 100));
	}

	/** The row's lines: as many buttons in each as fit, at the width their text needs. */
	private List<List<AbstractWidget>> lines(List<AbstractWidget> bar, int room) {
		List<List<AbstractWidget>> lines = new ArrayList<>();
		int used = room + 1;
		for (AbstractWidget b : bar) {
			int w = natural(b);
			if (used + w > room) {
				lines.add(new ArrayList<>());
				used = 0;
			}
			lines.get(lines.size() - 1).add(b);
			used += w + GAP;
		}
		if (lines.size() > 1) balance(lines.get(lines.size() - 2), lines.get(lines.size() - 1), room);
		return lines;
	}

	/** Moves buttons down while the last line has far fewer: neither icons alone nor one button all along it. */
	private void balance(List<AbstractWidget> above, List<AbstractWidget> last, int room) {
		int used = 0;
		for (AbstractWidget b : last) used += natural(b) + GAP;
		while (named(last) + 1 < named(above)) {
			AbstractWidget b = above.get(above.size() - 1);
			used += natural(b) + GAP;
			if (used - GAP > room) return;
			above.remove(b);
			last.add(0, b);
		}
	}

	private long named(List<AbstractWidget> line) {
		return line.stream().filter(b -> !icons.contains(b)).count();
	}

	private int natural(AbstractWidget b) {
		return icons.contains(b) ? ICON : TitleParts.buttonWidth(b);
	}

	@Override
	void layOut() {
		int room = (MenuLook.player() ? playerFrom() - 4 : width - margin) - margin;
		List<AbstractWidget> bar = there(single, multi, realms, mods);
		bar.addAll(others);
		if (settings != null) bar.add(settings);
		bar.addAll(icons);
		int barH = low ? 20 : 22, bottom = height - Math.max(19, height * 17 / 100);
		List<List<AbstractWidget>> lines = lines(bar, room);
		int y = bottom - lines.size() * (barH + GAP) + GAP, barTop = y;
		for (List<AbstractWidget> line : lines) {
			int spare = room + GAP, wide = 0;
			for (AbstractWidget b : line) {
				spare -= natural(b) + GAP;
				if (!icons.contains(b)) wide++;
			}
			// More lines than one end level: their buttons share what is left.
			if (lines.size() == 1) spare = 0;
			int x = margin;
			for (AbstractWidget b : line) {
				int w = natural(b);
				if (!icons.contains(b) && wide > 0) {
					int more = spare / wide--;
					spare -= more;
					w += more;
				}
				place(b, x, y + (icons.contains(b) ? (barH - ICON) / 2 : 0), w, icons.contains(b) ? ICON : barH);
				x += w + GAP;
			}
			y += barH + GAP;
		}
		cards(barTop - (low ? 8 : 12), room);
	}

	private void cards(int bottom, int room) {
		cardsTop = -1;
		int count = filled();
		if (count == 0) return;
		int free = bottom - (logoY + logoH + 30);
		int bigH = Math.min(free, Math.max(80, Math.min(150, height * 31 / 100))), bigW = Math.min(room, bigH * 16 / 10);
		int h = bigH * 85 / 100, w = h * 122 / 100;
		// One more when it nearly fits: they get a little narrower.
		int more = Math.min(count - 1, (int) ((room - bigW) / (float) (w + CARD_GAP) + 0.2f));
		if (more > 0) w = Math.min(w, (room - bigW) / more - CARD_GAP);
		cardsTop = bottom - bigH;
		placeSlot(0, margin, cardsTop, bigW, bigH);
		for (int i = 1; i <= more; i++) placeSlot(i, margin + bigW + CARD_GAP + (i - 1) * (w + CARD_GAP), bottom - h, w, h);
	}

	@Override
	void paint(Gfx g, float alpha) {
		// Darker towards the bottom, where the text is.
		g.gradient(0, height * 3 / 10, width, height, 0, Math.round(0xD8 * alpha) << 24);
		if (cardsTop >= 0) TitleParts.heading(g, Lang.tr(fresh ? "aerion.title.start" : "aerion.title.continue"), margin, cardsTop - 9, alpha);
		int logoW = Logo.width(logoH);
		boolean splash = !Minecraft.getInstance().options.hideSplashTexts().get() && (cardsTop < 0 || cardsTop - 18 > logoY + logoH + 12);
		TitleHead.put(margin, logoY, logoW, logoH, margin + logoW / 2, splash ? logoY + logoH + 8 : -1, 170);
	}
}
