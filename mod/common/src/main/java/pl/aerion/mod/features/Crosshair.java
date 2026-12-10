package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Gfx;

/** A crosshair of the player's own shape and colour (hud.json "features.crosshair"). */
public final class Crosshair {
	private Crosshair() {}

	/** Draws in the game's place; false leaves the game's own crosshair. */
	public static boolean draw(Gfx g) {
		// Over a window's panel the arrow pointer shows where a click goes.
		if (pl.aerion.screens.client.ScreensClient.pointing()) return true;
		HudConfig cfg = AerionClient.hud();
		if (cfg == null) return false;
		JsonObject f = cfg.feature("crosshair");
		if (!HudConfig.bool(f, "enabled", false)) return false;
		Minecraft mc = Minecraft.getInstance();
		var player = mc.player;
		if (player == null || !mc.options.getCameraType().isFirstPerson() || player.isSpectator()) return true;
		boolean target = HudConfig.flag(f, "target", false) && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY;
		int color = Chroma.parse(HudConfig.opt(f, target ? "targetColor" : "color", target ? "#ff5555" : "#ffffff"), 0xFFFFFFFF);
		int k = Gfx.guiScale(), cx = g.width() * k / 2, cy = g.height() * k / 2;
		g.push();
		g.scale(1f / k);
		paint(g, f, cx, cy, 0xFF000000 | color);
		if (HudConfig.flag(f, "level", false)) {
			// Where looking straight ahead (pitch 0) is on the screen: the longest reach at a player on
			// the same height. The game's FOV is vertical; zoom narrows it.
			double half = Math.toRadians(mc.options.fov().get() * Features.fovMultiplier() / 2.0);
			double off = Math.tan(Math.toRadians(player.getXRot())) * (g.height() * k / 2.0) / Math.tan(half);
			int lim = cy - 8 * k, ly = (int) Math.round(Math.max(-lim, Math.min(lim, off)));
			levelDot(g, f, cx, cy - ly);
		}
		if (HudConfig.flag(f, "attack", true)) {
			float strength = player.getAttackStrengthScale(0f);
			if (strength < 1f) {
				int w = 8 * k, top = cy + 7 * k;
				g.fill(cx - w, top, cx + w, top + k, 0x80000000);
				g.fill(cx - w, top, cx - w + Math.round(2 * w * strength), top + k, 0xFF000000 | color);
			}
		}
		g.pop();
		return true;
	}

	/**
	 * Coordinates are screen pixels; also used by the preview in the menu. Sizes follow the game's
	 * own GUI scale (not the menu's), so the preview is exactly as big as the crosshair in game.
	 */
	public static void paint(Gfx g, JsonObject f, int cx, int cy, int color) {
		int k = Gfx.realGuiScale();
		int size = Math.round(HudConfig.number(f, "size", 8, 1, 30) * k / 2f);
		int gap = Math.round(HudConfig.number(f, "gap", 3, 0, 20) * k / 2f);
		int t = Math.max(1, Math.round(HudConfig.number(f, "thickness", 2, 1, 8) * k / 2f));
		boolean outline = HudConfig.flag(f, "outline", true);
		switch (HudConfig.opt(f, "shape", "cross")) {
			case "dot" -> box(g, cx - t, cy - t, cx + t, cy + t, color, outline);
			case "circle" -> {
				int r = gap + size, steps = Math.max(24, r * 6);
				for (int pass = outline ? 0 : 1; pass < 2; pass++) {
					int grow = pass == 0 ? 1 : 0, c = pass == 0 ? 0xC0000000 : color;
					for (int i = 0; i < steps; i++) {
						double a = 2 * Math.PI * i / steps;
						int x = cx + (int) Math.round(Math.cos(a) * r), y = cy + (int) Math.round(Math.sin(a) * r);
						g.fill(x - t / 2 - grow, y - t / 2 - grow, x + (t + 1) / 2 + grow, y + (t + 1) / 2 + grow, c);
					}
				}
			}
			case "x" -> {
				for (int pass = outline ? 0 : 1; pass < 2; pass++) {
					int grow = pass == 0 ? 1 : 0, c = pass == 0 ? 0xC0000000 : color;
					for (int i = gap; i <= gap + size * 7 / 10; i++) {
						for (int[] s : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
							int x = cx + s[0] * i, y = cy + s[1] * i;
							g.fill(x - t / 2 - grow, y - t / 2 - grow, x + (t + 1) / 2 + grow, y + (t + 1) / 2 + grow, c);
						}
					}
				}
			}
			default -> {
				int a = t / 2, b = t - a;
				box(g, cx - gap - size, cy - a, cx - gap, cy + b, color, outline);
				box(g, cx + gap, cy - a, cx + gap + size, cy + b, color, outline);
				box(g, cx - a, cy - gap - size, cx + b, cy - gap, color, outline);
				box(g, cx - a, cy + gap, cx + b, cy + gap + size, color, outline);
			}
		}
		if (HudConfig.flag(f, "dot", false) && !"dot".equals(HudConfig.opt(f, "shape", "cross"))) {
			int a = t / 2, b = t - a;
			box(g, cx - a, cy - a, cx + b, cy + b, color, outline);
		}
	}

	/** The level mark in its own shape, size and colour. */
	public static void levelDot(Gfx g, JsonObject f, int cx, int cy) {
		int k = Gfx.realGuiScale();
		int r = Math.max(1, Math.round(HudConfig.number(f, "levelSize", 3, 1, 12) * k / 2f));
		int t = Math.max(1, Math.round(HudConfig.number(f, "thickness", 2, 1, 8) * k / 2f));
		int color = 0xFF000000 | Chroma.parse(HudConfig.opt(f, "levelColor", "#55ffff"), 0xFF55FFFF);
		boolean outline = HudConfig.flag(f, "outline", true);
		switch (HudConfig.opt(f, "levelShape", "square")) {
			case "round" -> {
				if (outline) disc(g, cx, cy, r + 1, -1, 0xC0000000);
				disc(g, cx, cy, r, -1, color);
			}
			case "ring" -> {
				int in = Math.max(0, r - Math.max(1, t * 2 / 3));
				if (outline) disc(g, cx, cy, r + 1, in - 1, 0xC0000000);
				disc(g, cx, cy, r, in, color);
			}
			case "line" -> {
				// A short level line: easy to lay on the crosshair's arms.
				int a = t / 2, b = t - a;
				box(g, cx - r * 2, cy - a, cx + r * 2, cy + b, color, outline);
			}
			default -> box(g, cx - r, cy - r, cx + r, cy + r, color, outline);
		}
	}

	/** A filled circle of radius r, with a hole of radius hole (negative: none), row by row. */
	private static void disc(Gfx g, int cx, int cy, int r, int hole, int color) {
		for (int dy = -r; dy < r; dy++) {
			double y = dy + 0.5;
			int w = (int) Math.round(Math.sqrt(Math.max(0, r * r - y * y)));
			if (w <= 0) continue;
			if (hole > 0 && Math.abs(y) < hole) {
				int h = (int) Math.round(Math.sqrt(hole * hole - y * y));
				g.fill(cx - w, cy + dy, cx - h, cy + dy + 1, color);
				g.fill(cx + h, cy + dy, cx + w, cy + dy + 1, color);
			} else {
				g.fill(cx - w, cy + dy, cx + w, cy + dy + 1, color);
			}
		}
	}

	private static void box(Gfx g, int x1, int y1, int x2, int y2, int color, boolean outline) {
		if (outline) g.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xC0000000);
		g.fill(x1, y1, x2, y2, color);
	}
}
