package pl.aerion.screens.client;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Names the place the player is in, for what is kept per world: waypoints, windows, the map. A
 * world is known by its folder, as two worlds may well be called "New World".
 */
public final class WorldKey {
	private WorldKey() {}

	private static final String SERVER = "server:", SAVE = "save:";
	/** How worlds were known before: by their name. */
	static final String BY_NAME = "world:";

	/** `server:<address>` or `save:<folder>`; null outside a world. */
	public static String current() {
		Minecraft mc = Minecraft.getInstance();
		var server = mc.getCurrentServer();
		if (server != null && !mc.isLocalServer()) return SERVER + server.ip;
		var own = mc.getSingleplayerServer();
		if (own == null) return null;
		Path folder = own.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
		return folder == null ? null : ofSave(folder.toString());
	}

	/** The key of a world by its folder. */
	public static String ofSave(String folder) {
		return SAVE + folder;
	}

	/** The key a world of this name had before worlds were known by their folders. */
	public static String oldOf(String worldName) {
		return BY_NAME + worldName;
	}

	/** The folders of this computer's worlds by the worlds' names. Reads every world's file. */
	public static Map<String, List<String>> savesByName() {
		Map<String, List<String>> out = new HashMap<>();
		for (var dir : Minecraft.getInstance().getLevelSource().findLevelCandidates()) {
			try {
				String name = NbtIo.readCompressed(dir.dataFile(), NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("Data").getStringOr("LevelName", "");
				out.computeIfAbsent(name, n -> new ArrayList<>()).add(dir.directoryName());
			} catch (Exception e) {
				Screens.LOG.warn("Aerion: can't read the name of the world {}: {}", dir.directoryName(), e.toString());
			}
		}
		return out;
	}
}
