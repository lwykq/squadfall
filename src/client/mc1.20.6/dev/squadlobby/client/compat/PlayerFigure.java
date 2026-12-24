package dev.squadlobby.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;

/** The player model with the few extras newer versions have built in. */
public class PlayerFigure extends PlayerModel<AbstractClientPlayer> {
	private final ModelPart root;

	public PlayerFigure(ModelPart root, boolean slim) {
		super(root, slim);
		this.root = root;
		this.young = false;
	}

	public ModelPart root() { return root; }

	public void resetPose() { root.getAllParts().forEach(ModelPart::resetPose); }

	@Override
	public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a) {
		// the outer skin layer follows the body
		hat.copyFrom(head);
		jacket.copyFrom(body);
		leftSleeve.copyFrom(leftArm);
		rightSleeve.copyFrom(rightArm);
		leftPants.copyFrom(leftLeg);
		rightPants.copyFrom(rightLeg);
		super.renderToBuffer(pose, buffer, light, overlay, r, g, b, a);
	}
}
