package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuData.*;
import static pl.aerion.mod.hud.MenuBase.*;
import static pl.aerion.mod.hud.MenuControls.*;
import static pl.aerion.mod.hud.MenuNav.*;
import static pl.aerion.mod.hud.MenuLayouts.*;
import static pl.aerion.mod.hud.AerionMenu.*;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.MixinGate;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Crosshair;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.platform.Gfx;

/** The settings of one HUD module or game feature (the page a tile opens), and the quick wheel's slots. */
final class ModuleTab {
	private final AerionMenu m;
	private static final net.minecraft.resources.Identifier CROSSHAIR = net.minecraft.resources.Identifier.withDefaultNamespace("hud/crosshair");
	private static final net.minecraft.resources.Identifier HOTBAR = net.minecraft.resources.Identifier.withDefaultNamespace("hud/hotbar");
	private static final net.minecraft.resources.Identifier HOTBAR_PICK = net.minecraft.resources.Identifier.withDefaultNamespace("hud/hotbar_selection");
	private static final net.minecraft.resources.Identifier HEART_BOX = net.minecraft.resources.Identifier.withDefaultNamespace("hud/heart/container");
	private static final net.minecraft.resources.Identifier FIRE = net.minecraft.resources.Identifier.withDefaultNamespace("textures/block/fire_1.png");

	ModuleTab(AerionMenu m) {
		this.m = m;
	}

	void detailBody() {
		HudConfig cfg = AerionClient.hud();
		// What the module or feature does, before its settings.
		String about = m.sub == Sub.GENERAL ? Lang.get("aerion.desc." + m.detail) : null;
		if (about != null) m.description(about);
		if (m.sub == Sub.GENERAL && isFeature(m.detail) && enabled(cfg, m.detail) && MixinGate.skipped().contains(m.detail)) m.restartHint(false);
		if (m.sub == Sub.KEY) {
			m.keysTab.keyTab();
		} else if (isFeature(m.detail)) {
			featureGeneral(cfg);
		} else if (m.sub == Sub.LOOK) {
			m.lookTab.moduleLook(cfg, cfg.module(m.detail));
		} else {
			moduleGeneral(cfg.module(m.detail));
		}
	}

	void moduleGeneral(JsonObject mod) {
		moduleOptions(mod);
		moduleBehavior(mod);
		modulePlace(mod);
	}

	/** The module's own options (none for some). */
	void moduleOptions(JsonObject mod) {
		List<Option> options = OPTIONS.getOrDefault(m.detail, List.of());
		if (!options.isEmpty() || m.detail.equals("text")) {
			m.beginCard(Lang.tr("aerion.sec.options"));
			for (Option o : options) {
				// The countdown's time and bell only when it counts down.
				if (m.detail.equals("stopwatch") && !o.key.equals("mode") && !"down".equals(HudConfig.opt(mod, "mode", "up"))) continue;
				option(mod, o);
			}
			if (m.detail.equals("totemWarn")) {
				// Empty: the default text (shown greyed in the field).
				m.textRow("totemWarn.text", Lang.tr("aerion.opt.totemWarn.text"), HudConfig.opt(mod, "text", ""), "! " + Lang.tr("aerion.hud.noTotem"), v -> setOption(mod, "text", v.trim()));
				m.note(Lang.tr("aerion.hint.totemText"));
			}
			if (m.detail.equals("text")) {
				m.textRow("text.text", Lang.tr("aerion.opt.text.text"), HudConfig.opt(mod, "text", Hud.DEFAULT_TEXT), Hud.DEFAULT_TEXT, v -> setOption(mod, "text", v));
				m.note(Lang.tr("aerion.hint.text") + " " + Hud.PLACEHOLDERS);
			}
			if (List.of("bossbar", "scoreboard", "chatbox", "title", "actionbar").contains(m.detail)) m.note(Lang.tr("aerion.hint.element"));
			m.endCard();
		}
	}


	/** Shown only in some situations, and how it comes and goes. */
	void moduleBehavior(JsonObject mod) {
		if (!gameElement(m.detail)) {
			m.beginCard(Lang.tr("aerion.sec.behavior"));
			String[] ids = Situations.IDS.toArray(new String[0]);
			// Several situations each: shown in any of them (or all at once), hidden in any.
			m.situations(Lang.tr("aerion.opt.showWhen"), "always", ids, HudConfig.opt(mod, "showWhen", "always"), v -> setOption(mod, "showWhen", v));
			if (Situations.picked(HudConfig.opt(mod, "showWhen", "always")).size() > 1) {
				m.toggle(Lang.tr("aerion.opt.showAll"), "1".equals(HudConfig.opt(mod, "showAll", "0")), v -> setOption(mod, "showAll", v ? "1" : "0"));
			}
			m.situations(Lang.tr("aerion.opt.hideWhen"), "never", ids, HudConfig.opt(mod, "hideWhen", "never"), v -> setOption(mod, "hideWhen", v));
			m.slider(Lang.tr("aerion.opt.showFor"), HudConfig.num(optionsOf(mod), "showFor", 0), 0, 0, 60, 1, " s", v -> setOption(mod, "showFor", String.valueOf(v)));
			m.slider(Lang.tr("aerion.opt.delay"), HudConfig.num(optionsOf(mod), "delay", 0), 0, 0, 10, 1, " s", v -> setOption(mod, "delay", String.valueOf(v)));
			m.slider(Lang.tr("aerion.opt.linger"), HudConfig.num(optionsOf(mod), "linger", 0), 0, 0, 30, 1, " s", v -> setOption(mod, "linger", String.valueOf(v)));
			m.toggle(Lang.tr("aerion.opt.animate"), "1".equals(HudConfig.opt(mod, "animate", "1")), v -> setOption(mod, "animate", v ? "1" : "0"));
			m.slider(Lang.tr("aerion.opt.fade"), HudConfig.num(optionsOf(mod), "fade", 170), 170, 50, 1500, 50, " ms", v -> setOption(mod, "fade", String.valueOf(v)));
			// Only modules coloured green/yellow/red can turn worse.
			if (List.of("fps", "ping", "memory", "light", "armorWarn").contains(m.detail)) m.toggle(Lang.tr("aerion.opt.pulse"), "1".equals(HudConfig.opt(mod, "pulse", "1")), v -> setOption(mod, "pulse", v ? "1" : "0"));
			m.note(Lang.tr("aerion.hint.behavior"));
			m.endCard();
		}
	}

	/**
	 * What the module costs while playing: its time per frame over the last second, green when
	 * light, yellow from 0.1 ms, red from 0.5 ms.
	 */
	void costRow(String id) {
		m.beginRow("cost:" + id);
		Txt.draw(m.g, Lang.tr("aerion.place.cost"), m.x, m.y + ROW / 2f, TEXT, m.text);
		double ms = pl.aerion.mod.Cost.lastMs(id);
		String value = ms <= 0 ? Lang.tr("aerion.place.costIdle") : Lang.tr("aerion.place.costValue").replace("{ms}", String.format(java.util.Locale.ROOT, ms < 0.01 ? "%.3f" : "%.2f", ms));
		int color = ms <= 0 ? m.muted : ms < 0.1 ? 0xFF55DD77 : ms < 0.5 ? 0xFFFFE25A : 0xFFFF5555;
		Txt.draw(m.g, ellipsize(value, m.x + m.colW - m.controlX(), SMALL), m.controlX(), m.y + ROW / 2f, SMALL, color);
		m.y += ROW;
		m.endRow();
	}

	/** Size and where it sits on the screen. */
	void modulePlace(JsonObject mod) {
		m.beginCard(Lang.tr("aerion.sec.place"));
		m.slider(Lang.tr("aerion.panel.scale"), HudConfig.num(mod, "scale", 100), defaultOf(mod, "scale", 100), 25, 400, 5, "%", v -> mod.addProperty("scale", v));
		m.toggle(Lang.tr("aerion.opt.lock"), "1".equals(HudConfig.opt(mod, "lock", "0")), v -> setOption(mod, "lock", v ? "1" : "0"));
		if (!gameElement(m.detail)) costRow(m.detail);
		if (!gameElement(m.detail)) {
			attachRow(mod);
			if (Hud.leader(AerionClient.hud(), m.detail) != null) {
				// In a column the place comes from the module above; corner, anchor and x/y don't apply.
				m.slider(Lang.tr("aerion.place.gap"), HudConfig.num(optionsOf(mod), "gap", 2), 2, 0, 20, 1, "", v -> setOption(mod, "gap", String.valueOf(v)));
				m.note(Lang.tr("aerion.hint.attached"));
				m.endCard();
				return;
			}
		}
		grid(mod);
		String[] anchors = {"free", "tl", "t", "tr", "l", "c", "r", "bl", "b", "br"};
		cycle(Lang.tr("aerion.place.anchor"), anchors, choiceLabels(anchors), HudConfig.opt(mod, "anchor", "free"), v -> setOption(mod, "anchor", v));
		if (!"free".equals(HudConfig.opt(mod, "anchor", "free"))) {
			m.slider(Lang.tr("aerion.place.margin"), HudConfig.num(optionsOf(mod), "margin", 4), 4, 0, 40, 1, "", v -> setOption(mod, "margin", String.valueOf(v)));
		} else {
			m.slider(Lang.tr("aerion.place.x"), HudConfig.num(mod, "x", 0) / 10, defaultOf(mod, "x", 0) / 10, 0, 100, 1, "%", v -> mod.addProperty("x", v * 10));
			m.slider(Lang.tr("aerion.place.y"), HudConfig.num(mod, "y", 0) / 10, defaultOf(mod, "y", 0) / 10, 0, 100, 1, "%", v -> mod.addProperty("y", v * 10));
		}
		m.endCard();
	}

	/** "Attach to": the switched-on modules this one can sit under (none that are below it already). */
	void attachRow(JsonObject mod) {
		HudConfig cfg = AerionClient.hud();
		List<String> values = new ArrayList<>(List.of("none"));
		List<String> labels = new ArrayList<>(List.of(Lang.tr("aerion.choice.none")));
		for (String id : Hud.MODULES.keySet()) {
			if (id.equals(m.detail) || gameElement(id) || !HudConfig.bool(cfg.module(id), "enabled", false) || Hud.inColumnOf(cfg, id, m.detail)) continue;
			values.add(id);
			labels.add(Lang.tr("aerion.module." + id));
		}
		String current = Hud.leader(cfg, m.detail);
		if (current != null && !values.contains(current)) {
			values.add(current);
			labels.add(Lang.tr("aerion.module." + current));
		}
		cycle(Lang.tr("aerion.place.attach"), values.toArray(String[]::new), labels.toArray(String[]::new), current == null ? "none" : current, v -> {
			if (!(mod.get("options") instanceof JsonObject)) mod.add("options", new JsonObject());
			if ("none".equals(v)) mod.getAsJsonObject("options").remove("attach");
			else mod.getAsJsonObject("options").addProperty("attach", v);
		});
	}

	/** One button that steps through the values (for lists too long to show side by side). */
	/** One of many (situations, anchor, badge): a drop-down list. */
	void cycle(String label, String[] values, String[] labels, String current, Consumer<String> set) {
		m.dropdown(label, values, labels, current, set);
	}

	/** Nine spots for the corners, edges and centre, drawn on a little screen. */
	void grid(JsonObject mod) {
		m.beginRow("grid");
		int cw = 11, ch = 6, gap = 2, pad = 3;
		int frameW = 3 * cw + 2 * gap + 2 * pad, frameH = 3 * ch + 2 * gap + 2 * pad;
		Txt.draw(m.g, Lang.tr("aerion.place.corner"), m.x, m.y + 2 + frameH / 2f, TEXT, m.text);
		int cx = m.controlX(), top = m.y + 2;
		Draw.control(m.g, cx, top, frameW, frameH, 2, m.line, Colors.mix(m.tile, 0xFF000000, 0.25f));
		int[] xs = {8, 500, 992}, ys = {10, 500, 990};
		int mx = HudConfig.num(mod, "x", 0), my = HudConfig.num(mod, "y", 0);
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				int tx = cx + pad + col * (cw + gap), ty = top + pad + row * (ch + gap);
				int vx = xs[col], vy = ys[row];
				String here = HudConfig.opt(mod, "anchor", "free");
				boolean on = here.equals("free") ? Math.abs(mx - vx) < 15 && Math.abs(my - vy) < 15 : here.equals(new String[][] {{"tl", "t", "tr"}, {"l", "c", "r"}, {"bl", "b", "br"}}[row][col]);
				boolean over = m.inside(tx, ty, cw, ch);
				Draw.rounded(m.g, tx, ty, cw, ch, 1, on ? m.accent : over ? Colors.mix(m.surface, m.text, 0.35f) : Colors.mix(m.surface, m.text, 0.16f));
				String code = new String[][] {{"tl", "t", "tr"}, {"l", "c", "r"}, {"bl", "b", "br"}}[row][col];
				m.hit(tx, ty, cw, ch, f -> {
					mod.addProperty("x", vx);
					mod.addProperty("y", vy);
					setOption(mod, "anchor", code);
					m.touch();
				}, false);
			}
		}
		m.y += frameH + 4;
		m.endRow();
	}

	/** Options that only mean something with another one set are left out until then. */
	boolean relevant(JsonObject f, String key) {
		return switch (m.detail + "." + key) {
			case "hitColor.color" -> !HudConfig.flag(f, "split", false);
			case "hitColor.playerColor", "hitColor.monsterColor", "hitColor.otherColor" -> HudConfig.flag(f, "split", false);
			case "hitboxes.aimColor" -> HudConfig.flag(f, "aim", false);
			case "hitboxes.reachColor" -> HudConfig.flag(f, "reach", true);
			case "tntTimer.midColor", "tntTimer.endColor" -> HudConfig.flag(f, "fade", true);
			case "chunkBorders.gridWidth" -> HudConfig.flag(f, "grid", true);
			case "clearGlass.join" -> HudConfig.flag(f, "frame", true);
			case "tooltips.bookLines", "tooltips.bookPages" -> HudConfig.flag(f, "books", true);
			default -> true;
		};
	}

	void featureGeneral(HudConfig cfg) {
		if (m.detail.equals("hotkeys")) {
			m.keysTab.hotkeysBody();
			return;
		}
		if (m.detail.equals("particles")) {
			m.soundsTab.particlesBody(cfg.feature("particles"));
			return;
		}
		if (m.detail.equals("packSets")) {
			m.keysTab.packSetsBody();
			return;
		}
		JsonObject f = cfg.feature(m.detail);
		if (m.detail.equals("crosshair")) crosshairPreview(f);
		if (m.detail.equals("overlays")) firePreview(f);
		m.beginCard(null);
		if (m.detail.equals("zoom")) {
			m.slider(Lang.tr("aerion.feature.zoomFactor"), HudConfig.num(f, "factor", 4), 4, 2, 10, 1, "x", v -> f.addProperty("factor", v));
			m.toggle(Lang.tr("aerion.feature.zoomSmooth"), HudConfig.bool(f, "smooth", true), v -> f.addProperty("smooth", v));
			m.toggle(Lang.tr("aerion.feature.zoomScroll"), HudConfig.bool(f, "scroll", true), v -> f.addProperty("scroll", v));
		} else if (m.detail.equals("freelook")) {
			m.toggle(Lang.tr("aerion.feature.freelookHold"), HudConfig.bool(f, "hold", true), v -> f.addProperty("hold", v));
		}
		for (Option o : OPTIONS.getOrDefault(m.detail, List.of())) {
			// The glint's own colour only once "Custom" is picked.
			if (m.detail.equals("effects") && o.key().equals("glintColor") && !HudConfig.opt(f, "glint", "default").equals("custom")) continue;
			if (!relevant(f, o.key())) continue;
			// The other hand's own numbers only once "Each hand on its own" is on.
			if (m.detail.equals("heldItem")) {
				boolean split = pl.aerion.mod.features.HeldItem.split();
				if (o.key().equals("split")) {
					m.toggle(Lang.tr("aerion.opt.heldItem.split"), split, v -> setOption(f, "split", v ? "1" : "0"));
					continue;
				}
				if (o.key().startsWith("off") && !split) continue;
				String hand = o.key().equals("offScale") ? "offHand" : o.key().equals("scale") && split ? "mainHand" : null;
				if (hand != null) {
					m.beginCard(null);
					Txt.Display.draw(m.g, Lang.tr("aerion.opt.heldItem." + hand).toUpperCase(Locale.ROOT), m.x + 1, m.y + 4, 5.5f, m.muted);
					m.y += 12;
				}
			}
			option(f, o);
		}
		if (m.detail.equals("badges")) badgePick(f);
		if (m.detail.equals("clearGlass") && !pl.aerion.mod.features.ClearGlass.canJoin() && HudConfig.flag(f, "join", false)) m.note(Lang.tr("aerion.hint.joinNeeds"));
		if (m.detail.equals("hurtCam")) m.note(Lang.tr("aerion.hint.hurtCam"));
		if (m.detail.equals("chat")) {
			chatOpacity();
			// Words: comma separated, kept short (hud.json values are at most 64 characters).
			m.textRow("chatWords", Lang.tr("aerion.opt.chat.words"), HudConfig.opt(f, "words", ""), Lang.tr("aerion.chat.wordsHint"), v -> setOption(f, "words", v.length() > 64 ? v.substring(0, 64) : v.trim()));
			m.textRow("chatHide", Lang.tr("aerion.opt.chat.hide"), HudConfig.opt(f, "hide", ""), Lang.tr("aerion.chat.hideHint"), v -> setOption(f, "hide", v.length() > 64 ? v.substring(0, 64) : v.trim()));
		}
		if (m.y == m.cardTop) m.note(Lang.tr(Features.key(m.detail) != null ? "aerion.hint.noOptions" : "aerion.hint.noOptionsSwitch"));
		m.endCard();
		if (List.of("freelook", "fullbright", "hitboxes", "overlays").contains(m.detail)) m.note(Lang.tr("aerion.panel.serverWarning"));
		if (m.detail.equals("fog")) m.note(Lang.tr("aerion.fog.serverWarning"));
		if (m.detail.equals("hitboxes")) m.soundsTab.entityList(f);
	}

	/** Which of your badges shows next to your own name (others see the first one on the list). */
	void badgePick(JsonObject f) {
		List<String> owned = pl.aerion.mod.Badges.mine();
		if (owned.isEmpty()) {
			m.note(Lang.tr("aerion.badge.none"));
			return;
		}
		List<String> values = new ArrayList<>(List.of("auto", "none"));
		values.addAll(owned);
		String[] ids = values.toArray(new String[0]);
		cycle(Lang.tr("aerion.badge.mine"), ids, choiceLabels(ids), HudConfig.opt(f, "mine", "auto"), v -> setOption(f, "mine", v));
		m.note(Lang.tr("aerion.badge.hint"));
	}

	/** The game's own chat options, here because they belong with the rest. */
	void chatOpacity() {
		var options = Minecraft.getInstance().options;
		m.slider(Lang.tr("aerion.chat.background"), (int) Math.round(options.textBackgroundOpacity().get() * 100), 50, 0, 100, 5, "%", v -> {
			options.textBackgroundOpacity().set(v / 100.0);
			m.gameOptionsChanged = true;
		});
		m.slider(Lang.tr("aerion.chat.text"), (int) Math.round(options.chatOpacity().get() * 100), 100, 10, 100, 5, "%", v -> {
			options.chatOpacity().set(v / 100.0);
			m.gameOptionsChanged = true;
		});
	}

	/**
	 * A small game screen on fire: sky, ground, the crosshair, hearts and hotbar, with the game's
	 * two flames placed as the game puts them (the right one mirrored), lowered and see-through as
	 * the two sliders say. The HUD stays on top, as in the game, where the fire is drawn with the
	 * world.
	 */
	void firePreview(JsonObject f) {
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
	void crosshairPreview(JsonObject f) {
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

	void option(JsonObject mod, Option o) {
		option(mod, o, m.detail);
	}

	void option(JsonObject mod, Option o, String owner) {
		// A module's own wording when it has one, else the shared one ("Text format", "Color by value").
		String own = Lang.get("aerion.opt." + owner + "." + o.key);
		String label = own != null ? own : Lang.tr("aerion.opt." + o.key);
		if (owner.equals("wheel") && o.key.startsWith("slot")) {
			wheelSlot(mod, o, label);
			return;
		}
		String value = HudConfig.opt(mod, o.key, o.def);
		if (owner.equals("menus") && o.key.equals("layout") && value.equals("new")) value = "live";
		if (o.isToggle()) {
			m.toggle(label, "1".equals(value), v -> setOption(mod, o.key, v ? "1" : "0"));
		} else if (o.color) {
			if (o.def.equals("theme")) {
				m.color(owner + "." + o.key, label, new String[] {"theme", "accent"}, new String[] {Lang.tr("aerion.choice.theme"), Lang.tr("aerion.style.accent")}, value, v -> setOption(mod, o.key, v));
			} else {
				// The glint is a texture written into a pack: a colour that keeps moving can't be one.
				m.color(owner + "." + o.key, label, new String[] {"accent"}, new String[] {Lang.tr("aerion.style.accent")}, value, !o.key.equals("glintColor"), v -> setOption(mod, o.key, v));
			}
		} else if (o.choices != null && owner.equals("memory") && o.key.equals("format")) {
			m.multiDropdown(label, o.choices, o.labels, value, v -> setOption(mod, o.key, v));
		} else if (o.choices != null) {
			String[] labels = o.labels;
			if (labels == null) {
				labels = new String[o.choices.length];
				for (int i = 0; i < labels.length; i++) labels[i] = Lang.tr("aerion.choice." + o.choices[i]);
			}
			// The menu's look sits under its layout and is drawn the same way: name above, choices across.
			boolean stacked = owner.equals("menus") && (o.key.equals("look") || o.key.equals("layout"));
			m.choice(label, o.choices, labels, value, stacked, v -> setOption(mod, o.key, v));
		} else {
			int n;
			try {
				n = Integer.parseInt(value);
			} catch (NumberFormatException e) {
				n = Integer.parseInt(o.def);
			}
			m.slider(label, n, defaultNumber(o), o.min, o.max, o.step, o.unit, v -> setOption(mod, o.key, String.valueOf(v)));
		}
	}


	/** A slot: what is in it; a click opens the picker under it. */
	void wheelSlot(JsonObject mod, Option o, String label) {
		String cur = HudConfig.opt(mod, o.key, o.def);
		boolean open = o.key.equals(m.wheelPicking), none = "none".equals(cur) || !Features.wheelValid(cur);
		if (open && m.wheelReveal) {
			// Just opened: the slot goes near the top, so its picker is in view.
			m.scroll = Math.max(0, m.y - (m.viewTop + 2 - m.scroll) - 4);
			m.wheelReveal = false;
		}
		m.beginRow("wheel:" + o.key);
		Txt.draw(m.g, label, m.x, m.y + ROW / 2f, TEXT, m.text);
		int bx = m.controlX(), bw = m.controlW(), bh = ROW - 4, by = m.y + 2;
		boolean over = m.inside(bx, by, bw, bh);
		Draw.rounded(m.g, bx, by, bw, bh, 3, open || over ? Colors.mix(m.control, m.text, 0.08f) : m.control);
		if (!none) Icons.draw(m.g, Features.wheelIcon(cur), bx + 4, by + 2, bh - 4, m.accent);
		Txt.draw(m.g, ellipsize(none ? Lang.tr("aerion.choice.none") : wheelName(cur), bw - bh - 10, SMALL), bx + (none ? 7 : bh + 3), by + bh / 2f, SMALL, none ? m.muted : m.text);
		m.hit(bx, by, bw, bh, f -> {
			m.wheelPicking = open ? null : o.key;
			m.wheelFind = "";
			m.wheelReveal = !open;
		}, false);
		m.y += ROW;
		m.endRow();
		if (open) wheelPicker(mod, o.key, cur);
	}

	/**
	 * Everything a slot can hold, in groups (actions, game features, HUD modules, the hotkeys'
	 * commands), narrowed by typing; and a field for a command of the player's own.
	 */
	void wheelPicker(JsonObject mod, String key, String cur) {
		int sh = 14;
		Draw.rounded(m.g, m.x, m.y, m.colW, sh, 3, Colors.mix(m.tile, m.accent, 0.12f));
		Draw.outline(m.g, m.x, m.y, m.colW, sh, Colors.alpha(m.accent, 0x90));
		Icons.draw(m.g, "search", m.x + 4, m.y + 3, 8, m.muted);
		boolean empty = m.wheelFind.isEmpty();
		String shown = empty ? Lang.tr("aerion.wheel.find") : m.wheelFind + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "");
		Txt.draw(m.g, ellipsize(shown, m.colW - 20, SMALL), m.x + 15, m.y + sh / 2f, SMALL, empty ? m.muted : m.text);
		m.y += sh + 5;
		List<String> commands = new ArrayList<>();
		for (var b : pl.aerion.mod.features.CommandKeys.binds()) {
			String t = b.text == null ? "" : b.text.strip();
			if (!t.isEmpty() && !commands.contains("cmd:" + t)) commands.add("cmd:" + t);
		}
		List<String> feats = new ArrayList<>(), mods = new ArrayList<>();
		for (String f : FEATURES) if (!f.equals("wheel")) feats.add("f:" + f);
		for (String id : Features.MODULE_IDS) mods.add("m:" + id);
		String q = plain(m.wheelFind.trim());
		boolean any = false;
		any |= wheelGroup(mod, key, cur, "aerion.wheel.actions", Features.WHEEL_ACTIONS, q);
		any |= wheelGroup(mod, key, cur, "aerion.nav.features", feats, q);
		any |= wheelGroup(mod, key, cur, "aerion.nav.hud", mods, q);
		any |= wheelGroup(mod, key, cur, "aerion.wheel.commands", commands, q);
		if (!any) m.note(Lang.tr("aerion.find.none"));
		m.textRow("wheelcmd:" + key, Lang.tr("aerion.wheel.custom"), cur.startsWith("cmd:") ? cur.substring(4) : "", "/home", v -> {
			if (v.isBlank()) return;
			setOption(mod, key, "cmd:" + v.strip());
			m.touch();
			m.wheelPicking = null;
		});
		m.y += 4;
	}

	boolean wheelGroup(JsonObject mod, String key, String cur, String title, List<String> values, String q) {
		List<String> shown = new ArrayList<>();
		for (String v : values) if (q.isEmpty() || plain(wheelName(v)).contains(q)) shown.add(v);
		if (shown.isEmpty()) return false;
		Txt.Display.draw(m.g, Lang.tr(title).toUpperCase(Locale.ROOT), m.x + 1, m.y + 4, 5.5f, m.muted);
		m.y += 11;
		int cw = (m.colW - 3) / 2, ch = 14;
		for (int i = 0; i < shown.size(); i++) {
			String v = shown.get(i);
			int cx = m.x + (i % 2) * (cw + 3), cy = m.y + (i / 2) * (ch + 2);
			if (m.clipping && (cy + ch < m.viewTop || cy > m.viewBottom)) continue;
			boolean on = v.equals(cur), over = m.inside(cx, cy, cw, ch);
			Draw.rounded(m.g, cx, cy, cw, ch, 3, on ? m.picked() : over ? m.control : m.tile);
			boolean none = "none".equals(v);
			if (!none) Icons.draw(m.g, Features.wheelIcon(v), cx + 3, cy + 3, 8, on ? m.accent : m.muted);
			Txt.draw(m.g, ellipsize(wheelName(v), cw - (none ? 8 : 16), SMALL), cx + (none ? 5 : 14), cy + ch / 2f, SMALL, on || over ? m.text : Colors.mix(m.muted, m.text, 0.4f));
			m.hit(cx, cy, cw, ch, f -> {
				setOption(mod, key, v);
				m.touch();
				m.wheelPicking = null;
			}, false);
		}
		m.y += ((shown.size() + 1) / 2) * (ch + 2) + 5;
		return true;
	}
}
