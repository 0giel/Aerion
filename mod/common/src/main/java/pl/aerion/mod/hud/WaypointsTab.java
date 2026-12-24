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
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Lang;
import pl.aerion.mod.MixinGate;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Waypoints;

/** A page of the in-game menu: waypoints. */
final class WaypointsTab {
	private final AerionMenu m;

	WaypointsTab(AerionMenu m) {
		this.m = m;
	}

	void draw() {
		HudConfig cfg = AerionClient.hud();
		JsonObject f = cfg.feature("waypoints");
		m.beginCard(null);
		m.toggle(Lang.tr("aerion.waypoint.show"), HudConfig.bool(f, "enabled", false), v -> f.addProperty("enabled", v));
		if (HudConfig.bool(f, "enabled", false) && MixinGate.skipped().contains("waypoints")) m.restartHint(true);
		for (Option o : List.of(Option.select("labels", "aim", "aim", "always"), Option.toggle("beam", true), Option.toggle("distance", true), Option.toggle("minimap", true), Option.toggle("death", true), Option.toggle("nether", true), Option.number("scale", 100, 40, 300))) {
			m.option(f, o, "waypoints");
		}
		m.endCard();
		var player = Minecraft.getInstance().player;
		if (player == null) return;
		String add = Lang.tr("aerion.waypoint.add"), open = Lang.tr("aerion.map.open");
		int addW = Math.round(Txt.width(add, TEXT)) + 20;
		m.button(m.x, m.y, addW, 15, add, true, () -> {
			f.addProperty("enabled", true);
			m.touch();
			m.naming = Waypoints.addHere(Lang.tr("aerion.waypoint.default"));
			m.namingFresh = true;
		});
		m.button(m.x + addW + 6, m.y, Math.round(Txt.width(open, TEXT)) + 20, 15, open, false, () -> Page.go(new MapPage()));
		m.y += 19;
		List<Waypoints.Point> points = Waypoints.all();
		if (points.isEmpty()) {
			m.note(Lang.tr("aerion.waypoint.empty"));
			return;
		}
		// Nearest first; points in other dimensions after them.
		String here = Waypoints.dimension(player);
		List<Waypoints.Point> sorted = new ArrayList<>(points);
		sorted.sort(java.util.Comparator.comparingDouble(w -> {
			double[] at = Waypoints.position(w, here);
			return at == null ? Double.MAX_VALUE : player.distanceToSqr(at[0] + 0.5, at[1], at[2] + 0.5);
		}));
		m.beginCard(null);
		for (Waypoints.Point w : sorted) waypointRow(w, player);
		m.endCard();
	}

	void waypointRow(Waypoints.Point w, net.minecraft.client.player.LocalPlayer player) {
		String id = "wp" + System.identityHashCode(w);
		m.beginRow(id);
		int rowY = m.y, right = m.x + m.colW;
		Draw.control(m.g, m.x, rowY + 3, 10, 10, 2, m.line, Waypoints.color(w));
		m.hit(m.x, rowY + 2, 10, 12, f -> m.expanded = id.equals(m.expanded) ? null : id, false);
		boolean editing = m.naming == w;
		String shown = editing ? w.name + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "") : w.name;
		Txt.draw(m.g, ellipsize(shown, m.colW - 156), m.x + 15, rowY + ROW / 2f, TEXT, w.enabled ? m.text : m.muted);
		m.hit(m.x + 15, rowY, m.colW - 156, ROW, f -> m.naming = w, false);
		double[] at = Waypoints.position(w, Waypoints.dimension(player));
		String where = at != null
				? Math.round(Math.sqrt(player.distanceToSqr(at[0] + 0.5, at[1], at[2] + 0.5))) + " m"
				: Lang.tr("aerion.waypoint.otherDim");
		Txt.draw(m.g, where, right - 52 - Txt.width(where, SMALL), rowY + ROW / 2f, SMALL, m.muted);
		m.iconButton(right - 47, rowY + 1, 14, "settings", () -> m.expanded = id.equals(m.expanded) ? null : id);
		m.iconButton(right - 31, rowY + 1, 14, w.enabled ? "freelook" : "hide", () -> {
			w.enabled = !w.enabled;
			Waypoints.save();
		});
		m.iconButton(right - 15, rowY + 1, 14, "close", () -> Waypoints.remove(w));
		m.y += ROW;
		m.endRow();
		if (!id.equals(m.expanded)) return;
		m.color(id, Lang.tr("aerion.waypoint.color"), new String[] {}, new String[] {}, w.color, v -> w.color = v);
		m.textRow(id + "x", "X", String.valueOf(w.x), "0", v -> setCoord(w, 0, v));
		m.textRow(id + "y", "Y", String.valueOf(w.y), "64", v -> setCoord(w, 1, v));
		m.textRow(id + "z", "Z", String.valueOf(w.z), "0", v -> setCoord(w, 2, v));
		String share = Lang.tr("aerion.waypoint.share"), map = Lang.tr("aerion.waypoint.onMap"), here = Lang.tr("aerion.waypoint.moveHere");
		int bx = m.x;
		for (String[] b : new String[][] {{"share", share}, {"map", map}, {"here", here}}) {
			int bw = Math.round(Txt.width(b[1], SMALL)) + 14;
			m.smallButton(bx, m.y, bw, 13, b[1], false, () -> {
				switch (b[0]) {
					case "share" -> Waypoints.share(w);
					case "map" -> Page.go(new MapPage(w.x, w.z));
					default -> {
						w.x = player.getBlockX();
						w.y = player.getBlockY();
						w.z = player.getBlockZ();
						w.dimension = Waypoints.dimension(player);
						Waypoints.save();
					}
				}
			});
			bx += bw + 4;
		}
		m.y += 19;
	}
}
