package pl.aerion.mod.hud;

import java.util.Arrays;

/**
 * Frame times of the last seconds, for the "1% low" FPS: the slowest frames show the stutter an
 * average hides. One frame costs a store into two arrays; the slowest frames are found at most
 * twice a second and only while a module asks for them.
 */
public final class FrameTimes {
	private FrameTimes() {}

	/** Enough for 10 s at 800 FPS; at higher rates the window gets shorter. */
	private static final int SIZE = 8192;
	private static final long WINDOW = 10_000_000_000L, REFRESH = 500_000_000L;
	private static final long[] AT = new long[SIZE];
	private static final int[] MICROS = new int[SIZE];
	private static final int[] SCRATCH = new int[SIZE];
	private static int next, count, low;
	private static long last, computed;

	/** Called once per game frame in a world. */
	static void frame(long now) {
		long d = last == 0 ? 0 : now - last;
		last = now;
		// A frame over 2 s is a loading screen or a stop in the debugger, not stutter.
		if (d <= 0 || d > 2_000_000_000L) return;
		AT[next] = now;
		MICROS[next] = (int) (d / 1000);
		next = (next + 1) % SIZE;
		count = Math.min(SIZE, count + 1);
	}

	/** Leaving a world: the next one starts with a clean window. */
	static void reset() {
		count = 0;
		last = 0;
		low = 0;
	}

	/** Average FPS of the slowest 1 % of the frames in the last 10 s; 0 before there are enough. */
	public static int low1() {
		long now = System.nanoTime();
		if (computed != 0 && now - computed < REFRESH) return low;
		computed = now;
		int n = 0;
		for (int i = 0; i < count; i++) {
			int k = Math.floorMod(next - 1 - i, SIZE);
			if (now - AT[k] > WINDOW) break;
			SCRATCH[n++] = MICROS[k];
		}
		if (n < 20) return low = 0;
		Arrays.sort(SCRATCH, 0, n);
		int worst = Math.max(1, n / 100);
		long sum = 0;
		for (int i = n - worst; i < n; i++) sum += SCRATCH[i];
		return low = sum <= 0 ? 0 : (int) Math.round(1e6 * worst / sum);
	}
}
