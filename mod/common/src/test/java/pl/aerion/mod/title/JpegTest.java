package pl.aerion.mod.title;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JpegTest {
	@Test
	void keepsTheSizeAndReplacesTheFile(@TempDir Path dir) throws Exception {
		BufferedImage leaves = new BufferedImage(320, 200, BufferedImage.TYPE_INT_RGB);
		Random r = new Random(1);
		for (int x = 0; x < 320; x++) for (int y = 0; y < 200; y++) leaves.setRGB(x, y, r.nextInt(0x1000000));
		Path file = dir.resolve("a.jpg");
		Jpeg.write(leaves, 0.9f, file);
		long sharp = Files.size(file);
		Jpeg.write(leaves, 0.3f, file);
		assertTrue(Files.size(file) < sharp, "a lower quality makes a smaller file, with nothing left of the old one");
		BufferedImage back = ImageIO.read(file.toFile());
		assertEquals(320, back.getWidth());
		assertEquals(200, back.getHeight());
	}
}
