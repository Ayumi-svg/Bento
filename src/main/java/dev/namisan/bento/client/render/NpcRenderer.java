package dev.namisan.bento.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.namisan.bento.Bento;
import dev.namisan.bento.ClientConfig;
import dev.namisan.bento.client.Wardrobe;
import dev.namisan.bento.client.BentoClient;
import dev.namisan.bento.entity.BentoNpc;
import dev.namisan.bento.entity.CustomerEntity;
import dev.namisan.bento.entity.StaffEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class NpcRenderer<T extends BentoNpc> extends MobRenderer<T, NpcModel<T>> {
    private static final ResourceLocation BASE = ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");
    private static final ResourceLocation EMOTES = Bento.id("textures/entity/emotes.png");
    private final StaffExtrasModel extras;
    private final net.minecraft.client.renderer.entity.ItemRenderer itemRenderer;

    public NpcRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new NpcModel<>(ctx.bakeLayer(BentoClient.NPC_LAYER)), 0.5f);
        extras = new StaffExtrasModel(ctx.bakeLayer(BentoClient.EXTRAS_LAYER));
        itemRenderer = ctx.getItemRenderer();
        addLayer(new Clothes(this));
        addLayer(new Extras(this));
        addLayer(new CrossedArmsItemLayer<>(this, ctx.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(T e) { return BASE; }

    @Override
    protected void scale(T e, PoseStack pose, float pt) {
        pose.scale(0.9375f, 0.9375f, 0.9375f);
        if (e instanceof CustomerEntity c && (c.emote() == CustomerEntity.LOVE || c.emote() == CustomerEntity.HAPPY)) {
            // big happy squash-and-stretch right when the feeling lands
            float t = (c.emoteAge() + pt) / 12f;
            if (t >= 0 && t < 1) {
                float k = (float) Math.sin(t * Math.PI * 2) * (1 - t);
                float sy = 1 - 0.22f * k, sxz = 1 + 0.14f * k;
                pose.scale(sxz, sy, sxz);
            }
        }
    }

    @Override
    public void render(T e, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        if (e instanceof CustomerEntity guest && guest.exitAge()>=0) {
            float t = Math.min(1,(guest.exitAge()+pt)/14f);
            if (t>=1) return;
            float lift = guest.emote()==CustomerEntity.ANGRY ? 0.19f : guest.emote()==CustomerEntity.LOVE ? 0.68f : 0.44f;
            float squash = (float)Math.sin(Math.PI*Math.min(1,t*4));
            float shrink = 1-(float)Math.pow(Math.max(0,(t-0.42f)/0.58f),2);
            pose.pushPose();
            pose.translate(0,lift*Math.sin(Math.PI*Math.max(0,(t-0.2)/0.8)),0);
            pose.scale(shrink*(1+0.18f*squash),shrink*(1-0.24f*squash),shrink*(1+0.18f*squash));
            super.render(e,yaw,pt,pose,buf,light);
            pose.popPose();
            return;
        }
        super.render(e, yaw, pt, pose, buf, light);
        if (e instanceof StaffEntity s) speech(s,s.speech(),s.speechAge()+pt,0.83,pose,buf);
        if (e instanceof CustomerEntity c) { bubble(c, pt, pose, buf, light); emote(c, pt, pose, buf);
            double height = 0.48 + (c.order().isEmpty()?0:0.56) + (c.critic()?0.4:0)
                + (c.emote()>0 && c.emoteAge()<61 ? 0.66:0);
            speech(c,c.speech(),c.speechAge()+pt,height,pose,buf);
        }
    }

    private void speech(BentoNpc s, String line, float age, double height, PoseStack pose, MultiBufferSource buf) {

        if (age<=0 || age>=BentoNpc.SPEECH_TICKS || line.isEmpty() || s.isInvisible() || (s instanceof StaffEntity worker && worker.onBreak()) ||
            net.minecraft.client.Minecraft.getInstance().options.hideGui ||
            entityRenderDispatcher.distanceToSqr(s)>196) return;
        float pop = age<6 ? Cozy_easeOutBack(age/6) : Math.min(1,(BentoNpc.SPEECH_TICKS-age)/7);

        int w = getFont().width(line);
        String top = "";
        // Grow up from the tail, leaving the order and emotion icons clear.
        if (w>100) {
            int split = -1;
            for (int i=line.indexOf(' '); i>0; i=line.indexOf(' ',i+1)) {
                int width = Math.max(getFont().width(line.substring(0,i)),getFont().width(line.substring(i+1)));
                if (width<w) { split=i; w=width; }
            }
            if (split>0) {
                top = line.substring(0,split);
                line = line.substring(split+1);
            }
        }
        int extra = top.isEmpty() ? 0 : 10;
        int r = (w+1)/2+6;
        pose.pushPose();
        pose.translate(0,s.getBbHeight()+height+0.03*Math.sin(age*0.14),0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        float scale = Math.min(0.021f,2.35f/(2*r))*pop;
        pose.scale(scale,-scale,scale);
        var m = pose.last().pose();
        var v = buf.getBuffer(RenderType.textBackground());
        for (int i=0;i<2;i++) {
            int c = i==0 ? 0xFF502F24 : 0xFFFFF3D9;
            float z = i*0.12f;
            box(v,m,-r+i,-6-extra,r-i,6,z,c);
            box(v,m,-r+2,-8+i-extra,r-2,-6-extra,z,c);
            box(v,m,-r+2,6,r-2,8-i,z,c);
            for (int j=0;j<4-i;j++) box(v,m,-4+j+i,8-i+j,4-j-i,9-i+j,z,c);
        }
        pose.translate(0,0,0.5);
        if (!top.isEmpty()) getFont().drawInBatch(top,-getFont().width(top)/2f,-14,0xFF502F24,false,
            pose.last().pose(),buf,net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,0xF000F0);
        getFont().drawInBatch(line,-getFont().width(line)/2f,-4,0xFF502F24,false,pose.last().pose(),buf,
            net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,0xF000F0);
        pose.popPose();
    }

    private static void box(com.mojang.blaze3d.vertex.VertexConsumer v,org.joml.Matrix4f m,
                            int x,int y,int r,int b,float z,int color) {
        v.addVertex(m,x,y,z).setColor(color).setLight(0xF000F0);
        v.addVertex(m,x,b,z).setColor(color).setLight(0xF000F0);
        v.addVertex(m,r,b,z).setColor(color).setLight(0xF000F0);
        v.addVertex(m,r,y,z).setColor(color).setLight(0xF000F0);
    }

    /** Emotion bubble: pops in with an overshoot, holds, then shrinks away (about 3 seconds). */
    private void emote(CustomerEntity c, float pt, PoseStack pose, MultiBufferSource buf) {
        int id = c.emote();
        float age = c.emoteAge() + pt;
        if (id <= 0 || age < 0 || age > 60) return;
        float s;
        if (age < 7) s = Cozy_easeOutBack(age / 7f);
        else if (age > 52) s = 1 - (age - 52) / 8f;
        else s = 1;
        if (s <= 0) return;
        pose.pushPose();
        float lift = Math.min(1f, age / 10f) * 0.15f;
        pose.translate(0, c.getBbHeight() + 0.5 + (c.critic()?0.35:0) + lift + (c.order().isEmpty() ? 0 : 0.55), 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        float size = 0.55f * s;
        pose.scale(-size, -size, size);
        var last = pose.last();
        var vc = buf.getBuffer(RenderType.entityCutoutNoCull(EMOTES));
        float u0 = (id - 1) / 5f, u1 = id / 5f;
        int light = 0xF000F0;
        vc.addVertex(last, -0.5f, -0.5f, 0).setColor(-1).setUv(u0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
        vc.addVertex(last, -0.5f, 0.5f, 0).setColor(-1).setUv(u0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
        vc.addVertex(last, 0.5f, 0.5f, 0).setColor(-1).setUv(u1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
        vc.addVertex(last, 0.5f, -0.5f, 0).setColor(-1).setUv(u1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
        pose.popPose();
    }

    private static float Cozy_easeOutBack(float t) {
        float c1 = 2.2f, c3 = c1 + 1;
        return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
    }

    /** Order bubble over a waiting diner: the dish they want, popping in when they order. */
    private void bubble(CustomerEntity c, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        ItemStack order = c.order();
        if (c.critic()) {
            pose.pushPose();
            pose.translate(0, c.getBbHeight() + (order.isEmpty() ? 0.45 : 1.05), 0);
            pose.mulPose(entityRenderDispatcher.cameraOrientation());
            pose.scale(0.3f, 0.3f, 0.3f);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            itemRenderer.renderStatic(new ItemStack(net.minecraft.world.item.Items.NETHER_STAR), ItemDisplayContext.FIXED, 0xF000F0, OverlayTexture.NO_OVERLAY, pose, buf, c.level(), c.getId() + 1);
            pose.popPose();
        }
        if (order.isEmpty()) return;
        pose.pushPose();
        pose.translate(0, c.getBbHeight() + 0.55, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        float s = 0.45f;
        if (c.mood() == 1) s *= 1f + 0.06f * (float) Math.sin((c.tickCount + pt) * 0.5f);
        pose.scale(s, s, s);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        itemRenderer.renderStatic(order, ItemDisplayContext.FIXED, 0xF000F0, OverlayTexture.NO_OVERLAY, pose, buf, c.level(), c.getId());
        pose.popPose();
    }

    /** Biome robe for customers plus an outfit overlay; full uniforms for staff. */
    private class Clothes extends RenderLayer<T, NpcModel<T>> {
        Clothes(NpcRenderer<T> parent) { super(parent); }

        @Override
        public void render(PoseStack pose, MultiBufferSource buf, int light, T e, float limb, float limbAmt, float pt, float age, float yaw, float pitch) {
            if (e.isInvisible()) return;
            if (e instanceof StaffEntity s) {
                renderColoredCutoutModel(getParentModel(), s.role() == StaffEntity.Role.CASHIER ? Wardrobe.staff(ClientConfig.CASHIER.get()).cashier() : Wardrobe.staff(ClientConfig.WAITER.get()).waiter(), pose, buf, light, e, -1);
            } else {
                renderColoredCutoutModel(getParentModel(), Wardrobe.customer(ClientConfig.VILLAGE.get(), e.look()), pose, buf, light, e, -1);
            }
        }
    }

    private class Extras extends RenderLayer<T, NpcModel<T>> {
        Extras(NpcRenderer<T> parent) { super(parent); }

        @Override
        public void render(PoseStack pose, MultiBufferSource buf, int light, T e, float limb, float limbAmt, float pt, float age, float yaw, float pitch) {
            if (!(e instanceof StaffEntity s) || e.isInvisible()) return;
            var uniform = s.role() == StaffEntity.Role.CASHIER ? ClientConfig.CASHIER.get() : ClientConfig.WAITER.get();
            var vc = buf.getBuffer(RenderType.entityCutoutNoCull(Wardrobe.staff(uniform).extras()));
            int overlay = getOverlayCoords(e, 0);
            pose.pushPose();
            if (s.role() == StaffEntity.Role.CASHIER) {
                getParentModel().getHead().translateAndRotate(pose);
                extras.cap.render(pose, vc, light, overlay);
            } else {
                getParentModel().body().translateAndRotate(pose);
                extras.bowtie.render(pose, vc, light, overlay);
            }
            pose.popPose();
        }
    }
}
