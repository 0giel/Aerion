package pl.aerion.mod.platform;

import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import pl.aerion.mod.features.ClearGlass;
import pl.aerion.mod.features.GlassJoin;

/** Glass models that join their frames with the same glass around them (Clear glass, see GlassJoin). */
public final class JoinedGlass {
	private JoinedGlass() {}

	/** Wraps every glass block's model; while the option is off the game's own quads pass through. */
	public static void register() {
		ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelAfterBake().register((model, context) -> {
			int kind = ClearGlass.kind(context.state());
			return kind == 0 ? model : new Model(model, kind == 2);
		}));
	}

	private static final ThreadLocal<MutableMesh> MESH = ThreadLocal.withInitial(() -> Renderer.get().mutableMesh());

	private static final class Model extends WrapperBlockStateModel {
		private final boolean stained;

		Model(BlockStateModel wrapped, boolean stained) {
			super(wrapped);
			this.stained = stained;
		}

		@Override
		public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
			// The shape depends on what is around: nothing may be kept for the same block elsewhere.
			return ClearGlass.joins(stained) ? null : super.createGeometryKey(level, pos, state, random);
		}

		@Override
		public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<Direction> cull) {
			if (!ClearGlass.joins(stained)) {
				super.emitQuads(out, level, pos, state, random, cull);
				return;
			}
			MutableMesh mesh = MESH.get();
			mesh.clear();
			super.emitQuads(mesh.emitter(), level, pos, state, random, cull);
			BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
			GlassJoin.Near near = (x, y, z) -> level.getBlockState(at.setWithOffset(pos, x, y, z));
			float[] corners = new float[20];
			mesh.forEachMutable(quad -> {
				for (int i = 0; i < 4; i++) {
					corners[5 * i] = quad.x(i);
					corners[5 * i + 1] = quad.y(i);
					corners[5 * i + 2] = quad.z(i);
					corners[5 * i + 3] = quad.u(i);
					corners[5 * i + 4] = quad.v(i);
				}
				boolean cut = GlassJoin.cut(state, near, corners, piece -> {
					out.copyFrom(quad);
					for (int i = 0; i < 4; i++) {
						out.pos(i, piece[5 * i], piece[5 * i + 1], piece[5 * i + 2]);
						out.uv(i, piece[5 * i + 3], piece[5 * i + 4]);
					}
					out.emit();
				});
				if (!cut) {
					out.copyFrom(quad);
					out.emit();
				}
			});
			mesh.clear();
		}
	}
}
