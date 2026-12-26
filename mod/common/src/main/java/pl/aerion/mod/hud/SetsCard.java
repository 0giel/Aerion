package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuBase.*;
import static pl.aerion.mod.hud.MenuData.*;

import net.minecraft.client.Minecraft;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Txt;

/**
 * The ready HUD layouts on the profiles page: each one a tile with its layout in small, a click
 * uses it (as a profile of its own). Under them, for the set in use: the game features that go
 * well with it, and a way back to the set's own layout.
 */
final class SetsCard {
	private SetsCard() {}

	private static final int GAP = 6, SURE_MS = 4000;
	/** When "Restore the set's layout" was pressed once; the second press does it. */
	private static long askedAt;

	/** The tiles: first on the page, so they stay under the pointer while the list of profiles grows. */
	static void draw(AerionMenu m, HudConfig cfg) {
		m.beginCard(Lang.tr("aerion.sets.title"));
		m.note(Lang.tr("aerion.sets.hint"));
		tiles(m, cfg, HudSets.ofProfile(Profiles.active(cfg)));
		m.endCard();
	}

	/** For the set in use: what goes well with it, and the way back to its own layout. */
	static void drawUsed(AerionMenu m, HudConfig cfg) {
		HudSets.HudSet used = HudSets.ofProfile(Profiles.active(cfg));
		if (used == null) return;
		m.beginCard(Lang.tr("aerion.sets.helpers").replace("{}", used.name()));
		for (String id : used.helpers()) m.toggle(name(id), enabled(cfg, id), v -> setEnabled(cfg, id, v));
		restore(m, cfg, used);
		m.endCard();
	}

	private static void tiles(AerionMenu m, HudConfig cfg, HudSets.HudSet used) {
		// All in one row where there is room; the pictures have the screen's own shape.
		int cols = Math.max(2, Math.min(HudSets.ALL.size(), (m.colW + GAP) / (78 + GAP)));
		var win = Minecraft.getInstance().getWindow();
		float shape = Math.max(0.4f, Math.min(0.75f, win.getGuiScaledHeight() / (float) Math.max(1, win.getGuiScaledWidth())));
		int w = (m.colW - (cols - 1) * GAP) / cols, picture = Math.round((w - 6) * shape) + 3, h = picture + 17;
		int n = 0;
		HudSets.HudSet told = used;
		for (HudSets.HudSet set : HudSets.ALL) {
			int x = m.x + (n % cols) * (w + GAP), y = m.y + (n / cols) * (h + GAP);
			boolean on = set == used, over = m.inside(x, y, w, h);
			if (over) told = set;
			Draw.rounded(m.g, x, y, w, h, 4, over && !on ? m.track : m.control);
			m.thumb(on ? cfg.modules() : HudSets.modules(set), on, x + 3, y + 3, w - 6, picture - 3);
			if (on) Draw.control(m.g, x, y, w, h, 4, m.accent, 0);
			Icons.draw(m.g, on ? "check" : set.icon(), x + 5, y + picture + 4, 9, on ? m.accent : m.muted);
			Txt.draw(m.g, ellipsize(set.name(), w - 22), x + 18, y + picture + 9, TEXT, m.text);
			if (!on) m.hit(x, y, w, h, f -> use(m, cfg, set), false);
			n++;
		}
		m.y += (n + cols - 1) / cols * (h + GAP);
		// What the one under the pointer (or in use) is for; the line keeps its place while there is none.
		if (told != null) Txt.draw(m.g, ellipsize(told.name() + ": " + told.hint(), m.colW, SMALL), m.x, m.y + 4, SMALL, m.text);
		m.y += 11;
	}

	private static void use(AerionMenu m, HudConfig cfg, HudSets.HudSet set) {
		m.commitField();
		askedAt = 0;
		if (!Profiles.useSet(cfg, set)) {
			ProfilesTab.profileSayFriend = false;
			ProfilesTab.profileSay(Lang.tr("aerion.profile.err.full"));
		}
	}

	/** Pressed twice, as every reset in the menu. */
	private static void restore(AerionMenu m, HudConfig cfg, HudSets.HudSet set) {
		boolean sure = System.currentTimeMillis() - askedAt < SURE_MS;
		String label = Lang.tr(sure ? "aerion.opt.resetSure" : "aerion.sets.restore");
		m.y += 4;
		m.smallButton(m.x, m.y, Math.round(Txt.width(label, SMALL)) + 14, 14, label, false, () -> {
			if (sure) Profiles.restoreSet(cfg, set);
			askedAt = sure ? 0 : System.currentTimeMillis();
		});
		m.y += 18;
	}
}
