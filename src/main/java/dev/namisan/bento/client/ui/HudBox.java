package dev.namisan.bento.client.ui;

import dev.namisan.bento.ClientConfig;
import net.minecraft.client.gui.GuiGraphics;

/** Shared geometry for the editor and the live overlays. */
record HudBox(int x,int y,int w,int h,float scale) {
    static final int PAD=6;
    static HudBox place(GuiGraphics g,boolean card,int width,int height) {
        int sw=g.guiWidth(),sh=g.guiHeight();
        float requested=(card ? ClientConfig.CARD_SCALE : ClientConfig.HUD_SCALE).get().floatValue();
        float scale=Math.min(requested,Math.min((sw-2f*PAD)/width,(sh-2f*PAD)/height));
        int w=(int)Math.ceil(width*scale),h=(int)Math.ceil(height*scale);
        int dx=sw-w-2*PAD,dy=sh-h-2*PAD;
        int x=Math.round(dx*(card ? ClientConfig.CARD_X : ClientConfig.HUD_X).get()/100f);
        int y=Math.round(dy*(card ? ClientConfig.CARD_Y : ClientConfig.HUD_Y).get()/100f);
        if(!card && ClientConfig.CORNER.get()!=ClientConfig.Corner.CUSTOM) {
            var c=ClientConfig.CORNER.get();
            x=c==ClientConfig.Corner.TOP_RIGHT || c==ClientConfig.Corner.BOTTOM_RIGHT ? dx : 0;
            y=c==ClientConfig.Corner.BOTTOM_LEFT || c==ClientConfig.Corner.BOTTOM_RIGHT ? Math.max(0,dy-34) : 0;
        }
        return new HudBox(x+PAD,y+PAD,w,h,scale);
    }
    boolean hit(double mx,double my) { return mx>=x && my>=y && mx<x+w && my<y+h; }
    // In 1.21.1 scissor rectangles use screen coordinates, ignoring the pose.
    static void clip(GuiGraphics g,int x,int y,int right,int bottom) {
        var m=g.pose().last().pose();
        g.enableScissor(Math.round(m.m30()+x*m.m00()),Math.round(m.m31()+y*m.m11()),
            Math.round(m.m30()+right*m.m00()),Math.round(m.m31()+bottom*m.m11()));
    }
    void begin(GuiGraphics g,float slide,int z) {
        float travel=x+w/2>g.guiWidth()/2 ? g.guiWidth()-x : -x-w;
        float shift=slide>1 ? Math.signum(travel)*(1-slide)*35 : travel*(1-slide);
        g.pose().pushPose();
        g.pose().translate(x+shift,y,z);
        g.pose().scale(scale,scale,1);
    }
}
