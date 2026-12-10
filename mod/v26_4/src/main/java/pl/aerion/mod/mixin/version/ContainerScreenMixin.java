package pl.aerion.mod.mixin.version;

import java.util.List;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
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
abstract class ContainerScreenMixin extends Screen implements QuickMove.Screen {
	private ContainerScreenMixin(Component title) {
		super(title);
	}

	@Shadow
	@Final
	protected AbstractContainerMenu menu;

	@Shadow
	protected boolean isQuickCrafting;

	/** 26.4 shows each slot as a widget, in groups (the container's, the player's). */
	@Shadow
	@Final
	private List<SlotGroup> slotGroups;

	@Shadow
	protected abstract void slotClicked(SlotWidget widget, int slotId, int button, ContainerInput input);

	private SlotWidget aerion$widget(Slot slot) {
		for (SlotGroup group : slotGroups) {
			for (SlotWidget w : group.children()) if (w.slot() == slot) return w;
		}
		return null;
	}

	@Override
	public void aerion$click(Slot slot, int button, boolean quick) {
		slotClicked(aerion$widget(slot), slot.index, button, quick ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP);
	}

	@Override
	public Slot aerion$slotAt(double x, double y) {
		for (SlotGroup group : slotGroups) {
			for (SlotWidget w : group.children()) if (w.isMouseOver(x, y)) return w.slot();
		}
		return null;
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

	/**
	 * 26.4's inventories leave the wheel to the screen (no method of their own to hook into): this
	 * one is added, and the wheel moves items only when nothing else used it.
	 */
	@Override
	public boolean mouseScrolled(double x, double y, double h, double v) {
		return super.mouseScrolled(x, y, h, v) || QuickMove.scrolled(this, x, y, v);
	}
}
