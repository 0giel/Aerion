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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.MixinGate;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Sounds;

/** A page of the in-game menu: sounds, and the hitbox and particle lists. */
final class SoundsTab {
	private final AerionMenu m;

	SoundsTab(AerionMenu m) {
		this.m = m;
	}


	/** The sounds of one group that match what is typed (spaces match the ids' underscores and dots). */
	List<String> groupSounds(String group, String q) {
		List<String> out = new ArrayList<>();
		for (String id : group.equals("recent") ? Sounds.recent() : allSounds()) {
			if ((group.equals("recent") || groupOf(id).equals(group)) && (q.isEmpty() || id.replace('.', '_').contains(q))) out.add(id);
		}
		return out;
	}

	/**
	 * A fold's heading: a click opens or shuts it. `count` is how many sounds it has, in the accent
	 * when some of them are set to their own volume.
	 */
	void soundFold(String group, boolean open, String count, boolean changed) {
		int hy = m.y, hh = 16;
		boolean over = m.inside(m.x - 3, hy, m.colW + 6, hh);
		Draw.rounded(m.g, m.x - 4, hy, m.colW + 8, hh, 3, over ? Colors.alpha(m.control, 0xB0) : Colors.alpha(m.tile, 0x90));
		Txt.draw(m.g, Lang.tr("aerion.sound." + group), m.x + 2, hy + hh / 2f, TEXT, over || open ? m.text : Colors.mix(m.muted, m.text, 0.4f));
		int ax = m.x + m.colW - 4;
		m.dropArrow(ax, hy + 8, open);
		if (count != null) Txt.draw(m.g, count, ax - 10 - Txt.width(count, SMALL), hy + hh / 2f, SMALL, changed ? Colors.mix(m.muted, m.accent, 0.7f) : m.muted);
		m.hit(m.x - 4, hy, m.colW + 8, hh, f -> {
			if (!LookTab.SOUND_OPEN.remove(group)) LookTab.SOUND_OPEN.add(group);
		}, false);
		m.y += hh + 3;
	}

	void draw() {
		HudConfig cfg = AerionClient.hud();
		JsonObject f = cfg.feature("sounds");
		// The game's categories: whole kinds of sounds at once (shut while searching, so the results show).
		boolean catsOpen = LookTab.SOUND_OPEN.contains("categories") && m.query.isEmpty();
		soundFold("categories", catsOpen, null, false);
		if (catsOpen) {
			soundCategories();
			m.y += 4;
		}
		// Single sounds, each kind in a fold of its own.
		m.toggle(Lang.tr("aerion.sound.enable"), HudConfig.bool(f, "enabled", true), v -> f.addProperty("enabled", v));
		if (HudConfig.bool(f, "enabled", true) && MixinGate.skipped().contains("sounds")) m.restartHint(true);
		// Typing goes straight into the search box.
		String reset = Lang.tr("aerion.sound.resetAll");
		int resetW = Math.round(Txt.width(reset, SMALL)) + 10, boxW = m.colW - resetW - 4;
		Draw.control(m.g, m.x, m.y, boxW, 13, 2, m.line, m.tile);
		Icons.draw(m.g, "search", m.x + 3, m.y + 2.5f, 8, m.muted);
		boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
		if (m.query.isEmpty()) Txt.draw(m.g, Lang.tr("aerion.sound.search"), m.x + 14, m.y + 6.5f, SMALL, m.muted);
		else Txt.draw(m.g, m.query + (blink ? "|" : ""), m.x + 14, m.y + 6.5f, SMALL, m.text);
		m.smallButton(m.x + boxW + 4, m.y, resetW, 13, reset, false, () -> {
			f.remove("options");
			m.touch();
		});
		m.y += 19;
		String q = m.query.toLowerCase(java.util.Locale.ROOT).trim().replaceAll("[\\s·]+", "_");
		JsonObject own = f.get("options") instanceof JsonObject o ? o : new JsonObject();
		boolean any = false;
		for (String group : SOUND_GROUPS) {
			List<String> list = groupSounds(group, q);
			// While searching, only the groups with something found, open.
			if (!q.isEmpty() && list.isEmpty()) continue;
			any = true;
			boolean open = !q.isEmpty() || LookTab.SOUND_OPEN.contains(group), changed = false;
			for (String id : list) changed |= own.has(id);
			soundFold(group, open, String.valueOf(list.size()), changed);
			if (!open) continue;
			if (list.isEmpty()) {
				m.note(Lang.tr(group.equals("recent") ? "aerion.sound.recentEmpty" : "aerion.sound.empty"));
				continue;
			}
			// There are well over a thousand sounds: only the rows on screen are drawn.
			for (String id : list) {
				if (m.y + 14 > m.viewTop && m.y < m.viewBottom) soundRow(f, id);
				m.y += 14;
			}
			m.y += 4;
		}
		if (!any) m.note(Lang.tr("aerion.sound.empty"));
	}

	/**
	 * The game's own volume for each kind of sound (the same as in its Music and Sounds options, in
	 * its words): the quick way to turn down all mobs or all blocks at once. Typing still searches
	 * single sounds.
	 */
	void soundCategories() {
		var options = net.minecraft.client.Minecraft.getInstance().options;
		m.beginCard(null);
		for (net.minecraft.sounds.SoundSource source : net.minecraft.sounds.SoundSource.values()) {
			String label = net.minecraft.network.chat.Component.translatable("soundCategory." + source.getName()).getString();
			m.slider(label, (int) Math.round(options.getSoundSourceVolume(source) * 100), 100, 0, 100, 5, "%", v -> {
				options.getSoundSourceOptionInstance(source).set(v / 100.0);
				m.gameOptionsChanged = true;
			});
		}
		m.endCard();
	}

	void soundRow(JsonObject f, String id) {
		String shown = id.startsWith("minecraft:") ? id.substring(10) : id;
		int value;
		try {
			value = Integer.parseInt(HudConfig.opt(f, id, "100"));
		} catch (NumberFormatException e) {
			value = 100;
		}
		int bx = m.x + m.colW - 124, w = 92;
		// "ambient.basalt_deltas.additions" reads as a faint "ambient" and "Basalt deltas · additions".
		int dot = shown.indexOf('.');
		String kind = dot > 0 ? shown.substring(0, dot) : "";
		String label = soundName(dot > 0 ? shown.substring(dot + 1) : shown);
		float kindW = kind.isEmpty() ? 0 : Txt.width(kind, SMALL) + 5;
		float room = bx - m.x - 6 - kindW;
		if (Txt.width(label, SMALL) > room) {
			while (label.length() > 1 && Txt.width(label + "…", SMALL) > room) label = label.substring(0, label.length() - 1);
			label = label + "…";
		}
		if (!kind.isEmpty()) Txt.draw(m.g, kind, m.x, m.y + 7, SMALL, Colors.mix(m.surface, m.muted, 0.6f));
		Txt.draw(m.g, label, m.x + kindW, m.y + 7, SMALL, value == 100 ? m.muted : m.text);
		int trackW = w - 26, ty = m.y + 6;
		Draw.rounded(m.g, bx, ty, trackW, 3, 1, m.track);
		int fill = Math.round(trackW * value / 100f);
		if (fill > 0) Draw.rounded(m.g, bx, ty, fill, 3, 1, value == 100 ? m.muted : m.accent);
		Draw.rounded(m.g, bx + Math.max(0, Math.min(trackW - 6, fill - 3)), ty - 2, 6, 7, 3, value == 100 ? m.text : m.accent);
		String pct = value + "%";
		Txt.draw(m.g, pct, bx + w - Txt.width(pct, SMALL), m.y + 7.5f, SMALL, value == 100 ? m.muted : m.text);
		m.hit(bx, m.y, trackW, 14, fr -> {
			int v = (int) Math.round(fr * 20) * 5;
			if (v == 100) {
				if (f.get("options") instanceof JsonObject o) o.remove(id);
			} else {
				setOption(f, id, String.valueOf(v));
			}
			m.touch();
		}, true);
		m.resetButton(bx + w + 2, m.y + 1, value != 100, () -> {
			if (f.get("options") instanceof JsonObject o) o.remove(id);
		});
		int px = bx + w + 16;
		boolean over = m.inside(px, m.y + 1, 14, 12);
		if (over) Draw.rounded(m.g, px, m.y + 1, 14, 12, 2, m.control);
		Icons.draw(m.g, "play", px + 3, m.y + 3, 8, over ? m.text : m.muted);
		m.hit(px, m.y + 1, 14, 12, fr -> preview(id), false);
	}


	/** Every kind of entity with its own switch and colour, on top of the groups above. */
	void entityList(JsonObject f) {
		m.y += 4;
		Txt.Display.draw(m.g, Lang.tr("aerion.hitboxes.each").toUpperCase(Locale.ROOT), m.x + 1, m.y + 4, 5.5f, m.muted);
		m.y += 12;
		int bx = m.x;
		for (String group : ENTITY_GROUPS) {
			String label = Lang.tr("aerion.hitboxes." + group);
			int w = Math.round(Txt.width(label, SMALL)) + 10;
			m.smallButton(bx, m.y, w, 12, label, group.equals(m.entityGroup), () -> m.entityGroup = group);
			bx += w + 2;
		}
		m.y += 16;
		boolean typing = "entityFind".equals(m.fieldKey);
		String find = typing ? m.fieldText : m.entityFind;
		Draw.control(m.g, m.x, m.y, m.colW, 13, 2, typing ? m.accent : m.inside(m.x, m.y, m.colW, 13) ? m.track : m.line, m.tile);
		Icons.draw(m.g, "search", m.x + 3, m.y + 2.5f, 8, m.muted);
		if (find.isEmpty() && !typing) Txt.draw(m.g, Lang.tr("aerion.hitboxes.search"), m.x + 14, m.y + 6.5f, SMALL, m.muted);
		else Txt.draw(m.g, ellipsize(find, m.colW - 22) + (typing && System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), m.x + 14, m.y + 6.5f, SMALL, m.text);
		m.hit(m.x, m.y, m.colW, 13, fr -> {
			m.fieldKey = "entityFind";
			m.fieldText = m.entityFind;
			m.fieldDone = v -> m.entityFind = v.trim();
		}, false);
		m.y += 17;
		String q = plain(find.trim());
		List<String> list = new ArrayList<>();
		for (String id : m.entityGroup.equals("near") ? pl.aerion.mod.features.Hitboxes.near() : pl.aerion.mod.features.Hitboxes.all()) {
			if (m.entityGroup.equals("changed") && !entityChanged(f, id)) continue;
			if (!q.isEmpty() && !plain(pl.aerion.mod.features.Hitboxes.name(id)).contains(q) && !id.contains(q)) continue;
			list.add(id);
		}
		if (!m.entityGroup.equals("near")) list.sort((a, b) -> BY_NAME.compare(pl.aerion.mod.features.Hitboxes.name(a), pl.aerion.mod.features.Hitboxes.name(b)));
		if (list.isEmpty()) m.note(Lang.tr(m.entityGroup.equals("near") && find.isEmpty() ? "aerion.hitboxes.nearEmpty" : "aerion.hitboxes.none"));
		for (String id : list) {
			boolean open = id.equals(m.entityOpen);
			if (open || m.y + 15 > m.viewTop && m.y < m.viewBottom) entityRow(f, id, open);
			else m.y += 15;
		}
	}

	/** A kind of entity: its name, its colour (a click opens the picker) and its switch. */
	void entityRow(JsonObject f, String id, boolean open) {
		String showKey = pl.aerion.mod.features.Hitboxes.SHOW + id, colorKey = pl.aerion.mod.features.Hitboxes.COLOR + id;
		boolean group = pl.aerion.mod.features.Hitboxes.groupShown(f, id), shown = HudConfig.flag(f, showKey, group);
		String color = HudConfig.opt(f, colorKey, null), used = color != null ? color : HudConfig.opt(f, "color", "#ffffff");
		boolean changed = entityChanged(f, id);
		int right = m.x + m.colW;
		if (open && m.wheelReveal) {
			// Just opened: the row goes near the top, so its picker is in view.
			m.scroll = Math.max(0, m.y - (m.viewTop + 2 - m.scroll) - 4);
			m.wheelReveal = false;
		}
		Txt.draw(m.g, ellipsize(pl.aerion.mod.features.Hitboxes.name(id), m.colW - 62, SMALL), m.x, m.y + 7.5f, SMALL, shown ? m.text : m.muted);
		m.resetButton(right - 56, m.y + 1, changed, () -> {
			if (f.get("options") instanceof JsonObject o) {
				o.remove(showKey);
				o.remove(colorKey);
			}
			m.entityOpen = null;
		});
		int sx = right - 38;
		if (open || m.inside(sx - 1, m.y + 2, 12, 12)) Draw.outline(m.g, sx, m.y + 3, 10, 10, m.text);
		m.swatch(sx, m.y + 3, 10, 10, used, Chroma.VALUE.equals(used), used.startsWith("#"));
		m.hit(sx - 2, m.y, 14, 15, fr -> {
			m.entityOpen = open ? null : id;
			m.wheelReveal = !open;
		}, false);
		m.switchAt("entity" + id, right - 20, m.y + 3, shown);
		m.hit(right - 22, m.y, 22, 15, fr -> {
			if (shown != group) ((JsonObject) f.get("options")).remove(showKey);
			else setOption(f, showKey, shown ? "0" : "1");
			m.touch();
		}, false);
		m.y += 15;
		if (!open) return;
		String now = used.startsWith("#") ? used : hex(Chroma.parse(used, 0xFFFFFFFF));
		m.picker("entity:" + id, now, v -> setOption(f, colorKey, v));
		m.y += 4;
	}


	/** Every particle with a slider: 0 % hides it, 2000 % makes twenty times as many. */
	void particlesBody(JsonObject f) {
		m.choice(Lang.tr("aerion.particles.change"), new String[] {"amount", "size"}, new String[] {Lang.tr("aerion.particles.amount"), Lang.tr("aerion.particles.size")},
				m.particleSizes ? "size" : "amount", v -> m.particleSizes = v.equals("size"));
		int bx = m.x;
		for (String group : PARTICLE_GROUPS) {
			String label = Lang.tr("aerion.particles." + group);
			int w = Math.round(Txt.width(label, SMALL)) + 10;
			m.smallButton(bx, m.y, w, 12, label, group.equals(m.particleGroup), () -> {
				m.particleGroup = group;
				m.scroll = 0;
			});
			bx += w + 2;
		}
		m.y += 16;
		String reset = Lang.tr("aerion.sound.resetAll");
		int resetW = Math.round(Txt.width(reset, SMALL)) + 10, boxW = m.colW - resetW - 4;
		boolean typing = "particleFind".equals(m.fieldKey);
		String find = typing ? m.fieldText : m.particleFind;
		Draw.control(m.g, m.x, m.y, boxW, 13, 2, typing ? m.accent : m.inside(m.x, m.y, boxW, 13) ? m.track : m.line, m.tile);
		Icons.draw(m.g, "search", m.x + 3, m.y + 2.5f, 8, m.muted);
		if (find.isEmpty() && !typing) Txt.draw(m.g, Lang.tr("aerion.particles.search"), m.x + 14, m.y + 6.5f, SMALL, m.muted);
		else Txt.draw(m.g, ellipsize(find, boxW - 22) + (typing && System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), m.x + 14, m.y + 6.5f, SMALL, m.text);
		m.hit(m.x, m.y, boxW, 13, fr -> {
			m.fieldKey = "particleFind";
			m.fieldText = m.particleFind;
			m.fieldDone = v -> {
				m.particleFind = v.trim();
				m.scroll = 0;
			};
		}, false);
		m.smallButton(m.x + boxW + 4, m.y, resetW, 13, reset, false, () -> {
			f.remove("options");
			m.touch();
		});
		m.y += 17;
		List<String> list = shownParticles(f, find);
		if (list.isEmpty()) {
			m.note(Lang.tr(m.particleGroup.equals("recent") && find.isEmpty() ? "aerion.particles.recentEmpty" : "aerion.particles.empty"));
			return;
		}
		// Only the rows on screen are drawn.
		for (String id : list) {
			if (m.y + 14 > m.viewTop && m.y < m.viewBottom) particleRow(f, id);
			m.y += 14;
		}
	}

	List<String> shownParticles(JsonObject f, String find) {
		List<String> source = m.particleGroup.equals("recent") ? pl.aerion.mod.features.ParticleEditor.recent() : pl.aerion.mod.features.ParticleEditor.all();
		String q = find.toLowerCase(Locale.ROOT).trim();
		List<String> out = new ArrayList<>();
		for (String id : source) {
			if (m.particleGroup.equals("changed") && !particleChanged(f, id)) continue;
			if (!q.isEmpty() && !id.replace('_', ' ').contains(q) && !particleName(id).toLowerCase(Locale.ROOT).contains(q)) continue;
			out.add(id);
		}
		// By the name shown (the language's own order); the two block entries stay first.
		if (!m.particleGroup.equals("recent")) {
			out.sort((p1, p2) -> {
				boolean b1 = p1.startsWith("aerion:"), b2 = p2.startsWith("aerion:");
				if (b1 != b2) return b1 ? -1 : 1;
				return BY_NAME.compare(particleName(p1), particleName(p2));
			});
		}
		return out;
	}

	void particleRow(JsonObject f, String id) {
		boolean size = m.particleSizes;
		String key = size ? pl.aerion.mod.features.ParticleEditor.SIZE + id : id;
		int max = size ? pl.aerion.mod.features.ParticleEditor.MAX_SIZE : pl.aerion.mod.features.ParticleEditor.MAX;
		int value = particleValue(f, key, max);
		int bx = m.x + m.colW - 120, w = 104;
		Txt.draw(m.g, ellipsize(particleName(id), bx - m.x - 6, SMALL), m.x, m.y + 7, SMALL, value == 100 ? m.muted : m.text);
		int trackW = w - 36, ty = m.y + 6;
		// The game's own amount (100 %) is marked on the track.
		int mark = Math.round(trackW * particleAt(100, max));
		m.g.fill(bx + mark, ty - 2, bx + mark + 1, ty + 5, m.muted);
		Draw.slider(m.g, bx, ty, trackW, 3, particleAt(value, max), 7, m.track, value == 100 ? m.muted : m.accent, value == 100 ? m.text : m.accent);
		String pct = value == 0 ? Lang.tr("aerion.particles.off") : value + "%";
		Txt.draw(m.g, pct, bx + w - Txt.width(pct, SMALL), m.y + 7.5f, SMALL, value == 100 ? m.muted : value == 0 ? 0xFFE5484D : m.text);
		m.hit(bx, m.y, trackW, 14, fr -> {
			int v = particleFrom((float) fr, max);
			if (size) v = Math.max(10, v);
			if (v == 100) {
				if (f.get("options") instanceof JsonObject o) o.remove(key);
			} else {
				setOption(f, key, String.valueOf(v));
			}
			m.touch();
		}, true);
		m.resetButton(bx + w + 2, m.y + 1, value != 100, () -> {
			if (f.get("options") instanceof JsonObject o) o.remove(key);
		});
	}
}
