package pl.aerion.mod.features;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** 3D skin layers: draws a player's outer skin parts as blocks, following the body's pose. */
public final class SkinLayerRender extends RenderLayer<AvatarRenderState, PlayerModel> {
	public SkinLayerRender(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState s, float yRot, float xRot) {
		int mask = ((SkinLayers.State) s).aerion$layers3d();
		if (mask == 0 || s.skin == null) return;
		SkinLayers.Mesh m = SkinLayers.mesh(s.skin);
		if (m == null) return;
		PlayerModel model = getParentModel();
		RenderType type = RenderTypes.entityTranslucent(s.skin.body().texturePath());
		int overlay = LivingEntityRenderer.getOverlayCoords(s, 0f);
		draw(out, pose, model.head, m.hat(), mask & SkinLayers.HAT, type, light, overlay);
		draw(out, pose, model.body, m.jacket(), mask & SkinLayers.JACKET, type, light, overlay);
		draw(out, pose, model.leftArm, m.leftSleeve(), mask & SkinLayers.LEFT_SLEEVE, type, light, overlay);
		draw(out, pose, model.rightArm, m.rightSleeve(), mask & SkinLayers.RIGHT_SLEEVE, type, light, overlay);
		draw(out, pose, model.leftLeg, m.leftPants(), mask & SkinLayers.LEFT_PANTS, type, light, overlay);
		draw(out, pose, model.rightLeg, m.rightPants(), mask & SkinLayers.RIGHT_PANTS, type, light, overlay);
	}

	private static void draw(SubmitNodeCollector out, PoseStack pose, ModelPart base, ModelPart blocks, int on, RenderType type, int light, int overlay) {
		if (on == 0 || blocks == null || !base.visible) return;
		pose.pushPose();
		base.translateAndRotate(pose);
		out.submitModelPart(blocks, pose, type, light, overlay, null);
		pose.popPose();
	}
}
