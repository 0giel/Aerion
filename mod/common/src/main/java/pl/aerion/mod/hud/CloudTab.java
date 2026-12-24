package pl.aerion.mod.hud;

import static pl.aerion.mod.hud.MenuData.*;
import static pl.aerion.mod.hud.MenuBase.*;
import static pl.aerion.mod.hud.MenuControls.*;
import static pl.aerion.mod.hud.MenuModulePages.*;
import static pl.aerion.mod.hud.MenuMods.*;
import static pl.aerion.mod.hud.MenuNav.*;
import static pl.aerion.mod.hud.MenuLayouts.*;
import static pl.aerion.mod.hud.AerionMenu.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.GameCloud;

/**
 * The cloud page (Tools → Cloud): Google Drive's space, every world of this instance with where
 * its copy stands and how many copies the Drive keeps, switches for one world or all of them,
 * each world's copies, and worlds from other instances to bring in. Deleting old copies stays in
 * the launcher (it deletes from the player's real Drive).
 */
final class CloudTab {
	private final AerionMenu m;

	CloudTab(AerionMenu m) {
		this.m = m;
	}

	private static final int SAVED = 0xFF5EE0A8, SENDING = 0xFF8AB4FF, WAITING = 0xFFF5C451, ERROR = 0xFFFF6B6B;

	/** When the page last asked the launcher: on entering, then every 15 s while it is open. */
	private long cloudAskedAt;

	void draw() {
		long now = System.currentTimeMillis();
		if (now - cloudAskedAt > 15_000) {
			cloudAskedAt = now;
			GameCloud.refresh();
		}
		if (!GameCloud.usable()) {
			m.note(Lang.tr("aerion.cloud.noLauncher"));
			return;
		}
		if (!GameCloud.shown()) {
			m.note(Lang.tr(GameCloud.known() ? "aerion.cloud.unavailable" : "aerion.cloud.loading"));
			return;
		}
		if (GameCloud.needsConnect()) {
			m.beginCard(null);
			m.description(Lang.tr("aerion.cloud.tipConnect"));
			String label = Lang.tr(GameCloud.connecting() ? "aerion.cloud.connecting" : "aerion.cloud.connect");
			m.button(m.x, m.y, Math.round(Txt.width(label, TEXT)) + 20, 15, label, true, GameCloud::connect);
			m.y += 19;
			m.endCard();
			return;
		}
		GameCloud.Overview o = GameCloud.overview();
		boolean old = GameCloud.overviewFailed();

		m.beginCard(Lang.tr("aerion.cloud.drive"));
		if (o != null && o.email() != null) {
			Icons.draw(m.g, "cloudCheck", m.x, m.y + 2, 9, SAVED);
			Txt.draw(m.g, ellipsize(o.email(), m.colW - 14, SMALL), m.x + 13, m.y + 6.5f, SMALL, m.text);
			m.y += 15;
		}
		if (o != null && o.used() >= 0) spaceBar(o);
		else if (old) m.note(Lang.tr("aerion.cloud.updateLauncher"));
		else if (o == null) m.note(Lang.tr("aerion.cloud.loading"));
		if (!old) {
			m.toggle(Lang.tr("aerion.cloud.every"), GameCloud.every(), GameCloud::setEvery);
			m.note(Lang.tr("aerion.cloud.everyHint"));
		}
		m.endCard();

		// The worlds here: all of them from the launcher, or (an older one) just the chosen ones.
		List<GameCloud.Local> local = new ArrayList<>();
		if (o != null) local.addAll(o.local());
		else if (old) for (String f : GameCloud.chosen()) local.add(new GameCloud.Local(f, f, 0));
		m.beginCard(Lang.tr("aerion.cloud.here"));
		if (local.isEmpty()) m.note(Lang.tr(o == null && !old ? "aerion.cloud.loading" : "aerion.cloud.noWorlds"));
		for (GameCloud.Local w : local) worldRow(w, o);
		m.endCard();
		m.note(Lang.tr(GameCloud.autoUpload() ? "aerion.cloud.goesAfter" : "aerion.cloud.sendInLauncher"));
		if (GameCloud.error != null) {
			for (String row : wrap(Lang.tr(GameCloud.error), m.colW)) {
				Txt.draw(m.g, row, m.x, m.y + 5, SMALL, ERROR);
				m.y += 10;
			}
			m.y += 3;
		}

		Set<String> here = new HashSet<>();
		for (GameCloud.Local w : local) here.add(w.folder());
		List<GameCloud.Backup> other = o == null && !old ? List.of() : GameCloud.elsewhere(here);
		if (!other.isEmpty()) {
			m.beginCard(Lang.tr("aerion.cloud.fromDrive"));
			for (GameCloud.Backup b : other) otherRow(b);
			m.endCard();
		}
		m.note(Lang.tr("aerion.cloud.pruneInLauncher"));
	}

	/** The Drive's space: everything else on it, then Aerion's copies (in the accent colour). */
	private void spaceBar(GameCloud.Overview o) {
		long limit = o.limit(), used = o.used(), mine = o.aerion();
		int h = 6;
		Draw.rounded(m.g, m.x, m.y + 2, m.colW, h, 3, m.track);
		if (limit > 0) {
			int others = Math.round(m.colW * Math.min(1f, Math.max(0, used - mine) / (float) limit));
			int ours = Math.min(m.colW - others, Math.max(mine > 0 ? 3 : 0, Math.round(m.colW * (mine / (float) limit))));
			if (others > 0) Draw.rounded(m.g, m.x, m.y + 2, others, h, 3, Colors.mix(m.track, m.text, 0.3f));
			if (ours > 0) Draw.rounded(m.g, m.x + others, m.y + 2, ours, h, 3, m.accent);
		}
		m.y += h + 6;
		String left = Lang.tr("aerion.cloud.spaceAerion").replace("{}", bytes(mine));
		String right = limit > 0
				? Lang.tr("aerion.cloud.spaceFree").replace("{free}", bytes(Math.max(0, limit - used))).replace("{total}", bytes(limit))
				: Lang.tr("aerion.cloud.spaceNoLimit");
		float rw = Txt.width(right, SMALL);
		Txt.draw(m.g, ellipsize(left, Math.round(m.colW - rw - 8), SMALL), m.x, m.y + 4, SMALL, m.text);
		Txt.draw(m.g, right, m.x + m.colW - rw, m.y + 4, SMALL, m.muted);
		m.y += 13;
		long free = limit - used;
		if (limit > 0 && (free < 1L << 30 || free * 20 < limit)) {
			for (String row : wrap(Lang.tr("aerion.cloud.spaceLow"), m.colW)) {
				Txt.draw(m.g, row, m.x, m.y + 5, SMALL, WAITING);
				m.y += 10;
			}
			m.y += 3;
		}
	}

	/** One world here: its state, its copies (the clock opens them), and its switch. */
	private void worldRow(GameCloud.Local w, GameCloud.Overview o) {
		String folder = w.folder();
		m.beginRow("cloud:" + folder);
		int rowY = m.y, right = m.x + m.colW, rh = ROW + 8;
		boolean on = GameCloud.on(folder);
		GameCloud.Sync st = on ? GameCloud.sync(folder) : null;
		String icon = st == null ? "cloud" : st == GameCloud.Sync.SYNCED ? "cloudCheck" : "cloudUp";
		int color = st == null ? m.muted : switch (st) {
			case SYNCED -> SAVED;
			case UPLOADING -> SENDING;
			default -> WAITING;
		};
		Icons.draw(m.g, icon, m.x, rowY + 7, 10, color);
		long[] c = o == null || o.copies() == null ? null : o.copies().get(folder);
		boolean copies = c != null && c[0] > 0;
		String meta = state(folder, st);
		if (copies) meta += "  \u00b7  " + Lang.tr("aerion.cloud.copies").replace("{n}", String.valueOf(c[0])).replace("{size}", bytes(c[1]));
		else if (w.size() > 0) meta += "  \u00b7  " + bytes(w.size());
		int textW = m.colW - 15 - (copies ? 50 : 30);
		Txt.draw(m.g, ellipsize(w.name(), textW, TEXT), m.x + 15, rowY + 7, TEXT, m.text);
		Txt.draw(m.g, ellipsize(meta, textW, SMALL), m.x + 15, rowY + 17, SMALL, m.muted);
		if (copies) m.iconButton(right - 46, rowY + 5, 14, "clock", () -> history(w));
		m.switchAt("cloud:" + folder, right - 21, rowY + 7, on);
		if (!GameCloud.changing(folder)) m.hit(right - 25, rowY + 3, 26, 18, f -> GameCloud.toggle(folder), false);
		m.y += rh;
		m.endRow();
	}

	private static String state(String folder, GameCloud.Sync st) {
		if (st == null) return Lang.tr("aerion.cloud.rowOff");
		GameCloud.Backup b = GameCloud.copy(folder);
		String when = b == null ? "" : GameCloud.ago(b.created());
		return switch (st) {
			case SYNCED -> Lang.tr("aerion.cloud.rowSaved").replace("{}", when);
			case PENDING -> Lang.tr("aerion.cloud.rowPending");
			case UPLOADING -> Lang.tr("aerion.cloud.uploading");
			case NEVER -> Lang.tr("aerion.cloud.rowNever");
		};
	}

	/** Every copy of a world; back comes to this page, which then asks again. */
	private void history(GameCloud.Local w) {
		Runnable back = () -> {
			cloudAskedAt = 0;
			Page.go(new AerionMenu());
		};
		Page.go(new CloudHistoryPage(w.folder(), w.name(), back, back));
	}

	/** A world on the Drive this instance doesn't have, with a button that brings it in. */
	private void otherRow(GameCloud.Backup b) {
		m.beginRow("cloudOther:" + b.id());
		int rowY = m.y, right = m.x + m.colW, rh = ROW + 8;
		Icons.draw(m.g, "cloud", m.x, rowY + 7, 10, m.muted);
		boolean busy = GameCloud.downloading(b);
		String label = Lang.tr(busy ? "aerion.cloud.downloading" : "aerion.cloud.download");
		int bw = Math.round(Txt.width(label, SMALL)) + 14, textW = m.colW - 15 - bw - 6;
		String from = (b.instanceName() == null ? "" : b.instanceName() + "  \u00b7  ") + GameCloud.ago(b.created());
		Txt.draw(m.g, ellipsize(b.worldName(), textW, TEXT), m.x + 15, rowY + 7, TEXT, m.text);
		Txt.draw(m.g, ellipsize(from, textW, SMALL), m.x + 15, rowY + 17, SMALL, m.muted);
		if (GameCloud.busy()) {
			Draw.rounded(m.g, right - bw, rowY + 5, bw, 14, 3, m.control);
			Txt.center(m.g, label, right - bw / 2f, rowY + 12, SMALL, m.muted);
		} else {
			m.smallButton(right - bw, rowY + 5, bw, 14, label, false, () -> GameCloud.download(b, () -> cloudAskedAt = 0));
		}
		m.y += rh;
		m.endRow();
	}

	/** Sizes up to gigabytes, one decimal. */
	static String bytes(long n) {
		if (n >= 1L << 30) return String.format(Locale.ROOT, "%.1f GB", n / (double) (1L << 30));
		return size(n);
	}
}
