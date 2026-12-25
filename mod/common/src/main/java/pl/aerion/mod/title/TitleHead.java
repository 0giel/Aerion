package pl.aerion.mod.title;

/**
 * Where the logo and the splash go this frame, when not in the middle: set by {@link TitleIsland} just
 * before the title screen draws them, and good for once (other screens draw the same logo in its usual place).
 */
public final class TitleHead {
	private TitleHead() {}

	private static int[] logo, splash;
	private static boolean noSplash;

	static void put(int logoX, int logoY, int logoW, int logoH, int splashX, int splashY, int splashW) {
		logo = new int[] {logoX, logoY, logoW, logoH};
		splash = new int[] {splashX, splashY, splashW};
		noSplash = splashY < 0;
	}

	/** The logo's box (x, y, width, height), or null: where the game has it. */
	public static int[] logo() {
		int[] box = logo;
		logo = null;
		return box;
	}

	/** The splash's middle and the room it has (x, y, width), or null: where the game has it. */
	public static int[] splash() {
		int[] at = splash;
		splash = null;
		return at;
	}

	/** Asked before {@link #splash}: there is no room for one. */
	public static boolean noSplash() {
		boolean none = splash != null && noSplash;
		if (none) splash = null;
		return none;
	}
}
