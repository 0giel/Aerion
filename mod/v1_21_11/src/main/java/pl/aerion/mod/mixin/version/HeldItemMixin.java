package pl.aerion.mod.mixin.version;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.HeldItem;

/** The held item's size and place, and the sword's block pose, in first person (features/HeldItem). */
@Mixin(ItemInHandRenderer.class)
abstract class HeldItemMixin {
	private static final String ARM = "renderArmWithItem";
	private static final String ITEM = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V";

	@Inject(method = ARM, at = @At("HEAD"), cancellable = true)
	private void aerion$begin(AbstractClientPlayer player, float frame, float pitch, InteractionHand hand, float attack, ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector nodes, int light, CallbackInfo ci) {
		if (HeldItem.hide(hand)) {
			ci.cancel();
			return;
		}
		HeldItem.begin(pose, HeldItem.offset(hand));
	}

	@Inject(method = ARM, at = @At("RETURN"))
	private void aerion$end(AbstractClientPlayer player, float frame, float pitch, InteractionHand hand, float attack, ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector nodes, int light, CallbackInfo ci) {
		HeldItem.end(pose, HeldItem.offset(hand));
	}

	@Inject(method = ARM, at = @At(value = "INVOKE", target = ITEM))
	private void aerion$item(AbstractClientPlayer player, float frame, float pitch, InteractionHand hand, float attack, ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector nodes, int light, CallbackInfo ci) {
		HeldItem.beforeItem(pose, hand, stack);
	}

	@Inject(method = ARM, at = @At(value = "INVOKE", target = ITEM, shift = At.Shift.AFTER))
	private void aerion$itemDone(AbstractClientPlayer player, float frame, float pitch, InteractionHand hand, float attack, ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector nodes, int light, CallbackInfo ci) {
		HeldItem.afterItem(pose);
	}
}
