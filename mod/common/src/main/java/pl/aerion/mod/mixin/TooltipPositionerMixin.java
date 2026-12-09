package pl.aerion.mod.mixin;

import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import org.joml.Vector2ic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.aerion.mod.features.Tooltips;

/** A tooltip taller than the screen starts at its top and moves with the mouse wheel. */
@Mixin(DefaultTooltipPositioner.class)
abstract class TooltipPositionerMixin {
	@Inject(method = "positionTooltip", at = @At("RETURN"), cancellable = true)
	private void aerion$scroll(int screenW, int screenH, int x, int y, int w, int h, CallbackInfoReturnable<Vector2ic> cir) {
		Vector2ic moved = Tooltips.place(cir.getReturnValue(), x, y, h);
		if (moved != cir.getReturnValue()) cir.setReturnValue(moved);
	}
}
