package pl.aerion.mod.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.CommandKeys;

/** Every key and mouse button the game hands to its key bindings, for commands on keys. */
@Mixin(KeyMapping.class)
abstract class KeyMappingCommandsMixin {
	@Inject(method = "set", at = @At("HEAD"))
	private static void aerion$commands(InputConstants.Key key, boolean down, CallbackInfo ci) {
		try {
			CommandKeys.key(key, down);
			pl.aerion.mod.features.FriendsKey.pressed(key, down);
			pl.aerion.mod.hud.Profiles.pressed(key, down);
		} catch (RuntimeException e) {
			pl.aerion.mod.AerionClient.warnOnce("commands", e);
		}
	}
}
