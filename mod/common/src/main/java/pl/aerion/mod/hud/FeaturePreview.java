package pl.aerion.mod.hud;

import com.google.gson.JsonObject;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.features.Crosshair;
import pl.aerion.mod.platform.Gfx;

/**
 * Small pictures above a game feature's settings, showing what they do as they are changed: for the
 * features whose effect can't be seen beside the menu (a name over a head, a block's outline…).
 */
final class FeaturePreview {
	private static final Identifier CROSSHAIR = Identifier.withDefaultNamespace("hud/crosshair");
	private static final Identifier HOTBAR = Identifier.withDefaultNamespace("hud/hotbar");
	private static final Identifier HOTBAR_PICK = Identifier.withDefaultNamespace("hud/hotbar_selection");
	private static final Identifier HEART_BOX = Identifier.withDefaultNamespace("hud/heart/container");
	private static final Identifier FIRE = Identifier.withDefaultNamespace("textures/block/fire_1.png");
	/** Height of the pictures that don't set their own. */
	private static final int H = 62;

	private final AerionMenu m;

	FeaturePreview(AerionMenu m) {
		this.m = m;
	}

	/** The feature's picture at the top of its settings; nothing for one without. */
	void draw(String id, JsonObject f) {
		switch (id) {
			case "crosshair" -> crosshair(f);
			case "overlays" -> fire(f);
			case "nameTags" -> scene(() -> nameTags(f));
			case "tntTimer" -> scene(() -> tnt(f));
			case "blockOutline" -> scene(() -> blockOutline(f));
			case "hitboxes" -> scene(() -> hitbox(f));
			default -> {}
		}
	}

	/** Sky and grass across the column, cut to its edges, with `body` drawn on them. */
	private void scene(Runnable body) {
		int ground = m.y + H * 13 / 20;
		m.g.scissor(m.x, m.y, m.x + m.colW, m.y + H);
		m.g.gradient(m.x, m.y, m.x + m.colW, ground, 0xFF5E8FE6, 0xFFA9CBFF);
		m.g.gradient(m.x, ground, m.x + m.colW, m.y + H, 0xFF6A9A45, 0xFF4B7D2E);
		body.run();
		m.g.endScissor();
		Draw.outline(m.g, m.x, m.y, m.colW, H, Colors.alpha(m.line, 0xC0));
		m.y += H + 6;
	}

	private static int color(JsonObject f, String key, String def) {
		return 0xFF000000 | Chroma.parse(HudConfig.opt(f, key, def), 0xFFFFFFFF);
	}

	/** A plain name and one with a team's colour, as they float over heads. */
	private void nameTags(JsonObject f) {
		int own = color(f, "color", "#ffffff"), team = HudConfig.flag(f, "recolor", false) ? own : 0xFF55FFFF;
		nameTag(f, "Steve", m.x + m.colW / 4, own);
		nameTag(f, "[VIP] Alex", m.x + m.colW * 3 / 4, team);
	}

	private void nameTag(JsonObject f, String name, int cx, int color) {
		int w = Gfx.textWidth(name), box = HudConfig.number(f, "background", 25, 0, 100) * 255 / 100;
		m.g.push();
		m.g.translate(cx, m.y + H / 2f);
		m.g.scale(HudConfig.number(f, "scale", 100, 50, 200) / 100f);
		m.g.fill(-w / 2 - 1, -5, w - w / 2 + 1, 5, Colors.alpha(color(f, "backgroundColor", "#000000"), box));
		m.g.text(name, -w / 2, -4, color, HudConfig.flag(f, "shadow", false));
		m.g.pop();
	}

	/** Lit TNT counting down over and over, the number in the colour it has at that moment. */
	private void tnt(JsonObject f) {
		float left = 4f - System.currentTimeMillis() % 4000 / 1000f;
		int color = color(f, "startColor", "#55ff55");
		if (HudConfig.flag(f, "fade", true)) {
			int middle = color(f, "midColor", "#ffe25a"), end = color(f, "endColor", "#ff4040");
			color = left > 2f ? Colors.mix(middle, color, (left - 2f) / 2f) : Colors.mix(end, middle, left / 2f);
		}
		item(new ItemStack(Items.TNT), m.x + m.colW / 2, m.y + H - 20, 2f);
		String text = String.format(java.util.Locale.ROOT, "%.1f", left);
		m.g.push();
		m.g.translate(m.x + m.colW / 2f, m.y + 14);
		m.g.scale(1.2f * HudConfig.number(f, "scale", 100, 50, 300) / 100f);
		m.g.text(text, -Gfx.textWidth(text) / 2, -4, color, false);
		m.g.pop();
	}

	private void item(ItemStack stack, int cx, int cy, float scale) {
		m.g.push();
		m.g.translate(cx, cy);
		m.g.scale(scale);
		m.g.item(stack, -8, -8);
		m.g.pop();
	}

	/** A block in its outline: corners where the game draws a block's in an inventory slot. */
	private void blockOutline(JsonObject f) {
		float s = 3f, cx = m.x + m.colW / 2f, cy = m.y + H / 2f;
		item(new ItemStack(Items.STONE), Math.round(cx), Math.round(cy), s);
		// In slot pixels from the middle: half the width, the side edges' half height, the top's half depth.
		float side = 7.07f * s, wall = 4.33f * s, slant = 3.54f * s;
		int fill = HudConfig.number(f, "fill", 0, 0, 100) * 255 / 100;
		if (fill > 0) {
			int tint = Colors.alpha(color(f, "fillColor", "accent"), fill);
			for (int row = Math.round(-wall - slant); row < wall + slant; row++) {
				float half = Math.min(side, (wall + slant - Math.abs(row)) / slant * side);
				m.g.fill(Math.round(cx - half), Math.round(cy) + row, Math.round(cx + half), Math.round(cy) + row + 1, tint);
			}
		}
		int line = Colors.alpha(color(f, "color", "#ffffff"), HudConfig.number(f, "opacity", 100, 0, 100) * 255 / 100);
		float w = HudConfig.number(f, "width", 2, 1, 8) / 2f;
		float[][] corners = {{0, -wall - slant}, {side, -wall}, {side, wall}, {0, wall + slant}, {-side, wall}, {-side, -wall}};
		for (int i = 0; i < 6; i++) line(cx + corners[i][0], cy + corners[i][1], cx + corners[(i + 1) % 6][0], cy + corners[(i + 1) % 6][1], w, line);
		for (int i = 1; i < 6; i += 2) line(cx, cy - wall + slant, cx + corners[i][0], cy + corners[i][1], w, line);
	}

	private void line(float x0, float y0, float x1, float y1, float width, int color) {
		m.g.push();
		m.g.translate(x0, y0);
		m.g.rotate((float) Math.atan2(y1 - y0, x1 - x0));
		// Hundredths of a unit: fills take whole numbers.
		m.g.scale(0.01f);
		int half = Math.round(width * 50);
		m.g.fill(0, -half, Math.round((float) Math.hypot(x1 - x0, y1 - y0) * 100), half, color);
		m.g.pop();
	}

	/** You in your box, which takes turns between its colours: far, within reach, aimed at. */
	private void hitbox(JsonObject f) {
		int cx = m.x + m.colW / 2, top = m.y + 5, bottom = m.y + H - 4, half = (bottom - top) / 6;
		m.g.player(cx - 24, top, cx + 24, bottom, 0f, false);
		java.util.List<Integer> colors = new java.util.ArrayList<>(java.util.List.of(color(f, "color", "#ffffff")));
		if (HudConfig.flag(f, "reach", true)) colors.add(color(f, "reachColor", "#ff5555"));
		if (HudConfig.flag(f, "aim", false)) colors.add(color(f, "aimColor", "#ffe25a"));
		int color = colors.get((int) (System.currentTimeMillis() / 1400 % colors.size()));
		m.g.layer();
		int fill = HudConfig.number(f, "fill", 0, 0, 100) * 255 / 100;
		if (fill > 0) m.g.fill(cx - half, top, cx + half, bottom, Colors.alpha(color, fill));
		float w = HudConfig.number(f, "width", 2, 1, 6) / 2f;
		float[][] corners = {{cx - half, top}, {cx + half, top}, {cx + half, bottom}, {cx - half, bottom}};
		for (int i = 0; i < 4; i++) line(corners[i][0], corners[i][1], corners[(i + 1) % 4][0], corners[(i + 1) % 4][1], w, color);
	}

	/**
	 * A small game screen on fire: sky, ground, the crosshair, hearts and hotbar, with the game's
	 * two flames placed as the game puts them (the right one mirrored), lowered and see-through as
	 * the two sliders say. The HUD stays on top, as in the game, where the fire is drawn with the
	 * world.
	 */
	private void fire(JsonObject f) {
		int w = m.colW, h = Math.max(70, Math.min(120, w * 9 / 32));
		m.g.scissor(m.x, m.y, m.x + w, m.y + h);
		m.g.gradient(m.x, m.y, m.x + w, m.y + h * 11 / 20, 0xFF5E8FE6, 0xFFA9CBFF);
		m.g.gradient(m.x, m.y + h * 11 / 20, m.x + w, m.y + h, 0xFF5F9440, 0xFF3F6B27);
		m.g.fill(m.x, m.y + h * 11 / 20, m.x + w, m.y + h * 11 / 20 + 1, 0xFF7DB356);
		float drop = HudConfig.number(f, "fireDrop", 0, 0, 100) / 100f;
		int alpha = HudConfig.number(f, "fireOpacity", 90, 0, 100) * 255 / 100;
		if (drop < 1f && alpha > 0) {
			// Placed as in the game (measured on a 16:9 screen): flame tips at two fifths, the bright
			// bottoms of the flames on the screen's edge, each a bit over half the width.
			int frame = (int) (System.currentTimeMillis() / 50 % 32), fw = w * 62 / 100, fh = h * 90 / 100, base = m.y + h * 12 / 100;
			int top = base + Math.round(drop * (m.y + h - base)), tint = alpha << 24 | 0xFFFFFF;
			m.g.stretch(FIRE, m.x - w * 6 / 100, top, fw, fh, 0, frame * 16, 16, 16, 16, 512, tint);
			m.g.stretch(FIRE, m.x + w - fw + w * 6 / 100, top, fw, fh, 16, (frame + 13) % 32 * 16, -16, 16, 16, 512, tint);
		}
		int tint = HudConfig.number(f, "tintOpacity", 0, 0, 80) * 255 / 100;
		if (tint > 0) m.g.fill(m.x, m.y, m.x + w, m.y + h, Colors.alpha(color(f, "tint", "#ff0000"), tint));
		// The HUD, at half the game's size.
		m.g.sprite(CROSSHAIR, m.x + w / 2 - 4, m.y + h / 2 - 4, 8, 8);
		int hx = m.x + w / 2 - 46, hy = m.y + h - 13;
		m.g.push();
		m.g.translate(hx, hy);
		m.g.scale(0.5f);
		m.g.sprite(HOTBAR, 0, 0, 182, 22);
		m.g.sprite(HOTBAR_PICK, -1, -1, 24, 23);
		for (int i = 0; i < 10; i++) {
			m.g.sprite(HEART_BOX, 1 + i * 8, -11, 9, 9);
			m.g.sprite(pl.aerion.mod.features.MountStats.HEART, 1 + i * 8, -11, 9, 9);
		}
		m.g.pop();
		m.g.endScissor();
		Draw.outline(m.g, m.x, m.y, w, h, Colors.alpha(m.line, 0xC0));
		m.y += h + 6;
	}

	/** The crosshair on a sample of sky and ground. */
	private void crosshair(JsonObject f) {
		// Drawn in screen pixels at the game's size: the strip grows for a big one.
		int k = Gfx.guiScale(), reach = (HudConfig.number(f, "size", 8, 1, 30) + HudConfig.number(f, "gap", 3, 0, 20)) * Gfx.realGuiScale();
		int h = Math.max(34, (reach + 12) / k + 1);
		m.g.gradient(m.x, m.y, m.x + m.colW, m.y + h / 2, 0xFF6F9BE8, 0xFFA8C8FF);
		m.g.gradient(m.x, m.y + h / 2, m.x + m.colW, m.y + h, 0xFF6A9A45, 0xFF4B7D2E);
		m.g.push();
		m.g.scale(1f / k);
		Crosshair.paint(m.g, f, (m.x + m.colW / 2) * k, (m.y + h / 2) * k, 0xFF000000 | Chroma.parse(HudConfig.opt(f, "color", "#ffffff"), 0xFFFFFFFF));
		// The level mark sits on the horizon; shown a little above, as when looking slightly down.
		if (HudConfig.flag(f, "level", false)) Crosshair.levelDot(m.g, f, (m.x + m.colW / 2) * k, (m.y + h / 2) * k - Math.max(6, reach / 2));
		m.g.pop();
		m.y += h + 5;
	}
}
