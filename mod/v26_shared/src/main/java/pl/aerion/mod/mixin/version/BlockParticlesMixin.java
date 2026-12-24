package pl.aerion.mod.mixin.version;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.aerion.mod.features.ParticleEditor;

/** The particle editor for the bits of broken and hit blocks (they have no particle type). */
@Mixin(ClientLevel.class)
abstract class BlockParticlesMixin {
	@Shadow
	private void addBreakingParticles(BlockPos pos, Direction side, BlockState state) {}

	@Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
	private void aerion$break(BlockPos pos, BlockState state, CallbackInfo ci) {
		int copies = ParticleEditor.blockCopies(ParticleEditor.BREAK);
		if (copies == 0) ci.cancel();
		else if (copies > 1) ParticleEditor.again(() -> ((ClientLevel) (Object) this).addDestroyBlockEffect(pos, state), copies);
	}

	/** Only the bits: the hitting sound is in the method around this one. */
	@Inject(method = "addBreakingParticles", at = @At("HEAD"), cancellable = true)
	private void aerion$hit(BlockPos pos, Direction side, BlockState state, CallbackInfo ci) {
		int copies = ParticleEditor.blockCopies(ParticleEditor.HIT);
		if (copies == 0) ci.cancel();
		else if (copies > 1) ParticleEditor.again(() -> addBreakingParticles(pos, side, state), copies);
	}

	@Inject(method = {"addDestroyBlockEffect", "addBreakingParticles"}, at = @At("RETURN"))
	private void aerion$bitsDone(CallbackInfo ci) {
		ParticleEditor.bitsDone();
	}
}
