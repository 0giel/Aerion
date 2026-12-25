package pl.aerion.mod.hud;

/**
 * Which edge of the screen the islands ({@link MenuIslands}) stand at when the player leaves it to
 * the menu ("Automatic"): the one that leaves the module being edited in view. To change edges the
 * pieces go out past one and come in at the other.
 */
final class IslandSide {
	/** How long the pieces take to go out before they come in at the other edge. */
	private static final float OUT_NS = 1.3e8f;
	/** The other edge has to show at least this much more of the module, or the menu stays. */
	private static final float WORTH_IT = 0.25f;

	private boolean right;
	/** Drawn once already: from now on a change of edge is seen, so it is animated. */
	private boolean drawn;
	/** When the pieces started to go out, 0 while they stay. */
	private long leftAt;

	boolean right() {
		return right;
	}

	/** Puts the pieces at an edge at once (the player's own choice). */
	void set(boolean toRight) {
		right = toRight;
		leftAt = 0;
	}

	/** Starts for the other edge if the module from `x0` to `x1` is seen better with a menu `menuW` wide there. */
	void show(float x0, float x1, int screenW, int menuW) {
		if (leftAt != 0 || better(right, x0, x1, screenW, menuW) == right) return;
		if (drawn) leftAt = System.nanoTime();
		else right = !right;
	}

	/** How far out the pieces are (0 to 1); true in `arrived` once they stand at the other edge. */
	float out(boolean animated, Runnable arrived) {
		drawn = true;
		if (leftAt == 0) return 0f;
		float t = animated ? (System.nanoTime() - leftAt) / OUT_NS : 1f;
		if (t < 1f) return t * t;
		set(!right);
		arrived.run();
		return 0f;
	}

	/** The better edge (true: right) for a module from `x0` to `x1`, coming from the edge the menu is at. */
	static boolean better(boolean right, float x0, float x1, int screenW, int menuW) {
		float here = under(right, x0, x1, screenW, menuW), there = under(!right, x0, x1, screenW, menuW);
		return here - there >= WORTH_IT ? !right : right;
	}

	/** How much of the module's width (0 to 1) is under the menu at an edge. */
	private static float under(boolean right, float x0, float x1, int screenW, int menuW) {
		float from = right ? screenW - menuW : 0, to = right ? screenW : menuW;
		return Math.max(0f, Math.min(x1, to) - Math.max(x0, from)) / Math.max(1f, x1 - x0);
	}
}
