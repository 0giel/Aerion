package pl.aerion.mod.mixin.version;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.HeldItem;

/** The held item's size and place, and the sword's block pose, in first person (features/HeldItem). */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HeldItemMixin {
	private static final String ARM = "submitArmWithItem";
	private static final String ITEM = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V";

	@Inject(method = ARM, at = @At("HEAD"), cancellable = true)
	private void aerion$begin(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float frame, float pitch, InteractionHand hand, float attack, ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector nodes, int light, CallbackInfo ci) {
		if (HeldItem.hide(hand)) {
			ci.cancel();
			return;
		}
		HeldItem.begin(pose, HeldItem.offset(hand));
	}

	@Inject(method = ARM, at = @At("RETURN"))
	private void aerion$end(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float frame, float pitch, InteractionHand hand, float attack, ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector nodes, int light, CallbackInfo ci) {
		HeldItem.end(pose, HeldItem.offset(hand));
	}

	@Inject(method = ARM, at = @At(value = "INVOKE", target = ITEM))
	private void aerion$item(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float frame, float pitch, InteractionHand hand, float attack, ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector nodes, int light, CallbackInfo ci) {
		HeldItem.beforeItem(pose, hand, stack);
	}

	@Inject(method = ARM, at = @At(value = "INVOKE", target = ITEM, shift = At.Shift.AFTER))
	private void aerion$itemDone(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float frame, float pitch, InteractionHand hand, float attack, ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector nodes, int light, CallbackInfo ci) {
		HeldItem.afterItem(pose);
	}
}
