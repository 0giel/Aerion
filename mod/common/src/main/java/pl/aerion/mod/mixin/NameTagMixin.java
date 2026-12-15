package pl.aerion.mod.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.aerion.mod.Badges;
import pl.aerion.mod.features.NameTags;

/** Names above heads: their colour (Name tags) and badges in front of players'. */
@Mixin(EntityRenderer.class)
abstract class NameTagMixin {
	@Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
	private void aerion$badge(Entity entity, CallbackInfoReturnable<Component> cir) {
		Component name = cir.getReturnValue(), shown = NameTags.colored(name);
		if (entity instanceof Player p) shown = Badges.decorate(p.getUUID(), shown);
		if (shown != name) cir.setReturnValue(shown);
	}
}
