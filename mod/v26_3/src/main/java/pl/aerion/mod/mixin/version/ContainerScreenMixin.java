package pl.aerion.mod.mixin.version;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.aerion.mod.features.QuickMove;

/** Quick moving in inventories (features/QuickMove): Shift + drag and the mouse wheel. */
@Mixin(AbstractContainerScreen.class)
abstract class ContainerScreenMixin implements QuickMove.Screen {
	@Shadow
	@Final
	protected AbstractContainerMenu menu;

	@Shadow
	protected boolean isQuickCrafting;

	@Shadow
	protected abstract void slotClicked(Slot slot, int slotId, int button, ContainerInput input);

	@Shadow
	private Slot getHoveredSlot(double x, double y) {
		throw new AssertionError();
	}

	@Override
	public void aerion$click(Slot slot, int button, boolean quick) {
		slotClicked(slot, slot.index, button, quick ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP);
	}

	@Override
	public Slot aerion$slotAt(double x, double y) {
		return getHoveredSlot(x, y);
	}

	@Override
	public AbstractContainerMenu aerion$menu() {
		return menu;
	}

	@Override
	public boolean aerion$quickCrafting() {
		return isQuickCrafting;
	}

	@Override
	public boolean aerion$creative() {
		return (Object) this instanceof CreativeModeInventoryScreen;
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"))
	private void aerion$pressed(MouseButtonEvent e, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		QuickMove.pressed(this, e);
	}

	@Inject(method = "mouseDragged", at = @At("HEAD"))
	private void aerion$dragged(MouseButtonEvent e, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
		QuickMove.dragged(this, e);
	}

	@Inject(method = "mouseReleased", at = @At("HEAD"))
	private void aerion$released(MouseButtonEvent e, CallbackInfoReturnable<Boolean> cir) {
		QuickMove.released();
	}

	@Inject(method = "mouseScrolled", at = @At("RETURN"), cancellable = true)
	private void aerion$scrolled(double x, double y, double h, double v, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() && QuickMove.scrolled(this, x, y, v)) cir.setReturnValue(true);
	}
}
