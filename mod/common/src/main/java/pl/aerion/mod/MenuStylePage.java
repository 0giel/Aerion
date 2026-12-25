package pl.aerion.mod;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.hud.Page;
import pl.aerion.mod.platform.EditorScreen;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;
import pl.aerion.mod.title.TitleMenu;

/**
 * The title screen's look in a panel on its right, the screen itself still showing (live):
 * background (aurora, a picture, the game's panorama, your world; colours, motion, particles), which buttons show, whether
 * they wear the theme, and the theme. Everything is saved at once, like the Aerion menu.
 */
public final class MenuStylePage implements Page {
	private record Hit(int x, int y, int w, int h, Runnable run) {}

	private record Slider(int x, int y, int w, int min, int max, IntConsumer set) {}

	/** A part of the colour picker: pressed and dragged, it gets where the pointer is, 0 to 1 each way. */
	private record Area(int x, int y, int w, int h, Place set) {}

	private interface Place {
		void at(float fx, float fy);
	}

	private final List<Hit> hits = new ArrayList<>();
	private final List<Slider> sliders = new ArrayList<>();
	private Slider dragging;
	private final List<Area> areas = new ArrayList<>();
	private Area picking;
	/** The colour whose picker is open, and its hue, saturation and value (a hue survives black and white). */
	private String openColor;
	private float[] hsv;
	/** Just opened: the panel scrolls until the whole picker is in view. */
	private boolean reveal;
	/** The colour code being typed, without its #; null when none is. */
	private String code;
	private int scroll, contentH, viewH;
	/** The scrolled part: what is drawn there only takes clicks inside it (not under the footer). */
	private int clipTop, clipBottom, contentFrom, contentTo;
	private float slideIn;
	private long opened = System.nanoTime();

	private static final int W = 196, PAD = 10, ROW = 18;

	@Override
	public boolean veil() {
		return false;
	}

	@Override
	public boolean showParent() {
		return true;
	}

	private static JsonObject menus() {
		return AerionClient.hud().feature("menus");
	}

	private static String opt(String key, String fallback) {
		return HudConfig.opt(menus(), key, fallback);
	}

	private static void set(String key, String value) {
		JsonObject f = menus();
		JsonObject o = f.has("options") && f.get("options").isJsonObject() ? f.getAsJsonObject("options") : new JsonObject();
		o.addProperty(key, value);
		f.add("options", o);
		AerionClient.saveHud();
	}

	/** The title screen lays itself out again (buttons shown or hidden, the player card). */
	private static void relayout() {
		if (Game.screen() instanceof EditorScreen s) s.refreshParent();
	}

	// --- Drawing ---------------------------------------------------------------------------------

	private int text, muted, surface, control, accent, accentText, line;

	@Override
	public void render(Gfx g, int mouseX, int mouseY) {
		Theme t = AerionClient.theme();
		text = t != null ? t.text : 0xFFFFFFFF;
		muted = t != null ? t.textMuted : 0xFFAAAAAA;
		surface = t != null ? t.surface : 0xFF1E1E22;
		control = t != null ? t.surface2 : 0xFF2A2A30;
		accent = t != null ? t.accent : 0xFF7AA2FF;
		accentText = t != null ? t.accentText : 0xFF000000;
		line = t != null ? t.border : 0xFF3A3A40;
		hits.clear();
		sliders.clear();
		areas.clear();
		// Slides in from the right.
		slideIn = Math.min(1f, (System.nanoTime() - opened) / 2.2e8f);
		float ease = 1 - (1 - slideIn) * (1 - slideIn);
		// The bottom stays clear of the game's version and copyright lines.
		int x0 = g.width() - Math.round((W + 8) * ease), top = 8, h = g.height() - 22;
		Draw.shadow(g, x0, top, W, h, 8);
		Draw.rounded(g, x0, top, W, h, 8, Colors.alpha(surface, 0xF4));
		Txt.Display.draw(g, Lang.tr("aerion.look.title"), x0 + PAD, top + 12, 8.5f, text);
		closeButton(g, x0 + W - 22, top + 5, mouseX, mouseY);
		viewH = h - 34 - 28;
		g.scissor(x0, top + 26, x0 + W, top + 26 + viewH);
		clipTop = top + 26;
		clipBottom = top + 26 + viewH;
		contentFrom = hits.size();
		int y = top + 30 - scroll, x = x0 + PAD, w = W - 2 * PAD;
		int startY = y;

		// Each part in a card of its own, under its heading: buttons, background, colours, particles,
		// what the title screen shows, the theme.
		// One look for the game's buttons and the Aerion menu (its "Menu look"); vanilla keeps the
		// game's own buttons.
		y = heading(g, Lang.tr("aerion.look.style"), x, y);
		int c0 = y = cardStart(g, "buttons", x, y, w);
		String lookNow = MenuLook.look();
		y = segments(g, x, y, w, new String[] {"lookTheme", "lookGlass", "lookSolid", "lookBlocky", "lookNeon"}, lookNow,
				mouseX, mouseY, v -> {
					set("look", v);
					if (v.equals("lookBlocky") != lookNow.equals("lookBlocky")) {
						MenuLook.refresh();
						relayout();
					}
				});
		// The buttons' colour (not with the game's own buttons).
		if (!lookNow.equals("lookBlocky")) y = colors(g, Lang.tr("aerion.look.buttonColor"), "buttonColor", x, y + 2, w, mouseX, mouseY);
		y = cardEnd("buttons", c0, y);

		// Where the title screen has its buttons.
		y = heading(g, Lang.tr("aerion.opt.menus.title"), x, y);
		c0 = y = cardStart(g, "title", x, y, w);
		String layout = TitleMenu.layout();
		y = segments(g, x, y, w, new String[] {"cards", "center", "classic"}, layout, mouseX, mouseY, v -> {
			set("title", v);
			relayout();
		});
		if (!layout.equals("classic")) y = toggle(g, Lang.tr("aerion.look.recent"), x, y, w, !"0".equals(opt("recent", "1")), mouseX, mouseY, v -> {
			set("recent", v ? "1" : "0");
			relayout();
		});
		y = cardEnd("title", c0, y);

		y = heading(g, Lang.tr("aerion.look.background"), x, y);
		c0 = y = cardStart(g, "background", x, y, w);
		String scene = MenuScene.mode();
		y = segments(g, x, y, w, new String[] {"aurora", "picture", "panorama", "world"}, scene, mouseX, mouseY, this::scene);
		boolean file = "picture".equals(scene), turn = "world".equals(scene), flat = !file && !turn && !"panorama".equals(scene);
		if (file || turn) y = pictures(g, x, y, w, turn, mouseX, mouseY);
		if (file) {
			y = toggle(g, Lang.tr("aerion.opt.menus.autoShots"), x, y, w, "1".equals(opt("autoShots", "0")), mouseX, mouseY, v -> set("autoShots", v ? "1" : "0"));
			y = toggle(g, Lang.tr("aerion.opt.menus.rotate"), x, y, w, "1".equals(opt("rotate", "0")), mouseX, mouseY, v -> set("rotate", v ? "1" : "0")) + 3;
		}
		if (file) y = slider(g, Lang.tr("aerion.look.blur"), x, y, w, number("blur", 6), 6, 0, 20, mouseX, mouseY, v -> set("blur", String.valueOf(v)));
		if (!flat) y = slider(g, Lang.tr("aerion.look.dim"), x, y, w, number("dim", 55), 55, 0, 90, mouseX, mouseY, v -> set("dim", String.valueOf(v)));
		if (flat || file) y = slider(g, Lang.tr("aerion.look.motion"), x, y, w, number("motion", 100), 100, 0, 300, mouseX, mouseY, v -> set("motion", String.valueOf(v)));
		y = cardEnd("background", c0, y);

		y = heading(g, Lang.tr("aerion.look.colors"), x, y);
		c0 = y = cardStart(g, "colors", x, y, w);
		y = colors(g, Lang.tr(flat ? "aerion.look.top" : "aerion.look.shadeTop"), "bgTop", x, y, w, mouseX, mouseY);
		y = colors(g, Lang.tr(flat ? "aerion.look.bottom" : "aerion.look.shadeBottom"), "bgBottom", x, y, w, mouseX, mouseY);
		if (flat) {
			y = colors(g, Lang.tr("aerion.look.aurora"), "auroraColor", x, y, w, mouseX, mouseY);
			y = slider(g, Lang.tr("aerion.look.auroraStrength"), x, y, w, number("aurora", 100), 100, 0, 200, mouseX, mouseY, v -> set("aurora", String.valueOf(v)));
		}
		y = cardEnd("colors", c0, y);

		y = heading(g, Lang.tr("aerion.look.particles"), x, y);
		c0 = y = cardStart(g, "particles", x, y, w);
		y = segments(g, x, y, w, new String[] {"auto", "none", "sparkles", "dust", "snow"}, opt("bgParticles", "auto"),
				mouseX, mouseY, v -> set("bgParticles", v));
		y = cardEnd("particles", c0, y);

		y = heading(g, Lang.tr("aerion.look.shown"), x, y);
		c0 = y = cardStart(g, "shown", x, y, w);
		y = toggle(g, Lang.tr("aerion.look.realms"), x, y, w, !MenuLook.hidden("realms"), mouseX, mouseY, v -> {
			set("show.realms", v ? "1" : "0");
			relayout();
		});
		y = toggle(g, Lang.tr("aerion.look.icons"), x, y, w, !MenuLook.hidden("icons"), mouseX, mouseY, v -> {
			set("show.icons", v ? "1" : "0");
			relayout();
		});
		y = toggle(g, Lang.tr("aerion.look.player"), x, y, w, !"0".equals(opt("player", "1")), mouseX, mouseY, v -> {
			set("player", v ? "1" : "0");
			relayout();
		});
		Minecraft mc = Minecraft.getInstance();
		boolean splash = !mc.options.hideSplashTexts().get();
		y = toggle(g, Lang.tr("aerion.look.splash"), x, y, w, splash, mouseX, mouseY, v -> {
			mc.options.hideSplashTexts().set(!v);
			mc.options.save();
			relayout();
		});
		y = cardEnd("shown", c0, y);

		Theme now = AerionClient.theme();
		if (now != null && !now.choices.isEmpty()) {
			y = heading(g, Lang.tr("aerion.look.theme"), x, y);
			int tw = (w - 6) / 3, th = 24, i = 0;
			for (Theme.Choice c : now.choices) {
				int tx = x + (i % 3) * (tw + 3), ty = y + (i / 3) * (th + 3);
				boolean on = c.id().equals(now.id);
				boolean over = inside(mouseX, mouseY, tx, ty, tw, th);
				if (on) Draw.rounded(g, tx - 1, ty - 1, tw + 2, th + 2, 4, accent);
				Draw.rounded(g, tx, ty, tw, th, 3, c.bg());
				Draw.rounded(g, tx + 4, ty + 4, 6, 6, 2, c.accent());
				if (over && !on) Draw.outline(g, tx, ty, tw, th, Colors.alpha(text, 0x80));
				String name = c.name();
				while (name.length() > 1 && Txt.width(name, 6f) > tw - 8) name = name.substring(0, name.length() - 1);
				Txt.draw(g, name, tx + 4, ty + th - 7, 6f, Colors.luminance(c.bg()) > 0.55f ? 0xFF1A1A1A : 0xFFF2F2F2);
				if (!on) hits.add(new Hit(tx, ty, tw, th, () -> AerionClient.requestTheme(c.id())));
				i++;
			}
			y += ((now.choices.size() + 2) / 3) * (th + 3);
		}
		contentH = y - startY + 8;
		g.endScissor();
		// A thin bar shows that there is more below.
		if (contentH > viewH) {
			int barH = Math.max(16, viewH * viewH / contentH);
			int barY = clipTop + Math.round((viewH - barH) * scroll / (float) (contentH - viewH));
			Draw.rounded(g, x0 + W - 5, barY, 2, barH, 1, Colors.alpha(text, 0x50));
		}
		contentTo = hits.size();

		// Footer: done.
		int fy = top + h - 26;
		Draw.hline(g, x0 + PAD, fy - 4, W - 2 * PAD, Colors.alpha(line, 0x80));
		String done = Lang.tr("aerion.look.done");
		int dw = Math.round(Txt.width(done, 7f)) + 20;
		button(g, x0 + W - PAD - dw, fy, dw, 18, done, true, mouseX, mouseY, null);
	}

	private final MenuThumbs thumbs = new MenuThumbs();
	private List<java.nio.file.Path> pictures;
	private long picturesAt;
	/** The panorama whose bin was clicked: another click on it deletes it, one anywhere else keeps it. */
	private java.nio.file.Path deleting;

	private void scene(String v) {
		pictures = null; // the other kind is listed now
		set("scene", v);
	}

	/** The player's own pictures and screenshots, or their panoramas, three in a row, and the folder to add more. */
	private int pictures(Gfx g, int x, int y, int w, boolean turn, int mx, int my) {
		long now = System.currentTimeMillis();
		if (pictures == null || now - picturesAt > 3000) {
			pictures = turn ? MenuPanorama.all() : MenuScene.pictures();
			picturesAt = now;
		}
		String option = turn ? "panorama" : "picture", chosen = opt(option, "");
		boolean rotate = !turn && "1".equals(opt("rotate", "0"));
		int tw = (w - 6) / 3, th = tw * 9 / 16, i = 0, shown = Math.min(pictures.size(), 24);
		for (java.nio.file.Path p : pictures.subList(0, shown)) {
			int tx = x + (i % 3) * (tw + 3), ty = y + (i / 3) * (th + 3);
			i++;
			String id = turn ? p.getFileName().toString() : MenuScene.pictureId(p);
			boolean on = !rotate && id.equals(chosen), asked = p.equals(deleting);
			// Only what is in view is read and drawn.
			if (ty + th > clipTop && ty < clipBottom) {
				g.fill(tx, ty, tx + tw, ty + th, control);
				thumbs.draw(g, turn ? MenuPanorama.side(p, 0) : p, tx, ty, tw, th);
				if (on) {
					Draw.outline(g, tx, ty, tw, th, accent);
					Draw.outline(g, tx + 1, ty + 1, tw - 2, th - 2, accent);
				} else if (inside(mx, my, tx, ty, tw, th)) {
					Draw.outline(g, tx, ty, tw, th, Colors.alpha(text, 0xA0));
				}
				if (asked) {
					g.fill(tx, ty, tx + tw, ty + th, 0xD0B3261E);
					Txt.center(g, Lang.tr("aerion.look.deleteAsk"), tx + tw / 2f, ty + th / 2f, 7f, 0xFFFFFFFF);
				} else if (turn && inside(mx, my, tx, ty, tw, th)) {
					// The bin shows on the picture under the pointer only.
					boolean bin = inside(mx, my, tx + tw - 13, ty + 2, 11, 11);
					Draw.rounded(g, tx + tw - 13, ty + 2, 11, 11, 3, bin ? 0xFFB3261E : 0xB0000000);
					Icons.draw(g, "trash", tx + tw - 11, ty + 4, 7, 0xFFFFFFFF);
				}
			}
			if (asked) {
				hits.add(new Hit(tx, ty, tw, th, () -> {
					MenuPanorama.delete(p);
					if (on) set(option, "");
					pictures = null;
				}));
				continue;
			}
			if (turn) hits.add(new Hit(tx + tw - 13, ty + 2, 11, 11, () -> deleting = p));
			// The launcher takes a name of at most 260 bytes.
			if (!on && id.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 260) hits.add(new Hit(tx, ty, tw, th, () -> {
				set(option, id);
				if (rotate) set("rotate", "0");
			}));
		}
		y += (shown + 2) / 3 * (th + 3);
		y = note(g, Lang.tr(shown > 0 ? "aerion.look.takeMore" : turn ? "aerion.look.noPanoramas" : "aerion.look.noPictures"), x, y, w);
		String open = Lang.tr("aerion.look.folder");
		button(g, x, y + 1, Math.round(Txt.width(open, 7f)) + 16, 15, open, false, mx, my, () -> {
			try {
				java.nio.file.Files.createDirectories(MenuScene.folder());
				Game.openPath(MenuScene.folder());
			} catch (java.io.IOException e) {
				AerionClient.warnOnce("menu-pictures-folder", e);
			}
		});
		return y + 21;
	}

	/** A label with its colour; a click opens the picker under it. The arrow goes back to the theme's. */
	private int colors(Gfx g, String label, String key, int x, int y, int w, int mx, int my) {
		String now = opt(key, "theme");
		boolean own = !"theme".equals(now), open = key.equals(openColor), over = inside(mx, my, x, y, w, ROW);
		int color = own ? Theme.color(now, 0xFFFFFFFF) : themeColor(key);
		if (over) Draw.rounded(g, x - 3, y, w + 6, ROW, 3, Colors.alpha(text, 0x10));
		Txt.draw(g, label, x, y + ROW / 2f, 7f, text);
		Icons.draw(g, open ? "chevronUp" : "chevronDown", x + w - 9, y + 5, 8, over ? text : muted);
		int sx = x + w - 38;
		Draw.rounded(g, sx - 1, y + 3, 26, 12, 4, Colors.alpha(text, 0x50));
		Draw.rounded(g, sx, y + 4, 24, 10, 3, 0xFF000000 | color);
		if (own) {
			boolean back = inside(mx, my, sx - 16, y + 3, 12, 12);
			if (back) Draw.rounded(g, sx - 16, y + 3, 12, 12, 2, control);
			Icons.draw(g, "undo", sx - 14, y + 5, 8, back ? text : muted);
			hits.add(new Hit(sx - 16, y + 3, 12, 12, () -> {
				code = null;
				set(key, "theme");
			}));
		}
		hits.add(new Hit(x - 3, y, w + 6, ROW, () -> {
			openColor = open ? null : key;
			code = null;
			hsv = null;
			reveal = !open;
		}));
		y += ROW + 2;
		return open ? picker(g, key, color, x, y, w, mx, my) : y;
	}

	private static int themeColor(String key) {
		Theme t = AerionClient.theme();
		if (t == null) return 0xFF000000;
		return switch (key) {
			case "bgTop" -> MenuScene.top(t);
			case "bgBottom" -> MenuScene.bottom(t);
			case "buttonColor" -> t.accent;
			default -> MenuScene.aurora(t);
		};
	}

	/** Saturation and brightness, hue, and the code to type. */
	private int picker(Gfx g, String key, int color, int x, int y, int w, int mx, int my) {
		if (hsv == null || (Colors.hsv(hsv[0], hsv[1], hsv[2]) & 0xFFFFFF) != (color & 0xFFFFFF)) hsv = Colors.toHsv(color);
		float[] c = hsv;
		int h = 56;
		for (int i = 0; i < w; i++) g.gradient(x + i, y, x + i + 1, y + h, Colors.hsv(c[0], (float) i / (w - 1), 1f), 0xFF000000);
		knob(g, x + c[1] * (w - 1), y + (1 - c[2]) * (h - 1), color);
		areas.add(new Area(x, y, w, h, (fx, fy) -> {
			c[1] = fx;
			c[2] = 1 - fy;
			pick(key, c);
		}));
		y += h + 6;
		for (int i = 0; i < w; i++) g.fill(x + i, y, x + i + 1, y + 7, Colors.hsv((float) i / w, 1f, 1f));
		knob(g, x + c[0] * (w - 1), y + 3.5f, Colors.hsv(c[0], 1f, 1f));
		areas.add(new Area(x, y - 2, w, 11, (fx, fy) -> {
			c[0] = Math.min(0.999f, fx);
			// Black, white and grey have no hue to change, so a colour comes out of them first.
			if (c[2] < 0.1f) c[2] = 0.8f;
			if (c[1] < 0.1f) c[1] = 0.8f;
			pick(key, c);
		}));
		y += 13;
		boolean typing = code != null;
		int fw = 64;
		if (typing) Draw.rounded(g, x - 1, y - 1, fw + 2, 17, 4, accent);
		Draw.rounded(g, x, y, fw, 15, 3, typing || !inside(mx, my, x, y, fw, 15) ? control : Colors.mix(control, text, 0.1f));
		String shown = typing ? "#" + code + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : hex(color);
		Txt.draw(g, shown, x + 7, y + 7.5f, 7f, text);
		hits.add(new Hit(x, y, fw, 15, () -> code = ""));
		y += 22;
		if (reveal) {
			reveal = false;
			if (y > clipBottom) scroll += y - clipBottom;
		}
		return y;
	}

	private void pick(String key, float[] c) {
		code = null;
		set(key, hex(Colors.hsv(c[0], c[1], c[2])));
	}

	private static void knob(Gfx g, float cx, float cy, int color) {
		int kx = Math.round(cx), ky = Math.round(cy);
		Draw.rounded(g, kx - 5, ky - 5, 10, 10, 5, 0x70000000);
		Draw.rounded(g, kx - 4, ky - 4, 8, 8, 4, 0xFFFFFFFF);
		Draw.rounded(g, kx - 3, ky - 3, 6, 6, 3, 0xFF000000 | color);
	}

	private static String hex(int argb) {
		return String.format("#%06x", argb & 0xFFFFFF);
	}

	@Override
	public boolean charTyped(int codepoint) {
		if (code == null || openColor == null) return false;
		if (Character.digit(codepoint, 16) >= 0) {
			code += Character.toLowerCase((char) codepoint);
			if (code.length() == 6) {
				set(openColor, "#" + code);
				code = null;
			}
		}
		return true;
	}

	@Override
	public boolean keyPressed(InputConstants.Key key) {
		if (code == null) return false;
		int k = key.getValue();
		if (k == InputConstants.KEY_BACKSPACE) {
			if (!code.isEmpty()) code = code.substring(0, code.length() - 1);
		} else if (k == InputConstants.KEY_ESCAPE || k == InputConstants.KEY_RETURN) {
			code = null;
		}
		return true;
	}

	private int number(String key, int fallback) {
		try {
			return Integer.parseInt(opt(key, String.valueOf(fallback)));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	/** Each card's height last frame: its background is drawn before what is in it. */
	private final java.util.Map<String, Integer> cards = new java.util.HashMap<>();

	private int cardStart(Gfx g, String key, int x, int y, int w) {
		Integer h = cards.get(key);
		if (h != null) Draw.rounded(g, x - 5, y, w + 10, h, 5, Colors.mix(surface, 0xFF000000, 0.22f));
		return y + 5;
	}

	private int cardEnd(String key, int start, int y) {
		cards.put(key, y - start + 5 + 4);
		return y + 4 + 8;
	}

	private int heading(Gfx g, String s, int x, int y) {
		Txt.Display.draw(g, s.toUpperCase(java.util.Locale.ROOT), x, y + 5, 5.5f, muted);
		return y + 13;
	}

	private int note(Gfx g, String s, int x, int y, int w) {
		StringBuilder row = new StringBuilder();
		for (String word : s.split(" ")) {
			String next = row.isEmpty() ? word : row + " " + word;
			if (Txt.width(next, 6f) > w && !row.isEmpty()) {
				Txt.draw(g, row.toString(), x, y + 4, 6f, muted);
				y += 9;
				row = new StringBuilder(word);
			} else {
				row = new StringBuilder(next);
			}
		}
		if (!row.isEmpty()) {
			Txt.draw(g, row.toString(), x, y + 4, 6f, muted);
			y += 9;
		}
		return y + 3;
	}

	private int segments(Gfx g, int x, int y, int w, String[] values, String now, int mx, int my, java.util.function.Consumer<String> set) {
		Draw.rounded(g, x, y, w, ROW, 4, control);
		int sw = (w - 4) / values.length;
		for (int i = 0; i < values.length; i++) {
			int sx = x + 2 + i * sw;
			boolean on = values[i].equals(now), over = inside(mx, my, sx, y + 2, sw, ROW - 4);
			if (on) Draw.rounded(g, sx, y + 2, sw, ROW - 4, 3, accent);
			else if (over) Draw.rounded(g, sx, y + 2, sw, ROW - 4, 3, Colors.alpha(text, 0x18));
			Txt.center(g, Lang.tr(values[i].equals("auto") ? "aerion.look.auto" : "aerion.choice." + values[i]), sx + sw / 2f, y + ROW / 2f, 6.5f, on ? accentText : text);
			String v = values[i];
			if (!on) hits.add(new Hit(sx, y + 2, sw, ROW - 4, () -> set.accept(v)));
		}
		return y + ROW + 5;
	}

	private int toggle(Gfx g, String label, int x, int y, int w, boolean on, int mx, int my, java.util.function.Consumer<Boolean> set) {
		boolean over = inside(mx, my, x, y, w, ROW);
		if (over) Draw.rounded(g, x - 3, y, w + 6, ROW, 3, Colors.alpha(text, 0x10));
		Txt.draw(g, label, x, y + ROW / 2f, 7f, text);
		int sx = x + w - 20, sy = y + (ROW - 10) / 2;
		Draw.rounded(g, sx, sy, 20, 10, 5, on ? accent : control);
		Draw.rounded(g, on ? sx + 11 : sx + 1, sy + 1, 8, 8, 4, on ? accentText : muted);
		hits.add(new Hit(x - 3, y, w + 6, ROW, () -> set.accept(!on)));
		return y + ROW + 1;
	}

	private int slider(Gfx g, String label, int x, int y, int w, int value, int def, int min, int max, int mx, int my, IntConsumer set) {
		Txt.draw(g, label, x, y + 6, 7f, text);
		String v = String.valueOf(value);
		float vw = Txt.width(v, 6.5f);
		Txt.draw(g, v, x + w - vw, y + 6, 6.5f, muted);
		// Back to the default: a small arrow before the number, faint while it already is the default.
		int rx = Math.round(x + w - vw - 14), ry = y - 2;
		boolean changed = value != def, over = changed && inside(mx, my, rx, ry, 12, 12);
		if (over) Draw.rounded(g, rx, ry, 12, 12, 2, control);
		Icons.draw(g, "undo", rx + 2, ry + 2, 8, over ? text : changed ? muted : Colors.alpha(muted, 0x40));
		if (changed) hits.add(new Hit(rx, ry, 12, 12, () -> set.accept(def)));
		int ty = y + 14, tw = w;
		float f = (value - min) / (float) Math.max(1, max - min);
		Draw.slider(g, x, ty, tw, 4, f, 9, control, accent, inside(mx, my, x, ty - 5, tw, 14) ? text : accent);
		sliders.add(new Slider(x, ty - 5, tw, min, max, set));
		return y + 24;
	}

	private void button(Gfx g, int x, int y, int w, int h, String label, boolean primary, int mx, int my, Runnable run) {
		boolean over = inside(mx, my, x, y, w, h);
		Draw.rounded(g, x, y, w, h, 4, primary ? (over ? Colors.mix(accent, 0xFFFFFFFF, 0.1f) : accent) : (over ? Colors.mix(control, text, 0.1f) : control));
		Txt.center(g, label, x + w / 2f, y + h / 2f, 7f, primary ? accentText : text);
		hits.add(new Hit(x, y, w, h, run == null ? () -> closeNow = true : run));
	}

	private void closeButton(Gfx g, int x, int y, int mx, int my) {
		boolean over = inside(mx, my, x, y, 16, 16);
		if (over) Draw.rounded(g, x, y, 16, 16, 3, control);
		Icons.draw(g, "close", x + 3, y + 3, 10, over ? text : muted);
		hits.add(new Hit(x, y, 16, 16, () -> closeNow = true));
	}

	// --- Input ---------------------------------------------------------------------------------

	private boolean closeNow;

	@Override
	public boolean pressed(double x, double y, int button) {
		boolean inView = y >= clipTop && y < clipBottom;
		code = null;
		deleting = null;
		for (Area a : areas) {
			if (inView && inside((int) x, (int) y, a.x, a.y, a.w, a.h)) {
				picking = a;
				pick(x, y);
				return false;
			}
		}
		for (Slider s : sliders) {
			if (inView && inside((int) x, (int) y, s.x, s.y, s.w, 14)) {
				dragging = s;
				drag(x);
				return false;
			}
		}
		for (int i = 0; i < hits.size(); i++) {
			Hit h = hits.get(i);
			if (i >= contentFrom && i < contentTo && !inView) continue;
			if (inside((int) x, (int) y, h.x, h.y, h.w, h.h)) {
				h.run.run();
				boolean close = closeNow;
				closeNow = false;
				return close;
			}
		}
		// A click outside the panel closes it.
		return x < Minecraft.getInstance().getWindow().getGuiScaledWidth() - W - 8;
	}

	private void drag(double x) {
		Slider s = dragging;
		float f = (float) Math.max(0, Math.min(1, (x - s.x) / s.w));
		s.set.accept(Math.round(s.min + f * (s.max - s.min)));
	}

	private void pick(double x, double y) {
		Area a = picking;
		a.set.at((float) Math.max(0, Math.min(1, (x - a.x) / (a.w - 1))), (float) Math.max(0, Math.min(1, (y - a.y) / (a.h - 1))));
	}

	@Override
	public void dragged(double x, double y, int screenW, int screenH) {
		if (picking != null) pick(x, y);
		if (dragging != null) drag(x);
	}

	@Override
	public void released() {
		dragging = null;
		picking = null;
	}

	@Override
	public void scrolled(double x, double y, double amount) {
		scroll = (int) Math.max(0, Math.min(Math.max(0, contentH - viewH), scroll - amount * 16));
	}

	@Override
	public void close() {
		thumbs.close();
	}
}
