package pl.aerion.mod.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Waypoints;
import pl.aerion.mod.platform.Gfx;
import pl.aerion.mod.platform.Textures;

/**
 * A map of the terrain around the player: square or round, north up or turning with the player.
 * It shows blocks only — never other players or mobs (a radar is banned on many servers). The
 * terrain is kept in a square around the player: walking shifts it and samples only the new edge,
 * and a band of rows is sampled again each frame so changes show within a few seconds, without
 * a frame that does it all. The picture is rebuilt from that only when the player moves a block,
 * turns or the terrain changed, and drawn as one texture.
 */
final class Minimap implements Hud.Module {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("aerion", "minimap");
	private static final int EMPTY = 0xFF1A1A1A;

	/** The sampled terrain: a square of `grid` blocks with its north-west corner at (gx, gz). */
	private int[] colors = new int[0];
	private int grid, gx, gz;
	/** The next row to sample again, and when the last band was done. */
	private int refreshRow;
	private long lastBand;
	private double owed;
	private boolean resampled;

	/** What the texture holds now, so it is rebuilt only when something changed. */
	private int[] pixels = new int[0];
	private int builtN = -1, builtX, builtZ;
	private float builtYaw = Float.NaN;
	private boolean builtRound, builtRotate, ready;
	/** The extra block around a smooth map, and the shift its round edge was cut for. */
	private int builtMargin;
	private double builtSx, builtSy;

	private int side(Hud.Ctx c) {
		return Math.max(48, Math.min(160, parse(c.opt("size", "80"), 80)));
	}

	private int zoom(Hud.Ctx c) {
		return Math.max(1, Math.min(4, parse(c.opt("zoom", "1"), 1)));
	}

	private static int parse(String s, int fallback) {
		try {
			return Integer.parseInt(s.trim());
		} catch (Exception e) {
			return fallback;
		}
	}

	/** A round map has no box around it, only its own edge. */
	@Override
	public boolean boxed(Hud.Ctx c) {
		return !"round".equals(c.opt("shape", "square"));
	}

	@Override
	public int[] size(Hud.Ctx c) {
		int p = c.style().padding();
		int s = side(c) / zoom(c) * zoom(c);
		return new int[] {s + 2 * p, s + 2 * p + (c.flag("coords", true) ? Hud.LINE + 1 : 0)};
	}

	/** Room around the player for any turn of the map (half the diagonal) plus a margin to walk into. */
	private static int reach(int n) {
		return (int) Math.ceil(n * 0.71 + n / 8.0) + 3;
	}

	/** Everything sampled again: a new size, a new world, or a jump too far to shift. */
	private void sampleAll(ClientLevel level, LocalPlayer player, int n) {
		int r = reach(n);
		grid = 2 * r + 1;
		gx = player.getBlockX() - r;
		gz = player.getBlockZ() - r;
		colors = MapColors.sample(level, gx, gz, grid, grid, 1);
		refreshRow = 0;
		resampled = true;
	}

	/** The square moved to a new corner: what both cover is kept, only the new edge is sampled. */
	private void shift(ClientLevel level, int nx, int nz) {
		int[] next = new int[grid * grid];
		int dx = nx - gx, dz = nz - gz;
		for (int z = 0; z < grid; z++) {
			int oz = z + dz;
			if (oz < 0 || oz >= grid) continue;
			int from = Math.max(0, dx), to = Math.min(grid, grid + dx);
			if (from < to) System.arraycopy(colors, oz * grid + from, next, z * grid + from - dx, to - from);
		}
		colors = next;
		gx = nx;
		gz = nz;
		// The rows that came into view (north or south), then the columns (west or east) in the rest.
		int rows0 = dz < 0 ? 0 : grid - dz, rows = Math.min(grid, Math.abs(dz));
		if (rows > 0) copyIn(level, 0, dz < 0 ? 0 : rows0, grid, rows);
		int cols0 = dx < 0 ? 0 : grid - dx, cols = Math.min(grid, Math.abs(dx));
		int zFrom = dz < 0 ? rows : 0, zRows = grid - rows;
		if (cols > 0 && zRows > 0) copyIn(level, dx < 0 ? 0 : cols0, zFrom, cols, zRows);
		resampled = true;
	}

	/** Samples a rectangle of the square (in its own coordinates) into it; true if anything changed. */
	private boolean copyIn(ClientLevel level, int x, int z, int w, int h) {
		int[] part = MapColors.sample(level, gx + x, gz + z, w, h, 1);
		boolean changed = false;
		for (int row = 0; row < h; row++) {
			int at = (z + row) * grid + x;
			for (int col = 0; col < w; col++) {
				int v = part[row * w + col];
				if (colors[at + col] != v) {
					colors[at + col] = v;
					changed = true;
				}
			}
		}
		return changed;
	}

	/**
	 * A band of rows sampled again, sized so the whole square is renewed every `refreshMs` (3 s by
	 * default: terrain seldom changes, walking is handled apart; longer costs less).
	 */
	private void refresh(ClientLevel level, long now, double refreshMs) {
		long dt = lastBand == 0 ? 16 : Math.max(1, Math.min(250, now - lastBand));
		lastBand = now;
		// Rows owed so far: with a slow renewal a frame may owe less than one, then none is sampled.
		owed = Math.min(grid / 4.0, owed + grid * dt / refreshMs);
		int rows = (int) owed;
		if (rows < 1) return;
		owed -= rows;
		if (refreshRow >= grid) refreshRow = 0;
		rows = Math.min(rows, grid - refreshRow);
		if (copyIn(level, 0, refreshRow, grid, rows)) resampled = true;
		refreshRow += rows;
	}

	private void sample(Minecraft mc, LocalPlayer player, int n, long now, double refreshMs) {
		ClientLevel level = mc.level;
		if (level == null) return;
		int r = reach(n);
		if (level != lastLevel || 2 * r + 1 != grid) {
			lastLevel = level;
			sampleAll(level, player, n);
			return;
		}
		int cx = gx + (grid - 1) / 2, cz = gz + (grid - 1) / 2;
		int offX = player.getBlockX() - cx, offZ = player.getBlockZ() - cz;
		if (Math.abs(offX) > n / 8 || Math.abs(offZ) > n / 8) {
			if (Math.abs(offX) >= grid / 2 || Math.abs(offZ) >= grid / 2) sampleAll(level, player, n);
			else shift(level, player.getBlockX() - r, player.getBlockZ() - r);
			return;
		}
		refresh(level, now, refreshMs);
	}

	private ClientLevel lastLevel;

	@Override
	public void draw(Hud.Ctx c, Gfx g) {
		int p = c.style().padding();
		int z = zoom(c);
		int n = side(c) / z, s = n * z;
		boolean round = "round".equals(c.opt("shape", "square")), rotate = c.flag("rotate", false);
		LocalPlayer player = c.player();
		long now = System.currentTimeMillis();
		if (player != null) sample(c.mc(), player, n, now, Math.max(1, Math.min(30, parse(c.opt("refresh", "3"), 3))) * 1000.0);
		float yaw = player != null ? player.getYRot() : 0;
		double a = Math.toRadians(yaw);
		// The player's forward and right on the ground (x east, z south).
		double fx = -Math.sin(a), fz = Math.cos(a), rx = -Math.cos(a), rz = -Math.sin(a);
		// Smooth: the picture glides with the player between blocks instead of stepping a block at
		// a time. It is a block bigger on each side and drawn shifted by where the player stands
		// within their block (turned with the map), clipped to the map's square.
		boolean smooth = c.flag("smooth", true);
		double sx = 0, sy = 0;
		if (smooth && player != null) {
			double wx = player.getX() - (player.getBlockX() + 0.5), wz = player.getZ() - (player.getBlockZ() + 0.5);
			sx = rotate ? wx * rx + wz * rz : wx;
			sy = rotate ? -(wx * fx + wz * fz) : wz;
		}
		if (player != null) build(player, n, round, rotate, yaw, fx, fz, rx, rz, smooth, sx, sy);

		if (!round) g.fill(p - 1, p - 1, p + s + 1, p + s + 1, 0xC0000000);
		if (ready && builtN == n) {
			if (builtMargin == 0) {
				g.texture(TEXTURE, p, p, s, s, n, n, 0xFFFFFFFF);
			} else {
				int m = n + 2;
				g.scissor(p, p, p + s, p + s);
				g.push();
				g.translate((float) (-sx * z), (float) (-sy * z));
				g.texture(TEXTURE, p - z, p - z, m * z, m * z, m, m, 0xFFFFFFFF);
				g.pop();
				g.endScissor();
			}
		}
		// A smooth edge over the stepped one of the round picture.
		if (round) MapMarks.ring(g, p + s / 2f, p + s / 2f, s / 2f);
		float cx = p + s / 2f, cy = p + s / 2f;
		float half = s / 2f;
		int accent = c.theme() != null ? c.theme().accent : 0xFFFFFFFF;

		if (player != null && Waypoints.showOnMinimap()) {
			String here = Waypoints.dimension(player);
			for (Waypoints.Point w : Waypoints.all()) {
				double[] at = w.enabled ? Waypoints.position(w, here) : null;
				if (at == null) continue;
				double dx = at[0] + 0.5 - player.getX(), dz = at[2] + 0.5 - player.getZ();
				double ox = rotate ? dx * rx + dz * rz : dx, oy = rotate ? -(dx * fx + dz * fz) : dz;
				ox *= z;
				oy *= z;
				double limit = half - 5;
				double far = round ? Math.hypot(ox, oy) / limit : Math.max(Math.abs(ox), Math.abs(oy)) / limit;
				if (far <= 1) {
					MapMarks.pin(g, Math.round(cx + (float) ox), Math.round(cy + (float) oy), w, 3, false);
				} else {
					MapMarks.edge(g, cx + (float) (ox / far), cy + (float) (oy / far), Math.atan2(ox, -oy), w);
				}
			}
		}
		// The player: up when the map turns with them, otherwise towards where they look.
		MapMarks.arrow(g, cx, cy, rotate ? 0 : Math.atan2(fx, -fz), 5.5f, Colors.alpha(accent, 255));

		if (c.flag("north", true)) {
			String[] names = {"N", "E", "S", "W"};
			double[][] dirs = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
			for (int i = 0; i < 4; i++) {
				double ox = rotate ? dirs[i][0] * rx + dirs[i][1] * rz : dirs[i][0];
				double oy = rotate ? -(dirs[i][0] * fx + dirs[i][1] * fz) : dirs[i][1];
				float lx = cx + (float) (ox * (half - 5)), ly = cy + (float) (oy * (half - 5));
				float size = i == 0 ? 7f : 5.5f;
				Txt.center(g, names[i], lx + 0.6f, ly + 0.6f, size, 0xC0000000);
				Txt.center(g, names[i], lx, ly, size, i == 0 ? 0xFFFFFFFF : 0xD0E0E0E0);
			}
		}
		if (c.flag("coords", true) && player != null && !pl.aerion.mod.features.Streamer.hidesPlace()) {
			String t = player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ();
			Hud.text(c, g, t, p + (s - Hud.width(c, t)) / 2, p + s + 2, c.style().text(), c.style().shadow());
		}
	}


	/** Rebuilds the texture from the sampled terrain when the player moved a block or turned. */
	private void build(LocalPlayer player, int n, boolean round, boolean rotate, float yaw, double fx, double fz, double rx, double rz,
			boolean smooth, double sx, double sy) {
		int bx = player.getBlockX(), bz = player.getBlockZ();
		int margin = smooth ? 1 : 0;
		// A round map's edge stays put on the screen, so it is cut again as the picture slides.
		boolean edgeMoved = round && smooth && (Math.abs(sx - builtSx) > 0.04 || Math.abs(sy - builtSy) > 0.04);
		boolean same = !resampled && !edgeMoved && n == builtN && margin == builtMargin && bx == builtX && bz == builtZ && round == builtRound && rotate == builtRotate
				&& (!rotate || Math.abs(yaw - builtYaw) < 1f);
		if (same) return;
		int m = n + 2 * margin;
		if (pixels.length != m * m) pixels = new int[m * m];
		double px = bx + 0.5, pz = bz + 0.5, mid = m / 2.0, radius = n / 2.0;
		for (int oy = 0; oy < m; oy++) {
			for (int ox = 0; ox < m; ox++) {
				double dx = ox + 0.5 - mid, dy = oy + 0.5 - mid;
				int i = oy * m + ox;
				if (round) {
					double d = Math.hypot(dx - sx, dy - sy);
					if (d > radius - 0.5) {
						pixels[i] = 0;
						continue;
					}
				}
				double wx = rotate ? dx * rx - dy * fx : dx, wz = rotate ? dx * rz - dy * fz : dy;
				int cx = (int) Math.floor(px + wx) - gx, cz = (int) Math.floor(pz + wz) - gz;
				int col = cx >= 0 && cz >= 0 && cx < grid && cz < grid ? colors[cz * grid + cx] : 0;
				pixels[i] = col != 0 ? col : EMPTY;
			}
		}
		Textures.update(TEXTURE, m, m, pixels);
		ready = true;
		resampled = false;
		builtN = n;
		builtMargin = margin;
		builtSx = sx;
		builtSy = sy;
		builtX = bx;
		builtZ = bz;
		builtYaw = yaw;
		builtRound = round;
		builtRotate = rotate;
	}
}
