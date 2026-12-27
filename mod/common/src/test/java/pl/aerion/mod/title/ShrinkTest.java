package pl.aerion.mod.title;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

class ShrinkTest {
	/** Black and white columns, one pixel each. */
	private static BufferedImage stripes(int w, int h) {
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		for (int x = 0; x < w; x += 2) for (int y = 0; y < h; y++) out.setRGB(x, y, 0xFFFFFF);
		return out;
	}

	@Test
	void keepsProportionsAndSmallPictures() {
		BufferedImage small = Shrink.within(stripes(1920, 1080), 1600);
		assertEquals(1600, small.getWidth());
		assertEquals(900, small.getHeight());
		BufferedImage as = stripes(854, 480);
		assertSame(as, Shrink.within(as, 1600));
	}

	@Test
	void mixesPixelsInsteadOfSkippingThem() {
		BufferedImage small = Shrink.halved(stripes(800, 400), 100, 50);
		assertEquals(100, small.getWidth());
		for (int x = 1; x < 99; x++) {
			int grey = small.getRGB(x, 20) & 0xFF;
			assertTrue(grey > 100 && grey < 156, "column " + x + " is " + grey);
		}
	}
}
