package pl.aerion.mod.mixin;

import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.aerion.mod.features.GameCloud;

/** The world list scrolls far enough to show the worlds from Google Drive under its own. */
@Mixin(AbstractSelectionList.class)
abstract class WorldListCloudMixin {
	@Inject(method = "contentHeight", at = @At("RETURN"), cancellable = true)
	private void aerion$cloudRows(CallbackInfoReturnable<Integer> cir) {
		if ((Object) this instanceof WorldSelectionList list) {
			int extra = GameCloud.extraHeight(list);
			if (extra > 0) cir.setReturnValue(cir.getReturnValue() + extra);
		}
	}
}
