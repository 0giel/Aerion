package pl.aerion.mod.hud;

/** A page of the in-game menu with a class of its own ({@code *Tab}); {@link MenuBase#pages} lists them by section. */
interface MenuPage {
	/** Draws the page from the menu's current row ({@code m.x}, {@code m.y}) down. */
	void draw();
}
