package pl.aerion.mod.mixin.version;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LogoRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Logo;
import pl.aerion.mod.Theme;
import pl.aerion.mod.platform.Gfx;
import pl.aerion.mod.title.TitleHead;

/** The Aerion logo instead of "Minecraft: Java Edition", when the player turned it on. */
@Mixin(LogoRenderer.class)
abstract class LogoRendererMixin {
	@Inject(
			method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IFI)V",
			at = @At("HEAD"),
			cancellable = true)
	private void aerion$logo(GuiGraphicsExtractor g, int width, float alpha, int top, CallbackInfo ci) {
		Theme t = AerionClient.theme();
		int[] box = TitleHead.logo();
		if (t != null && t.logo && (box != null ? Logo.draw(new Gfx(g), t, box, alpha) : Logo.draw(new Gfx(g), t, width, top, alpha))) {
			ci.cancel();
			return;
		}
		if (box == null) return;
		// The game's own logo (256 wide in the middle, 44 high from `top`), brought where the layout has it.
		float k = box[2] / 256f;
		aerion$moved = new Gfx(g);
		aerion$moved.push();
		aerion$moved.translate(box[0] - (width / 2f - 128) * k, box[1] - top * k);
		aerion$moved.scale(k);
	}

	@Unique private Gfx aerion$moved;

	@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IFI)V", at = @At("RETURN"))
	private void aerion$logoDone(GuiGraphicsExtractor g, int width, float alpha, int top, CallbackInfo ci) {
		if (aerion$moved != null) aerion$moved.pop();
		aerion$moved = null;
	}
}
