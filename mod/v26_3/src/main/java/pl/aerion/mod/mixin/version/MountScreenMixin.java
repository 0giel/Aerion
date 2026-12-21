package pl.aerion.mod.mixin.version;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractMountInventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.MountStats;
import pl.aerion.mod.platform.Gfx;

/** A horse's (donkey's, llama's, camel's) stats in its inventory (features/MountStats). */
@Mixin(AbstractMountInventoryScreen.class)
abstract class MountScreenMixin {
	@Shadow
	@Final
	protected LivingEntity mount;

	@Shadow
	@Final
	protected int inventoryColumns;

	@Inject(method = "extractBackground", at = @At("TAIL"))
	private void aerion$stats(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		Screen s = (Screen) (Object) this;
		MountStats.drawInventory(new Gfx(g), s.width, s.height, mount, inventoryColumns);
	}
}
