package pl.aerion.mod.mixin;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.Lang;
import pl.aerion.mod.features.Reconnect;

/** "Reconnect" on the game's disconnect screen, with a countdown when chosen (features/Reconnect). */
@Mixin(DisconnectedScreen.class)
abstract class DisconnectedScreenMixin extends Screen {
	@Shadow
	@Final
	private Screen parent;

	@Shadow
	@Final
	private LinearLayout layout;

	@Unique
	private Button aerion$again;

	/** When it connects by itself (0: it doesn't). */
	@Unique
	private long aerion$at;

	@Unique
	private boolean aerion$counted;

	protected DisconnectedScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void aerion$reconnect(CallbackInfo ci) {
		if (!Reconnect.available()) return;
		if (!aerion$counted) {
			aerion$counted = true;
			int s = Reconnect.autoSeconds();
			if (s > 0) aerion$at = System.currentTimeMillis() + s * 1000L;
		}
		aerion$again = Button.builder(aerion$label(), b -> {
			aerion$at = 0;
			Reconnect.connect(parent, false);
		}).width(200).build();
		layout.addChild(aerion$again);
		addRenderableWidget(aerion$again);
		layout.arrangeElements();
		repositionElements();
	}

	@Unique
	private Component aerion$label() {
		String text = Lang.tr("aerion.reconnect.button");
		if (aerion$at > 0) text += " (" + Math.max(0, (aerion$at - System.currentTimeMillis() + 999) / 1000) + ")";
		return Component.literal(text);
	}

	@Override
	public void tick() {
		super.tick();
		if (aerion$again == null || aerion$at == 0) return;
		if (System.currentTimeMillis() >= aerion$at) {
			aerion$at = 0;
			Reconnect.connect(parent, true);
			return;
		}
		aerion$again.setMessage(aerion$label());
	}
}
