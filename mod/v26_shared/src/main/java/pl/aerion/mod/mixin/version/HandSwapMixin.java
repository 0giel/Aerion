package pl.aerion.mod.mixin.version;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.aerion.mod.features.HeldItem;

/** 1.7 animations: the held item doesn't dip after a hit (features/HeldItem). */
@Mixin(FirstPersonHandsAndItems.class)
abstract class HandSwapMixin {
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F"))
	private float aerion$noDip(LocalPlayer player, float partial, Operation<Float> original) {
		return HeldItem.noDip() ? 1f : original.call(player, partial);
	}
}
