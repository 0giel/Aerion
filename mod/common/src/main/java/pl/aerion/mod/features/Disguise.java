package pl.aerion.mod.features;

import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Streamer mode against finding a player from a picture of the world. Minecraft takes the turn of
 * a block's texture (grass, stone, sand…) and the small shift of plants (grass, ferns, flowers)
 * from the block's coordinates, so tools that read them off a screenshot or a stream can brute-force
 * where it was taken; the cloud pattern gives the position too. While the mode is on, all three
 * are worked out from a stand-in position: the real one mixed with a key drawn at random every
 * time the mode goes on and in every world entered. The world still looks natural (and stays the same while playing), but
 * what it shows no longer belongs to the real coordinates, and without the key they can't be
 * worked back. Only what is drawn changes: plants that can be bumped into (bamboo, dripstone) keep
 * their real shift, so the game and the server agree on where they stand.
 */
public final class Disguise {
	private Disguise() {}

	private static final SecureRandom RANDOM = new SecureRandom();
	/** Read by the threads that build chunks; a new one needs the chunks built again. */
	private static volatile long key = RANDOM.nextLong(), cloudKey = RANDOM.nextLong();
	/** Set every tick from streamer mode and its option; read from the threads that build chunks. */
	private static volatile boolean on;
	/** The single player server's thread: the world as the server sees it is never changed. */
	private static volatile Thread server;
	/** Block states with a shift and no collision (the shift is safe to change), learned on use. */
	private static final Map<BlockState, Boolean> LOOSE = new ConcurrentHashMap<>();

	/** A new stand-in for every place: nothing seen before says anything about what is seen now. */
	static void shuffle() {
		key = RANDOM.nextLong();
	}

	private static volatile boolean clouds;

	static void set(boolean active, boolean cloudsToo, Thread serverThread) {
		on = active;
		if (cloudsToo && !clouds) cloudKey = RANDOM.nextLong();
		clouds = cloudsToo;
		server = serverThread;
	}

	public static boolean active() {
		return on;
	}

	private static boolean applies() {
		return on && Thread.currentThread() != server;
	}

	private static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	/** The stand-in for a position: same height (plants two blocks tall stay whole), x and z keyed. */
	private static BlockPos standIn(BlockPos p) {
		long k = key;
		long h = mix(mix(k ^ p.getX() * 0x9E3779B97F4A7C15L) ^ (p.getZ() * 0xC2B2AE3D27D4EB4FL + k));
		return new BlockPos((int) (h % 30_000_000L), p.getY(), (int) ((h >>> 32) % 30_000_000L));
	}

	/** The position a block's texture turn is taken from. */
	public static BlockPos forTexture(BlockPos pos) {
		return applies() ? standIn(pos) : pos;
	}

	/** The position a plant's shift is taken from (the real one for plants that can be bumped into). */
	public static BlockPos forShift(BlockState state, BlockPos pos) {
		if (!applies() || !loose(state)) return pos;
		return standIn(pos);
	}

	private static boolean loose(BlockState state) {
		Boolean known = LOOSE.get(state);
		if (known != null) return known;
		// Asking for the collision asks for the shift again: the real one meanwhile.
		LOOSE.put(state, false);
		boolean loose;
		try {
			loose = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
		} catch (RuntimeException e) {
			loose = false;
		}
		LOOSE.put(state, loose);
		return loose;
	}

	/** The camera position the clouds are laid out from: moved by a keyed distance. */
	public static Vec3 forClouds(Vec3 camera) {
		if (!clouds || camera == null) return camera;
		long h = mix(cloudKey + 0x632BE59BD9B4E019L);
		return camera.add((h & 0xFFFFF) + 4096, 0, ((h >>> 20) & 0xFFFFF) + 4096);
	}
}
