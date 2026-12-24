package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuData.*;
import static pl.aerion.mod.hud.MenuBase.*;
import static pl.aerion.mod.hud.MenuControls.*;
import static pl.aerion.mod.hud.MenuModulePages.*;
import static pl.aerion.mod.hud.MenuMods.*;
import static pl.aerion.mod.hud.MenuNav.*;
import static pl.aerion.mod.hud.MenuLayouts.*;
import static pl.aerion.mod.hud.AerionMenu.*;

import com.google.gson.JsonObject;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.MenuBase.Look;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;

/** A page of the in-game menu: the look (themes, theme codes, colours). */
final class LookTab {
	private final AerionMenu m;

	LookTab(AerionMenu m) {
		this.m = m;
	}

	/** The player's themes as tiles; a click asks the launcher to switch to that one. */
	void themePicker() {
		Theme t = AerionClient.theme();
		if (t == null || t.choices.isEmpty()) return;
		m.beginCard(Lang.tr("aerion.sec.theme"));
		m.beginRow("themes");
		int tw = 62, th = 30, gap = 4;
		int perRow = Math.max(1, (m.colW + gap) / (tw + gap));
		int startY = m.y;
		for (int i = 0; i < t.choices.size(); i++) {
			Theme.Choice c = t.choices.get(i);
			int tx = m.x + (i % perRow) * (tw + gap), ty = startY + (i / perRow) * (th + gap);
			boolean on = c.id().equals(t.id) || (t.id.isEmpty() && c.name().equals(t.name));
			boolean over = m.inside(tx, ty, tw, th);
			if (on) Draw.rounded(m.g, tx - 1, ty - 1, tw + 2, th + 2, 5, m.accent);
			Draw.rounded(m.g, tx, ty, tw, th, 4, c.bg());
			Draw.rounded(m.g, tx + 5, ty + 5, 9, 9, 2, c.surface());
			Draw.rounded(m.g, tx + 16, ty + 5, 9, 9, 2, c.accent());
			if (over && !on) Draw.outline(m.g, tx, ty, tw, th, Colors.alpha(m.text, 0x80));
			Txt.draw(m.g, ellipsize(c.name(), tw - 10), tx + 5, ty + th - 8, SMALL, Colors.luminance(c.bg()) > 0.55f ? 0xFF1A1A1A : 0xFFF2F2F2);
			if (!on) m.hit(tx, ty, tw, th, f -> AerionClient.requestTheme(c.id()), false);
		}
		m.y = startY + ((t.choices.size() + perRow - 1) / perRow) * (th + gap) - gap;
		m.endRow();
		m.note(Lang.tr("aerion.hint.theme"));
		themeCodes();
		m.endCard();
	}

	/** What the theme codes last said (copied, not a code…) and when. */
	String themeSay;
	long themeSayAt;

	void themeSay(String s) {
		themeSay = s;
		themeSayAt = System.currentTimeMillis();
	}

	/** "Copy code" and "Paste code" (codes as the launcher's), and a pasted theme waiting for a yes. */
	void themeCodes() {
		if (!pl.aerion.mod.features.ThemeCodes.available()) return;
		m.beginRow("themeCodes");
		String copy = Lang.tr("aerion.themeCode.copy"), paste = Lang.tr("aerion.themeCode.paste");
		int w1 = Math.round(Txt.width(copy, SMALL)) + 16, w2 = Math.round(Txt.width(paste, SMALL)) + 16;
		m.y += 2;
		m.smallButton(m.x, m.y, w1, 14, copy, false, () -> themeSay(Lang.tr(pl.aerion.mod.features.ThemeCodes.copy() ? "aerion.themeCode.copied" : "aerion.themeCode.none")));
		m.smallButton(m.x + w1 + 4, m.y, w2, 14, paste, false, () -> {
			String error = pl.aerion.mod.features.ThemeCodes.paste();
			themeSay(error == null ? null : Lang.tr(error));
		});
		m.y += 18;
		m.endRow();
		pl.aerion.mod.features.ThemeCodes.Preview p = pl.aerion.mod.features.ThemeCodes.pending;
		if (p != null) {
			m.beginRow("themeCodeAdd");
			int tw = 62, th = 30;
			Draw.rounded(m.g, m.x, m.y, tw, th, 4, p.bg());
			Draw.rounded(m.g, m.x + 5, m.y + 5, 9, 9, 2, p.surface());
			Draw.rounded(m.g, m.x + 16, m.y + 5, 9, 9, 2, p.accent());
			Txt.draw(m.g, ellipsize(p.name(), tw - 10), m.x + 5, m.y + th - 8, SMALL, Colors.luminance(p.bg()) > 0.55f ? 0xFF1A1A1A : 0xFFF2F2F2);
			int lx = m.x + tw + 8;
			Txt.draw(m.g, ellipsize(Lang.tr("aerion.themeCode.ask").replace("{}", p.name()), m.colW - tw - 8), lx, m.y + 2, SMALL, m.text);
			String yes = Lang.tr("aerion.themeCode.add"), no = Lang.tr("aerion.add.cancel");
			int wy = Math.round(Txt.width(yes, SMALL)) + 16;
			m.smallButton(lx, m.y + 14, wy, 14, yes, true, () -> {
				pl.aerion.mod.features.ThemeCodes.add(p);
				themeSay(Lang.tr("aerion.themeCode.added").replace("{}", p.name()));
			});
			m.smallButton(lx + wy + 4, m.y + 14, Math.round(Txt.width(no, SMALL)) + 16, 14, no, false, () -> pl.aerion.mod.features.ThemeCodes.pending = null);
			m.y += th + 4;
			m.endRow();
		}
		if (themeSay != null && System.currentTimeMillis() - themeSayAt < 5000) m.note(themeSay);
	}

	void draw() {
		HudConfig cfg = AerionClient.hud();
		m.beginCard(null);
		m.toggle(Lang.tr("aerion.panel.hud"), cfg.enabled(), v -> cfg.root.addProperty("enabled", v));
		m.toggle(Lang.tr("aerion.style.animations"), animationsOn(), v -> cfg.root.addProperty("animations", v));
		m.endCard();
		m.beginCard(Lang.tr("aerion.sec.presets"));
		m.beginRow("presets");
		int bx = m.x, by = m.y + 2;
		String active = activePreset(cfg.style());
		for (String id : PRESETS) {
			String label = Lang.tr("aerion.preset." + id);
			int w = Math.round(Txt.width(label, SMALL)) + 14;
			m.smallButton(bx, by, w, ROW - 4, label, id.equals(active), () -> {
				// Picking the active look again takes it off: back to the default one.
				applyPreset(cfg.style(), id.equals(active) && !id.equals("default") ? "default" : id);
				m.touch();
			});
			bx += w + 3;
		}
		if (active == null) Txt.draw(m.g, Lang.tr("aerion.preset.custom"), bx + 4, by + (ROW - 4) / 2f, SMALL, m.muted);
		m.y += ROW;
		m.endRow();
		m.note(Lang.tr("aerion.hint.presets"));
		m.endCard();
		lookFields(m.new Look(cfg.style(), null));
	}

	void moduleLook(HudConfig cfg, JsonObject module) {
		m.note(Lang.tr("aerion.look.ownHint"));
		Look look = m.new Look(cfg.style(), module);
		lookFields(look);
		if (look.own() != null) {
			m.y += 2;
			String label = Lang.tr("aerion.look.useShared");
			int w = Math.round(Txt.width(label, SMALL)) + 14;
			m.smallButton(m.x, m.y, w, 13, label, false, () -> {
				module.remove("style");
				m.touch();
			});
			m.y += 16;
		}
	}

	void lookFields(Look l) {
		String theme = Lang.tr("aerion.style.theme"), none = Lang.tr("aerion.style.none"), acc = Lang.tr("aerion.style.accent");
		m.reserve = l.module != null ? 14 : 0;

		m.beginCard(Lang.tr("aerion.sec.text"));
		int top = m.y;
		m.color("text", Lang.tr("aerion.style.text"), new String[] {"theme"}, new String[] {theme}, HudConfig.str(l.read("text"), "text", "theme"), v -> l.write().addProperty("text", v));
		l.mark("text", top);
		if (Chroma.VALUE.equals(HudConfig.str(l.read("text"), "text", "theme"))) {
			top = m.y;
			m.toggle(Lang.tr("aerion.style.chromaWave"), HudConfig.bool(l.read("chromaWave"), "chromaWave", false), v -> l.write().addProperty("chromaWave", v));
			l.mark("chromaWave", top);
		}
		top = m.y;
		m.choiceRow(Lang.tr("aerion.style.font"), new String[] {"game", "smooth"}, new String[] {Lang.tr("aerion.style.game"), Lang.tr("aerion.style.smooth")}, HudConfig.str(l.read("font"), "font", "smooth"), v -> l.write().addProperty("font", v));
		l.mark("font", top);
		top = m.y;
		m.toggle(Lang.tr("aerion.style.shadow"), HudConfig.bool(l.read("shadow"), "shadow", true), v -> l.write().addProperty("shadow", v));
		l.mark("shadow", top);
		top = m.y;
		m.toggle(Lang.tr("aerion.style.outline"), HudConfig.bool(l.read("outline"), "outline", false), v -> l.write().addProperty("outline", v));
		l.mark("outline", top);
		if (HudConfig.bool(l.read("outline"), "outline", false)) {
			top = m.y;
			m.color("outlineColor", Lang.tr("aerion.style.outlineColor"), new String[] {"accent"}, new String[] {Lang.tr("aerion.style.accent")},
					HudConfig.str(l.read("outlineColor"), "outlineColor", "#000000"), v -> l.write().addProperty("outlineColor", v));
			l.mark("outlineColor", top);
		}
		top = m.y;
		m.choiceRow(Lang.tr("aerion.style.align"), new String[] {"left", "center", "right"}, new String[] {Lang.tr("aerion.style.left"), Lang.tr("aerion.style.center"), Lang.tr("aerion.style.right")}, HudConfig.str(l.read("align"), "align", "left"), v -> l.write().addProperty("align", v));
		l.mark("align", top);

		m.endCard();
		m.beginCard(Lang.tr("aerion.sec.background"));
		top = m.y;
		m.color("background", Lang.tr("aerion.style.background"), new String[] {"theme", "none", "vanilla"}, new String[] {theme, none, Lang.tr("aerion.preset.vanilla")}, HudConfig.str(l.read("background"), "background", "theme"), v -> l.write().addProperty("background", v));
		l.mark("background", top);
		if (usesChroma(l)) {
			top = m.y;
			m.slider(Lang.tr("aerion.style.chromaSpeed"), HudConfig.num(l.read("chromaSpeed"), "chromaSpeed", Chroma.DEFAULT_SPEED), Chroma.DEFAULT_SPEED, 1, 10, 1, "", v -> l.write().addProperty("chromaSpeed", v));
			l.mark("chromaSpeed", top);
		}
		top = m.y;
		m.slider(Lang.tr("aerion.style.opacity"), HudConfig.num(l.read("opacity"), "opacity", 55), 55, 0, 100, 5, "%", v -> l.write().addProperty("opacity", v));
		l.mark("opacity", top);
		top = m.y;
		m.color("gradient", Lang.tr("aerion.style.gradient"), new String[] {"none", "accent"}, new String[] {none, acc}, HudConfig.str(l.read("gradient"), "gradient", "none"), v -> l.write().addProperty("gradient", v));
		l.mark("gradient", top);
		top = m.y;
		m.slider(Lang.tr("aerion.style.padding"), HudConfig.num(l.read("padding"), "padding", 3), 3, 0, 10, 1, "", v -> l.write().addProperty("padding", v));
		l.mark("padding", top);
		top = m.y;
		m.slider(Lang.tr("aerion.style.radius"), HudConfig.num(l.read("radius"), "radius", 0), 0, 0, 8, 1, "", v -> l.write().addProperty("radius", v));
		l.mark("radius", top);

		m.endCard();
		m.beginCard(Lang.tr("aerion.sec.border"));
		top = m.y;
		String border = HudConfig.str(l.read("border"), "border", "none");
		m.color("border", Lang.tr("aerion.style.border"), new String[] {"none", "accent"}, new String[] {none, acc}, border, v -> l.write().addProperty("border", v));
		l.mark("border", top);
		top = m.y;
		String[] bars = {"none", "left", "top", "right", "bottom"};
		m.choice(Lang.tr("aerion.style.bar"), bars, choiceLabels(bars), HudConfig.str(l.read("bar"), "bar", "none"), v -> l.write().addProperty("bar", v));
		l.mark("bar", top);
		if (!"none".equals(border)) {
			top = m.y;
			m.slider(Lang.tr("aerion.style.borderWidth"), HudConfig.num(l.read("borderWidth"), "borderWidth", 1), 1, 1, 4, 1, "", v -> l.write().addProperty("borderWidth", v));
			l.mark("borderWidth", top);
		}
		m.endCard();
		m.reserve = 0;
	}


	/** The sound groups that are open (kept between openings of the menu): the game's categories at first. */
	static final java.util.Set<String> SOUND_OPEN = new java.util.HashSet<>(java.util.Set.of("categories"));
}
