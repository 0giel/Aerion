package pl.aerion.mod.title;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/** Saves a picture as a JPEG of a chosen quality ({@code ImageIO.write} always takes 0.75). */
final class Jpeg {
	private Jpeg() {}

	/** `quality` from 0 to 1; a file that is there already is replaced. */
	static void write(BufferedImage picture, float quality, Path file) throws IOException {
		Files.deleteIfExists(file);
		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
		try (ImageOutputStream out = ImageIO.createImageOutputStream(file.toFile())) {
			writer.setOutput(out);
			ImageWriteParam how = writer.getDefaultWriteParam();
			how.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			how.setCompressionQuality(quality);
			writer.write(null, new IIOImage(picture, null, null), how);
		} finally {
			writer.dispose();
		}
	}
}
