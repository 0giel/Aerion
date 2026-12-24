package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuData.*;
import static pl.aerion.mod.hud.MenuBase.*;
import static pl.aerion.mod.hud.MenuControls.*;
import static pl.aerion.mod.hud.MenuModulePages.*;
import static pl.aerion.mod.hud.MenuMods.*;
import static pl.aerion.mod.hud.MenuNav.*;
import static pl.aerion.mod.hud.MenuLayouts.*;
import static pl.aerion.mod.hud.AerionMenu.*;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Features;

/** A page of the in-game menu: keys, command keys and pack sets. */
final class KeysTab {
	private final AerionMenu m;

	KeysTab(AerionMenu m) {
		this.m = m;
	}

	void keyTab() {
		KeyMapping k = Features.key(m.detail);
		if (k == null) {
			m.note(Lang.tr("aerion.key.none.feature"));
			return;
		}
		String label = switch (m.detail) {
			case "zoom", "freelook", "perspective", "fovKey" -> Lang.tr("aerion.key.hold");
			case "toggleSprint" -> Lang.tr("aerion.key.sprint");
			case "toggleSneak" -> Lang.tr("aerion.key.sneak");
			default -> Lang.tr("aerion.key.toggle");
		};
		m.beginCard(null);
		// The stopwatch's start key first: it is the one used while playing.
		if (m.detail.equals("stopwatch")) {
			keyRow(Lang.tr("key.aerion.stopwatch"), Features.key("stopwatchStart"));
			keyRow(Lang.tr("key.aerion.stopwatchMode"), Features.key("stopwatchMode"));
		}
		keyRow(label, k);
		if (m.detail.equals("fullbright")) {
			keyRow(Lang.tr("aerion.key.brighter"), Features.key("fullbrightUp"));
			keyRow(Lang.tr("aerion.key.darker"), Features.key("fullbrightDown"));
		}
		m.endCard();
		m.note(Lang.tr("aerion.hint.keys"));
	}

	void draw() {
		keyboard();
		if (pickedKey != null) {
			List<KeyMapping> on = KeyBoard.byKey().getOrDefault(pickedKey, List.of());
			m.beginCard(Lang.tr("aerion.key.onKey").replace("{}", keyName(pickedKey)));
			if (on.isEmpty()) m.note(Lang.tr("aerion.key.free"));
			for (KeyMapping k : on) keyRow(Component.translatable(k.getName()).getString(), k);
			m.endCard();
			return;
		}
		m.beginCard(null);
		keyRow(Lang.tr("aerion.key.menu"), Features.key("menu"));
		keyRow(Lang.tr("key.aerion.quickSearch"), Features.key("quickSearch"));
		m.endCard();
		m.beginCard(Lang.tr("aerion.key.features"));
		keyRow(Lang.tr("aerion.feature.zoom"), Features.key("zoom"));
		keyRow(Lang.tr("aerion.feature.freelook"), Features.key("freelook"));
		keyRow(Lang.tr("aerion.feature.fullbright"), Features.key("fullbright"));
		keyRow(Lang.tr("aerion.feature.fullbright") + ": " + Lang.tr("aerion.key.brighter"), Features.key("fullbrightUp"));
		keyRow(Lang.tr("aerion.feature.fullbright") + ": " + Lang.tr("aerion.key.darker"), Features.key("fullbrightDown"));
		keyRow(Lang.tr("aerion.feature.fovLock"), Features.key("fovLock"));
		keyRow(Lang.tr("aerion.feature.hitboxes"), Features.key("hitboxes"));
		keyRow(Lang.tr("aerion.feature.overlays"), Features.key("overlays"));
		keyRow(Lang.tr("aerion.nav.sounds"), Features.key("sounds"));
		keyRow(Lang.tr("aerion.feature.crosshair"), Features.key("crosshair"));
		keyRow(Lang.tr("aerion.feature.hurtCam"), Features.key("hurtCam"));
		keyRow(Lang.tr("aerion.feature.lightLevels"), Features.key("lightLevels"));
		keyRow(Lang.tr("aerion.feature.blockOutline"), Features.key("blockOutline"));
		keyRow(Lang.tr("aerion.feature.chat"), Features.key("chat"));
		keyRow(Lang.tr("aerion.feature.perspective"), Features.key("perspective"));
		keyRow(Lang.tr("aerion.feature.fovKey"), Features.key("fovKey"));
		keyRow(Lang.tr("aerion.feature.worldLook"), Features.key("worldLook"));
		keyRow(Lang.tr("aerion.feature.hitColor"), Features.key("hitColor"));
		keyRow(Lang.tr("aerion.feature.screens"), Features.key("screens"));
		keyRow(Lang.tr("aerion.feature.packSets"), Features.key("packSets"));
		keyRow(Lang.tr("aerion.feature.chunkBorders"), Features.key("chunkBorders"));
		keyRow(Lang.tr("aerion.feature.ownName"), Features.key("ownName"));
		keyRow(Lang.tr("aerion.feature.tntTimer"), Features.key("tntTimer"));
		keyRow(Lang.tr("aerion.feature.streamer"), Features.key("streamer"));
		keyRow(Lang.tr("aerion.feature.wheel"), Features.key("wheel"));
		keyRow(Lang.tr("aerion.feature.shulkerPreview"), Features.key("shulkerPreview"));
		keyRow(Lang.tr("key.aerion.stopwatch"), Features.key("stopwatchStart"));
		keyRow(Lang.tr("key.aerion.mirrors"), Features.key("mirrors"));
		keyRow(Lang.tr("key.aerion.mirrorGrab"), Features.key("mirrorGrab"));
		keyRow(Lang.tr("key.aerion.mirrorType"), Features.key("mirrorType"));
		keyRow(Lang.tr("aerion.waypoint.add"), Features.key("waypointAdd"));
		keyRow(Lang.tr("aerion.map.title"), Features.key("map"));
		keyRow(Lang.tr("key.aerion.profile"), Features.key("profile"));
		keyRow(Lang.tr("aerion.key.sprint"), Features.key("toggleSprint"));
		keyRow(Lang.tr("aerion.key.sneak"), Features.key("toggleSneak"));
		m.endCard();
		m.beginCard(Lang.tr("aerion.key.modules"));
		for (String id : Features.MODULE_IDS) keyRow(Lang.tr("aerion.module." + id), Features.key(id));
		m.endCard();
	}

	/** Hotkeys: each a key, a command or message, sent at once or put into the chat, and remove. */
	void hotkeysBody() {
		m.beginCard(null);
		List<pl.aerion.mod.features.CommandKeys.Bind> list = pl.aerion.mod.features.CommandKeys.binds();
		for (int i = 0; i < list.size(); i++) {
			pl.aerion.mod.features.CommandKeys.Bind b = list.get(i);
			String field = "cmd:" + i;
			m.beginRow(field);
			int keyW = Math.min(86, m.colW / 4), bh = ROW - 3;
			boolean listening = m.capturingCmd == b;
			String keyLabel = listening ? Lang.tr("aerion.key.press") : b.key.isEmpty() ? Lang.tr("aerion.cmd.setKey") : keyName(b.key);
			m.button(m.x, m.y + 1, keyW, bh, ellipsize(keyLabel, keyW - 6, SMALL), listening, () -> {
				m.commitField();
				m.capturing = null;
				m.capturingCmd = b;
			});
			String mode = Lang.tr(b.send ? "aerion.cmd.send" : "aerion.cmd.toChat");
			int modeW = Math.round(Math.max(Txt.width(Lang.tr("aerion.cmd.send"), SMALL), Txt.width(Lang.tr("aerion.cmd.toChat"), SMALL))) + 12;
			int right = m.x + m.colW, closeX = right - bh, modeX = closeX - 3 - modeW;
			int fx = m.x + keyW + 4, fw = modeX - 4 - fx;
			boolean typing = field.equals(m.fieldKey), over = m.inside(fx, m.y + 1, fw, bh);
			Draw.control(m.g, fx, m.y + 1, fw, bh, 3, typing ? m.accent : over ? m.track : m.line, typing ? m.tile : m.control);
			String shown = typing ? m.fieldText + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : b.text;
			boolean empty = !typing && b.text.isEmpty();
			Txt.draw(m.g, ellipsize(empty ? "/spawn" : shown, fw - 10), fx + 5, m.y + 1 + bh / 2f, SMALL, empty ? m.muted : m.text);
			m.hit(fx, m.y + 1, fw, bh, f -> {
				m.capturingCmd = null;
				m.fieldKey = field;
				m.fieldText = b.text;
				m.fieldDone = v -> {
					b.text = pl.aerion.mod.features.CommandKeys.clean(v);
					pl.aerion.mod.features.CommandKeys.save();
				};
			}, false);
			m.smallButton(modeX, m.y + 2, modeW, bh - 2, mode, b.send, () -> {
				b.send = !b.send;
				pl.aerion.mod.features.CommandKeys.save();
			});
			m.iconButton(closeX, m.y + 1, bh, "close", () -> {
				if (field.equals(m.fieldKey)) m.fieldKey = null;
				if (m.capturingCmd == b) m.capturingCmd = null;
				pl.aerion.mod.features.CommandKeys.remove(b);
			});
			m.y += ROW;
			// Where it works: everywhere, or only on one server (switched with the server joined now).
			String here = Profiles.server();
			boolean limited = b.server != null && !b.server.isEmpty();
			String where = limited ? Lang.tr("aerion.cmd.onlyOn").replace("{}", b.server) : Lang.tr("aerion.cmd.everywhere");
			int ww = Math.round(Txt.width(ellipsize(where, m.colW - keyW - 10, SMALL), SMALL)) + 12;
			boolean canChange = limited || here != null;
			m.smallButton(m.x + keyW + 4, m.y, ww, 11, ellipsize(where, m.colW - keyW - 10, SMALL), limited, () -> {
				if (b.server != null && !b.server.isEmpty()) b.server = "";
				else if (here != null) b.server = here;
				pl.aerion.mod.features.CommandKeys.save();
			});
			if (!canChange) Txt.draw(m.g, Lang.tr("aerion.cmd.joinToLimit"), m.x + keyW + 10 + ww, m.y + 6, SMALL, m.muted);
			m.y += 14;
			// The key's other actions run too.
			if (!b.key.isEmpty()) {
				for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
					// F3 combinations and spectator keys don't fire on their own: no clash.
					if (!other.isUnbound() && other.saveString().equals(b.key) && KeyBoard.context(other).equals("game")) {
						Txt.draw(m.g, Lang.tr("aerion.key.taken").replace("{}", Component.translatable(other.getName()).getString()), m.x + keyW + 4, m.y + 3, SMALL, 0xFFFFAA33);
						m.y += 9;
						break;
					}
				}
			}
			m.endRow();
		}
		if (list.size() < pl.aerion.mod.features.CommandKeys.MAX) {
			String add = "+ " + Lang.tr("aerion.cmd.add");
			m.button(m.x, m.y, Math.round(Txt.width(add, TEXT)) + 20, 15, add, false, () -> {
				m.commitField();
				m.capturingCmd = pl.aerion.mod.features.CommandKeys.add();
			});
			m.y += 21;
		}
		if (m.capturingCmd != null) {
			Txt.draw(m.g, Lang.tr("aerion.cmd.pressKey"), m.x + 2, m.y + 2, SMALL, m.accent);
			m.y += 11;
		}
		m.note(Lang.tr("aerion.cmd.hint"));
		m.endCard();
	}

	/** Saved sets of resource packs: the packs in use now, then each set with Use, Save here, Delete. */
	void packSetsBody() {
		m.beginCard(null);
		List<String> now = new ArrayList<>();
		for (String id : pl.aerion.mod.features.PackSets.current()) {
			if (!pl.aerion.mod.features.PackSets.builtIn(id)) now.add(pl.aerion.mod.features.PackSets.title(id));
		}
		java.util.Collections.reverse(now);
		String nowText = now.isEmpty() ? Lang.tr("aerion.packSets.onlyGame") : String.join(", ", now);
		Txt.draw(m.g, ellipsize(Lang.tr("aerion.packSets.now").replace("{}", nowText), m.colW - 4, SMALL), m.x + 2, m.y + 6, SMALL, m.muted);
		m.y += 16;
		List<pl.aerion.mod.features.PackSets.Set> list = pl.aerion.mod.features.PackSets.sets();
		for (int i = 0; i < list.size(); i++) {
			pl.aerion.mod.features.PackSets.Set set = list.get(i);
			String field = "packSet:" + i;
			m.beginRow(field);
			int bh = ROW - 3, right = m.x + m.colW, closeX = right - bh, saveX = closeX - 2 - bh;
			boolean active = pl.aerion.mod.features.PackSets.isCurrent(set);
			String use = Lang.tr(active ? "aerion.packSets.active" : "aerion.packSets.apply");
			int useW = Math.round(Math.max(Txt.width(Lang.tr("aerion.packSets.apply"), SMALL), Txt.width(Lang.tr("aerion.packSets.active"), SMALL))) + 14;
			int useX = saveX - 4 - useW, fw = useX - 4 - m.x;
			boolean typing = field.equals(m.fieldKey), over = m.inside(m.x, m.y + 1, fw, bh);
			Draw.control(m.g, m.x, m.y + 1, fw, bh, 3, typing ? m.accent : over ? m.track : m.line, typing ? m.tile : m.control);
			String shown = typing ? m.fieldText + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : set.name;
			Txt.draw(m.g, ellipsize(shown, fw - 10), m.x + 5, m.y + 1 + bh / 2f, SMALL, m.text);
			m.hit(m.x, m.y + 1, fw, bh, f -> {
				m.fieldKey = field;
				m.fieldText = set.name;
				m.fieldDone = v -> {
					String name = v.strip();
					if (!name.isEmpty()) set.name = name.length() > 32 ? name.substring(0, 32) : name;
					pl.aerion.mod.features.PackSets.save();
				};
			}, false);
			m.button(useX, m.y + 1, useW, bh, use, active, () -> {
				m.commitField();
				if (!pl.aerion.mod.features.PackSets.isCurrent(set)) pl.aerion.mod.features.PackSets.apply(set);
			});
			m.iconButton(saveX, m.y + 1, bh, "check", () -> {
				m.commitField();
				pl.aerion.mod.features.PackSets.update(set);
			});
			m.iconButton(closeX, m.y + 1, bh, "close", () -> {
				if (field.equals(m.fieldKey)) m.fieldKey = null;
				pl.aerion.mod.features.PackSets.remove(set);
			});
			m.y += ROW;
			// Which packs the set holds, newest on top as in the game's list.
			List<String> names = new ArrayList<>();
			for (String id : set.packs) if (!pl.aerion.mod.features.PackSets.builtIn(id)) names.add(pl.aerion.mod.features.PackSets.title(id));
			java.util.Collections.reverse(names);
			int missing = pl.aerion.mod.features.PackSets.missing(set);
			String holds = (names.isEmpty() ? Lang.tr("aerion.packSets.onlyGame") : String.join(", ", names))
					+ (missing > 0 ? "  \u00b7  " + Lang.tr("aerion.packSets.missing").replace("{}", String.valueOf(missing)) : "");
			Txt.draw(m.g, ellipsize(holds, m.colW - 8, SMALL), m.x + 4, m.y + 3, SMALL, missing > 0 ? 0xFFFFAA33 : m.muted);
			m.y += 12;
			m.endRow();
		}
		if (list.isEmpty()) {
			m.note(Lang.tr("aerion.packSets.empty"));
		}
		if (list.size() < pl.aerion.mod.features.PackSets.MAX) {
			String add = "+ " + Lang.tr("aerion.packSets.save");
			m.button(m.x, m.y, Math.round(Txt.width(add, TEXT)) + 20, 15, add, false, () -> {
				m.commitField();
				pl.aerion.mod.features.PackSets.saveCurrent();
			});
			m.y += 21;
		}
		String packsButton = Lang.tr("aerion.packSets.open");
		m.button(m.x, m.y, Math.round(Txt.width(packsButton, TEXT)) + 20, 15, packsButton, false, () -> {
			m.commitField();
			Minecraft mc = Minecraft.getInstance();
			// The game's own packs screen; closing it comes back here.
			pl.aerion.mod.platform.Game.setScreen(new net.minecraft.client.gui.screens.packs.PackSelectionScreen(mc.getResourcePackRepository(), repo -> {
				mc.options.updateResourcePacks(repo);
				pl.aerion.mod.platform.Game.setScreen(new pl.aerion.mod.platform.EditorScreen((Page) m, null));
			}, mc.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
		});
		m.y += 21;
		keyRow(Lang.tr("aerion.packSets.key"), Features.key("packSets"));
		m.note(Lang.tr("aerion.packSets.hint"));
		m.endCard();
	}

	/**
	 * The keyboard and mouse as in the launcher: bound keys in the accent, keys whose actions clash
	 * in red. Clicking a key lists its actions; while a binding waits, clicking a key binds it.
	 */
	void keyboard() {
		Map<String, List<KeyMapping>> byKey = KeyBoard.byKey();
		int u = Math.max(10, (int) ((m.colW - 2) / KeyBoard.WIDTH));
		int top = m.y + 2, left = m.x + Math.max(0, (m.colW - Math.round(u * KeyBoard.WIDTH)) / 2);
		int conflicts = 0;
		for (List<KeyMapping> l : byKey.values()) if (KeyBoard.clashes(l)) conflicts++;
		keyBlock(KeyBoard.MAIN, left, top, u, byKey);
		keyBlock(KeyBoard.NAV, left + Math.round(15.5f * u), top, u, byKey);
		m.y = top + 6 * u + u / 4 + 4;
		String mouse = Lang.tr("aerion.key.mouse");
		Txt.draw(m.g, mouse, left, m.y + u / 2f, SMALL, m.muted);
		float mx = left + Txt.width(mouse, SMALL) + 6;
		for (KeyBoard.Cap c : KeyBoard.MOUSE) {
			keyCap(c, Math.round(mx), m.y, Math.round(c.w() * u) - 1, u - 1, byKey);
			mx += c.w() * u;
		}
		String status = conflicts > 0 ? Lang.tr("aerion.key.conflicts").replace("{}", String.valueOf(conflicts)) : Lang.tr("aerion.key.noConflicts");
		Txt.draw(m.g, status, mx + 8, m.y + u / 2f, SMALL, conflicts > 0 ? 0xFFFF6B6B : m.muted);
		if (pickedKey != null) {
			String all = Lang.tr("aerion.key.showAll");
			int w = Math.round(Txt.width(all, SMALL)) + 12;
			m.smallButton(m.x + m.colW - w, m.y, w, u - 1, all, false, () -> pickedKey = null);
		}
		m.y += u + 6;
		if (m.capturing != null) {
			Txt.draw(m.g, Lang.tr("aerion.key.pressFor").replace("{}", Component.translatable(m.capturing.getName()).getString()), m.x + 2, m.y + 4, SMALL, m.accent);
			m.y += 11;
		}
	}

	void keyBlock(List<List<KeyBoard.Cap>> rows, int left, int top, int u, Map<String, List<KeyMapping>> byKey) {
		for (int r = 0; r < rows.size(); r++) {
			float cx = left;
			int cy = top + r * u + (r > 0 ? u / 4 : 0);
			for (KeyBoard.Cap c : rows.get(r)) {
				if (c.name() != null) keyCap(c, Math.round(cx), cy, Math.round(c.w() * u) - 1, u - 1, byKey);
				cx += c.w() * u;
			}
		}
	}

	void keyCap(KeyBoard.Cap c, int cx, int cy, int w, int h, Map<String, List<KeyMapping>> byKey) {
		List<KeyMapping> on = byKey.get(c.name());
		boolean clash = KeyBoard.clashes(on), bound = on != null && !on.isEmpty(), over = m.inside(cx, cy, w, h);
		int red = 0xFFE5484D;
		int fill = clash ? Colors.mix(m.control, red, 0.45f) : bound ? Colors.mix(m.control, m.accent, 0.45f) : over ? m.track : m.control;
		int edge = clash ? red : bound || over ? m.accent : m.line;
		Draw.control(m.g, cx, cy, w, h, 2, edge, fill);
		if (c.name().equals(pickedKey)) Draw.outline(m.g, cx - 1, cy - 1, w + 2, h + 2, m.text);
		float size = Math.min(SMALL, h * 0.42f);
		String label = c.label();
		if (Txt.width(label, size) > w - 2) label = label.substring(0, Math.min(2, label.length()));
		Txt.center(m.g, label, cx + w / 2f, cy + h / 2f, size, bound || clash ? m.text : m.muted);
		if (clash && on != null) Txt.draw(m.g, String.valueOf(on.size()), cx + w - 5, cy + 3, 5f, m.text);
		m.hit(cx, cy, w, h, f -> {
			if (m.capturingCmd != null) {
				m.bindCommand(InputConstants.getKey(c.name()));
				m.capturingCmd = null;
			} else if (m.capturing != null) {
				m.bind(InputConstants.getKey(c.name()));
				m.capturing = null;
			} else {
				pickedKey = c.name().equals(pickedKey) ? null : c.name();
				m.scroll = 0;
			}
		}, false);
	}

	void keyRow(String label, KeyMapping k) {
		if (k == null) return;
		m.beginRow("key:" + label);
		Txt.draw(m.g, label, m.x, m.y + ROW / 2f, TEXT, m.text);
		int bx = m.controlX(), w = m.x + m.colW - bx - 15;
		boolean listening = m.capturing == k;
		if (k.isUnbound() && !listening) {
			// An empty slot stays quiet, so the bound keys stand out in the list.
			boolean over = m.inside(bx, m.y + 1, w, ROW - 3);
			Draw.control(m.g, bx, m.y + 1, w, ROW - 3, 3, over ? m.track : m.control, over ? m.control : m.tile);
			Txt.center(m.g, Lang.tr("aerion.key.none"), bx + w / 2f, m.y + 1 + (ROW - 3) / 2f, SMALL, m.muted);
			m.hit(bx, m.y + 1, w, ROW - 3, f -> m.capturing = k, false);
		} else {
			String shown = listening ? Lang.tr("aerion.key.press") : k.getTranslatedKeyMessage().getString();
			m.button(bx, m.y + 1, w, ROW - 3, shown, listening, () -> m.capturing = k);
			m.iconButton(bx + w + 2, m.y + 1, ROW - 3, "close", () -> {
				m.capturing = k;
				m.bind(InputConstants.UNKNOWN);
				m.capturing = null;
			});
		}
		m.y += ROW;
		if (!k.isUnbound()) {
			for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
				if (other != k && other.same(k) && KeyBoard.context(other).equals(KeyBoard.context(k))) {
					String who = Component.translatable(other.getName()).getString();
					Txt.draw(m.g, ellipsize(Lang.tr("aerion.key.taken").replace("{}", who), m.x + m.colW - bx, SMALL), bx, m.y + 3, SMALL, 0xFFFFAA33);
					m.y += 9;
					break;
				}
			}
		}
		m.endRow();
	}
}
