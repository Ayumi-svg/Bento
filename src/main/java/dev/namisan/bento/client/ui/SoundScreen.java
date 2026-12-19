package dev.namisan.bento.client.ui;

import dev.namisan.bento.ClientConfig;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class SoundScreen extends Screen {
    private final Screen parent;
    private int x,y;
    private long lastPreview=-1000;
    public SoundScreen(Screen parent) {
        super(Component.literal("Bento sounds"));
        this.parent=parent;
    }
    private void slider(int top,boolean star,ModConfigSpec.DoubleValue setting) {
        addRenderableWidget(new AbstractSliderButton(x+17,y+top,216,15,Component.empty(),setting.get()/2) {
            { updateMessage(); }
            @Override protected void updateMessage() {
                setMessage(Component.literal((star?"Star pops ":"Keyboard ")+Math.round(value*200)+"%"));
            }
            @Override protected void applyValue() {
                setting.set(Math.round(value*40)/20.0);
                if(Util.getMillis()-lastPreview>180) {
                    if(star) UiPops.star(2); else UiPops.press();
                    lastPreview=Util.getMillis();
                }
            }
            @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) {
                if(star) UiPops.star(2); else UiPops.press();
            }
            @Override public void renderWidget(GuiGraphics g,int mx,int my,float pt) {
                int l=getX(),t=getY(),fill=(int)Math.round((width-8)*setting.get()/2);
                Cozy.round(g,l,t+5,width,5,Cozy.CREAM_LO);
                if(fill>0) g.fill(l+2,t+5,l+4+fill,t+10,star?Cozy.GOLD:Cozy.TEAL);
                g.fill(l+width/2,t+3,l+width/2+1,t+12,Cozy.WOOD_LO);
                Cozy.round(g,l+fill,t+1,8,13,Cozy.OUT);
                Cozy.round(g,l+fill+1,t+2,6,11,isHoveredOrFocused()?Cozy.GOLD_HI:Cozy.WOOD_HI);
            }
        });
    }
    @Override protected void init() {
        x=(width-250)/2; y=(height-172)/2;
        slider(55,false,ClientConfig.POP_VOLUME);
        slider(99,true,ClientConfig.STAR_VOLUME);
        addRenderableWidget(new CozyButton(x+11,y+143,71,19,Component.literal("Reset"),CozyButton.Style.CREAM,()->{
            ClientConfig.POP_VOLUME.set(1d);ClientConfig.STAR_VOLUME.set(1d);rebuildWidgets();
        }));
        addRenderableWidget(new CozyButton(x+87,y+143,76,19,Component.literal("Preview"),CozyButton.Style.GOLD,
            ()->UiPops.star(2)) {
            @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) {}
        });
        addRenderableWidget(new CozyButton(x+168,y+143,71,19,Component.literal("Done"),CozyButton.Style.GREEN,this::onClose));
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt) {
        renderTransparentBackground(g);
        Cozy.wood(g,x,y,250,172);
        g.renderItem(new ItemStack(Items.NOTE_BLOCK),x+11,y+7);
        Cozy.title(g,font,"Bento sounds",x+32,y+11);
        for(int i=0;i<2;i++) {
            int top=y+31+i*44;
            Cozy.card(g,x+10,top,230,41);
            if(i==1) Cozy.star(g,x+20,top+9,true); else Cozy.gem(g,x+21,top+10);
            Cozy.text(g,font,i==0?"Keyboard clicks":"Report star pops",x+33,top+8,Cozy.TEXT);
            String pct=Math.round(100*(i==0?ClientConfig.POP_VOLUME:ClientConfig.STAR_VOLUME).get())+"%";
            Cozy.text(g,font,pct,x+229-font.width(pct),top+8,Cozy.TEAL);
        }
        Cozy.center(g,font,"0% mute    •    100% normal    •    200% max",x+125,y+124,Cozy.CREAM);
        for(var widget:renderables) widget.render(g,mx,my,pt);
    }
    @Override public void removed(){ ClientConfig.SPEC.save(); }
    @Override public void onClose(){minecraft.setScreen(parent);}
}
