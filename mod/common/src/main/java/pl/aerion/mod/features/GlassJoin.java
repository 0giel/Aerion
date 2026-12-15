package pl.aerion.mod.features;

import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Clear glass with joined frames: one glass block's face is cut into its frame and its inside, and
 * the pieces of the frame that meet the same glass next to it take the inside's look. This is only
 * the arithmetic; the model it is used in (platform/JoinedGlass) is each game version's own. Runs
 * on the threads that build chunks.
 */
public final class GlassJoin {
	private GlassJoin() {}

	/** The frame's width: one of the texture's sixteen pixels. */
	private static final float FRAME = 1 / 16f, EPS = 1e-4f;

	/** The block this many steps away. */
	public interface Near {
		BlockState at(int x, int y, int z);
	}

	/** One piece: for each of the four corners x, y, z, u, v. */
	public interface Out {
		void piece(float[] corners);
	}

	/**
	 * Cuts a face given as four corners (x, y, z, u, v each, in blocks and texture units). False when
	 * it stays as it is: nothing to join, or a shape that isn't a plain rectangle.
	 */
	public static boolean cut(BlockState state, Near near, float[] q, Out out) {
		int flat = -1;
		float[] min = new float[3], max = new float[3];
		for (int axis = 0; axis < 3; axis++) {
			min[axis] = Math.min(Math.min(q[axis], q[5 + axis]), Math.min(q[10 + axis], q[15 + axis]));
			max[axis] = Math.max(Math.max(q[axis], q[5 + axis]), Math.max(q[10 + axis], q[15 + axis]));
			if (max[axis] - min[axis] < EPS) flat = axis;
		}
		if (flat < 0) return false;
		int a = flat == 0 ? 2 : 0, b = flat == 1 ? 2 : 1;
		boolean pane = state.getBlock() instanceof IronBarsBlock;
		if (pane && flat == 1) {
			// A pane's top or bottom, seen through the one above or below: gone when that one is alike.
			boolean top = q[1] > 0.5f;
			if (near.at(0, top ? 1 : -1, 0) != state) return false;
			return true;
		}
		// A pane's narrow ends and sides of its middle have no frame across.
		if (max[a] - min[a] < EPS || max[b] - min[b] < EPS) return false;
		boolean a0 = min[a] < EPS && same(state, near, a, -1, b, 0), a1 = max[a] > 1 - EPS && same(state, near, a, 1, b, 0);
		boolean b0 = min[b] < EPS && same(state, near, a, 0, b, -1), b1 = max[b] > 1 - EPS && same(state, near, a, 0, b, 1);
		if (!a0 && !a1 && !b0 && !b1) return false;
		// Where each corner of the rectangle is in the list, for the texture's place and the winding.
		int[] at = new int[4];
		java.util.Arrays.fill(at, -1);
		for (int i = 0; i < 4; i++) {
			boolean hi = Math.abs(q[5 * i + a] - max[a]) < EPS, up = Math.abs(q[5 * i + b] - max[b]) < EPS;
			at[(hi ? 1 : 0) + (up ? 2 : 0)] = i;
		}
		for (int i : at) if (i < 0) return false;
		// The texture's place as a straight line along each side.
		float wa = max[a] - min[a], wb = max[b] - min[b];
		float u0 = q[5 * at[0] + 3], v0 = q[5 * at[0] + 4];
		float ua = (q[5 * at[1] + 3] - u0) / wa, va = (q[5 * at[1] + 4] - v0) / wa, ub = (q[5 * at[2] + 3] - u0) / wb, vb = (q[5 * at[2] + 4] - v0) / wb;
		float[] la = lines(min[a], max[a]), lb = lines(min[b], max[b]);
		for (int i = 0; i + 1 < la.length; i++) {
			for (int j = 0; j + 1 < lb.length; j++) {
				float ma = (la[i] + la[i + 1]) / 2, mb = (lb[j] + lb[j + 1]) / 2;
				int sa = ma < FRAME ? -1 : ma > 1 - FRAME ? 1 : 0, sb = mb < FRAME ? -1 : mb > 1 - FRAME ? 1 : 0;
				boolean joinA = sa < 0 ? a0 : sa > 0 && a1, joinB = sb < 0 ? b0 : sb > 0 && b1;
				// An inner corner keeps its pixel where the block across isn't the same glass.
				if (joinA && joinB && !same(state, near, a, sa, b, sb)) joinA = joinB = false;
				float[] piece = new float[20];
				for (int k = 0; k < 4; k++) {
					boolean hi = Math.abs(q[5 * k + a] - max[a]) < EPS, up = Math.abs(q[5 * k + b] - max[b]) < EPS;
					float pa = hi ? la[i + 1] : la[i], pb = up ? lb[j + 1] : lb[j];
					piece[5 * k + flat] = q[flat];
					piece[5 * k + a] = pa;
					piece[5 * k + b] = pb;
					// Joined: the inside's colour, taken from the middle across the missing frame.
					float ta = joinA ? 0.5f : pa, tb = joinB ? 0.5f : pb;
					piece[5 * k + 3] = u0 + ua * (ta - min[a]) + ub * (tb - min[b]);
					piece[5 * k + 4] = v0 + va * (ta - min[a]) + vb * (tb - min[b]);
				}
				out.piece(piece);
			}
		}
		return true;
	}

	/** Where to cut a side: at the frame's inner edges that lie within it. */
	private static float[] lines(float from, float to) {
		boolean low = from < FRAME - EPS && to > FRAME + EPS, high = from < 1 - FRAME - EPS && to > 1 - FRAME + EPS;
		float[] out = new float[2 + (low ? 1 : 0) + (high ? 1 : 0)];
		int n = 0;
		out[n++] = from;
		if (low) out[n++] = FRAME;
		if (high) out[n++] = 1 - FRAME;
		out[n] = to;
		return out;
	}

	private static boolean same(BlockState state, Near near, int a, int sa, int b, int sb) {
		int[] d = new int[3];
		d[a] = sa;
		d[b] = sb;
		return near.at(d[0], d[1], d[2]).getBlock() == state.getBlock();
	}
}
