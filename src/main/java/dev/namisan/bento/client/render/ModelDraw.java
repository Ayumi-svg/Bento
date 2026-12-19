package dev.namisan.bento.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws a block's baked model from a block entity renderer (so it can squash
 * and stretch), with vanilla-style face shading so it matches placed blocks.
 */
public final class ModelDraw {
    private static final RandomSource RAND = RandomSource.create();

    public static void draw(BlockState state, Level level, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        VertexConsumer vc = buf.getBuffer(RenderType.cutout());
        for (Direction d : Direction.values()) quads(model.getQuads(state, d, RAND, ModelData.EMPTY, RenderType.cutout()), level, pose, vc, light, overlay);
        quads(model.getQuads(state, null, RAND, ModelData.EMPTY, RenderType.cutout()), level, pose, vc, light, overlay);
    }

    private static void quads(java.util.List<BakedQuad> qs, Level level, PoseStack pose, VertexConsumer vc, int light, int overlay) {
        for (BakedQuad q : qs) {
            float s = q.isShade() && level != null ? level.getShade(q.getDirection(), true) : 1f;
            vc.putBulkData(pose.last(), q, s, s, s, 1f, light, overlay);
        }
    }

    /** Quick squash-and-stretch: squash first, small overshoot, settle. t in 0..1. */
    public static void squash(PoseStack pose, float t, float strength) {
        if (t <= 0 || t >= 1) return;
        float k = (float) Math.sin(t * Math.PI * 2) * (1 - t);
        float sy = 1 - strength * k, sxz = 1 + strength * 0.5f * k;
        pose.translate(0.5, 0, 0.5);
        pose.scale(sxz, sy, sxz);
        pose.translate(-0.5, 0, -0.5);
    }

    /** Placement pop: grows in with an overshoot. t in 0..1. */
    public static void pop(PoseStack pose, float t) {
        if (t <= 0 || t >= 1) return;
        float c1 = 1.70158f, c3 = c1 + 1;
        float s = 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
        s = 0.6f + 0.4f * s;
        pose.translate(0.5, 0, 0.5);
        pose.scale(s, s, s);
        pose.translate(-0.5, 0, -0.5);
    }

    private ModelDraw() {}
}
