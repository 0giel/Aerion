package pl.aerion.mod.mixin.version;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import pl.aerion.mod.features.Handover;
import pl.aerion.mod.hud.HandoverPage;
import pl.aerion.mod.platform.EditorScreen;

/** The last view of the world stays in place of "Saving world" while another game takes over. */
@Mixin(Minecraft.class)
abstract class QuietLeaveMixin {
	@ModifyArg(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V"))
	private Screen aerion$keepPicture(Screen saving) {
		return Handover.leaving() ? new EditorScreen(new HandoverPage(), null) : saving;
	}
}
