package pl.aerion.mod.mixin;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.features.GameCloud;
import pl.aerion.mod.hud.CloudHistoryPage;
import pl.aerion.mod.platform.EditorScreen;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Gfx;
import pl.aerion.mod.platform.Painter;

/**
 * Google Drive in the world list: a cloud beside each world (its backup on or off), a clock for
 * every copy of it on the Drive (see {@link CloudHistoryPage}), and below the
 * worlds the ones on the Drive this instance doesn't have, each with a download button. Before
 * the Drive is connected, "Connect cloud" in the top right corner. Nothing shows with a launcher
 * that doesn't answer.
 */
@Mixin(SelectWorldScreen.class)
abstract class SelectWorldCloudMixin extends Screen {
	/** Buttons made up front and given out each frame to the rows on screen. */
	@Unique
	private static final int POOL = 24;

	@Shadow
	private WorldSelectionList list;

	@Shadow
	@Final
	protected Screen lastScreen;

	@Unique
	private final List<Button> aerion$toggles = new ArrayList<>(), aerion$downloads = new ArrayList<>(), aerion$histories = new ArrayList<>();
	@Unique
	private final String[] aerion$toggleFor = new String[POOL], aerion$historyFor = new String[POOL], aerion$historyName = new String[POOL];
	@Unique
	private final GameCloud.Backup[] aerion$downloadFor = new GameCloud.Backup[POOL];
	@Unique
	private final String[] aerion$tips = new String[POOL * 2];

	private SelectWorldCloudMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void aerion$cloud(CallbackInfo ci) {
		if (!GameCloud.usable()) return;
		GameCloud.opened();
		aerion$toggles.clear();
		aerion$downloads.clear();
		aerion$histories.clear();
		Screen back = lastScreen, self = this;
		Button connect = Button.builder(Component.literal(Lang.tr("aerion.cloud.connect")), b -> GameCloud.connect())
				.bounds(width - 124, 4, 120, 20)
				.tooltip(Tooltip.create(Component.literal(Lang.tr("aerion.cloud.tipConnect"))))
				.build();
		// First the places (before the buttons are drawn), then the icons over them.
		addRenderableWidget(Painter.of(g -> {
			Game.setVisible(connect, GameCloud.needsConnect());
			connect.active = !GameCloud.connecting();
			connect.setMessage(Component.literal(Lang.tr(GameCloud.connecting() ? "aerion.cloud.connecting" : "aerion.cloud.connect")));
			aerion$place();
		}));
		addRenderableWidget(connect);
		for (int i = 0; i < POOL; i++) {
			int n = i;
			Button t = Button.builder(Component.empty(), b -> GameCloud.toggle(aerion$toggleFor[n])).bounds(0, 0, 20, 20).build();
			Button d = Button.builder(Component.empty(), b -> {
				GameCloud.Backup w = aerion$downloadFor[n];
				if (w != null) GameCloud.download(w, () -> Game.setScreen(new SelectWorldScreen(back)));
			}).bounds(0, 0, 20, 20).build();
			// Every copy of the world on the Drive; one comes back beside it as a new world.
			Button h = Button.builder(Component.empty(), b -> {
				String folder = aerion$historyFor[n];
				if (folder != null)
					Game.setScreen(new EditorScreen(new CloudHistoryPage(folder, aerion$historyName[n], () -> Game.setScreen(self),
							() -> Game.setScreen(new SelectWorldScreen(back))), self));
			}).bounds(0, 0, 20, 20).tooltip(Tooltip.create(Component.literal(Lang.tr("aerion.cloud.history")))).build();
			Game.setVisible(t, false);
			Game.setVisible(d, false);
			Game.setVisible(h, false);
			aerion$toggles.add(addRenderableWidget(t));
			aerion$downloads.add(addRenderableWidget(d));
			aerion$histories.add(addRenderableWidget(h));
		}
		addRenderableWidget(Painter.of(this::aerion$draw));
		// The world list takes every click over it; these sit over its edge, so they are asked first
		// (drawing keeps its order).
		@SuppressWarnings("unchecked")
		java.util.List<net.minecraft.client.gui.components.events.GuiEventListener> kids =
				(java.util.List<net.minecraft.client.gui.components.events.GuiEventListener>) children();
		java.util.List<Button> first = new ArrayList<>(aerion$toggles);
		first.addAll(aerion$downloads);
		first.addAll(aerion$histories);
		kids.removeAll(first);
		kids.addAll(0, first);
	}

	@Unique
	private Set<String> aerion$here() {
		return GameCloud.here(list);
	}

	/** Where the worlds from the Drive start: under the last world. */
	@Unique
	private int aerion$extraTop() {
		int y = list.getY() + 4 - (int) list.scrollAmount();
		for (var e : list.children()) y = Math.max(y, e.getY() + e.getHeight());
		return y + 4;
	}

	@Unique
	private boolean aerion$inside(int y, int h) {
		return y >= list.getY() && y + h <= list.getBottom();
	}

	@Unique
	private void aerion$tip(Button b, int slot, String tip) {
		if (!tip.equals(aerion$tips[slot])) {
			aerion$tips[slot] = tip;
			b.setTooltip(Tooltip.create(Component.literal(tip)));
		}
	}

	@Unique
	private void aerion$place() {
		if (list == null) return;
		int x = list.getRowLeft() - 26, used = 0, past = 0;
		if (GameCloud.ready()) {
			for (var e : list.children()) {
				if (!(e instanceof WorldSelectionList.WorldListEntry w) || used >= POOL) continue;
				int y = e.getY() + (e.getHeight() - 20) / 2;
				if (!aerion$inside(y, 20)) continue;
				String folder = w.getLevelSummary().getLevelId();
				Button b = aerion$toggles.get(used);
				aerion$toggleFor[used] = folder;
				b.setPosition(x, y);
				b.active = !GameCloud.changing(folder);
				aerion$tip(b, used, GameCloud.tip(folder));
				Game.setVisible(b, true);
				used++;
				if (GameCloud.hasCopies(folder)) {
					Button h = aerion$histories.get(past);
					aerion$historyFor[past] = folder;
					aerion$historyName[past] = w.getLevelSummary().getLevelName();
					h.setPosition(x - 22, y);
					Game.setVisible(h, true);
					past++;
				}
			}
		}
		for (int i = used; i < POOL; i++) {
			aerion$toggleFor[i] = null;
			Game.setVisible(aerion$toggles.get(i), false);
		}
		for (int i = past; i < POOL; i++) {
			aerion$historyFor[i] = null;
			Game.setVisible(aerion$histories.get(i), false);
		}
		int shown = 0;
		{
			List<GameCloud.Backup> extra = GameCloud.elsewhere(aerion$here());
			int y = aerion$extraTop() + 12;
			for (GameCloud.Backup w : extra) {
				int by = y + 8;
				if (shown < POOL && aerion$inside(by, 20)) {
					Button b = aerion$downloads.get(shown);
					aerion$downloadFor[shown] = w;
					b.setPosition(x, by);
					b.active = !GameCloud.busy();
					aerion$tip(b, POOL + shown, Lang.tr("aerion.cloud.tipDownload"));
					Game.setVisible(b, true);
					shown++;
				}
				y += 36;
			}
		}
		for (int i = shown; i < POOL; i++) {
			aerion$downloadFor[i] = null;
			Game.setVisible(aerion$downloads.get(i), false);
		}
	}

	@Unique
	private void aerion$draw(Gfx g) {
		if (list == null) return;
		for (int i = 0; i < POOL; i++) {
			Button b = aerion$toggles.get(i);
			if (!Game.visible(b) || aerion$toggleFor[i] == null) continue;
			String folder = aerion$toggleFor[i];
			if (!GameCloud.on(folder)) {
				Icons.draw(g, "cloud", b.getX() + 4f, b.getY() + 4f, 12, Colors.alpha(0xFFFFFFFF, b.active ? 200 : 90));
				continue;
			}
			// Green with a tick only when the copy is up to date; yellow with an arrow while changes wait.
			switch (GameCloud.sync(folder)) {
				case SYNCED -> Icons.draw(g, "cloudCheck", b.getX() + 4f, b.getY() + 4f, 12, 0xFF5EE0A8);
				case UPLOADING -> Icons.draw(g, "cloudUp", b.getX() + 4f, b.getY() + 4f, 12, 0xFF8AB4FF);
				default -> Icons.draw(g, "cloudUp", b.getX() + 4f, b.getY() + 4f, 12, 0xFFF5C451);
			}
		}
		for (int i = 0; i < POOL; i++) {
			Button b = aerion$histories.get(i);
			if (Game.visible(b)) Icons.draw(g, "clock", b.getX() + 4f, b.getY() + 4f, 12, Colors.alpha(0xFFFFFFFF, 200));
		}
		List<GameCloud.Backup> extra = GameCloud.elsewhere(aerion$here());
		if (extra.isEmpty()) return;
		int left = list.getRowLeft(), y = aerion$extraTop();
		g.scissor(list.getX(), list.getY(), list.getRight(), list.getBottom());
		g.text(Lang.tr("aerion.cloud.fromDrive"), left + 2, y, 0xFFA0A0A0, false);
		y += 12;
		for (GameCloud.Backup w : extra) {
			g.fill(left, y, left + 32, y + 32, 0x40000000);
			Icons.draw(g, "cloud", left + 8f, y + 8f, 16, 0xC0FFFFFF);
			g.text(w.worldName(), left + 36, y + 1, 0xFFFFFFFF, true);
			String sub = GameCloud.downloading(w) ? Lang.tr("aerion.cloud.downloading")
					: (w.instanceName() == null ? "" : w.instanceName() + " · ") + aerion$when(w.created());
			g.text(sub, left + 36, y + 12, 0xFF909090, false);
			y += 36;
		}
		if (GameCloud.error != null) g.text(Lang.tr(GameCloud.error), left + 2, y, 0xFFFF6B6B, false);
		g.endScissor();
		for (int i = 0; i < POOL; i++) {
			Button b = aerion$downloads.get(i);
			if (Game.visible(b)) Icons.draw(g, "addMods", b.getX() + 4f, b.getY() + 4f, 12, Colors.alpha(0xFFFFFFFF, b.active ? 220 : 90));
		}
	}

	@Unique
	private static String aerion$when(long millis) {
		if (millis <= 0) return "";
		var t = java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), java.time.ZoneId.systemDefault());
		return t.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
	}
}
