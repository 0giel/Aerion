package pl.aerion.mod.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The menu makes way for the module being edited, and otherwise stays where it is. */
class IslandSideTest {
	private static final int SCREEN = 640, MENU = 536;

	private static boolean better(boolean right, float x0, float x1) {
		return IslandSide.better(right, x0, x1, SCREEN, MENU);
	}

	@Test
	void goesToTheOtherEdgeFromTheModule() {
		assertEquals(true, better(false, 4, 60), "a module on the left sends the menu right");
		assertEquals(false, better(true, 560, 636), "a module on the right sends it left");
	}

	@Test
	void staysWhereTheModuleIsSeen() {
		assertEquals(true, better(true, 4, 60));
		assertEquals(false, better(false, 560, 636));
	}

	@Test
	void staysWhenTheOtherEdgeIsNoBetter() {
		for (boolean right : new boolean[] {false, true}) {
			assertEquals(right, better(right, 290, 350), "in the middle it is under the menu either way");
			assertEquals(right, better(right, 0, SCREEN), "as wide as the screen");
		}
	}
}
