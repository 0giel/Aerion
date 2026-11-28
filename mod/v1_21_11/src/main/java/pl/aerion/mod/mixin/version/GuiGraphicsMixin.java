package pl.aerion.mod.mixin.version;

import net.minecraft.client.gui.GuiGraphics;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.resources.metadata.gui.GuiSpriteScaling;
import pl.aerion.mod.Containers;

/** Inventories in the theme's colours: the panel pictures are tinted and dark titles recoloured. */
@Mixin(GuiGraphics.class)
abstract class GuiGraphicsMixin {
	@ModifyArg(
			method = "blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;innerBlit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIFFFFI)V"),
			index = 1)
	private Identifier aerion$recolour(Identifier texture) {
		return Containers.texture(texture);
	}

	@ModifyArg(
			method = "blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;IIIII)V"),
			index = 6)
	private int aerion$tintSprite(RenderPipeline pipeline, TextureAtlasSprite sprite, int x, int y, int w, int h, int color) {
		return Containers.tintSprite(sprite.contents().name(), color);
	}

	@ModifyArg(
			method = "blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitNineSlicedSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;Lnet/minecraft/client/resources/metadata/gui/GuiSpriteScaling$NineSlice;IIIII)V"),
			index = 7)
	private int aerion$tintNineSlice(RenderPipeline pipeline, TextureAtlasSprite sprite, GuiSpriteScaling.NineSlice slice, int x, int y, int w, int h, int color) {
		return Containers.tintSprite(sprite.contents().name(), color);
	}

	@ModifyVariable(
			method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V",
			at = @At("HEAD"),
			argsOnly = true,
			ordinal = 2)
	private int aerion$title(int color) {
		return Containers.text(color);
	}

	/** Progress arrows, flames and bubbles drawn partly (as far as the work has got): from the
	 *  recoloured picture of the sprite, so they match the themed panel. */
	@Inject(method = "blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIIIIII)V", at = @At("HEAD"), cancellable = true)
	private void aerion$partialSprite(RenderPipeline pipeline, Identifier sprite, int spriteW, int spriteH, int u, int v, int x, int y, int w, int h, int color, CallbackInfo ci) {
		Identifier made = Containers.spriteTexture(sprite);
		if (made == null) return;
		((GuiGraphics) (Object) this).blit(pipeline, made, x, y, (float) u, (float) v, w, h, spriteW, spriteH, color);
		ci.cancel();
	}

	/** The same for such sprites drawn whole (the villager's trade arrow). */
	@Inject(method = "blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
	private void aerion$wholeSprite(RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int color, CallbackInfo ci) {
		Identifier made = Containers.spriteTexture(sprite);
		if (made == null) return;
		((GuiGraphics) (Object) this).blit(pipeline, made, x, y, 0f, 0f, w, h, w, h, color);
		ci.cancel();
	}
}
