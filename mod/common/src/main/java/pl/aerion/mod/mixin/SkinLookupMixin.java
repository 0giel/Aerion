package pl.aerion.mod.mixin;

import java.util.function.Supplier;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.aerion.mod.features.GameSkins;

/**
 * The player's own skin and cape, changed from the menu, show at once (the title screen's model,
 * the face in the menu, the player in the world) instead of after a restart. Every look of the
 * player goes through this lookup; others' lookups are left alone.
 */
@Mixin(SkinManager.class)
abstract class SkinLookupMixin {
	@Inject(method = "createLookup", at = @At("RETURN"), cancellable = true)
	private void aerion$ownLook(GameProfile profile, boolean requireSecure, CallbackInfoReturnable<Supplier<PlayerSkin>> cir) {
		if (!GameSkins.own(profile.id())) return;
		Supplier<PlayerSkin> base = cir.getReturnValue();
		cir.setReturnValue(() -> GameSkins.look(base.get()));
	}
}
