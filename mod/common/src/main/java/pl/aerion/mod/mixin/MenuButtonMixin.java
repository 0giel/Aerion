package pl.aerion.mod.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.Host;
import pl.aerion.mod.Lang;
import pl.aerion.mod.MenuLook;
import pl.aerion.mod.TitleCard;
import pl.aerion.mod.platform.EditorScreen;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Painter;
import pl.aerion.mod.title.LastSeen;
import pl.aerion.mod.title.TitleMenu;

/** A button to Aerion's HUD layout and menu in the corner of the title and pause screens; on the title screen also "Host a world" on the player's card. */
@Mixin({TitleScreen.class, PauseScreen.class})
abstract class MenuButtonMixin extends Screen {
	private MenuButtonMixin(Component title) {
		super(title);
	}

	/**
	 * The title screen's buttons the player hid (Aerion → menu look): Realms, the row of small
	 * icons. The buttons below move up so no gap is left.
	 */
	private void hideButtons() {
		boolean realms = !MenuLook.hidden("realms"), icons = !MenuLook.hidden("icons");
		String realmsText = Component.translatable("menu.online").getString();
		int mid = width / 2;
		java.util.List<int[]> gone = new java.util.ArrayList<>();
		java.util.List<net.minecraft.client.gui.components.AbstractWidget> column = new java.util.ArrayList<>();
		for (var child : children()) {
			if (!(child instanceof net.minecraft.client.gui.components.AbstractWidget wd) || !Game.visible(wd)) continue;
			int cx = wd.getX() + wd.getWidth() / 2;
			// The main column only (with the small icons beside its rows, as on 1.21.11): not the
			// version and copyright lines along the bottom edge.
			if (Math.abs(cx - mid) > 120 || wd.getY() >= height - 20) continue;
			column.add(wd);
			boolean isRealms = wd.getMessage().getString().equals(realmsText);
			boolean isIcon = wd.getWidth() == 20 && wd.getHeight() == 20;
			if ((isRealms && !realms) || (isIcon && !icons)) {
				Game.setVisible(wd, false);
				wd.active = false;
				boolean known = false;
				for (int[] r : gone) known |= r[0] == wd.getY();
				if (!known) gone.add(new int[] {wd.getY(), wd.getHeight()});
			}
		}
		if (gone.isEmpty()) return;
		for (var wd : column) {
			if (!Game.visible(wd)) continue;
			int dy = 0;
			for (int[] r : gone) if (r[0] < wd.getY()) dy += r[1] + 4;
			if (dy > 0) wd.setY(wd.getY() - dy);
		}
	}

	/**
	 * "Mods" in the row of small icons: the list of this instance's mods. On 26.x the row moves
	 * over to stay in the middle; on 1.21.11 the icons stand on both sides of "Options" and
	 * "Quit", and this one goes outside the right one. Gone with the other icons, and with a
	 * launcher that can't change mods.
	 */
	private void modsButton() {
		if (MenuLook.hidden("icons") || !pl.aerion.mod.features.GameMods.available()) return;
		java.util.List<net.minecraft.client.gui.components.AbstractWidget> row = new java.util.ArrayList<>();
		for (var child : children()) {
			if (child instanceof net.minecraft.client.gui.components.AbstractWidget wd && Game.visible(wd) && wd.getWidth() == 20 && wd.getHeight() == 20
					&& Math.abs(wd.getX() + 10 - width / 2) <= 150) row.add(wd);
		}
		if (row.isEmpty()) return;
		int y = row.stream().mapToInt(net.minecraft.client.gui.components.AbstractWidget::getY).max().getAsInt();
		row.removeIf(wd -> wd.getY() != y);
		row.sort(java.util.Comparator.comparingInt(net.minecraft.client.gui.components.AbstractWidget::getX));
		boolean together = row.get(row.size() - 1).getX() - row.get(0).getX() <= (row.size() - 1) * 28;
		if (together) for (var wd : row) wd.setX(wd.getX() - 12);
		int x = row.get(row.size() - 1).getX() + 24;
		iconButton("mods", "navMods", Lang.tr("aerion.menu.mods"), Lang.tr("aerion.menu.modsHint"), x, y,
				this::openMods);
	}

	private void openMods() {
		Game.setScreen(new EditorScreen(pl.aerion.mod.hud.AerionMenu.modsFromTitle(), this));
	}

	/**
	 * The title screen's top right corner: "Quit Game" as an X there, the menu's look as a brush
	 * icon beside it. "Options" says "Settings" and takes the whole row
	 * it shared with "Quit Game".
	 */
	private void titleCorner() {
		Screen self = this;
		String quitText = Component.translatable("menu.quit").getString(), optionsText = Component.translatable("menu.options").getString();
		net.minecraft.client.gui.components.AbstractWidget quit = null, options = null;
		for (var child : children()) {
			if (!(child instanceof net.minecraft.client.gui.components.AbstractWidget wd) || !Game.visible(wd)) continue;
			String text = wd.getMessage().getString();
			if (text.equals(quitText)) quit = wd;
			else if (text.equals(optionsText)) options = wd;
		}
		int right = width - 4;
		if (quit != null) {
			if (options != null && options.getY() == quit.getY()) options.setWidth(quit.getX() + quit.getWidth() - options.getX());
			// The game's button goes; an X in the corner quits the same way.
			Game.setVisible(quit, false);
			quit.active = false;
			iconButton("quit", "quit", quitText, quitText, right - 20, 4, () -> Minecraft.getInstance().stop());
			right -= 24;
		}
		if (options != null) options.setMessage(Component.literal(Lang.tr("aerion.menu.settings")));
		// Aerion's own settings (how the menu opens and sounds, the first setup again), beside the X.
		iconButton("settings", "settings", Lang.tr("aerion.nav.settings"), Lang.tr("aerion.menu.settingsTip"), right - 20, 4,
				() -> Game.setScreen(new EditorScreen(pl.aerion.mod.hud.AerionMenu.settingsFromTitle(), self)));
		right -= 24;
		// The menu's look: background, which buttons show, theme - in a panel over this screen.
		iconButton("brush", "brush", Lang.tr("aerion.menu.look"), Lang.tr("aerion.menu.look") + " - " + Lang.tr("aerion.menu.lookHint"), right - 20, 4,
				() -> Game.setScreen(new EditorScreen(new pl.aerion.mod.MenuStylePage(), self)));
		right -= 24;
		// The skin and cape window (with a launcher that can change them), left of the brush.
		if (pl.aerion.mod.features.GameSkins.available()) {
			iconButton("skin", "shirt", Lang.tr("aerion.nav.skins"), Lang.tr("aerion.nav.skins"), right - 20, 4,
					() -> Game.setScreen(new EditorScreen(pl.aerion.mod.hud.AerionMenu.skinsFromTitle(), self)));
			right -= 24;
		}
		// Aerion's menu, named as in the pause menu: the settings are found from here too.
		addRenderableWidget(Button.builder(Component.literal(Lang.tr("aerion.menu.button")),
						b -> Game.setScreen(new EditorScreen(pl.aerion.mod.hud.AerionMenu.fromTitleMenu(), self)))
				.bounds(right - 60, 4, 60, 20)
				.tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(Lang.tr("aerion.menu.titleTip"))))
				.build());
	}

	/**
	 * One of Aerion's layouts: its background is drawn first, so what the game (and other mods) already put on
	 * the screen is added again after it; the layout then finds the buttons among the screen's by itself.
	 */
	private void arrange(TitleMenu menu) {
		var before = java.util.List.copyOf(children());
		// The game fades all its buttons alike; the first one tells how far that is.
		var first = before.stream().filter(c -> c instanceof net.minecraft.client.gui.components.AbstractWidget).map(c -> (net.minecraft.client.gui.components.AbstractWidget) c).findFirst();
		addRenderableWidget(Painter.of(g -> menu.draw(g, children(), first.map(b -> b.getAlpha()).orElse(1f))));
		for (Button b : menu.buttons()) addRenderableWidget(b);
		for (var child : before) {
			if (child instanceof net.minecraft.client.gui.components.AbstractWidget wd) {
				removeWidget(wd);
				addRenderableWidget(wd);
			} else if (child instanceof Painter p) {
				removeWidget(p);
				addRenderableWidget(p);
			}
		}
	}

	/**
	 * A small square button with an icon: with the game's own buttons the pixel sprite
	 * (`aerion:icon/<sprite>`), with Aerion's themed buttons the smooth icon (`icon` from the
	 * menu's icon set) drawn over a themed button.
	 */
	private void iconButton(String sprite, String icon, String label, String tip, int x, int y, Runnable press) {
		var tooltip = net.minecraft.client.gui.components.Tooltip.create(Component.literal(tip));
		if (pl.aerion.mod.AerionClient.buttons() == null) {
			var b = net.minecraft.client.gui.components.SpriteIconButton.builder(Component.literal(label), x0 -> press.run(), true)
					.width(20)
					.sprite(net.minecraft.resources.Identifier.fromNamespaceAndPath("aerion", "icon/" + sprite), 15, 15)
					.build();
			b.setPosition(x, y);
			b.setTooltip(tooltip);
			addRenderableWidget(b);
			return;
		}
		Button b = Button.builder(Component.empty(), x0 -> press.run()).bounds(x, y, 20, 20).tooltip(tooltip).build();
		addRenderableWidget(b);
		addRenderableWidget(Painter.of(g -> {
			if (!Game.visible(b)) return;
			int a = Math.round(b.getAlpha() * 255);
			if (a > 8) pl.aerion.mod.Icons.draw(g, icon, b.getX() + 4f, b.getY() + 4f, 12, pl.aerion.mod.Colors.alpha(0xFFFFFFFF, a));
		}));
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void aerion$menuButton(CallbackInfo ci) {
		Screen self = this;
		if (self instanceof TitleScreen) {
			hideButtons();
		}
		TitleMenu menu = self instanceof TitleScreen ? TitleMenu.of(self, width, height) : null;
		if (menu != null) {
			// A button like the others here, not a small icon.
			if (pl.aerion.mod.features.GameMods.available()) addRenderableWidget(Button.builder(Component.literal(Lang.tr("aerion.menu.mods")), b -> openMods())
					.bounds(width / 2 - 50, height / 2, 100, 20)
					.tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(Lang.tr("aerion.menu.modsHint")))).build());
			arrange(menu);
		} else if (self instanceof TitleScreen) modsButton();
		if (self instanceof PauseScreen) LastSeen.paused();
		if (self instanceof TitleScreen) {
			titleCorner();
		} else {
			addRenderableWidget(Button.builder(
							Component.literal(Lang.tr("aerion.menu.button")),
							b -> Game.setScreen(new EditorScreen(new pl.aerion.mod.hud.AerionMenu(), self)))
					.bounds(width - 64, 4, 60, 20)
					.build());
		}
		java.util.List<int[]> own = new java.util.ArrayList<>();
		// The buttons in the middle are about to be moved by the layout: nothing there is in the player's way.
		if (menu == null) for (var child : children()) {
			if (child instanceof net.minecraft.client.gui.components.AbstractWidget wd && Game.visible(wd)) {
				own.add(new int[] {wd.getX(), wd.getY(), wd.getWidth(), wd.getHeight()});
			}
		}
		int[] card = self instanceof TitleScreen && MenuLook.player() ? TitleCard.place(menu != null ? menu.playerFrom() : width / 2 + 106, width, height, own) : null;
		if (card != null) {
			// The skin and cape button is in the top right corner (titleCorner).
			int[] b = TitleCard.button(card);
			Button host = Button.builder(Component.literal(Lang.tr("aerion.host.button")), x -> Host.start(self))
					.bounds(b[0], b[1], b[2], b[3])
					.build();
			int[] m = TitleCard.model(card);
			Minecraft mc = Minecraft.getInstance();
			PlayerSkinWidget model = new PlayerSkinWidget(m[2], m[3], mc.getEntityModels(), mc.getSkinManager().createLookup(mc.getGameProfile(), false));
			model.setPosition(m[0], m[1]);
			// The title screen fades its buttons in the first time: the name and hint follow the host
			// button's alpha, and the model (drawn opaque) appears once the fade is done.
			addRenderableWidget(Painter.of(g -> {
				Game.setVisible(model, host.getAlpha() >= 0.98f);
				TitleCard.draw(g, card, host.getAlpha());
			}));
			addRenderableWidget(model);
			addRenderableWidget(host);
			if (menu != null) {
				menu.leave(model);
				menu.leave(host);
			}
		}
	}
}
