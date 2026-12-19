package dev.namisan.bento.client.ui;

import dev.namisan.bento.ClientConfig;
import dev.namisan.bento.client.BentoClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A transient shortcut to the same immutable snapshot as the chat link. */
final class ReportCard {
    private static final int DURATION=12000;
    private static final ItemStack BOOK=new ItemStack(Items.WRITABLE_BOOK);
    private record Summary(int id,String name,int stars,long net,boolean partial,boolean interrupted) {}
    private static Summary active;
    private static long age,last;
    private static boolean visible;

    static boolean realNotice() { return active!=null && active.id()!=0; }
    static void clear() { active=null; age=last=0; visible=false; }
    static void dismiss(int id) { if(active!=null && active.id()==id) clear(); }
    static void show(int id,ListTag pages) {
        clear();
        if(!ClientConfig.HUD.get() || !ClientConfig.SHOW_CARDS.get()) return;
        var first=pages.getCompound(0);
        boolean single=pages.size()==1, partial=false, interrupted=false;
        long net=0;
        for(int i=0;i<pages.size();i++) {
            var day=pages.getCompound(i);
            net+=day.getLong("Net");
            partial|=day.getBoolean("Partial");
            interrupted|=day.getBoolean("Interrupted");
        }
        active=new Summary(id,single?first.getString("Name"):pages.size()+" shops",
            single?first.getInt("Stars"):0,net,partial,interrupted);
    }

    static void tick(Minecraft mc) {
        if(active!=null && (!ClientConfig.MORNING.get() || !ClientConfig.HUD.get()
            || !ClientConfig.SHOW_CARDS.get() || mc.player==null || !mc.player.isAlive())) clear();
        if(mc.screen!=null || mc.options.hideGui) { last=0; visible=false; }
        while(BentoClient.REPORT.consumeClick()) {
            if(visible && active!=null) {
                if(active.id()==0) ReportScreen.openSample();
                else ReportScreen.openNotice(active.id());
            }
        }
    }

    private static String fit(Font font,String s,int width) {
        return font.width(s)<=width?s:font.plainSubstrByWidth(s,width-font.width("..."))+"...";
    }

    static void render(GuiGraphics g,long now,boolean staffBusy) {
        if(active==null) return;
        if(staffBusy) { last=0; visible=false; return; }
        if(last!=0) age+=Math.max(0,now-last);
        last=now;
        if(age>=DURATION) { clear(); return; }
        visible=true;
        float slide=age<350?Cozy.easeOutBack(age/350f):Math.min(1f,(DURATION-age)/300f);
        var f=Minecraft.getInstance().font;
        var box=HudBox.place(g,true,191,54);
        box.begin(g,slide,260);
        Cozy.wood(g,0,0,191,54);
        Cozy.round(g,3,3,185,48,Cozy.CREAM);
        Cozy.round(g,5,5,181,15,Cozy.TEAL);
        Cozy.text(g,f,active.id()==0?"Report preview":active.interrupted()?"Recorded totals":"Daily report",10,9,Cozy.CREAM_HI);
        // Align the last star and shortcut with the same inset from the teal header.
        int right=182;
        if(active.stars()>0) Cozy.stars(g,right-(4*9+7),9,active.stars());
        g.renderItem(BOOK,9,26);
        Cozy.text(g,f,fit(f,active.name(),149),30,24,Cozy.TEXT);
        String amount=active.partial()?"Partial": "Net "+(active.net()>0?"+":"")+active.net();
        Cozy.gem(g,31,38);
        var key=BentoClient.REPORT;
        String binding=key.getTranslatedKeyMessage().getString();
        String hint="Press "+binding+" to open";
        // Preserve the entire key name when the full instruction would crowd the total.
        if(f.width(hint)>94) hint="Press "+binding;
        if(key.isUnbound() || f.width(hint)>94) hint=active.id()==0?"Preview":"Open via chat";
        int width=Math.max(65,Math.min(94,f.width(hint))+8);
        int left=right-width;
        Cozy.text(g,f,fit(f,amount,left-44),40,37,active.net()<0?Cozy.RED_LO:Cozy.TEAL);
        Cozy.round(g,left,35,width,12,Cozy.WOOD_DEEP);
        Cozy.center(g,f,fit(f,hint,width-8),left+width/2,37,Cozy.GOLD_HI);
        g.fill(6,49,6+(int)(179*(DURATION-age)/DURATION),51,Cozy.GOLD);
        g.pose().popPose();
    }
}
