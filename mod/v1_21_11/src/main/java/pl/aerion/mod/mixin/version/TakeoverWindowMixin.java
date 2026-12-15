package pl.aerion.mod.mixin.version;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.aerion.mod.features.Takeover;

/** A game that takes over from another loads out of sight (features/Takeover). */
@Mixin(Window.class)
abstract class TakeoverWindowMixin {
	/** Full screen windows can't be made hidden. */
	@WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J", remap = false))
	private long aerion$stayHidden(int w, int h, CharSequence title, long monitor, long share, Operation<Long> original) {
		if (monitor == 0 && Takeover.hide()) GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
		return original.call(w, h, title, monitor, share);
	}
}
