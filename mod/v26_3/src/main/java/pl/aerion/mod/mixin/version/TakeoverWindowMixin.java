package pl.aerion.mod.mixin.version;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import pl.aerion.mod.features.Takeover;

/** A game that takes over from another loads out of sight (features/Takeover). */
@Mixin(Window.class)
abstract class TakeoverWindowMixin {
	@ModifyArg(method = "createWindow", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuBackend;createWindow(Ljava/lang/String;IIJ)J"), index = 3)
	private long aerion$stayHidden(long flags) {
		return Takeover.hide() ? flags | org.lwjgl.sdl.SDLVideo.SDL_WINDOW_HIDDEN : flags;
	}
}
