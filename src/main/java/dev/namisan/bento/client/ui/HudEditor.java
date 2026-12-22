package dev.namisan.bento.client.ui;

import dev.namisan.bento.ClientConfig;
import dev.namisan.bento.client.ui.CozyButton.Style;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Uses the same client settings as MinecraftForge. Only write to disk on exit. */
public final class HudEditor extends Screen {
    private final Screen parent;
    private boolean card,top,moving;
    private double grabX,grabY;
    private int left,y;
    private HudBox stats,notice;

    public HudEditor(Screen parent) {
        super(Component.literal("Bento HUD layout"));
        this.parent=parent;
    }
    private void button(int x,int dy,int w,String label,Style style,Runnable action) {
        addRenderableWidget(new CozyButton(left+x,y+dy,w,17,Component.literal(label),style,action));
    }
    private void select(boolean next) {
        card=next;
        rebuildWidgets();
    }
    private boolean shown() {
        return (card ? ClientConfig.SHOW_CARDS : ClientConfig.SHOW_STATS).get();
    }
    @Override protected void init() {
        left=(width-304)/2;
        y=top ? 5 : height-75;
        button(7,6,75,"Shop panel",card ? Style.TAB : Style.GOLD,()->select(false));
        button(85,6,75,"Shift cards",card ? Style.GOLD : Style.TAB,()->select(true));
        button(163,6,74,ClientConfig.HUD.get()?"HUD on":"HUD off",ClientConfig.HUD.get()?Style.GREEN:Style.RED,
            ()->{ ClientConfig.HUD.set(!ClientConfig.HUD.get()); rebuildWidgets(); });
        button(240,6,57,top?"To foot":"To top",Style.STEEL,()->{ top=!top; rebuildWidgets(); });
        var size=card ? ClientConfig.CARD_SCALE : ClientConfig.HUD_SCALE;
        addRenderableWidget(new AbstractSliderButton(left+67,y+28,93,17,Component.empty(),(size.get()-.4)/1.1) {
            @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { UiPops.glide(); }
            @Override protected void updateMessage() { setMessage(Component.literal("Size "+Math.round(size.get()*100)+"%")); }
            @Override protected void applyValue() { size.set((40+Math.round(value*22)*5)/100.0); }
            @Override public void renderWidget(GuiGraphics g,int mx,int my,float pt) {
                int x=getX(),t=getY();
                Cozy.round(g,x-60,t,width+60,height,Cozy.CREAM);
                Cozy.text(g,font,"Size "+Math.round(size.get()*100)+"%",x-56,t+5,Cozy.TEXT);
                Cozy.round(g,x+4,t+7,width-8,3,Cozy.WOOD_LO);
                int thumb=x+(int)Math.round(value*(width-8));
                Cozy.round(g,thumb,t+2,8,13,isHoveredOrFocused()?Cozy.GOLD:Cozy.TEAL);
            }
        });
        button(163,28,48,shown()?"Shown":"Hidden",shown()?Style.GREEN:Style.RED,()->{
            (card ? ClientConfig.SHOW_CARDS : ClientConfig.SHOW_STATS).set(!shown());
            rebuildWidgets();
        });
        button(214,28,40,"Reset",Style.CREAM,()->{
            size.set(1.0);
            if(card) { ClientConfig.CARD_X.set(0); ClientConfig.CARD_Y.set(60); }
            else { ClientConfig.CORNER.set(ClientConfig.Corner.TOP_LEFT); ClientConfig.HUD_X.set(0); ClientConfig.HUD_Y.set(0); }
            (card ? ClientConfig.SHOW_CARDS : ClientConfig.SHOW_STATS).set(true);
            rebuildWidgets();
        });
        button(257,28,40,"Done",Style.GREEN,this::onClose);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt) {
        g.fill(0,0,width,height,0x660F0816);
        if(card) { stats=WaiterHud.preview(g); g.flush(); notice=ShiftCard.preview(g); }
        else { notice=ShiftCard.preview(g); g.flush(); stats=WaiterHud.preview(g); }
        HudBox active=card ? notice : stats;
        g.flush();
        g.pose().pushPose();
        g.pose().translate(0,0,550);
        boolean overlap=stats.x()<notice.x()+notice.w() && stats.x()+stats.w()>notice.x()
            && stats.y()<notice.y()+notice.h() && stats.y()+stats.h()>notice.y();
        g.renderOutline(active.x()-3,active.y()-3,active.w()+6,active.h()+6,overlap?Cozy.RED:Cozy.GOLD_HI);
        if(!moving) {
            g.pose().translate(0,0,10);
            Cozy.wood(g,left,y,304,70);
            for(var widget:renderables) widget.render(g,mx,my,pt);
            String tip=!ClientConfig.HUD.get()?"Preview only. The HUD is switched off."
                : !shown()?"Preview only. This panel is hidden in game."
                : overlap?"Panels overlap. Drag one to a clear spot."
                :"Drag either preview to move it. Changes save on exit.";
            Cozy.center(g,font,tip,left+152,y+53,Cozy.TEXT_LIGHT);
        }
        g.pose().popPose();
    }
    @Override public boolean mouseClicked(double mx,double my,int key) {
        if(key!=0 || (mx>=left && mx<left+304 && my>=y && my<y+70))
            return super.mouseClicked(mx,my,key);
        if(stats==null || notice==null) return false;
        boolean a=stats.hit(mx,my),b=notice.hit(mx,my);
        if(!a && !b) return false;
        select(b && (!a || card));
        HudBox box=card ? notice : stats;
        grabX=mx-box.x(); grabY=my-box.y(); moving=true;
        return true;
    }
    private static int percent(double offset,int space) {
        return (int)net.minecraft.util.Mth.clamp(Math.round(100*(offset-HudBox.PAD)/Math.max(1,space-2*HudBox.PAD)),0,100);
    }
    @Override public boolean mouseDragged(double mx,double my,int key,double dx,double dy) {
        if(!moving) return super.mouseDragged(mx,my,key,dx,dy);
        HudBox box=card ? notice : stats;
        if(!card) ClientConfig.CORNER.set(ClientConfig.Corner.CUSTOM);
        (card ? ClientConfig.CARD_X : ClientConfig.HUD_X).set(percent(mx-grabX,width-box.w()));
        (card ? ClientConfig.CARD_Y : ClientConfig.HUD_Y).set(percent(my-grabY,height-box.h()));
        return true;
    }
    @Override public boolean mouseReleased(double mx,double my,int key) {
        if(moving) { UiPops.glide(); moving=false; return true; }
        return super.mouseReleased(mx,my,key);
    }
    @Override public void removed() { ClientConfig.SPEC.save(); }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
