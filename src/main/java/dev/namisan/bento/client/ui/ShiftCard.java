package dev.namisan.bento.client.ui;

import com.mojang.math.Axis;
import dev.namisan.bento.ClientConfig;
import dev.namisan.bento.client.BentoClient;
import dev.namisan.bento.client.Wardrobe;
import dev.namisan.bento.client.render.StaffExtrasModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

/** Only one short-lived message. A shop change or a change of shift cancels it. */
final class ShiftCard {
    private static CompoundTag note;
    private record Pending(CompoundTag message,long received) {}
    private static final java.util.Deque<Pending> pending=new java.util.ArrayDeque<>();
    private static UUID shop;
    private static long start;
    private static ModelPart body;
    private static StaffExtrasModel extras;

    static void reset() { note=null; pending.clear(); shop=null; body=null; extras=null; }
    static void accept(CompoundTag data,long now) {
        if (!ClientConfig.SHOW_CARDS.get() || !ClientConfig.HUD.get()) { pending.clear(); note=null; return; }
        if (!data.hasUUID("ShopId")) return;
        UUID next=data.getUUID("ShopId");
        if(!next.equals(shop)) { pending.clear(); note=null; }
        if(note!=null && note.getBoolean("Arrival")!=data.getBoolean("Trading")) note=null;
        pending.removeIf(p -> p.message.getBoolean("Arrival")!=data.getBoolean("Trading") || now-p.received>20000);
        shop=next;
        if(data.contains("ShiftCard") && ClientConfig.HUD.get()) {
            if(pending.size()<7) pending.addLast(new Pending(data.getCompound("ShiftCard"),now));
        }
    }

    static boolean busy() { return note!=null || !pending.isEmpty(); }

    static void render(GuiGraphics g,long now,BlockPos pos) {
        var mc=Minecraft.getInstance();
        if(mc.player==null || pos==null) return;
        if(note==null && !pending.isEmpty()) {
            Pending p=pending.removeFirst();
            if(now-p.received>20000) return;
            note=p.message;
            start=now+350;
        }
        if(note==null) return;
        long age=now-start;
        if(age>=4350 || mc.player.distanceToSqr(pos.getCenter())>=24*24 || !ClientConfig.HUD.get()) { note=null; return; }
        if(age<0 || mc.screen!=null) return;
        draw(g,note,age);
    }

    static HudBox preview(GuiGraphics g) {
        var sample=new CompoundTag();
        sample.putString("Name","Maya");
        sample.putBoolean("Night",true);
        sample.putInt("Variant",1);
        return draw(g,sample,1100);
    }

    private static HudBox draw(GuiGraphics g,CompoundTag note,long age) {
        var mc=Minecraft.getInstance();
        boolean arrive=note.getBoolean("Arrival"), night=note.getBoolean("Night"), cashier=note.getInt("Role")==0;
        int variant=note.getInt("Variant");
        String line = arrive ? switch(variant) {
            case 0 -> night ? "Lanterns lit! I'm here." : "Morning! I'm here.";
            case 1 -> cashier ? "Ready at the till!" : "Apron on. Let's go!";
            default -> night ? "Night crew, reporting!" : "Ready for my shift!";
        } : switch(variant) {
            case 0 -> "I'm heading home. Bye!";
            case 1 -> cashier ? "Till's all yours, boss!" : "Time to hang my apron.";
            default -> night ? "Sweet dreams, boss!" : "See you next shift!";
        };
        var font=mc.font;
        int w=191,h=54;
        HudBox box=HudBox.place(g,true,w,h);
        float slide=age<330 ? Cozy.easeOutBack(age/330f) : Math.min(1,(4350-age)/290f);
        int x=0,y=0;
        int accent=night ? Cozy.TEAL : Cozy.WOOD_DEEP;
        box.begin(g,slide,260);
        Cozy.round(g,x+1,y+3,w,h,0x55000000);
        Cozy.wood(g,x,y,w,h);
        Cozy.round(g,x+3,y+3,w-6,h-6,Cozy.CREAM_HI);
        Cozy.round(g,x+4,y+4,42,46,night ? Cozy.STEEL : Cozy.GOLD_HI);
        Cozy.round(g,x+49,y+5,w-54,14,accent);
        String name=font.plainSubstrByWidth(note.getString("Name"),71);
        Cozy.title(g,font,name,x+54,y+8);
        String role=cashier ? "Cashier" : "Waiter";
        Cozy.text(g,font,role,x+w-10-font.width(role),y+8,Cozy.GOLD_HI);
        Cozy.star(g,x+53,y+23,true);
        Cozy.text(g,font,arrive ? "Clocking in" : "Heading home",x+64,y+23,Cozy.TEAL);
        Cozy.text(g,font,font.plainSubstrByWidth(line,w-59),x+53,y+36,Cozy.TEXT);
        g.fill(x+51,y+48,x+51+Math.round((w-59)*(1-age/4350f)),y+49,Cozy.GOLD);
        portrait(g,x+4,y+4,cashier,age);
        g.pose().popPose();
        return box;
    }

    private static void portrait(GuiGraphics g,int x,int y,boolean cashier,long age) {
        var mc=Minecraft.getInstance();
        if(body==null) {
            body=mc.getEntityModels().bakeLayer(BentoClient.NPC_LAYER);
            extras=new StaffExtrasModel(mc.getEntityModels().bakeLayer(BentoClient.EXTRAS_LAYER));
        }
        var outfit=Wardrobe.staff(cashier ? ClientConfig.CASHIER.get() : ClientConfig.WAITER.get());
        g.flush();
        HudBox.clip(g,x,y,x+42,y+46);
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x+21,y+28+Math.sin(age/230.0),55);
        pose.scale(32,32,-32);
        pose.mulPose(Axis.XP.rotationDegrees(7));
        pose.mulPose(Axis.YP.rotationDegrees(-24));
        layer(g,body,ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png"));
        layer(g,body,cashier ? outfit.cashier() : outfit.waiter());
        layer(g,cashier ? extras.cap : extras.bowtie,outfit.extras());
        pose.popPose();
        g.flush();
        g.disableScissor();
    }
    private static void layer(GuiGraphics g,ModelPart model,ResourceLocation texture) {
        model.render(g.pose(),g.bufferSource().getBuffer(RenderType.entityCutoutNoCull(texture)),0xf000f0,OverlayTexture.NO_OVERLAY);
    }
}
