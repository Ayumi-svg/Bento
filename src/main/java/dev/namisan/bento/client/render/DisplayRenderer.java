package dev.namisan.bento.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.namisan.bento.block.CounterBlockEntity;
import dev.namisan.bento.block.ShelfBlock;
import dev.namisan.bento.block.ShelfBlockEntity;
import dev.namisan.bento.block.ShopContainerBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Shows stock on shelves (two rows of three) and dishes laid out on the serving counter. */
public class DisplayRenderer<T extends ShopContainerBlockEntity> implements BlockEntityRenderer<T> {
    private final ItemRenderer items;

    public DisplayRenderer(BlockEntityRendererProvider.Context ctx) {
        items = ctx.getItemRenderer();
    }

    @Override
    public void render(T be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        pose.pushPose();
        ModelDraw.pop(pose, be.bounce.placed(be.getLevel(), pt));
        ModelDraw.squash(pose, be.bounce.used(be.getLevel(), pt), 0.12f);
        ModelDraw.draw(be.getBlockState(), be.getLevel(), pose, buf, light, overlay);
        if (be instanceof ShelfBlockEntity shelf) shelf(shelf, pose, buf, light);
        else if (be instanceof CounterBlockEntity counter) counter(counter, pose, buf, light);
        pose.popPose();
    }

    private void shelf(ShelfBlockEntity be, PoseStack pose, MultiBufferSource buf, int light) {
        Direction f = be.getBlockState().getValue(ShelfBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-f.toYRot() + 180));
        var variant = be.getBlockState().getBlock() instanceof ShelfBlock sb ? sb.variant : ShelfBlock.Variant.SHELF;
        for (int i = 0; i < ShelfBlockEntity.SLOTS; i++) {
            ItemStack s = be.getItem(i);
            if (s.isEmpty()) continue;
            int col = i % 3, row = i / 3;
            boolean block = s.getItem() instanceof BlockItem;
            pose.pushPose();
            double x = (col - 1) * 0.3125;
            double y, z;
            switch (variant) {
                case CRATE -> { y = (row == 0 ? 9 / 16.0 : 2.5 / 16.0) + (block ? 0.08 : 0.12); z = row == 0 ? 0.25 : -0.22; }
                case CASE -> { y = (row == 0 ? 11.2 / 16.0 : 7 / 16.0) + (block ? 0.07 : 0.11); z = -0.05; }
                default -> { y = (row == 0 ? 9 / 16.0 : 2 / 16.0) + (block ? 0.09 : 0.13); z = -0.20; }
            }
            pose.translate(x, y, z);
            float sc = block ? 0.22f : 0.3f;
            pose.scale(sc, sc, sc);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            items.renderStatic(s, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buf, be.getLevel(), (int) be.getBlockPos().asLong() + i);
            // a second copy peeking behind when there is more stock
            if (s.getCount() > 1) {
                pose.translate(0.12, 0.06, -0.35);
                items.renderStatic(s, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buf, be.getLevel(), (int) be.getBlockPos().asLong() + i + 7);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    private void counter(CounterBlockEntity be, PoseStack pose, MultiBufferSource buf, int light) {
        int shown = 0;
        for (int i = 0; i < CounterBlockEntity.SLOTS && shown < 4; i++) {
            ItemStack s = be.getItem(i);
            if (s.isEmpty()) continue;
            pose.pushPose();
            double x = 0.3 + (shown % 2) * 0.4, z = 0.3 + (shown / 2) * 0.4;
            pose.translate(x, 15.05 / 16.0, z);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.mulPose(Axis.ZP.rotationDegrees(shown * 37 % 360));
            pose.scale(0.34f, 0.34f, 0.34f);
            items.renderStatic(s, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buf, be.getLevel(), (int) be.getBlockPos().asLong() + i);
            pose.popPose();
            shown++;
        }
    }

    @SuppressWarnings("unused")
    private static Minecraft mc() { return Minecraft.getInstance(); }
}
