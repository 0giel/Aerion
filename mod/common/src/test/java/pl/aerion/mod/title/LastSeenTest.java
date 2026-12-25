package pl.aerion.mod.title;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class LastSeenTest {
	private static int[] all(int color) {
		int[] px = new int[10_000];
		Arrays.fill(px, color);
		return px;
	}

	@Test
	void keepsNoBlackPictures() {
		assertTrue(LastSeen.tooDark(all(0xFF0A0A12)));
		assertFalse(LastSeen.tooDark(all(0xFF506070)));
		assertFalse(LastSeen.tooDark(all(0xFF3A3A3A)));
	}
}
