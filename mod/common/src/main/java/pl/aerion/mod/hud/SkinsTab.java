package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuData.*;
import static pl.aerion.mod.hud.MenuBase.*;
import static pl.aerion.mod.hud.MenuControls.*;
import static pl.aerion.mod.hud.MenuNav.*;
import static pl.aerion.mod.hud.MenuLayouts.*;
import static pl.aerion.mod.hud.AerionMenu.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Logo;
import pl.aerion.mod.Txt;
import pl.aerion.mod.platform.Gfx;

/** A page of the in-game menu: the skins window (skin, cape, accounts) and its player preview. */
final class SkinsTab implements MenuPage {
	private final AerionMenu m;

	SkinsTab(AerionMenu m) {
		this.m = m;
	}

	/** The title screen's skins window: Skin and Cape in the sidebar. */
	void skinsSidebar(int left, int top, int h) {
		int side = Colors.alpha(m.sidebar, m.glass);
		m.g.scissor(left, top, left + 6, top + h);
		Draw.rounded(m.g, left, top, 12, h, 6, side);
		m.g.endScissor();
		m.g.fill(left + 6, top, left + SIDE, top + h, side);
		Logo.draw(m.g, AerionClient.theme(), left + 9, top + 8, 13);
		m.navCompact = false;
		int nx = left + 5, ny = top + 30;
		if (animationsOn() && m.navTargetY >= 0) {
			m.navY = m.navY < 0 ? m.navTargetY : m.navY + (m.navTargetY - m.navY) * Math.min(1f, m.dt * 14f);
			if (Math.abs(m.navTargetY - m.navY) < 0.3f) m.navY = m.navTargetY;
		}
		m.navTop.clear();
		ny = m.navHead(nx, ny, "aerion.nav.skins");
		var gs = pl.aerion.mod.features.GameSkins.skins;
		ny = m.navEntry(nx, ny, "skinTab", skinTab.equals("skin"), "skinLayers", Lang.tr("aerion.skins.skin"), gs.isEmpty() ? "" : String.valueOf(gs.size()), () -> {
			skinTab = "skin";
			m.scroll = 0;
		});
		var gc = pl.aerion.mod.features.GameSkins.capes;
		ny = m.navEntry(nx, ny, "capeTab", skinTab.equals("cape"), "look", Lang.tr("aerion.skins.cape"), gc.isEmpty() ? "" : String.valueOf(gc.size()), () -> {
			skinTab = "cape";
			m.scroll = 0;
		});
		if (pl.aerion.mod.features.GameAccounts.available()) {
			var ga = pl.aerion.mod.features.GameAccounts.accounts;
			m.navEntry(nx, ny, "accountTab", skinTab.equals("account"), "ownName", Lang.tr("aerion.skins.account"), ga.size() < 2 ? "" : String.valueOf(ga.size()), () -> {
				skinTab = "account";
				m.scroll = 0;
			});
		}
		if (animationsOn() && m.navY >= 0) m.block(nx + 2, Math.round(m.navY) + 1, 14, 14, m.accent);
		for (Runnable r : m.navTop) r.run();
		m.navTop.clear();
		int py = top + h - 26;
		// The player at the foot: a click shows the accounts to play with.
		if (pl.aerion.mod.features.GameAccounts.available()) {
			if (m.inside(left + 5, py - 2, SIDE - 10, 22)) Draw.rounded(m.g, left + 5, py - 2, SIDE - 10, 22, 3, m.control);
			m.hit(left + 5, py - 2, SIDE - 10, 22, f -> {
				skinTab = "account";
				m.scroll = 0;
			}, false);
		}
		Draw.hline(m.g, left + 6, py - 4, SIDE - 12, m.line);
		m.g.playerFace(left + 9, py + 2, 16);
		Txt.draw(m.g, ellipsize(Minecraft.getInstance().getUser().getName(), SIDE - 36), left + 30, py + 6, TEXT, m.text);
		Txt.draw(m.g, "Aerion " + VERSION, left + 30, py + 15, 6f, m.muted);
	}

	/**
	 * The player as they look now, with what was just picked: dragging turns it, and the buttons
	 * under it put an elytra on (the cape shows on it) and turn it round.
	 */
	void playerPreview(int px, int py, int pw, int ph) {
		Draw.rounded(m.g, px, py, pw, ph, 5, m.tile);
		int boxH = ph - 26;
		boolean wings = Gfx.elytraReady();
		try {
			m.g.player(px + 6, py + 6, px + pw - 6, py + boxH, previewYaw, previewElytra && wings);
		} catch (RuntimeException e) {
			// Only the preview is lost, never the window.
			AerionClient.warnOnce("preview", e);
		}
		m.hit(px, py, pw, boxH, f -> {
			if (Float.isNaN(m.previewGrab)) {
				m.previewGrab = (float) f;
				m.previewGrabYaw = previewYaw;
			}
			previewYaw = (m.previewGrabYaw + ((float) f - m.previewGrab) * 400f) % 360f;
		}, true);
		int by = py + ph - 22, turnW = 18, elytraW = pw - 12 - turnW - 4;
		if (wings) m.button(px + 6, by, elytraW, 16, Lang.tr("aerion.skins.elytra"), previewElytra, () -> previewElytra = !previewElytra);
		else {
			// Items exist only after the first world: until then the button waits, saying so.
			Draw.rounded(m.g, px + 6, by, elytraW, 16, 3, Colors.alpha(m.control, 0x80));
			Txt.center(m.g, Lang.tr("aerion.skins.elytra"), px + 6 + elytraW / 2f, by + 8, TEXT, Colors.alpha(m.text, 0x70));
			Txt.center(m.g, Lang.tr("aerion.skins.elytraLater"), px + pw / 2f, by - 6, 6f, m.muted);
		}
		int tx = px + 6 + elytraW + 4;
		boolean over = m.inside(tx, by, turnW, 16);
		Draw.rounded(m.g, tx, by, turnW, 16, 3, m.body(false, over));
		Icons.draw(m.g, "redo", tx + 4, by + 3, 10, m.text);
		m.hit(tx, by, turnW, 16, f -> previewYaw = (previewYaw + 180f) % 360f, false);
	}

	/**
	 * Skins from the launcher's library and the account's capes, as cards with the look from the
	 * front; a click puts one on the account. The game itself shows it after a restart.
	 */
	@Override
	public void draw() {
		pl.aerion.mod.features.GameSkins.opened();
		if (!m.titleSkins) {
			m.rowKey = "skins:tab";
			boolean accounts = pl.aerion.mod.features.GameAccounts.available();
			String[] keys = accounts ? new String[] {"skin", "cape", "account"} : new String[] {"skin", "cape"};
			String[] names = accounts ? new String[] {Lang.tr("aerion.skins.skin"), Lang.tr("aerion.skins.cape"), Lang.tr("aerion.skins.account")} : new String[] {Lang.tr("aerion.skins.skin"), Lang.tr("aerion.skins.cape")};
			m.segments(m.x, m.colW, keys, names, skinTab, v -> {
				skinTab = v;
				m.scroll = 0;
			});
			m.y += ROW + 2;
		}
		if (skinTab.equals("account")) {
			accountsPage();
			return;
		}
		String err = pl.aerion.mod.features.GameSkins.error;
		// Here the new look shows at once; only others on a server need the player to join again.
		boolean restart = pl.aerion.mod.features.GameSkins.changed && pl.aerion.mod.features.Reconnect.onServer();
		int bar = err != null || restart ? 30 : 0, bottom = m.viewBottom;
		if (bar > 0) {
			m.viewBottom = bottom - bar - 3;
			m.g.scissor(m.x - 10, m.viewTop, m.x + m.colW + 10, m.viewBottom);
		}
		// The player as they look now, beside the cards, when the page is wide enough.
		int fullW = m.colW, previewTop = m.y, previewH = 0;
		if (m.colW >= 2 * (SKIN_W + SKIN_GAP) + PREVIEW_W + 8) {
			previewH = Math.max(120, Math.min(190, m.viewBottom - m.y - 6));
			playerPreview(m.x + m.colW - PREVIEW_W, previewTop, PREVIEW_W, previewH);
			m.colW -= PREVIEW_W + 10;
		}
		if (!pl.aerion.mod.features.GameSkins.listed) {
			if (err == null) m.note(Lang.tr("aerion.skins.loading"));
		} else if (!pl.aerion.mod.features.GameSkins.microsoft) {
			// The library still shows; only a Microsoft account can wear one.
			m.note(Lang.tr("aerion.skins.offline"));
			if (skinTab.equals("skin")) skinCards();
		} else if (skinTab.equals("cape")) {
			capeCards();
		} else {
			skinCards();
		}
		m.colW = fullW;
		m.y = Math.max(m.y, previewTop + previewH + 6);
		if (bar == 0) return;
		m.g.endScissor();
		m.viewBottom = bottom;
		int top = bottom - bar;
		Draw.rounded(m.g, m.x, top, m.colW, bar, 5, Colors.mix(m.surface, m.control, 0.6f) | 0xFF000000);
		if (err != null) {
			Icons.draw(m.g, "armorWarn", m.x + 7, top + 10.5f, 9, WARN);
			Txt.draw(m.g, ellipsize(Lang.tr(err), m.colW - 30, SMALL), m.x + 20, top + 15, SMALL, m.text);
		} else {
			String label = Lang.tr("aerion.skins.rejoin");
			int w = Math.round(Txt.width(label, TEXT)) + 20;
			Icons.draw(m.g, "check", m.x + 7, top + 10.5f, 9, m.accent);
			Txt.draw(m.g, ellipsize(Lang.tr("aerion.skins.restart"), m.colW - w - 32, SMALL), m.x + 20, top + 15, SMALL, m.text);
			m.button(m.x + m.colW - w - 6, top + 7, w, 16, label, true, () -> {
				m.close();
				pl.aerion.mod.features.GameSkins.changed = false;
				pl.aerion.mod.features.Reconnect.rejoin();
			});
		}
		m.y += bar + 3;
	}

	/**
	 * The launcher's accounts as cards with their skin; picking another asks before the game starts
	 * again with it, back in the same place.
	 */
	void accountsPage() {
		pl.aerion.mod.features.GameAccounts.opened();
		String err = pl.aerion.mod.features.GameAccounts.error, picked = pl.aerion.mod.features.GameAccounts.picked;
		int bar = err != null || picked != null ? 30 : 0, bottom = m.viewBottom;
		if (bar > 0) {
			m.viewBottom = bottom - bar - 3;
			m.g.scissor(m.x - 10, m.viewTop, m.x + m.colW + 10, m.viewBottom);
		}
		var list = pl.aerion.mod.features.GameAccounts.accounts;
		String pickedName = null;
		if (!pl.aerion.mod.features.GameAccounts.listed) {
			if (err == null) m.note(Lang.tr("aerion.skins.loading"));
		} else {
			int cols = Math.max(1, (m.colW + SKIN_GAP) / (SKIN_W + SKIN_GAP));
			int top = m.y, n = 0;
			boolean relogin = false;
			for (var a : list) {
				boolean on = pl.aerion.mod.features.GameAccounts.playing(a);
				if (a.id().equals(picked)) pickedName = a.name();
				relogin |= !a.usable() && !on;
				Runnable pick = on || !a.usable() ? null : () -> {
					pl.aerion.mod.features.GameAccounts.picked = a.id();
					pl.aerion.mod.features.GameAccounts.error = null;
				};
				int[] at = cardFrame(n++, cols, "acc" + a.id(), a.name(), on, pick);
				// Picked, not yet played: an outline without the tick.
				if (a.id().equals(picked)) Draw.outline(m.g, at[0], at[1], SKIN_W, SKIN_H, m.accent);
				var tex = pl.aerion.mod.features.GameSkins.texture(a.file());
				if (tex == null || a.h() != a.w()) Icons.draw(m.g, "skinLayers", at[0] + SKIN_W / 2f - 12, at[1] + 24, 24, a.usable() || on ? m.muted : Colors.alpha(m.muted, 0x60));
				else skinFront(tex, a.w(), a.h(), "slim".equals(a.variant()), at[0] + SKIN_W / 2 - 16, at[1] + 8, 2);
				if (!a.usable() && !on) Icons.draw(m.g, "armorWarn", at[0] + 4, at[1] + 4, 9, WARN);
			}
			m.y = top + ((n + cols - 1) / cols) * (SKIN_H + SKIN_GAP);
			if (relogin) m.note(Lang.tr("aerion.account.unusable"));
			m.note(Lang.tr("aerion.account.addHint"));
		}
		if (bar == 0) return;
		m.g.endScissor();
		m.viewBottom = bottom;
		int top = bottom - bar;
		Draw.rounded(m.g, m.x, top, m.colW, bar, 5, Colors.mix(m.surface, m.control, 0.6f) | 0xFF000000);
		if (err != null) {
			Icons.draw(m.g, "armorWarn", m.x + 7, top + 10.5f, 9, WARN);
			Txt.draw(m.g, ellipsize(Lang.tr(err), m.colW - 30, SMALL), m.x + 20, top + 15, SMALL, m.text);
		} else {
			boolean busy = pl.aerion.mod.features.GameAccounts.switching;
			String label = Lang.tr(busy ? "aerion.skins.loading" : "aerion.account.switch");
			int w = Math.round(Txt.width(label, TEXT)) + 20;
			Txt.draw(m.g, ellipsize(Lang.tr("aerion.account.ask").replace("{}", pickedName == null ? "" : pickedName), m.colW - w - 20, SMALL), m.x + 8, top + 15, SMALL, m.text);
			m.button(m.x + m.colW - w - 6, top + 7, w, 16, label, true, () -> pl.aerion.mod.features.GameAccounts.switchNow(m::close));
		}
		m.y += bar + 3;
	}

	void skinCards() {
		var list = pl.aerion.mod.features.GameSkins.skins;
		var current = pl.aerion.mod.features.GameSkins.current;
		boolean known = list.stream().anyMatch(pl.aerion.mod.features.GameSkins.Look::on);
		List<Runnable> cards = new ArrayList<>();
		int cols = Math.max(1, (m.colW + SKIN_GAP) / (SKIN_W + SKIN_GAP));
		int[] n = {0};
		// What the account wears now, when it isn't one of the library's.
		if (current != null && !known) cards.add(() -> skinCard(n[0]++, cols, "current", Lang.tr("aerion.skins.yours"), current.file(), current.w(), current.h(), current.variant().equals("slim"), true, null));
		boolean wear = pl.aerion.mod.features.GameSkins.microsoft;
		cards.add(() -> skinCard(n[0]++, cols, "default", Lang.tr("aerion.skins.default"), null, 0, 0, false, false, wear ? () -> pl.aerion.mod.features.GameSkins.applySkin(null) : null));
		for (var s : list) cards.add(() -> skinCard(n[0]++, cols, s.id(), s.name(), s.file(), s.w(), s.h(), "slim".equals(s.variant()), s.on(), wear ? () -> pl.aerion.mod.features.GameSkins.applySkin(s.id()) : null));
		int top = m.y;
		for (Runnable c : cards) c.run();
		m.y = top + ((cards.size() + cols - 1) / cols) * (SKIN_H + SKIN_GAP);
		m.note(Lang.tr("aerion.skins.addHint"));
	}

	void capeCards() {
		var list = pl.aerion.mod.features.GameSkins.capes;
		int cols = Math.max(1, (m.colW + SKIN_GAP) / (SKIN_W + SKIN_GAP));
		int top = m.y, n = 0;
		boolean any = pl.aerion.mod.features.GameSkins.capeOn();
		capeCard(n++, cols, "none", Lang.tr("aerion.skins.none"), null, 0, 0, !any, () -> pl.aerion.mod.features.GameSkins.setCape(null));
		for (var c : list) capeCard(n++, cols, c.id(), c.name() == null || c.name().isEmpty() ? Lang.tr("aerion.skins.cape") : c.name(), c.file(), c.w(), c.h(), c.on(), () -> pl.aerion.mod.features.GameSkins.setCape(c.id()));
		m.y = top + ((n + cols - 1) / cols) * (SKIN_H + SKIN_GAP);
		if (list.isEmpty()) m.note(Lang.tr("aerion.skins.noCapes"));
	}

	/** The frame of a card: where it is (x, y), lit under the pointer, marked when worn. */
	int[] cardFrame(int index, int cols, String key, String name, boolean on, Runnable pick) {
		int cx = m.x + (index % cols) * (SKIN_W + SKIN_GAP), cy = m.y + (index / cols) * (SKIN_H + SKIN_GAP);
		boolean over = m.inside(cx, cy, SKIN_W, SKIN_H);
		String busy = pl.aerion.mod.features.GameSkins.busy;
		Draw.rounded(m.g, cx, cy, SKIN_W, SKIN_H, 5, Colors.mix(m.tile, m.control, m.ease("skin" + key, over && pick != null ? 1 : 0)));
		if (on) Draw.outline(m.g, cx, cy, SKIN_W, SKIN_H, m.accent);
		Txt.center(m.g, ellipsize(name == null ? "" : name, SKIN_W - 8, SMALL), cx + SKIN_W / 2f, cy + SKIN_H - 9, SMALL, on ? m.text : m.muted);
		if (on) Icons.draw(m.g, "check", cx + SKIN_W - 13, cy + 4, 9, m.accent);
		if (key.equals(busy)) Txt.center(m.g, "…", cx + SKIN_W / 2f, cy + SKIN_H - 20, TEXT, m.accent);
		if (pick != null && !on && busy == null) m.hit(cx, cy, SKIN_W, SKIN_H, f -> pick.run(), false);
		return new int[] {cx, cy};
	}

	void skinCard(int index, int cols, String key, String name, String file, int w, int h, boolean slim, boolean on, Runnable pick) {
		int[] at = cardFrame(index, cols, key, name, on, pick);
		var tex = pl.aerion.mod.features.GameSkins.texture(file);
		if (tex == null) {
			// The default skin: a plain figure.
			Icons.draw(m.g, "skinLayers", at[0] + SKIN_W / 2f - 12, at[1] + 24, 24, m.muted);
			return;
		}
		// 16 x 32 skin pixels, twice as big.
		skinFront(tex, w, h, slim, at[0] + SKIN_W / 2 - 16, at[1] + 8, 2);
	}

	void capeCard(int index, int cols, String key, String name, String file, int w, int h, boolean on, Runnable pick) {
		int[] at = cardFrame(index, cols, key, name, on, pick);
		var tex = pl.aerion.mod.features.GameSkins.texture(file);
		if (tex == null) {
			Icons.draw(m.g, "close", at[0] + SKIN_W / 2f - 10, at[1] + 28, 20, m.muted);
			return;
		}
		// The cape's outside: 10 x 16 of its 64 x 32 (bigger for HD capes).
		int f = Math.max(1, w / 64);
		m.g.push();
		m.g.translate(at[0] + SKIN_W / 2f - 15, at[1] + 12);
		m.g.scale(3f / f);
		m.g.region(tex, 0, 0, 10 * f, 16 * f, f, f, w, h, 0xFFFFFFFF);
		m.g.pop();
	}

	/** A skin from the front: head, body, arms and legs with their outer layer, `scale` times its pixels. */
	void skinFront(net.minecraft.resources.Identifier tex, int w, int h, boolean slim, int sx, int sy, float scale) {
		int f = Math.max(1, w / 64);
		boolean modern = h >= w;
		int arm = slim ? 3 : 4;
		m.g.push();
		m.g.translate(sx, sy);
		m.g.scale(scale / f);
		int[][] parts = {
				{8, 8, 8, 8, 4, 0}, {20, 20, 8, 12, 4, 8}, {44, 20, arm, 12, 4 - arm, 8},
				{modern ? 36 : 44, modern ? 52 : 20, arm, 12, 12, 8}, {4, 20, 4, 12, 4, 20}, {modern ? 20 : 4, modern ? 52 : 20, 4, 12, 8, 20}};
		for (int[] p : parts) m.g.region(tex, p[4] * f, p[5] * f, p[2] * f, p[3] * f, p[0] * f, p[1] * f, w, h, 0xFFFFFFFF);
		// The outer layer: hat on every skin, the rest only on 64 x 64 ones.
		int[][] outer = modern ? new int[][] {
				{40, 8, 8, 8, 4, 0}, {20, 36, 8, 12, 4, 8}, {44, 36, arm, 12, 4 - arm, 8},
				{52, 52, arm, 12, 12, 8}, {4, 36, 4, 12, 4, 20}, {4, 52, 4, 12, 8, 20}} : new int[][] {{40, 8, 8, 8, 4, 0}};
		for (int[] p : outer) m.g.region(tex, p[4] * f, p[5] * f, p[2] * f, p[3] * f, p[0] * f, p[1] * f, w, h, 0xFFFFFFFF);
		m.g.pop();
	}
}
