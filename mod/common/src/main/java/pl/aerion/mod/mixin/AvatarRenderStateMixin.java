package pl.aerion.mod.mixin;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import pl.aerion.mod.features.SkinLayers;

/** Which outer skin parts a player is drawn with as 3D blocks this frame. */
@Mixin(AvatarRenderState.class)
abstract class AvatarRenderStateMixin implements SkinLayers.State {
	@Unique
	private int aerion$layers3d;

	@Override
	public int aerion$layers3d() {
		return aerion$layers3d;
	}

	@Override
	public void aerion$layers3d(int mask) {
		aerion$layers3d = mask;
	}
}
