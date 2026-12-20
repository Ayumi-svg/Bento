package dev.namisan.bento.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.namisan.bento.block.MenuBoardBlock;
import dev.namisan.bento.block.MenuBoardBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;

/** Chalk-board menu: MENU title, then nine dishes per page with their prices. */
public class MenuBoardRenderer implements BlockEntityRenderer<MenuBoardBlockEntity> {
    private final ItemRenderer items;
    private final Font font;

    public MenuBoardRenderer(BlockEntityRendererProvider.Context ctx) {
        items = ctx.getItemRenderer();
        font = ctx.getFont();
    }

    @Override
    public void render(MenuBoardBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        Direction f = be.getBlockState().getValue(MenuBoardBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-f.toYRot() + 180));
        pose.translate(0, 0, (13.5 / 16.0 - 0.5) - 0.004); // the chalk-board surface (board hangs on the back edge of the block)
        var view = be.spread();
        var menu = view.entries();
        int half=(menu.size()+1)/2;
        if(view.wide()) menu=view.right()?menu.subList(half,menu.size()):menu.subList(0,half);
        String title = view.wide() ? (view.right() ? "MENU  II" : "MENU  I") : "MENU";

        text(pose,buf,title,0,13.15f/16,0xF2D27A,light,Math.min(0.009f,0.77f/font.width(title)));
        if (menu.size()==0) text(pose,buf,view.entries().isEmpty() ? "Choose dishes" : "Bon appétit!",0,8.5f/16,0xBFD8CC,light,0.0075f);
        boolean large = view.wide() && menu.size()<=6;
        int cols = large ? 2 : 3;
        for (int i=0; i<menu.size(); i++) {
            var e = menu.get(i);
            float cx = ((cols-1)*0.5f-i%cols)*(large ? 0.423f : 0.285f);
            float cy = (10.65f-i/cols*3.04f)/16;
            pose.pushPose();
            pose.translate(cx+(large ? 0.097f : 0.062f),cy,-0.018);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            float size = large ? 0.176f : 0.146f;
            pose.scale(size,size,0.012f);
            items.renderStatic(e.item(), ItemDisplayContext.GUI, light, OverlayTexture.NO_OVERLAY, pose, buf, be.getLevel(), i);
            pose.popPose();
            String price = e.price()+"◆";
            float scale = Math.min(large ? 0.010f : 0.0079f,(large ? 0.18f : 0.125f)/font.width(price));
            text(pose,buf,price,cx-(large ? 0.095f : 0.073f),cy,0xC1FFCE,light,scale);
        }
        pose.popPose();
    }

    private void text(PoseStack pose, MultiBufferSource buf, String s, float x, float y, int color, int light, float scale) {
        pose.pushPose();
        pose.translate(x, y, -0.012);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(scale, -scale, scale);
        float w = font.width(s);
        font.drawInBatch(s, -w / 2f, -4, color, false, pose.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }
}
