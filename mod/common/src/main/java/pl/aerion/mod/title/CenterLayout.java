package pl.aerion.mod.title;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Logo;
import pl.aerion.mod.platform.Gfx;

/**
 * The title screen with its buttons in the middle, as the game has them but closer together: "Continue" on
 * top, single- and multiplayer side by side, the rest smaller under them.
 */
final class CenterLayout extends TitleMenu {
	private static final int SPLASH = 15, CONTINUE = 41, MAIN = 24, SMALL = 21, PER_ROW = 3;

	/** The column's width: the game's own font needs more room than Aerion's. */
	private final int columnW = AerionClient.buttons() == null ? 236 : 200;
	private int logoY, logoH, splashY;

	CenterLayout(Screen screen, int width, int height) {
		super(screen, width, height, 1, Kind.CONTINUE);
	}

	@Override
	public int playerFrom() {
		return width / 2 + columnW / 2 + 6;
	}

	/** Realms is the first of its row, with nothing left of it. */
	@Override
	boolean realmsIconsBeside() {
		return true;
	}

	@Override
	void layOut() {
		List<AbstractWidget> main = there(single, multi), rest = there(realms, mods);
		rest.addAll(others);
		if (settings != null) rest.add(settings);
		int restRows = (rest.size() + PER_ROW - 1) / PER_ROW, perIcons = (columnW + GAP) / (ICON + GAP), iconRows = (icons.size() + perIcons - 1) / perIcons;
		boolean splash = !Minecraft.getInstance().options.hideSplashTexts().get();
		int buttons = (filled() > 0 ? CONTINUE + 6 : 0) + (main.isEmpty() ? 0 : MAIN + GAP) + restRows * (SMALL + GAP) + iconRows * (ICON + GAP) + 2;
		// The logo stays clear of the corner's buttons in a narrow window.
		int top = width < 540 ? 28 : 12, room = height - 14 - top - buttons;
		logoH = Math.max(20, Math.min(45, room - 6 - (splash ? SPLASH : 0)));
		if (logoH < 30 && splash) {
			splash = false;
			logoH = Math.min(45, room - 6);
		}
		int all = logoH + 6 + (splash ? SPLASH : 0) + buttons;
		logoY = Math.max(top, (height - all) * 45 / 100);
		splashY = splash ? logoY + logoH + 9 : -1;
		int x = (width - columnW) / 2, y = logoY + logoH + 6 + (splash ? SPLASH : 0);
		if (filled() > 0) {
			placeSlot(0, x, y, columnW, CONTINUE);
			y += CONTINUE + 6;
		}
		if (!main.isEmpty()) {
			row(main, x, y, columnW, MAIN);
			y += MAIN + GAP;
		}
		for (int i = 0; i < rest.size(); i += PER_ROW) {
			row(rest.subList(i, Math.min(rest.size(), i + PER_ROW)), x, y, columnW, SMALL);
			y += SMALL + GAP;
		}
		y += 2;
		for (int i = 0; i < icons.size(); i++) {
			int line = i / perIcons, n = Math.min(perIcons, icons.size() - line * perIcons);
			place(icons.get(i), (width - n * (ICON + GAP) + GAP) / 2 + i % perIcons * (ICON + GAP), y + line * (ICON + GAP), ICON, ICON);
		}
	}

	@Override
	void paint(Gfx g, float alpha) {
		TitleParts.softShade(g, width / 2, height * 46 / 100, 300, height * 118 / 100, alpha);
		int logoW = Logo.width(logoH);
		TitleHead.put((width - logoW) / 2, logoY, logoW, logoH, width / 2, splashY, columnW);
	}
}
