package pl.aerion.mod.mixin.version;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.aerion.mod.platform.Textures;

/**
 * 26.4 sends a downloaded skin to the GPU and drops its pixels: 3D skins copy them on the way (it
 * reads which pixels of the outer layer are see-through).
 */
@Mixin(SkinTextureDownloader.class)
abstract class SkinDownloadMixin {
	@Inject(method = "registerTextureInManager", at = @At("HEAD"))
	private void aerion$copy(ClientAsset.Texture texture, NativeImage contents, CallbackInfoReturnable<CompletableFuture<ClientAsset.Texture>> cir) {
		Textures.rememberSkin(texture.texturePath(), contents);
	}
}
