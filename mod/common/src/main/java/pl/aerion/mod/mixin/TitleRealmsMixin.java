package pl.aerion.mod.mixin;

import com.mojang.realmsclient.gui.screens.RealmsNotificationsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.aerion.mod.MenuLook;
import pl.aerion.mod.title.TitleMenu;

/** The Realms button's news and invitation icons (the newspaper): gone with the button, or moved with it. */
@Mixin(TitleScreen.class)
abstract class TitleRealmsMixin {
	@Shadow private RealmsNotificationsScreen realmsNotificationsScreen;
	/** The size of screen the icons were last laid out for, in Aerion's layouts. */
	@Unique private int[] aerion$laidFor;

	@Inject(method = "realmsNotificationsEnabled", at = @At("HEAD"), cancellable = true)
	private void aerion$noRealmsNews(CallbackInfoReturnable<Boolean> cir) {
		if (MenuLook.hidden("realms")) cir.setReturnValue(false);
	}

	/** The game reckons their place from the screen's size: it gets the one that puts them on the button where the layout has it. */
	@Inject(method = "tick", at = @At("HEAD"))
	private void aerion$realmsNewsPlace(CallbackInfo ci) {
		int[] size = TitleMenu.realmsScreen((Screen) (Object) this);
		if (size == null || realmsNotificationsScreen == null || size == aerion$laidFor) return;
		aerion$laidFor = size;
		realmsNotificationsScreen.init(size[0], size[1]);
	}
}
