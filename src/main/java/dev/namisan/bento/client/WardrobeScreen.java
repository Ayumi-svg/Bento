package dev.namisan.bento.client;

import com.mojang.math.Axis;
import dev.namisan.bento.ClientConfig;
import dev.namisan.bento.ClientConfig.Uniform;
import dev.namisan.bento.client.render.StaffExtrasModel;
import net.minecraft.client.gui.GuiGraphics;
import dev.namisan.bento.client.ui.Cozy;
import dev.namisan.bento.client.ui.CozyButton;
import dev.namisan.bento.client.ui.CozyButton.Style;
import dev.namisan.bento.BentoRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.Util;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModContainer;

public final class WardrobeScreen extends Screen {
    private static final String[] GUESTS = {"Grower","Pie baker","Dockhand","Bookworm","Mountaineer","Florist","Forager","Silk trader","Food critic"};
    private final Screen parent;
    private final ModContainer mod;
    private Uniform waiter = ClientConfig.WAITER.get(), cashier = ClientConfig.CASHIER.get();
    private boolean village = ClientConfig.VILLAGE.get();
    private int guest, x, y;
    private ModelPart body;
    private StaffExtrasModel extras;

    public WardrobeScreen(Screen parent, ModContainer mod) {
        super(Component.literal("Bento Wardrobe"));
        this.parent = parent;
        this.mod = mod;
    }

    private static Component name(Uniform u) {
        return Component.literal(switch(u) {
            case BERRY -> "Berry Café";
            case MARKET -> "Old Town";
            case CLASSIC -> "Classic";
        });
    }
    private Uniform next(Uniform u) {
        return Uniform.values()[(u.ordinal()+1)%Uniform.values().length];
    }
    private Component guests() { return Component.literal(village ? "Village" : "Classic"); }
    private long openedAt;
    private CozyButton[] choices;
    private CozyButton button(int left, int top, int w, Component label, Style style, Runnable action) {
        return addRenderableWidget(new CozyButton(x+left, y+top, w, 19, label, style, action));
    }

    @Override protected void init() {
        x = (width-304)/2;
        y = (height-218)/2;
        openedAt = Util.getMillis();
        body = minecraft.getEntityModels().bakeLayer(BentoClient.NPC_LAYER);
        extras = new StaffExtrasModel(minecraft.getEntityModels().bakeLayer(BentoClient.EXTRAS_LAYER));
        var first = button(13,153,88,name(waiter),Style.WOOD, () -> waiter=next(waiter));
        var second = button(108,153,88,name(cashier),Style.WOOD, () -> cashier=next(cashier));
        var third = button(203,153,88,guests(),Style.WOOD, () -> village=!village);
        choices = new CozyButton[]{first, second, third};
        button(206,90,16,Component.literal("<"),Style.CREAM, () -> guest=(guest+8)%9);
        button(272,90,16,Component.literal(">"),Style.CREAM, () -> guest=(guest+1)%9);
        button(13,188,42,Component.literal("HUD"),Style.STEEL,
            () -> minecraft.setScreen(new dev.namisan.bento.client.ui.HudEditor(this)));
        button(58,188,43,Component.literal("SFX"),Style.STEEL,
            () -> minecraft.setScreen(new dev.namisan.bento.client.ui.SoundScreen(this)));
        button(108,188,88,Component.literal("Cancel"),Style.CREAM, this::onClose);
        button(203,188,88,Component.literal("Save"),Style.GREEN, () -> {
            ClientConfig.WAITER.set(waiter);
            ClientConfig.CASHIER.set(cashier);
            ClientConfig.VILLAGE.set(village);
            ClientConfig.SPEC.save();
            onClose();
        });
    }
    @Override public void onClose() { minecraft.setScreen(parent); }

    private void layer(GuiGraphics g, ModelPart part, ResourceLocation tex) {
        part.render(g.pose(),g.bufferSource().getBuffer(RenderType.entityCutoutNoCull(tex)),
            0xf000f0,OverlayTexture.NO_OVERLAY);
    }
    private void preview(GuiGraphics g, int center, ResourceLocation outfit, Uniform uniform, boolean cap) {
        g.flush();
        var pose=g.pose();
        pose.pushPose();
        com.mojang.blaze3d.systems.RenderSystem.setShaderLights(
                new org.joml.Vector3f(-.45f,-.72f,.68f).normalize(),
                new org.joml.Vector3f(.55f,-.24f,.44f).normalize());
        try {
            pose.translate(x+center,y+80,90);
            pose.scale(31,31,-31);
            pose.mulPose(Axis.XP.rotationDegrees(9));
            pose.mulPose(Axis.YP.rotationDegrees(20));
            layer(g,body,new ResourceLocation("textures/entity/villager/villager.png"));
            layer(g,body,outfit);
            if (uniform!=null) layer(g,cap ? extras.cap : extras.bowtie,Wardrobe.staff(uniform).extras());
            g.flush();
        } finally {
            pose.popPose();
            com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
        }
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt) {
        renderBackground(g);
        g.pose().pushPose();
        Cozy.popIn(g,openedAt,x+152,y+109);
        Cozy.wood(g,x,y,304,218);
        g.renderItem(new ItemStack(BentoRegistry.REGISTER.get()),x+10,y+9);
        Cozy.title(g,font,"Bento Wardrobe",x+30,y+7);
        Cozy.text(g,font,"Only you see these changes.",x+30,y+18,Cozy.CREAM_LO);
        Cozy.card(g,x+7,y+33,290,147);
        choices[0].setMessage(name(waiter));
        choices[1].setMessage(name(cashier));
        choices[2].setMessage(guests());
        for (int i=0;i<3;i++) {
            int c=x+57+95*i;
            Cozy.well(g,c-44,y+39,88,110,Cozy.CREAM_LO);
            Cozy.center(g,font,i==0?"Waiter":i==1?"Cashier":"Customers",c,y+45,Cozy.TEXT);
            Cozy.round(g,c-14,y+124,28,5,Cozy.darken(Cozy.CREAM_LO,0.15f));
            String caption = i==0 ? "Bow tie" : i==1 ? "Visor" : village ? GUESTS[guest] : "Look "+(guest+1);
            Cozy.center(g,font,caption,c,y+135,Cozy.TEXT_SOFT);
        }
        preview(g,57,Wardrobe.staff(waiter).waiter(),waiter,false);
        preview(g,152,Wardrobe.staff(cashier).cashier(),cashier,true);
        preview(g,247,Wardrobe.customer(village,guest),null,false);
        for (var widget:renderables) widget.render(g,mx,my,pt);
        g.pose().popPose();
    }
}
