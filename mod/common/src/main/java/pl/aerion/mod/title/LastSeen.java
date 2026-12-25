package pl.aerion.mod.title;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.HitResult;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.MenuShots;
import pl.aerion.mod.platform.Game;

/**
 * How a world or server looked when it was last played, for its card on the title screen: a small clean
 * picture (no HUD or hand) taken as the pause menu opens, when nobody notices the moment it takes. Kept in
 * {@code aerion-backgrounds/last}, one for each place.
 */
public final class LastSeen {
	private LastSeen() {}

	private static final int W = 800, H = 500, KEEP = 30;
	private static final long AGAIN_MS = 60_000;
	/** Mean brightness, of 255, under which a picture is not kept. */
	private static final int DARK = 32;
	private static String takenOf;
	private static long takenAt;

	private static Path folder() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("aerion-backgrounds").resolve("last");
	}

	/** Where the picture of a world (its folder) or a server (its address) is. */
	static Path file(boolean server, String id) {
		String key = server ? "server:" + id.toLowerCase(java.util.Locale.ROOT) : "world:" + id;
		return folder().resolve(UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)) + ".jpg");
	}

	/** The pause menu opens: the next picture of the world drawn behind it is kept. */
	public static void paused() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || TitleMenu.layout().equals("classic")) return;
		Path file = here(mc);
		if (file == null) return;
		long now = System.currentTimeMillis();
		if (file.toString().equals(takenOf) && now - takenAt < AGAIN_MS) return;
		if (!telling(mc)) return;
		takenOf = file.toString();
		takenAt = now;
		MenuShots.next(f -> save(f, file));
	}

	/** Whether the view says something about the place: not the floor, a wall in the face, or under water. */
	private static boolean telling(Minecraft mc) {
		var p = mc.player;
		return Math.abs(p.getXRot()) <= 40 && p.isAlive() && !p.isUnderWater() && !p.isSleeping() && p.pick(3, 1, false).getType() == HitResult.Type.MISS;
	}

	private static Path here(Minecraft mc) {
		var own = mc.getSingleplayerServer();
		if (own != null) return file(false, own.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString());
		ServerData s = mc.getCurrentServer();
		return RecentPlay.worthNoting(s) ? file(true, s.ip) : null;
	}

	/** Night and unlit caves: a black card tells less than the picture before it. */
	static boolean tooDark(int[] argb) {
		long sum = 0;
		int n = 0;
		for (int i = 0; i < argb.length; i += 37, n++) sum += (argb[i] >> 16 & 0xFF) * 3 + (argb[i] >> 8 & 0xFF) * 6 + (argb[i] & 0xFF);
		return n == 0 || sum / n < 10 * DARK;
	}

	private static void save(Game.Frame f, Path file) {
		RecentPlay.READER.execute(() -> {
			if (tooDark(f.argb())) return;
			try {
				BufferedImage full = new BufferedImage(f.width(), f.height(), BufferedImage.TYPE_INT_RGB);
				full.setRGB(0, 0, f.width(), f.height(), f.argb(), 0, f.width());
				double k = Math.max((double) W / f.width(), (double) H / f.height());
				int dw = (int) Math.ceil(f.width() * k), dh = (int) Math.ceil(f.height() * k);
				BufferedImage out = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
				Graphics2D g = out.createGraphics();
				g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				g.drawImage(full, (W - dw) / 2, (H - dh) / 2, dw, dh, null);
				g.dispose();
				Files.createDirectories(file.getParent());
				Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
				ImageIO.write(out, "jpg", tmp.toFile());
				Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				prune(file.getParent());
			} catch (Exception e) {
				AerionClient.warnOnce("last-seen", e);
			}
		});
	}

	/** Places not played for long go first. */
	private static void prune(Path dir) throws java.io.IOException {
		List<Path> all = new ArrayList<>();
		try (var files = Files.newDirectoryStream(dir, "*.jpg")) {
			files.forEach(all::add);
		}
		all.sort(java.util.Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed());
		for (int i = KEEP; i < all.size(); i++) Files.deleteIfExists(all.get(i));
	}
}
