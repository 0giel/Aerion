package pl.aerion.mod;

import net.minecraft.resources.Identifier;
import pl.aerion.mod.platform.Gfx;
import pl.aerion.mod.platform.Textures;

/**
 * Flat shapes made of fills, drawn in screen pixels rather than the game's large GUI pixels, so
 * rounded corners are smooth and borders thin at every GUI scale. Coordinates are GUI pixels.
 */
public final class Draw {
	private Draw() {}

	/** The drawing target of the widget being rendered, for hooks that aren't handed one. */
	public static Gfx current;

	// --- corners from a texture ---------------------------------------------------------------
	// A rounded shape drawn row by row costs about six fills per corner row: hundreds per window, a
	// few thousand per menu frame. Instead, the corners come from one picture made at first use:
	// smoothed quarter circles for every radius up to MAX_R screen pixels, so a rounded box is three
	// fills and four small images, whatever its radius. Bigger radii use the rows as before.
	private static final Identifier CORNERS = Identifier.fromNamespaceAndPath("aerion", "corners");
	private static final int MAX_R = 40, ROW_H = 2 * MAX_R + 1, CORNERS_W = (MAX_R + 1) * (MAX_R + 1) - 1, CORNERS_H = 7 * ROW_H;
	private static boolean cornersLoaded, cornersFailed;

	/** Kinds of corner: a filled disc, a ring `line` wide (1 to 3), and the disc inside that ring. */
	private static final int DISC = 0;

	private static int ring(int line) {
		return line;
	}

	private static int inner(int line) {
		return 3 + line;
	}

	private static boolean corners() {
		if (cornersLoaded || cornersFailed) return cornersLoaded;
		try {
			int[] argb = new int[CORNERS_W * CORNERS_H];
			for (int kind = 0; kind < 7; kind++) {
				int line = kind == 0 ? 0 : kind <= 3 ? kind : kind - 3;
				for (int r = 1; r <= MAX_R; r++) {
					int u = r * r - 1, v = kind * ROW_H;
					double outer = (double) r * r, in = (double) (r - line) * (r - line);
					for (int py = 0; py < 2 * r; py++) {
						for (int px = 0; px < 2 * r; px++) {
							int hits = 0;
							for (int sy = 0; sy < 4; sy++) {
								double dy = py + (sy + 0.5) / 4 - r;
								for (int sx = 0; sx < 4; sx++) {
									double dx = px + (sx + 0.5) / 4 - r, d = dx * dx + dy * dy;
									boolean on = kind == 0 ? d <= outer : kind <= 3 ? d <= outer && d > in : d <= in;
									if (on) hits++;
								}
							}
							if (hits > 0) argb[(v + py) * CORNERS_W + u + px] = (Math.round(hits * 255f / 16) << 24) | 0xFFFFFF;
						}
					}
				}
			}
			Textures.registerSmooth(CORNERS, CORNERS_W, CORNERS_H, argb);
			cornersLoaded = true;
		} catch (RuntimeException e) {
			cornersFailed = true;
			AerionClient.LOG.warn("Aerion UI: rounded corners drawn row by row: {}", e.toString());
		}
		return cornersLoaded;
	}

	/** Whether a corner of `r` screen pixels (and a ring `line` wide) can come from the picture. */
	private static boolean fromPicture(int r, int line) {
		return r > 0 && r <= MAX_R && line <= 3 && line < r && corners();
	}

	/** The four corners of a W×H box (screen pixels, in a pose scaled to them), `kind` tinted `color`. */
	private static void cornerImages(Gfx g, int X, int Y, int W, int H, int r, int kind, int color) {
		cornerImages(g, X, Y, W, H, r, kind, color, color);
	}

	private static void cornerImages(Gfx g, int X, int Y, int W, int H, int r, int kind, int top, int bottom) {
		int u = r * r - 1, v = kind * ROW_H;
		g.region(CORNERS, X, Y, r, r, u, v, CORNERS_W, CORNERS_H, top);
		g.region(CORNERS, X + W - r, Y, r, r, u + r, v, CORNERS_W, CORNERS_H, top);
		g.region(CORNERS, X, Y + H - r, r, r, u, v + r, CORNERS_W, CORNERS_H, bottom);
		g.region(CORNERS, X + W - r, Y + H - r, r, r, u + r, v + r, CORNERS_W, CORNERS_H, bottom);
	}

	/** Left and right inset of a rounded row: `i` rows from the top or bottom edge. */
	private static float inset(int i, int r) {
		if (i >= r) return 0;
		double dy = r - i - 0.5;
		return (float) (r - Math.sqrt((double) r * r - dy * dy));
	}

	private static int faded(int color, float coverage) {
		return Colors.alpha(color, Math.round(((color >>> 24) & 0xFF) * coverage));
	}

	/** One row of a rounded shape; the partly covered end pixels keep the curve smooth. */
	private static void row(Gfx g, int x, int y, int w, float inset, int color) {
		int solid = (int) Math.ceil(inset);
		g.fill(x + solid, y, x + w - solid, y + 1, color);
		float edge = solid - inset;
		if (solid > 0 && edge > 0.02f) {
			int soft = faded(color, edge);
			g.fill(x + solid - 1, y, x + solid, y + 1, soft);
			g.fill(x + w - solid, y, x + w - solid + 1, y + 1, soft);
		}
	}

	/** How round corners are (1 = as asked, 0 = square); the Aerion menu's blocky look sets 0 while it draws. */
	public static float corners = 1f;

	public static void rounded(Gfx g, int x, int y, int w, int h, int r, int color) {
		if (w <= 0 || h <= 0) return;
		r = Math.round(r * corners);
		r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		if (r == 0) {
			g.fill(x, y, x + w, y + h, color);
			return;
		}
		if ((color >>> 24) == 0) return;
		int k = Gfx.guiScale();
		int X = x * k, Y = y * k, W = w * k, H = h * k, R = r * k;
		g.push();
		g.scale(1f / k);
		g.fill(X, Y + R, X + W, Y + H - R, color);
		if (fromPicture(R, 0)) {
			g.fill(X + R, Y, X + W - R, Y + R, color);
			g.fill(X + R, Y + H - R, X + W - R, Y + H, color);
			cornerImages(g, X, Y, W, H, R, DISC, color);
			g.pop();
			return;
		}
		for (int i = 0; i < R; i++) {
			float in = inset(i, R);
			row(g, X, Y + i, W, in, color);
			row(g, X, Y + H - 1 - i, W, in, color);
		}
		g.pop();
	}

	/**
	 * A slider's bar and knob in screen pixels: the knob is a true circle that stays within the bar,
	 * the bar is `h` high with its top at `y`. `f` is how far along the value is (0 to 1).
	 */
	public static void slider(Gfx g, int x, int y, int w, int h, float f, float knob, int track, int fill, int knobColor) {
		if (w <= 0 || h <= 0) return;
		f = Float.isNaN(f) ? 0 : Math.max(0, Math.min(1, f));
		int k = Gfx.guiScale();
		int X = x * k, Y = y * k, W = w * k, H = h * k;
		int d = Math.min(W, Math.round(knob * k / 2) * 2), at = X + Math.round((W - d) * f), mid = at + d / 2;
		g.push();
		g.scale(1f / k);
		// Each side of the knob has its own piece of the bar: neither runs through it.
		pill(g, X, Y, W, H, X, mid, fill);
		pill(g, X, Y, W, H, mid, X + W, track);
		int r = d / 2, top = Y + H / 2 - r;
		if (r > 0 && r <= MAX_R && corners()) {
			g.region(CORNERS, at, top, d, d, r * r - 1, DISC, CORNERS_W, CORNERS_H, knobColor);
		} else {
			for (int i = 0; i < r; i++) {
				row(g, at, top + i, d, inset(i, r), knobColor);
				row(g, at, top + d - 1 - i, d, inset(i, r), knobColor);
			}
		}
		g.pop();
	}

	/** The part from `from` to `to` of a bar with round ends (screen pixels). */
	private static void pill(Gfx g, int X, int Y, int W, int H, int from, int to, int color) {
		int r = H / 2;
		for (int i = 0; i < H; i++) {
			int d = Math.min(i, H - 1 - i), in = (int) Math.ceil(d < r ? inset(d, r) : 0);
			int a = Math.max(from, X + in), b = Math.min(to, X + W - in);
			if (a < b) g.fill(a, Y + i, b, Y + i + 1, color);
		}
	}

	/** A rounded box shaded from `top` to `bottom`, row by row in screen pixels. */
	public static void roundedGradient(Gfx g, int x, int y, int w, int h, int r, int top, int bottom) {
		if (w <= 0 || h <= 0) return;
		r = Math.round(r * corners);
		r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		int k = Gfx.guiScale();
		int X = x * k, Y = y * k, W = w * k, H = h * k, R = r * k;
		g.push();
		g.scale(1f / k);
		if (H > 1 && (R == 0 || fromPicture(R, 0))) {
			// Three shaded bands and the corners in the colour at their middle.
			float span = H - 1;
			int atR = Colors.mix(top, bottom, R / span), atHR = Colors.mix(top, bottom, (H - R) / span);
			g.gradient(X, Y + R, X + W, Y + H - R, atR, atHR);
			if (R > 0) {
				g.gradient(X + R, Y, X + W - R, Y + R, top, atR);
				g.gradient(X + R, Y + H - R, X + W - R, Y + H, atHR, bottom);
				cornerImages(g, X, Y, W, H, R, DISC, Colors.mix(top, bottom, R / 2f / span), Colors.mix(top, bottom, (H - R / 2f) / span));
			}
			g.pop();
			return;
		}
		for (int i = 0; i < H; i++) {
			int d = Math.min(i, H - 1 - i);
			float in = d < R ? inset(d, R) : 0;
			row(g, X, Y + i, W, in, Colors.mix(top, bottom, H <= 1 ? 0 : i / (float) (H - 1)));
		}
		g.pop();
	}

	/** A control: a thin border in `edge` around a body in `fill` (which stays see-through). */
	public static void control(Gfx g, int x, int y, int w, int h, int r, int edge, int fill) {
		control(g, x, y, w, h, r, edge, fill, 1);
	}

	/** The same with a border `width` times the thin one. */
	public static void control(Gfx g, int x, int y, int w, int h, int r, int edge, int fill, int width) {
		if (w <= 0 || h <= 0) return;
		r = Math.round(r * corners);
		r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		int k = Gfx.guiScale();
		int X = x * k, Y = y * k, W = w * k, H = h * k, R = r * k;
		int line = Math.max(1, k / 3) * Math.max(1, width);
		g.push();
		g.scale(1f / k);
		if (fromPicture(R, line)) {
			g.fill(X, Y + R, X + line, Y + H - R, edge);
			g.fill(X + W - line, Y + R, X + W, Y + H - R, edge);
			g.fill(X + R, Y, X + W - R, Y + line, edge);
			g.fill(X + R, Y + H - line, X + W - R, Y + H, edge);
			cornerImages(g, X, Y, W, H, R, ring(line), edge);
			if ((fill >>> 24) != 0) {
				g.fill(X + line, Y + R, X + W - line, Y + H - R, fill);
				g.fill(X + R, Y + line, X + W - R, Y + R, fill);
				g.fill(X + R, Y + H - R, X + W - R, Y + H - line, fill);
				cornerImages(g, X, Y, W, H, R, inner(line), fill);
			}
			g.pop();
			return;
		}
		// Middle part, between the rounded corners.
		g.fill(X, Y + R, X + line, Y + H - R, edge);
		g.fill(X + W - line, Y + R, X + W, Y + H - R, edge);
		int bodyTop = Math.max(R, line);
		g.fill(X + line, Y + bodyTop, X + W - line, Y + H - bodyTop, fill);
		if (R == 0) {
			g.fill(X, Y, X + W, Y + line, edge);
			g.fill(X, Y + H - line, X + W, Y + H, edge);
		}
		int innerR = Math.max(0, R - line);
		for (int i = 0; i < Math.max(R, line); i++) {
			for (int rowY : new int[] {Y + i, Y + H - 1 - i}) {
				if (R == 0) {
					continue;
				}
				float outer = inset(i, R);
				if (i < line) {
					row(g, X, rowY, W, outer, edge);
					continue;
				}
				int inner = line + Math.round(inset(i - line, innerR));
				int solid = (int) Math.ceil(outer);
				// Border on both sides of the body, with the outer end softened as in row().
				g.fill(X + solid, rowY, X + inner, rowY + 1, edge);
				g.fill(X + W - inner, rowY, X + W - solid, rowY + 1, edge);
				float soft = solid - outer;
				if (solid > 0 && soft > 0.02f) {
					int c = faded(edge, soft);
					g.fill(X + solid - 1, rowY, X + solid, rowY + 1, c);
					g.fill(X + W - solid, rowY, X + W - solid + 1, rowY + 1, c);
				}
				g.fill(X + inner, rowY, X + W - inner, rowY + 1, fill);
			}
		}
		g.pop();
	}

	/** A frame one screen pixel wide just outside a box. */
	public static void outline(Gfx g, int x, int y, int w, int h, int color) {
		int k = Gfx.guiScale();
		int X = x * k, Y = y * k, W = w * k, H = h * k;
		g.push();
		g.scale(1f / k);
		g.fill(X - 1, Y - 1, X + W + 1, Y, color);
		g.fill(X - 1, Y + H, X + W + 1, Y + H + 1, color);
		g.fill(X - 1, Y, X, Y + H, color);
		g.fill(X + W, Y, X + W + 1, Y + H, color);
		g.pop();
	}

	/** Horizontal line one screen pixel high. */
	public static void hline(Gfx g, int x, int y, int w, int color) {
		int k = Gfx.guiScale();
		g.push();
		g.scale(1f / k);
		g.fill(x * k, y * k, (x + w) * k, y * k + 1, color);
		g.pop();
	}

	/** Vertical line one screen pixel wide. */
	public static void vline(Gfx g, int x, int y, int h, int color) {
		int k = Gfx.guiScale();
		g.push();
		g.scale(1f / k);
		g.fill(x * k, y * k, x * k + 1, (y + h) * k, color);
		g.pop();
	}

	/** A square of `size` screen pixels centred on a point, with a dark rim so it shows on anything. */
	public static void handle(Gfx g, int x, int y, int size, int color) {
		int k = Gfx.guiScale();
		int X = x * k - size / 2, Y = y * k - size / 2;
		g.push();
		g.scale(1f / k);
		g.fill(X - 1, Y - 1, X + size + 1, Y + size + 1, 0x48000000);
		g.fill(X, Y, X + size, Y + size, color);
		g.pop();
	}

	/** A soft shadow under a window. */
	public static void shadow(Gfx g, int x, int y, int w, int h, int r) {
		for (int i = 6; i >= 1; i--) rounded(g, x - i, y - i + 2, w + 2 * i, h + 2 * i, r + i, 0x0C000000);
	}

	/** A button or slider label in smooth text; false when the game's own text must draw it. */
	public static boolean label(Gfx g, String text, int x, int y, int w, int h, boolean active, int alpha) {
		float size = 8.5f;
		if (!Txt.supports(text) || Txt.width(text, size) > w - 8) return false;
		int color = Colors.alpha(active ? 0xFFFFFFFF : 0xFFA0A0A0, alpha);
		Txt.center(g, text, x + w / 2f, y + h / 2f, size, color);
		return true;
	}

	/** Minecraft writes titles and hints in white on the background, so light themes are dimmed. */
	public static int behindText(Theme t, int c) {
		return t.light ? Colors.forWhiteText(c) : c;
	}

	public static void background(Gfx g, Theme t, int alpha) {
		// Menus out of a world show the launcher's background picture when it has one.
		if (alpha == 0xFF && MenuPicture.draw(g, t)) return;
		int top = Colors.alpha(behindText(t, MenuScene.top(t)), alpha);
		int bottom = Colors.alpha(behindText(t, MenuScene.bottom(t)), alpha);
		g.gradient(0, 0, g.width(), g.height(), top, bottom);
	}

	/** The game's hotbar greys: the frame's light top-left edge, its middle and its dark bottom-right edge. */
	public static final int V_LIGHT = 0xFF939393, V_MID = 0xFF7E7E7E, V_DARK = 0xFF5D5D5D;

	/**
	 * The edge of the game's hotbar, 2 px: a black line, then grey, light at the top and left and
	 * dark at the bottom and right. `k` fades it (0..1).
	 */
	public static void vanillaEdge(Gfx g, int x, int y, int w, int h, float k) {
		int black = faded(0xFF000000, k), light = faded(V_LIGHT, k), dark = faded(V_DARK, k);
		g.fill(x, y, x + w, y + 1, black);
		g.fill(x, y + h - 1, x + w, y + h, black);
		g.fill(x, y + 1, x + 1, y + h - 1, black);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, black);
		g.fill(x + 1, y + 1, x + w - 1, y + 2, light);
		g.fill(x + 1, y + 2, x + 2, y + h - 1, light);
		g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, dark);
		g.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, dark);
	}

	/** A hotbar slot's inside: see-through dark, a little darker along the top and left. */
	public static void vanillaCell(Gfx g, int x, int y, int w, int h, float k) {
		g.fill(x, y, x + w, y + h, faded(0x78000000, k));
		g.fill(x, y, x + w, y + 1, faded(0x50000000, k));
		g.fill(x, y + 1, x + 1, y + h, faded(0x50000000, k));
	}

	/** A box like the game's hotbar: its edge, a grey line, then a see-through dark inside. */
	public static void vanillaBox(Gfx g, int x, int y, int w, int h, float k) {
		if (w < 6 || h < 6) return;
		vanillaEdge(g, x, y, w, h, k);
		int mid = faded(V_MID, k);
		g.fill(x + 2, y + 2, x + w - 2, y + 3, mid);
		g.fill(x + 2, y + h - 3, x + w - 2, y + h - 2, mid);
		g.fill(x + 2, y + 3, x + 3, y + h - 3, mid);
		g.fill(x + w - 3, y + 3, x + w - 2, y + h - 3, mid);
		vanillaCell(g, x + 3, y + 3, w - 6, h - 6, k);
	}
}
