package pl.aerion.mod.title;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

class CardPicturesTest {
	private static BufferedImage white(int w, int h) {
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setRGB(x, y, 0xFFFFFF);
		return img;
	}

	private static int alpha(int argb) {
		return argb >>> 24;
	}

	@Test
	void fillsTheCardAndCutsItsCorners() {
		int w = 60, h = 40;
		int[] px = CardPictures.make(white(64, 64), w, h, 8, false, false);
		assertEquals(w * h, px.length);
		assertEquals(0, alpha(px[0]));
		assertEquals(0xFFFFFFFF, px[h / 2 * w + w / 2]);
		assertEquals(255, alpha(px[h / 2 * w]));
		// The blocky look has none.
		assertEquals(255, alpha(CardPictures.make(white(64, 64), w, h, 0, false, false)[0]));
	}

	@Test
	void isDarkWhereTheTextGoes() {
		int w = 60, h = 40;
		int[] px = CardPictures.make(white(160, 100), w, h, 0, true, false);
		assertEquals(0xFF, px[w / 2] & 0xFF);
		assertTrue((px[(h - 1) * w + w / 2] & 0xFF) < 0x40);
	}

	@Test
	void aServersIconStandsInTheMiddle() {
		int w = 60, h = 40;
		int[] px = CardPictures.make(white(64, 64), w, h, 0, false, true);
		assertEquals(0xFF, px[h / 2 * w + w / 2] & 0xFF);
		assertTrue((px[h / 2 * w] & 0xFF) < 0xE0);
	}
}
