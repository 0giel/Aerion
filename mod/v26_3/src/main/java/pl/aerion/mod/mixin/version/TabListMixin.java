package pl.aerion.mod.mixin.version;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.TabList;
import pl.aerion.mod.platform.Gfx;

/** The player list (Tab): ping as a number, the header and footer hidden. */
@Mixin(PlayerTabOverlay.class)
abstract class TabListMixin {
	/** The ping column's width in the row: wider for the number. */
	@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = 13))
	private int aerion$pingColumn(int width) {
		return TabList.pingColumn(width);
	}

	@Inject(method = "extractPingIcon", at = @At("HEAD"), cancellable = true)
	private void aerion$ping(GuiGraphicsExtractor g, int width, int x, int y, PlayerInfo info, CallbackInfo ci) {
		if (TabList.drawPing(new Gfx(g), width, x, y, info.getLatency())) ci.cancel();
	}

	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;header:Lnet/minecraft/network/chat/Component;"))
	private Component aerion$header(Component header) {
		return TabList.header(header);
	}

	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;footer:Lnet/minecraft/network/chat/Component;"))
	private Component aerion$footer(Component footer) {
		return TabList.footer(footer);
	}
}
