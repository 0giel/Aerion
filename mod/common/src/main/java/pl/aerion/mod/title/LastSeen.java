package pl.aerion.mod.title;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.HitResult;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.MenuShots;
import pl.aerion.mod.platform.Game;

/**
 * How a world or server looked when it was last played: a clean picture (no HUD or hand) taken as the pause
 * menu opens, when nobody notices the moment it takes. Kept in {@code aerion-backgrounds/last}, one for each
 * place. The title screen shows it on the place's card, and the launcher's Start page over its whole window
 * (places.rs finds it by the same name).
 */
public final class LastSeen {
	private LastSeen() {}

	/** The longest side in pixels: as big as the game on screens up to 4K, so it is sharp over a whole window (about 1 MB). */
	private static final int SIDE = 3840;
	/** Java's own 0.75 smears leaves and grass. */
	private static final float QUALITY = 0.9f;
	private static final int KEEP = 30;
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
		if (mc.level == null || mc.player == null) return;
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
				Files.createDirectories(file.getParent());
				Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
				Jpeg.write(Shrink.within(full, SIDE), QUALITY, tmp);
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
