package dev.namisan.bento.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.namisan.bento.block.RegisterBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** The register with a bouncy ring whenever a sale goes through, and a pop when placed. */
public class RegisterRenderer implements BlockEntityRenderer<RegisterBlockEntity> {
    public RegisterRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(RegisterBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        pose.pushPose();
        ModelDraw.pop(pose, be.bounce.placed(be.getLevel(), pt));
        ModelDraw.squash(pose, be.bounce.used(be.getLevel(), pt), 0.18f);
        ModelDraw.draw(be.getBlockState(), be.getLevel(), pose, buf, light, overlay);
        pose.popPose();
    }
}
