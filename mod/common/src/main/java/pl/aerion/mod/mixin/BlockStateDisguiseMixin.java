package pl.aerion.mod.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.aerion.mod.features.Disguise;

/** Streamer mode: texture turns and plant shifts come from a keyed stand-in position (see Disguise). */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateDisguiseMixin {
	@ModifyVariable(method = "getSeed", at = @At("HEAD"), argsOnly = true)
	private BlockPos aerion$textureTurn(BlockPos pos) {
		return Disguise.active() ? Disguise.forTexture(pos) : pos;
	}

	@ModifyVariable(method = "getOffset", at = @At("HEAD"), argsOnly = true)
	private BlockPos aerion$plantShift(BlockPos pos) {
		return Disguise.active() ? Disguise.forShift((BlockState) (Object) this, pos) : pos;
	}
}
