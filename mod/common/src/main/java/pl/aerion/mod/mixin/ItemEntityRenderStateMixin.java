package pl.aerion.mod.mixin;

import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import pl.aerion.mod.features.ItemPhysics;

/** Whether a dropped item is on the ground, for item physics. */
@Mixin(ItemEntityRenderState.class)
abstract class ItemEntityRenderStateMixin implements ItemPhysics.State {
	@Unique
	private boolean aerion$onGround;

	@Override
	public boolean aerion$onGround() {
		return aerion$onGround;
	}

	@Override
	public void aerion$onGround(boolean onGround) {
		aerion$onGround = onGround;
	}
}
