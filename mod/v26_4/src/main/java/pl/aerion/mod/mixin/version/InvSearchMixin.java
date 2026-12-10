package pl.aerion.mod.mixin.version;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.aerion.mod.features.InvSearch;
import pl.aerion.mod.platform.Gfx;

/** The search box over chests and the inventory (features/InvSearch). */
@Mixin(AbstractContainerScreen.class)
abstract class InvSearchMixin extends Screen {
	@Shadow
	@Final
	protected AbstractContainerMenu menu;

	@Shadow
	protected int leftPos;

	@Shadow
	protected int topPos;

	@Shadow
	protected int imageWidth;

	protected InvSearchMixin(Component title) {
		super(title);
	}

	private boolean aerion$search() {
		return InvSearch.on() && !((Object) this instanceof CreativeModeInventoryScreen);
	}

	@Inject(method = "extractSlots", at = @At("TAIL"))
	private void aerion$slots(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!aerion$search()) return;
		// 26.4 draws the slots in screen space (26.3 inside the window's shift): shift as before.
		Gfx gfx = new Gfx(g);
		gfx.push();
		gfx.translate(leftPos, topPos);
		InvSearch.drawSlots(gfx, this, menu.slots);
		gfx.pop();
	}

	@Inject(method = "extractContents", at = @At("TAIL"))
	private void aerion$box(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (aerion$search()) InvSearch.drawBox(new Gfx(g), leftPos, topPos, imageWidth);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void aerion$click(MouseButtonEvent e, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		if (aerion$search() && InvSearch.clicked(e.x(), e.y())) cir.setReturnValue(true);
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void aerion$key(KeyEvent e, CallbackInfoReturnable<Boolean> cir) {
		if (aerion$search() && InvSearch.key(aerion$action(e))) cir.setReturnValue(true);
	}

	private static int aerion$action(KeyEvent e) {
		int k = e.key();
		boolean control = e.hasControlDown();
		if (e.isEscape() || k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) return InvSearch.END;
		if (k == InputConstants.KEY_BACKSPACE) return control ? InvSearch.CLEAR : InvSearch.BACK;
		if (k == InputConstants.KEY_DELETE || (control && k == InputConstants.KEY_A)) return InvSearch.CLEAR;
		if (control && k == InputConstants.KEY_F) return InvSearch.FOCUS;
		return InvSearch.OTHER;
	}

	@Inject(method = "removed", at = @At("TAIL"))
	private void aerion$removed(CallbackInfo ci) {
		InvSearch.closed();
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (aerion$search() && InvSearch.typed(e.codepoint(), false)) return true;
		return super.charTyped(e);
	}
}
