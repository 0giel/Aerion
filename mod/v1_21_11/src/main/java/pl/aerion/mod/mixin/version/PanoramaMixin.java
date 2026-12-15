package pl.aerion.mod.mixin.version;

import net.minecraft.client.renderer.texture.CubeMapTexture;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.aerion.mod.MenuPanorama;

/** The menu's turning panorama reads the player's own pictures when they chose one. */
@Mixin(CubeMapTexture.class)
abstract class PanoramaMixin {
	@ModifyVariable(method = "loadContents", at = @At("HEAD"), argsOnly = true)
	private ResourceManager aerion$ownPanorama(ResourceManager game) {
		return MenuPanorama.over(game);
	}
}
