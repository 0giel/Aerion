package pl.aerion.mod.hud;

import com.mojang.blaze3d.platform.InputConstants;
import pl.aerion.mod.platform.EditorScreen;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;

/** One view of Aerion's in-game screen: the module menu or the HUD layout editor. */
public interface Page {
	void render(Gfx g, int mouseX, int mouseY);

	/** True when the click closes the screen. */
	boolean pressed(double x, double y, int button);

	void dragged(double x, double y, int screenW, int screenH);

	void released();

	void scrolled(double x, double y, double amount);

	/** Whether the game blurs and tints the world behind this page. */
	default boolean veil() {
		return true;
	}

	/** Whether the screen underneath (the title screen) stays drawn behind this page, live. */
	default boolean showParent() {
		return false;
	}

	/** A key press; true when the page used it. */
	default boolean keyPressed(InputConstants.Key key) {
		return false;
	}

	/** A key let go; true when the page used it. */
	default boolean keyReleased(InputConstants.Key key) {
		return false;
	}

	/** Whether the game (single player) pauses while the page is open. */
	default boolean pauses() {
		return true;
	}

	/** A typed character; true when the page used it. */
	default boolean charTyped(int codepoint) {
		return false;
	}

	/** Save what changed; called when the page is left. */
	void close();

	/** Files dropped on the game window while this page shows. */
	default void filesDropped(java.util.List<java.nio.file.Path> paths) {}

	static void go(Page next) {
		if (Game.screen() instanceof EditorScreen s) s.show(next);
	}
}
