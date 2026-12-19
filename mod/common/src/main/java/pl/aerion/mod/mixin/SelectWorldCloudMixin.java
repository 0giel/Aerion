package pl.aerion.mod.mixin;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.GameCloud;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Painter;

/**
 * "Cloud" in the world list's top right corner: the selected world's Google Drive backup on or
 * off, or connecting Google Drive. Shows once the launcher says the cloud exists.
 */
@Mixin(SelectWorldScreen.class)
abstract class SelectWorldCloudMixin extends Screen {
	@Shadow
	private WorldSelectionList list;

	@Unique
	private String aerion$shownText, aerion$shownTip;

	private SelectWorldCloudMixin(Component title) {
		super(title);
	}

	@Unique
	private String aerion$selected() {
		if (list == null) return null;
		return list.getSelectedOpt().map(e -> e.getLevelSummary().getLevelId()).orElse(null);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void aerion$cloudButton(CallbackInfo ci) {
		if (!GameCloud.usable()) return;
		GameCloud.opened();
		Button b = Button.builder(Component.literal(GameCloud.label(null)), x -> GameCloud.press(aerion$selected()))
				.bounds(width - 124, 4, 120, 20)
				.build();
		aerion$shownText = null;
		aerion$shownTip = null;
		// Follows the selection and the launcher's answers every frame; hidden until it answers.
		addRenderableWidget(Painter.of(g -> {
			String folder = aerion$selected();
			Game.setVisible(b, GameCloud.shown());
			b.active = GameCloud.active(folder);
			String text = GameCloud.label(folder), tip = GameCloud.tip(folder);
			if (!text.equals(aerion$shownText)) {
				aerion$shownText = text;
				b.setMessage(Component.literal(text));
			}
			if (!tip.equals(aerion$shownTip)) {
				aerion$shownTip = tip;
				b.setTooltip(Tooltip.create(Component.literal(tip)));
			}
		}));
		addRenderableWidget(b);
	}
}
