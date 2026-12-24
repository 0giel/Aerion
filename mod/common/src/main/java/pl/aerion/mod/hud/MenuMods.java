package pl.aerion.mod.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Logo;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.GameMods;
import pl.aerion.mod.platform.Gfx;

/** Part of {@link AerionMenu}: Adding mods, packs and shaders from the game, and the skins window. */
abstract class MenuMods extends MenuModulePages {
	// --- adding mods from the game ---------------------------------------------------------------

	/**
	 * Mods, resource packs and shaders from Modrinth, and what the instance has. Mod Menu, when it
	 * is there, stays the place for the list of loaded mods and their settings.
	 */
	void addPage() {
		if (!addOpen) {
			addOpen = true;
			GameMods.opened();
		}
		if (!GameMods.shaders() && GameMods.kind.equals(GameMods.SHADER)) GameMods.kind = GameMods.MOD;
		List<Say> says = addSays();
		int bar = addBarHeight(says), bottom = viewBottom;
		if (bar > 0) {
			// The list ends above the bar, for the eye and for clicks.
			viewBottom = bottom - bar - 3;
			g.scissor(x - 10, viewTop, x + colW + 10, viewBottom);
		}
		List<String> kinds = addKinds();
		// From the title screen the sidebar has the kinds.
		if (!fromTitle) {
		rowKey = "add:kind";
		segments(x, colW, kinds.toArray(String[]::new), kinds.stream().map(k -> Lang.tr("aerion.add." + k)).toArray(String[]::new), GameMods.kind, v -> {
			GameMods.kind = v;
			closeInfo();
			GameMods.message = null;
			removing = null;
			scroll = 0;
		});
		y += ROW;
		}
		int have = GameMods.of(GameMods.kind).size();
		rowKey = "add:view";
		segments(x, colW, new String[] {"find", "have"}, new String[] {Lang.tr("aerion.add.find"), Lang.tr("aerion.add.have") + (have > 0 ? " · " + have : "")}, addInstalled ? "have" : "find", v -> {
			addInstalled = v.equals("have");
			closeInfo();
			GameMods.message = null;
			removing = null;
			query = "";
			scroll = 0;
		});
		y += ROW + 2;
		if (infoHit != null || infoItem != null) infoPage();
		else if (addInstalled) addHave();
		else addFind();
		if (bar == 0) return;
		g.endScissor();
		viewBottom = bottom;
		addBar(says, bottom - bar, bar);
		y += bar + 3;
	}

	/**
	 * The sidebar of the window the title screen's "Mods" button opens: only mods, packs and
	 * shaders, each with how many the instance has; the rest of Aerion's menu stays out of it.
	 */
	void modsSidebar(int left, int top, int h) {
		int side = Colors.alpha(sidebar, glass);
		g.scissor(left, top, left + 6, top + h);
		Draw.rounded(g, left, top, 12, h, 6, side);
		g.endScissor();
		g.fill(left + 6, top, left + SIDE, top + h, side);
		Logo.draw(g, AerionClient.theme(), left + 9, top + 8, 13);
		navCompact = false;
		int nx = left + 5, ny = top + 30;
		if (animationsOn() && navTargetY >= 0) {
			navY = navY < 0 ? navTargetY : navY + (navTargetY - navY) * Math.min(1f, dt * 14f);
			if (Math.abs(navTargetY - navY) < 0.3f) navY = navTargetY;
		}
		navTop.clear();
		ny = navHead(nx, ny, "aerion.navhead.mods");
		for (String k : addKinds()) {
			int n = GameMods.of(k).size();
			String icon = k.equals(GameMods.MOD) ? "addMods" : k.equals(GameMods.PACK) ? "packs" : "worldLook";
			ny = navEntry(nx, ny, "kind" + k, GameMods.kind.equals(k), icon, Lang.tr("aerion.add." + k), n > 0 ? String.valueOf(n) : "", () -> {
				GameMods.kind = k;
				closeInfo();
				GameMods.message = null;
				removing = null;
				query = "";
				scroll = 0;
			});
		}
		if (animationsOn() && navY >= 0) block(nx + 2, Math.round(navY) + 1, 14, 14, accent);
		for (Runnable r : navTop) r.run();
		navTop.clear();
		if (h < ny - top + FOOT_H) return;
		int py = top + h - 26;
		Draw.hline(g, left + 6, py - 4, SIDE - 12, line);
		g.playerFace(left + 9, py + 2, 16);
		Txt.draw(g, ellipsize(Minecraft.getInstance().getUser().getName(), SIDE - 36), left + 30, py + 6, TEXT, text);
		Txt.draw(g, "Aerion " + VERSION, left + 30, py + 15, 6f, muted);
	}

	/** The title screen's skins window: Skin and Cape in the sidebar. */
	void skinsSidebar(int left, int top, int h) {
		int side = Colors.alpha(sidebar, glass);
		g.scissor(left, top, left + 6, top + h);
		Draw.rounded(g, left, top, 12, h, 6, side);
		g.endScissor();
		g.fill(left + 6, top, left + SIDE, top + h, side);
		Logo.draw(g, AerionClient.theme(), left + 9, top + 8, 13);
		navCompact = false;
		int nx = left + 5, ny = top + 30;
		if (animationsOn() && navTargetY >= 0) {
			navY = navY < 0 ? navTargetY : navY + (navTargetY - navY) * Math.min(1f, dt * 14f);
			if (Math.abs(navTargetY - navY) < 0.3f) navY = navTargetY;
		}
		navTop.clear();
		ny = navHead(nx, ny, "aerion.nav.skins");
		var gs = pl.aerion.mod.features.GameSkins.skins;
		ny = navEntry(nx, ny, "skinTab", skinTab.equals("skin"), "skinLayers", Lang.tr("aerion.skins.skin"), gs.isEmpty() ? "" : String.valueOf(gs.size()), () -> {
			skinTab = "skin";
			scroll = 0;
		});
		var gc = pl.aerion.mod.features.GameSkins.capes;
		ny = navEntry(nx, ny, "capeTab", skinTab.equals("cape"), "look", Lang.tr("aerion.skins.cape"), gc.isEmpty() ? "" : String.valueOf(gc.size()), () -> {
			skinTab = "cape";
			scroll = 0;
		});
		if (pl.aerion.mod.features.GameAccounts.available()) {
			var ga = pl.aerion.mod.features.GameAccounts.accounts;
			navEntry(nx, ny, "accountTab", skinTab.equals("account"), "ownName", Lang.tr("aerion.skins.account"), ga.size() < 2 ? "" : String.valueOf(ga.size()), () -> {
				skinTab = "account";
				scroll = 0;
			});
		}
		if (animationsOn() && navY >= 0) block(nx + 2, Math.round(navY) + 1, 14, 14, accent);
		for (Runnable r : navTop) r.run();
		navTop.clear();
		int py = top + h - 26;
		// The player at the foot: a click shows the accounts to play with.
		if (pl.aerion.mod.features.GameAccounts.available()) {
			if (inside(left + 5, py - 2, SIDE - 10, 22)) Draw.rounded(g, left + 5, py - 2, SIDE - 10, 22, 3, control);
			hit(left + 5, py - 2, SIDE - 10, 22, f -> {
				skinTab = "account";
				scroll = 0;
			}, false);
		}
		Draw.hline(g, left + 6, py - 4, SIDE - 12, line);
		g.playerFace(left + 9, py + 2, 16);
		Txt.draw(g, ellipsize(Minecraft.getInstance().getUser().getName(), SIDE - 36), left + 30, py + 6, TEXT, text);
		Txt.draw(g, "Aerion " + VERSION, left + 30, py + 15, 6f, muted);
	}

	/**
	 * The player as they look now, with what was just picked: dragging turns it, and the buttons
	 * under it put an elytra on (the cape shows on it) and turn it round.
	 */
	void playerPreview(int px, int py, int pw, int ph) {
		Draw.rounded(g, px, py, pw, ph, 5, tile);
		int boxH = ph - 26;
		boolean wings = Gfx.elytraReady();
		try {
			g.player(px + 6, py + 6, px + pw - 6, py + boxH, previewYaw, previewElytra && wings);
		} catch (RuntimeException e) {
			// Only the preview is lost, never the window.
			AerionClient.warnOnce("preview", e);
		}
		hit(px, py, pw, boxH, f -> {
			if (Float.isNaN(previewGrab)) {
				previewGrab = (float) f;
				previewGrabYaw = previewYaw;
			}
			previewYaw = (previewGrabYaw + ((float) f - previewGrab) * 400f) % 360f;
		}, true);
		int by = py + ph - 22, turnW = 18, elytraW = pw - 12 - turnW - 4;
		if (wings) button(px + 6, by, elytraW, 16, Lang.tr("aerion.skins.elytra"), previewElytra, () -> previewElytra = !previewElytra);
		else {
			// Items exist only after the first world: until then the button waits, saying so.
			Draw.rounded(g, px + 6, by, elytraW, 16, 3, Colors.alpha(control, 0x80));
			Txt.center(g, Lang.tr("aerion.skins.elytra"), px + 6 + elytraW / 2f, by + 8, TEXT, Colors.alpha(text, 0x70));
			Txt.center(g, Lang.tr("aerion.skins.elytraLater"), px + pw / 2f, by - 6, 6f, muted);
		}
		int tx = px + 6 + elytraW + 4;
		boolean over = inside(tx, by, turnW, 16);
		Draw.rounded(g, tx, by, turnW, 16, 3, body(false, over));
		Icons.draw(g, "redo", tx + 4, by + 3, 10, text);
		hit(tx, by, turnW, 16, f -> previewYaw = (previewYaw + 180f) % 360f, false);
	}

	/**
	 * Skins from the launcher's library and the account's capes, as cards with the look from the
	 * front; a click puts one on the account. The game itself shows it after a restart.
	 */
	void skinsPage() {
		pl.aerion.mod.features.GameSkins.opened();
		if (!titleSkins) {
			rowKey = "skins:tab";
			boolean accounts = pl.aerion.mod.features.GameAccounts.available();
			String[] keys = accounts ? new String[] {"skin", "cape", "account"} : new String[] {"skin", "cape"};
			String[] names = accounts ? new String[] {Lang.tr("aerion.skins.skin"), Lang.tr("aerion.skins.cape"), Lang.tr("aerion.skins.account")} : new String[] {Lang.tr("aerion.skins.skin"), Lang.tr("aerion.skins.cape")};
			segments(x, colW, keys, names, skinTab, v -> {
				skinTab = v;
				scroll = 0;
			});
			y += ROW + 2;
		}
		if (skinTab.equals("account")) {
			accountsPage();
			return;
		}
		String err = pl.aerion.mod.features.GameSkins.error;
		// Here the new look shows at once; only others on a server need the player to join again.
		boolean restart = pl.aerion.mod.features.GameSkins.changed && pl.aerion.mod.features.Reconnect.onServer();
		int bar = err != null || restart ? 30 : 0, bottom = viewBottom;
		if (bar > 0) {
			viewBottom = bottom - bar - 3;
			g.scissor(x - 10, viewTop, x + colW + 10, viewBottom);
		}
		// The player as they look now, beside the cards, when the page is wide enough.
		int fullW = colW, previewTop = y, previewH = 0;
		if (colW >= 2 * (SKIN_W + SKIN_GAP) + PREVIEW_W + 8) {
			previewH = Math.max(120, Math.min(190, viewBottom - y - 6));
			playerPreview(x + colW - PREVIEW_W, previewTop, PREVIEW_W, previewH);
			colW -= PREVIEW_W + 10;
		}
		if (!pl.aerion.mod.features.GameSkins.listed) {
			if (err == null) note(Lang.tr("aerion.skins.loading"));
		} else if (!pl.aerion.mod.features.GameSkins.microsoft) {
			// The library still shows; only a Microsoft account can wear one.
			note(Lang.tr("aerion.skins.offline"));
			if (skinTab.equals("skin")) skinCards();
		} else if (skinTab.equals("cape")) {
			capeCards();
		} else {
			skinCards();
		}
		colW = fullW;
		y = Math.max(y, previewTop + previewH + 6);
		if (bar == 0) return;
		g.endScissor();
		viewBottom = bottom;
		int top = bottom - bar;
		Draw.rounded(g, x, top, colW, bar, 5, Colors.mix(surface, control, 0.6f) | 0xFF000000);
		if (err != null) {
			Icons.draw(g, "armorWarn", x + 7, top + 10.5f, 9, WARN);
			Txt.draw(g, ellipsize(Lang.tr(err), colW - 30, SMALL), x + 20, top + 15, SMALL, text);
		} else {
			String label = Lang.tr("aerion.skins.rejoin");
			int w = Math.round(Txt.width(label, TEXT)) + 20;
			Icons.draw(g, "check", x + 7, top + 10.5f, 9, accent);
			Txt.draw(g, ellipsize(Lang.tr("aerion.skins.restart"), colW - w - 32, SMALL), x + 20, top + 15, SMALL, text);
			button(x + colW - w - 6, top + 7, w, 16, label, true, () -> {
				close();
				pl.aerion.mod.features.GameSkins.changed = false;
				pl.aerion.mod.features.Reconnect.rejoin();
			});
		}
		y += bar + 3;
	}

	/**
	 * The launcher's accounts as cards with their skin; picking another asks before the game starts
	 * again with it, back in the same place.
	 */
	void accountsPage() {
		pl.aerion.mod.features.GameAccounts.opened();
		String err = pl.aerion.mod.features.GameAccounts.error, picked = pl.aerion.mod.features.GameAccounts.picked;
		int bar = err != null || picked != null ? 30 : 0, bottom = viewBottom;
		if (bar > 0) {
			viewBottom = bottom - bar - 3;
			g.scissor(x - 10, viewTop, x + colW + 10, viewBottom);
		}
		var list = pl.aerion.mod.features.GameAccounts.accounts;
		String pickedName = null;
		if (!pl.aerion.mod.features.GameAccounts.listed) {
			if (err == null) note(Lang.tr("aerion.skins.loading"));
		} else {
			int cols = Math.max(1, (colW + SKIN_GAP) / (SKIN_W + SKIN_GAP));
			int top = y, n = 0;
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
				if (a.id().equals(picked)) Draw.outline(g, at[0], at[1], SKIN_W, SKIN_H, accent);
				var tex = pl.aerion.mod.features.GameSkins.texture(a.file());
				if (tex == null || a.h() != a.w()) Icons.draw(g, "skinLayers", at[0] + SKIN_W / 2f - 12, at[1] + 24, 24, a.usable() || on ? muted : Colors.alpha(muted, 0x60));
				else skinFront(tex, a.w(), a.h(), "slim".equals(a.variant()), at[0] + SKIN_W / 2 - 16, at[1] + 8, 2);
				if (!a.usable() && !on) Icons.draw(g, "armorWarn", at[0] + 4, at[1] + 4, 9, WARN);
			}
			y = top + ((n + cols - 1) / cols) * (SKIN_H + SKIN_GAP);
			if (relogin) note(Lang.tr("aerion.account.unusable"));
			note(Lang.tr("aerion.account.addHint"));
		}
		if (bar == 0) return;
		g.endScissor();
		viewBottom = bottom;
		int top = bottom - bar;
		Draw.rounded(g, x, top, colW, bar, 5, Colors.mix(surface, control, 0.6f) | 0xFF000000);
		if (err != null) {
			Icons.draw(g, "armorWarn", x + 7, top + 10.5f, 9, WARN);
			Txt.draw(g, ellipsize(Lang.tr(err), colW - 30, SMALL), x + 20, top + 15, SMALL, text);
		} else {
			boolean busy = pl.aerion.mod.features.GameAccounts.switching;
			String label = Lang.tr(busy ? "aerion.skins.loading" : "aerion.account.switch");
			int w = Math.round(Txt.width(label, TEXT)) + 20;
			Txt.draw(g, ellipsize(Lang.tr("aerion.account.ask").replace("{}", pickedName == null ? "" : pickedName), colW - w - 20, SMALL), x + 8, top + 15, SMALL, text);
			button(x + colW - w - 6, top + 7, w, 16, label, true, () -> pl.aerion.mod.features.GameAccounts.switchNow(this::close));
		}
		y += bar + 3;
	}

	void skinCards() {
		var list = pl.aerion.mod.features.GameSkins.skins;
		var current = pl.aerion.mod.features.GameSkins.current;
		boolean known = list.stream().anyMatch(pl.aerion.mod.features.GameSkins.Look::on);
		List<Runnable> cards = new ArrayList<>();
		int cols = Math.max(1, (colW + SKIN_GAP) / (SKIN_W + SKIN_GAP));
		int[] n = {0};
		// What the account wears now, when it isn't one of the library's.
		if (current != null && !known) cards.add(() -> skinCard(n[0]++, cols, "current", Lang.tr("aerion.skins.yours"), current.file(), current.w(), current.h(), current.variant().equals("slim"), true, null));
		boolean wear = pl.aerion.mod.features.GameSkins.microsoft;
		cards.add(() -> skinCard(n[0]++, cols, "default", Lang.tr("aerion.skins.default"), null, 0, 0, false, false, wear ? () -> pl.aerion.mod.features.GameSkins.applySkin(null) : null));
		for (var s : list) cards.add(() -> skinCard(n[0]++, cols, s.id(), s.name(), s.file(), s.w(), s.h(), "slim".equals(s.variant()), s.on(), wear ? () -> pl.aerion.mod.features.GameSkins.applySkin(s.id()) : null));
		int top = y;
		for (Runnable c : cards) c.run();
		y = top + ((cards.size() + cols - 1) / cols) * (SKIN_H + SKIN_GAP);
		note(Lang.tr("aerion.skins.addHint"));
	}

	void capeCards() {
		var list = pl.aerion.mod.features.GameSkins.capes;
		int cols = Math.max(1, (colW + SKIN_GAP) / (SKIN_W + SKIN_GAP));
		int top = y, n = 0;
		boolean any = pl.aerion.mod.features.GameSkins.capeOn();
		capeCard(n++, cols, "none", Lang.tr("aerion.skins.none"), null, 0, 0, !any, () -> pl.aerion.mod.features.GameSkins.setCape(null));
		for (var c : list) capeCard(n++, cols, c.id(), c.name() == null || c.name().isEmpty() ? Lang.tr("aerion.skins.cape") : c.name(), c.file(), c.w(), c.h(), c.on(), () -> pl.aerion.mod.features.GameSkins.setCape(c.id()));
		y = top + ((n + cols - 1) / cols) * (SKIN_H + SKIN_GAP);
		if (list.isEmpty()) note(Lang.tr("aerion.skins.noCapes"));
	}

	/** The frame of a card: where it is (x, y), lit under the pointer, marked when worn. */
	int[] cardFrame(int index, int cols, String key, String name, boolean on, Runnable pick) {
		int cx = x + (index % cols) * (SKIN_W + SKIN_GAP), cy = y + (index / cols) * (SKIN_H + SKIN_GAP);
		boolean over = inside(cx, cy, SKIN_W, SKIN_H);
		String busy = pl.aerion.mod.features.GameSkins.busy;
		Draw.rounded(g, cx, cy, SKIN_W, SKIN_H, 5, Colors.mix(tile, control, ease("skin" + key, over && pick != null ? 1 : 0)));
		if (on) Draw.outline(g, cx, cy, SKIN_W, SKIN_H, accent);
		Txt.center(g, ellipsize(name == null ? "" : name, SKIN_W - 8, SMALL), cx + SKIN_W / 2f, cy + SKIN_H - 9, SMALL, on ? text : muted);
		if (on) Icons.draw(g, "check", cx + SKIN_W - 13, cy + 4, 9, accent);
		if (key.equals(busy)) Txt.center(g, "…", cx + SKIN_W / 2f, cy + SKIN_H - 20, TEXT, accent);
		if (pick != null && !on && busy == null) hit(cx, cy, SKIN_W, SKIN_H, f -> pick.run(), false);
		return new int[] {cx, cy};
	}

	void skinCard(int index, int cols, String key, String name, String file, int w, int h, boolean slim, boolean on, Runnable pick) {
		int[] at = cardFrame(index, cols, key, name, on, pick);
		var tex = pl.aerion.mod.features.GameSkins.texture(file);
		if (tex == null) {
			// The default skin: a plain figure.
			Icons.draw(g, "skinLayers", at[0] + SKIN_W / 2f - 12, at[1] + 24, 24, muted);
			return;
		}
		// 16 x 32 skin pixels, twice as big.
		skinFront(tex, w, h, slim, at[0] + SKIN_W / 2 - 16, at[1] + 8, 2);
	}

	void capeCard(int index, int cols, String key, String name, String file, int w, int h, boolean on, Runnable pick) {
		int[] at = cardFrame(index, cols, key, name, on, pick);
		var tex = pl.aerion.mod.features.GameSkins.texture(file);
		if (tex == null) {
			Icons.draw(g, "close", at[0] + SKIN_W / 2f - 10, at[1] + 28, 20, muted);
			return;
		}
		// The cape's outside: 10 x 16 of its 64 x 32 (bigger for HD capes).
		int f = Math.max(1, w / 64);
		g.push();
		g.translate(at[0] + SKIN_W / 2f - 15, at[1] + 12);
		g.scale(3f / f);
		g.region(tex, 0, 0, 10 * f, 16 * f, f, f, w, h, 0xFFFFFFFF);
		g.pop();
	}

	/** A skin from the front: head, body, arms and legs with their outer layer, `scale` times its pixels. */
	void skinFront(net.minecraft.resources.Identifier tex, int w, int h, boolean slim, int sx, int sy, float scale) {
		int f = Math.max(1, w / 64);
		boolean modern = h >= w;
		int arm = slim ? 3 : 4;
		g.push();
		g.translate(sx, sy);
		g.scale(scale / f);
		int[][] parts = {
				{8, 8, 8, 8, 4, 0}, {20, 20, 8, 12, 4, 8}, {44, 20, arm, 12, 4 - arm, 8},
				{modern ? 36 : 44, modern ? 52 : 20, arm, 12, 12, 8}, {4, 20, 4, 12, 4, 20}, {modern ? 20 : 4, modern ? 52 : 20, 4, 12, 8, 20}};
		for (int[] p : parts) g.region(tex, p[4] * f, p[5] * f, p[2] * f, p[3] * f, p[0] * f, p[1] * f, w, h, 0xFFFFFFFF);
		// The outer layer: hat on every skin, the rest only on 64 x 64 ones.
		int[][] outer = modern ? new int[][] {
				{40, 8, 8, 8, 4, 0}, {20, 36, 8, 12, 4, 8}, {44, 36, arm, 12, 4 - arm, 8},
				{52, 52, arm, 12, 12, 8}, {4, 36, 4, 12, 4, 20}, {4, 52, 4, 12, 8, 20}} : new int[][] {{40, 8, 8, 8, 4, 0}};
		for (int[] p : outer) g.region(tex, p[4] * f, p[5] * f, p[2] * f, p[3] * f, p[0] * f, p[1] * f, w, h, 0xFFFFFFFF);
		g.pop();
	}

	List<Say> addSays() {
		List<Say> out = new ArrayList<>();
		if (GameMods.error != null) out.add(new Say("armorWarn", WARN, Lang.tr(GameMods.error)));
		if (GameMods.message != null) out.add(new Say("check", accent, GameMods.message));
		if (GameMods.changed) {
			for (GameMods.Problem p : GameMods.problems) {
				// The bar must leave room for the list; the rest shows as these get solved.
				if (out.size() >= 3) break;
				out.add(new Say("armorWarn", WARN, Lang.tr("aerion.add.problem." + p.kind()).replace("{}", p.name()).replace("{other}", p.other())));
			}
		}
		return out;
	}

	int addBarHeight(List<Say> says) {
		int h = 0;
		for (Say s : says) h += wrap(s.text, colW - 28).size() * 10 + 3;
		if (GameMods.changed || GameMods.error != null) h += 20;
		return h == 0 ? 0 : h + 9;
	}

	/**
	 * What went wrong or was done, and the restart that puts mod changes to work: a bar that stays
	 * under the list, so the list never moves under the pointer.
	 */
	void addBar(List<Say> says, int top, int h) {
		Draw.rounded(g, x, top, colW, h, 5, Colors.mix(surface, control, 0.6f) | 0xFF000000);
		int by = top + 5;
		for (Say s : says) {
			Icons.draw(g, s.icon, x + 7, by + 0.5f, 9, s.color);
			for (String row : wrap(s.text, colW - 28)) {
				Txt.draw(g, row, x + 20, by + 5, SMALL, text);
				by += 10;
			}
			by += 3;
		}
		if (GameMods.error != null) {
			String again = Lang.tr("aerion.add.retry");
			int w = Math.round(Txt.width(again, SMALL)) + 16;
			smallButton(x + colW - w - 6, by, w, 15, again, false, GameMods::retry);
		} else if (GameMods.changed) {
			String label = Lang.tr("aerion.hint.restartNow");
			int w = AerionClient.canRelaunch() ? Math.round(Txt.width(label, TEXT)) + 20 : 0;
			Txt.draw(g, ellipsize(Lang.tr("aerion.add.restart"), colW - w - 20, SMALL), x + 8, by + 7, SMALL, muted);
			if (w > 0) button(x + colW - w - 6, by - 1, w, 16, label, true, () -> {
				close();
				AerionClient.restartAndReturn();
			});
		}
	}

	void addFind() {
		// Typing goes straight into the search, as on the sounds page.
		Draw.control(g, x, y, colW, 16, 3, query.isEmpty() ? line : accent, tile);
		Icons.draw(g, "search", x + 5, y + 4, 8, muted);
		if (query.isEmpty()) Txt.draw(g, ellipsize(Lang.tr("aerion.add.search"), colW - 24, SMALL), x + 17, y + 8, SMALL, muted);
		else Txt.draw(g, tail(query + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), colW - 36, SMALL), x + 17, y + 8, SMALL, text);
		if (!query.isEmpty()) iconButton(x + colW - 14, y + 2, 12, "close", () -> query = "");
		hit(x, y, colW, 16, f -> finding = false, false);
		y += 21;
		GameMods.search(query);
		if (GameMods.hits.isEmpty()) {
			if (GameMods.error == null) note(Lang.tr(GameMods.searching ? "aerion.add.searching" : "aerion.add.nothing"));
			return;
		}
		int top = y;
		for (GameMods.Hit h : GameMods.hits) {
			if (y + ADD_ROW > viewTop && y < viewBottom) hitRow(h);
			y += ADD_ROW + 3;
		}
		if (GameMods.hits.size() < GameMods.total && y > top) {
			String more = Lang.tr(GameMods.searching ? "aerion.add.searching" : "aerion.add.more");
			smallButton(x, y, colW, 15, more, false, GameMods::more);
			y += 20;
		}
	}

	void addRowFrame(String key, String icon, String title) {
		boolean over = inside(x, y, colW, ADD_ROW);
		Draw.rounded(g, x, y, colW, ADD_ROW, 4, Colors.mix(tile, control, ease("add" + key, over ? 1 : 0)));
		var picture = GameMods.icon(icon);
		if (picture != null) {
			g.texture(picture, x + 5, y + 5, 20, 20, 20, 20, 0xFFFFFFFF);
		} else {
			// Its first letter until the picture comes (or when it has none).
			Draw.rounded(g, x + 5, y + 5, 20, 20, 3, track);
			Txt.Display.center(g, title.isEmpty() ? "?" : title.substring(0, title.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT), x + 15, y + 15, HEADING, muted);
		}
	}

	void hitRow(GameMods.Hit h) {
		addRowFrame(h.project, h.icon, h.title);
		boolean busy = GameMods.busy(h.project);
		String label = Lang.tr(busy ? "aerion.add.adding" : "aerion.add.add");
		int w = Math.round(Txt.width(label, SMALL)) + 16, bx = x + colW - w - 6;
		if (h.installed && !busy) {
			bx = x + colW - 20;
			Icons.draw(g, "check", bx + 2, y + 10, 10, accent);
		} else if (busy) {
			Txt.draw(g, label, bx + 8, y + ADD_ROW / 2f, SMALL, muted);
		} else {
			smallButton(bx, y + 8, w, 14, label, false, () -> {
				removing = null;
				GameMods.install(h);
			});
		}
		int room = bx - x - 36;
		String count = downloads(h.downloads);
		float cw = Txt.width(count, SMALL);
		String title = ellipsize(h.title, Math.round(room - cw - 14), TEXT);
		Txt.draw(g, title, x + 31, y + 9, TEXT, text);
		float tw = Txt.width(title, TEXT);
		Icons.draw(g, "addMods", x + 31 + tw + 5, y + 5.5f, 6, muted);
		Txt.draw(g, count, x + 31 + tw + 12, y + 9.5f, SMALL, muted);
		Txt.draw(g, ellipsize(h.description, room, SMALL), x + 31, y + 20, SMALL, muted);
		// The rest of the row opens its page (the buttons above come first).
		hit(x, y, colW, ADD_ROW, f -> openInfo(h, null), false);
	}

	void addHave() {
		boolean mods = GameMods.kind.equals(GameMods.MOD);
		if (mods) {
			int n = GameMods.updates(), bx = x;
			if (n > 0) {
				String all = Lang.tr("aerion.add.updateAll").replace("{}", String.valueOf(n));
				int w = Math.round(Txt.width(all, TEXT)) + 20;
				button(bx, y, w, 16, all, false, () -> GameMods.update(null));
				bx += w + 4;
			}
			if (GameMods.modMenu()) {
				String open = Lang.tr("aerion.add.modMenu");
				smallButton(bx, y, Math.round(Txt.width(open, SMALL)) + 16, 15, open, false, () -> {
					close();
					GameMods.openModMenu();
				});
				bx += 1;
			}
			if (bx > x) y += 21;
			if (GameMods.checking()) note(Lang.tr("aerion.add.checking"));
		}
		List<GameMods.Item> list = GameMods.of(GameMods.kind);
		if (!query.isBlank()) {
			String q = plain(query.trim());
			list.removeIf(i -> !plain(i.title).contains(q));
			Txt.draw(g, query + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), x + 13, y + 6, SMALL, text);
			Icons.draw(g, "search", x, y + 2, 8, muted);
			y += 15;
		}
		if (list.isEmpty()) {
			if (GameMods.error == null) note(Lang.tr(GameMods.listed ? "aerion.add.none" : "aerion.add.searching"));
			return;
		}
		// Always by name: a row must not jump away from the pointer when it is switched.
		for (GameMods.Item i : list) {
			GameMods.Confirm c = GameMods.confirm;
			boolean ask = c != null && c.item().file.equals(i.file);
			if (ask || (y + ADD_ROW > viewTop && y < viewBottom)) haveRow(i, mods);
			y += ADD_ROW + 3;
			if (ask) confirmRow(c);
		}
	}

	void haveRow(GameMods.Item i, boolean mod) {
		String key = i.kind + i.file;
		addRowFrame(key, i.icon, i.title);
		boolean busy = GameMods.busy(i.file), pack = i.kind.equals(GameMods.PACK);
		int bx = x + colW - 20;
		if (key.equals(removing)) {
			String sure = Lang.tr("aerion.add.sure");
			int w = Math.round(Txt.width(sure, SMALL)) + 14;
			bx = x + colW - w - 6;
			boolean over = inside(bx, y + 8, w, 14);
			Draw.rounded(g, bx, y + 8, w, 14, 3, over ? 0xFFE5484D : Colors.mix(control, 0xFFE5484D, 0.6f));
			Txt.center(g, sure, bx + w / 2f, y + 15, SMALL, 0xFFFFFFFF);
			hit(bx, y + 8, w, 14, f -> {
				removing = null;
				GameMods.remove(i, false);
			}, false);
			// A click anywhere else on the row keeps it.
			hit(x, y, colW, ADD_ROW, f -> removing = null, false);
		} else if (busy) {
			Txt.draw(g, "…", bx + 4, y + ADD_ROW / 2f, TEXT, muted);
		} else if ("remove".equals(i.pending) || "update".equals(i.pending)) {
			iconButton(bx, y + 8, 14, "undo", () -> GameMods.undo(i));
		} else {
			iconButton(bx, y + 8, 14, "trash", () -> removing = key);
			if (mod || pack) {
				boolean on = mod ? i.on() : GameMods.packInUse(i.file);
				bx -= 25;
				switchAt("add" + key, bx, y + 10, on);
				hit(bx - 3, y + 4, 26, 22, f -> {
					removing = null;
					GameMods.message = null;
					if (mod) GameMods.switchMod(i, !on, false);
					else GameMods.usePack(i.file, !on);
				}, false);
			}
			if (i.update != null && i.pending == null) {
				String up = Lang.tr("aerion.add.update");
				int w = Math.round(Txt.width(up, SMALL)) + 12;
				bx -= w + 6;
				smallButton(bx, y + 8, w, 14, up, false, () -> GameMods.update(i));
			}
		}
		int room = bx - x - 36;
		Txt.draw(g, ellipsize(i.title, room), x + 31, y + 9, TEXT, i.on() ? text : muted);
		String state = null;
		if (i.waits()) {
			state = "update".equals(i.pending) && i.update != null ? Lang.tr("aerion.add.waits.update").replace("{}", i.update)
					: Lang.tr("aerion.add.waits." + ("remove".equals(i.pending) ? "remove" : i.on() ? "on" : "off"));
		}
		String under = state != null ? state : i.update != null ? (i.version == null ? "" : i.version + " ") + "→ " + i.update : i.version != null ? i.version : i.file;
		Txt.draw(g, ellipsize(under, room, SMALL), x + 31, y + 20, SMALL, state != null ? accent : muted);
		hit(x, y, colW, ADD_ROW, f -> openInfo(null, i), false);
	}

	void openInfo(GameMods.Hit h, GameMods.Item i) {
		removing = null;
		infoHit = h;
		infoItem = i;
		infoTab = "about";
		infoBack = scroll;
		scroll = 0;
	}

	void closeInfo() {
		if (infoHit == null && infoItem == null) return;
		infoHit = null;
		infoItem = null;
		pageLines = null;
		GameMods.dropPictures();
		scroll = infoBack;
	}

	/**
	 * A project's page, as the launcher shows it: the head (picture, name, author, downloads, what
	 * it is, the buttons), then Description with the details beside it, Gallery and Versions.
	 */
	void infoPage() {
		GameMods.Hit h = infoHit;
		GameMods.Item it = infoItem;
		String project = h != null ? h.project : it.project;
		GameMods.Info in = GameMods.info(project, it);
		String title = !in.title.isEmpty() ? in.title : h != null ? h.title : it.title;
		int top = y;
		iconButton(x, y + 9, 14, "back", this::closeInfo);
		int px = x + 19, ps = 34;
		var picture = GameMods.icon(in.icon != null ? in.icon : h != null ? h.icon : it.icon);
		if (picture != null) g.texture(picture, px, y, ps, ps, ps, ps, 0xFFFFFFFF);
		else {
			Draw.rounded(g, px, y, ps, ps, 4, track);
			Txt.Display.center(g, title.isEmpty() ? "?" : title.substring(0, title.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT), px + ps / 2f, y + ps / 2f, HEADING, muted);
		}
		int tx = px + ps + 8, room = x + colW - tx;
		Txt.Display.draw(g, heading(title, room), tx, y + 7, HEADING, text);
		List<String> about = new ArrayList<>();
		String author = !in.author.isEmpty() ? in.author : h != null && h.author != null ? h.author : "";
		if (!author.isEmpty()) about.add(Lang.tr("aerion.add.by").replace("{}", author));
		long dl = in.downloads >= 0 ? in.downloads : h != null ? h.downloads : -1;
		if (dl >= 0) about.add(Lang.tr("aerion.add.downloads").replace("{}", downloads(dl)));
		if (it != null && it.version != null) about.add(it.version);
		Txt.draw(g, ellipsize(String.join(" · ", about), room, SMALL), tx, y + 19, SMALL, muted);
		y += ps + 6;
		String summary = !in.description.isEmpty() ? in.description : h != null && h.description != null ? h.description : "";
		for (String row : wrap(summary, colW - 6, TEXT)) {
			Txt.draw(g, row, x, y + 5, TEXT, Colors.mix(muted, text, 0.6f));
			y += 11;
		}
		y += 5;
		infoButtons(in, h, it);
		y += 24;
		// The tabs: Gallery only with pictures, Versions only for Modrinth projects.
		List<String> tabs = new ArrayList<>(List.of("about"));
		List<String> names = new ArrayList<>(List.of(Lang.tr("aerion.add.tab.about")));
		if (!in.gallery.isEmpty()) {
			tabs.add("gallery");
			names.add(Lang.tr("aerion.add.tab.gallery") + " · " + in.gallery.size());
		}
		if (project != null && GameMods.available()) {
			tabs.add("versions");
			names.add(Lang.tr("aerion.add.tab.versions"));
		}
		if (!tabs.contains(infoTab)) infoTab = "about";
		if (tabs.size() > 1) {
			rowKey = "add:infoTab";
			segments(x, colW, tabs.toArray(String[]::new), names.toArray(String[]::new), infoTab, v -> {
				infoTab = v;
				scroll = Math.min(scroll, y - top);
			});
			y += ROW + 4;
		}
		switch (infoTab) {
			case "gallery" -> galleryTab(in);
			case "versions" -> versionsTab(in);
			default -> {
				boolean side = colW >= 330;
				int bodyW = side ? colW - INFO_SIDE - INFO_GAP : colW, start = y;
				if (side) {
					int keep = y;
					infoSide(in, x + bodyW + INFO_GAP, INFO_SIDE);
					int sideEnd = y;
					y = keep;
					pageBody(in, bodyW);
					y = Math.max(y, sideEnd);
				} else {
					pageBody(in, bodyW);
					y += 8;
					infoSide(in, x, colW);
				}
				if (y == start) note(Lang.tr(in.loading ? "aerion.add.loadingInfo" : "aerion.add.noInfo"));
			}
		}
	}

	/** Installed (or Add), Update, and the page on Modrinth. */
	void infoButtons(GameMods.Info in, GameMods.Hit h, GameMods.Item it) {
		int bx = x;
		boolean installed = it != null || h != null && h.installed;
		String busyKey = h != null ? h.project : it.file;
		if (GameMods.busy(busyKey)) {
			Txt.draw(g, Lang.tr("aerion.add.adding"), bx, y + 8, SMALL, muted);
			bx += Math.round(Txt.width(Lang.tr("aerion.add.adding"), SMALL)) + 10;
		} else if (installed) {
			String label = Lang.tr("aerion.add.installed");
			int w = Math.round(Txt.width(label, SMALL)) + 20;
			Draw.rounded(g, bx, y + 1, w, 15, 3, Colors.alpha(accent, 0x30));
			Icons.draw(g, "check", bx + 4, y + 4.5f, 8, accent);
			Txt.draw(g, label, bx + 15, y + 8.5f, SMALL, accent);
			bx += w + 6;
		} else if (h != null) {
			String label = Lang.tr("aerion.add.add");
			int w = Math.round(Txt.width(label, TEXT)) + 22;
			button(bx, y, w, 17, label, true, () -> GameMods.install(h));
			bx += w + 6;
		}
		if (it != null && it.update != null && it.pending == null && !GameMods.busy(it.file)) {
			String label = Lang.tr("aerion.add.update");
			int w = Math.round(Txt.width(label, TEXT)) + 20;
			button(bx, y, w, 17, label, false, () -> GameMods.update(it));
			bx += w + 6;
		}
		String url = in.url;
		if (url != null && url.startsWith("https://modrinth.com/")) {
			String open = Lang.tr("aerion.add.page");
			int w = Math.round(Txt.width(open, TEXT)) + 20;
			button(bx, y, w, 17, open, false, () -> openLink(url));
		}
	}

	/** Beside the description: licence, loaders, game versions, where it runs, links. */
	void infoSide(GameMods.Info in, int sx, int sw) {
		int keepX = x;
		x = sx;
		if (in.license != null && !in.license.isBlank()) sideItem("license", in.license, sw);
		if (!in.loaders.isEmpty()) {
			List<String> names = in.loaders.stream().map(l -> l.isEmpty() ? l : Character.toUpperCase(l.charAt(0)) + l.substring(1)).toList();
			sideItem("loaders", String.join(", ", names), sw);
		}
		if (in.gameVersions != null) sideItem("game", in.gameVersions, sw);
		if (in.client != null || in.server != null) {
			sideItem("sides", Lang.tr("aerion.add.side." + (in.client == null ? "unknown" : in.client)) + " / " + Lang.tr("aerion.add.side." + (in.server == null ? "unknown" : in.server)), sw);
		}
		if (!in.links.isEmpty()) {
			Txt.draw(g, Lang.tr("aerion.add.side.links").toUpperCase(Locale.ROOT), x, y + 4, 6f, muted);
			y += 10;
			for (String[] l : in.links) {
				String key = "aerion.add.link." + l[0];
				String label = Lang.get(key) != null ? Lang.tr(key) : l[0];
				boolean over = inside(x, y, sw, 11);
				Txt.draw(g, ellipsize(label, sw, SMALL), x, y + 5, SMALL, over ? Colors.mix(accent, 0xFFFFFFFF, 0.3f) : accent);
				if (over) Draw.hline(g, x, y + 9, Math.round(Math.min(sw, Txt.width(label, SMALL))), accent);
				String url = l[1];
				hit(x, y, sw, 11, f -> openLink(url), false);
				y += 11;
			}
			y += 6;
		}
		x = keepX;
	}

	void sideItem(String key, String value, int sw) {
		Txt.draw(g, Lang.tr("aerion.add.side." + key).toUpperCase(Locale.ROOT), x, y + 4, 6f, muted);
		y += 10;
		for (String row : wrap(value, sw, SMALL)) {
			Txt.draw(g, row, x, y + 5, SMALL, text);
			y += 10;
		}
		y += 6;
	}

	void galleryTab(GameMods.Info in) {
		for (GameMods.Picture p : in.gallery) {
			int w = colW, h = p.w() > 0 ? Math.round((float) p.h() * w / p.w()) : w / 2;
			drawPicture(p.file(), x, y, w, h, null);
			y += h + 4;
			if (!p.title().isEmpty()) {
				Txt.draw(g, ellipsize(p.title(), colW, SMALL), x, y + 5, SMALL, muted);
				y += 12;
			}
			y += 8;
		}
	}

	void versionsTab(GameMods.Info in) {
		GameMods.versions(in);
		if (in.versions == null) {
			note(Lang.tr("aerion.add.searching"));
			return;
		}
		if (!in.versionsFor.isEmpty()) note(Lang.tr("aerion.add.versionsFor").replace("{}", in.versionsFor));
		if (in.versions.isEmpty()) {
			note(Lang.tr("aerion.add.noVersions"));
			return;
		}
		String have = infoItem != null ? infoItem.version : null;
		for (GameMods.Version v : in.versions) {
			if (y + 24 > viewTop && y < viewBottom) {
				boolean mine = have != null && have.equals(v.number());
				Draw.rounded(g, x, y, colW, 24, 4, mine ? Colors.mix(tile, accent, 0.18f) : tile);
				Txt.draw(g, ellipsize(v.name() != null && !v.name().isEmpty() ? v.name() : v.number(), colW / 2), x + 7, y + 8, TEXT, text);
				String date = v.published() != null && v.published().length() >= 10 ? v.published().substring(0, 10) : "";
				Txt.draw(g, ellipsize(v.number() + (date.isEmpty() ? "" : " · " + date), colW / 2, SMALL), x + 7, y + 18, SMALL, muted);
				String kind = v.kind() == null ? "release" : v.kind();
				String label = Lang.tr("aerion.add.kind." + kind);
				int kw = Math.round(Txt.width(label, SMALL)) + 10, kx = x + colW - kw - 6;
				int kc = kind.equals("release") ? accent : kind.equals("beta") ? WARN : 0xFFE5484D;
				Draw.rounded(g, kx, y + 5, kw, 14, 3, Colors.alpha(kc, 0x30));
				Txt.center(g, label, kx + kw / 2f, y + 12, SMALL, kc);
				String count = downloads(v.downloads());
				Txt.draw(g, count, kx - 8 - Txt.width(count, SMALL), y + 12, SMALL, muted);
				if (mine) Icons.draw(g, "check", kx - 22 - Txt.width(count, SMALL), y + 8, 8, accent);
			}
			y += 27;
		}
	}

	/** A picture of the page, or a tile while it loads; a click follows its link. */
	void drawPicture(String file, int px, int py, int w, int h, String link) {
		if (py + h <= viewTop || py >= viewBottom) return;
		var tex = GameMods.picture(file);
		if (tex != null) g.texture(tex, px, py, w, h, w, h, 0xFFFFFFFF);
		else Draw.rounded(g, px, py, w, h, 3, track);
		if (link != null) {
			if (inside(px, py, w, h)) Draw.outline(g, px, py, w, h, Colors.alpha(accent, 0xA0));
			hit(px, py, w, h, f -> openLink(link), false);
		}
	}
}
