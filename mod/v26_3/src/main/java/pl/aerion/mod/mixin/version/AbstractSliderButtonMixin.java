package pl.aerion.mod.mixin.version;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Theme;
import pl.aerion.mod.platform.Gfx;

/** Sliders: a themed track and an accent-coloured handle. */
@Mixin(AbstractSliderButton.class)
abstract class AbstractSliderButtonMixin {
	private static final String BLIT =
			"Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V";

	@WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target = BLIT, ordinal = 0))
	private void aerion$track(
			GuiGraphicsExtractor g, RenderPipeline p, Identifier s, int x, int y, int w, int h, int c, Operation<Void> original) {
		Draw.current = new Gfx(g);
		Theme t = AerionClient.buttons();
		if (t == null) {
			original.call(g, p, s, x, y, w, h, c);
			return;
		}
		AbstractSliderButton b = (AbstractSliderButton) (Object) this;
		int a = (c >>> 24) & 0xFF;
		pl.aerion.mod.ButtonLook.Palette look = pl.aerion.mod.ButtonLook.of(t);
		float lit = b.isHoveredOrFocused() ? 1f : 0f;
		Draw.control(new Gfx(g), x, y, w, h, look.corners(), look.edge(lit, a), look.body(0f, a));
	}

	@WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target = BLIT, ordinal = 1))
	private void aerion$handle(
			GuiGraphicsExtractor g, RenderPipeline p, Identifier s, int x, int y, int w, int h, int c, Operation<Void> original) {
		Theme t = AerionClient.buttons();
		if (t == null) {
			original.call(g, p, s, x, y, w, h, c);
			return;
		}
		int a = (c >>> 24) & 0xFF;
		Draw.rounded(new Gfx(g), x + 1, y + 1, w - 2, h - 2, pl.aerion.mod.ButtonLook.of(t).corners(), Colors.alpha(pl.aerion.mod.ButtonLook.accent(t), a));
	}

	@WrapOperation(
			method = "extractWidgetRenderState",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/gui/components/AbstractSliderButton;extractScrollingStringOverContents(Lnet/minecraft/client/gui/ActiveTextCollector;Lnet/minecraft/network/chat/Component;I)V"))
	private void aerion$label(AbstractSliderButton b, ActiveTextCollector out, Component text, int margin, Operation<Void> original) {
		boolean smooth = AerionClient.buttons() != null && Draw.current != null
				&& Draw.label(Draw.current, text.getString(), b.getX(), b.getY(), b.getWidth(), b.getHeight(), b.isActive(), Math.round(b.getAlpha() * 255));
		if (!smooth) original.call(b, out, text, margin);
	}
}
