package dev.namisan.bento.client;

import dev.namisan.bento.client.ui.CheckoutScreen;
import dev.namisan.bento.client.ui.ShopScreen;
import dev.namisan.bento.net.BentoNet;
import net.minecraft.client.Minecraft;

public final class ClientHooks {
    public static void openGuide() { Minecraft.getInstance().setScreen(new dev.namisan.bento.client.ui.GuideScreen()); }
    public static void onShopView(BentoNet.ShopView v) {
        Minecraft mc = Minecraft.getInstance();
        if(v.kind()==4) { mc.setScreen(new dev.namisan.bento.client.ui.DiningScreen(v.pos())); return; }
        if(v.kind()==3) { dev.namisan.bento.client.ui.ReportScreen.receive(mc,v.data()); return; }
        if((v.kind()==0 || v.kind()==2) && mc.screen instanceof dev.namisan.bento.client.ui.GuideScreen goals
            && goals.update(v.pos(),v.data())) return;
        if (v.kind()==2) {
            if(mc.screen instanceof dev.namisan.bento.client.ui.ReportScreen report) report.update(v.pos(),v.data());
            if (mc.screen instanceof ShopScreen s && s.pos().equals(v.pos())) s.update(v.data());
            return;
        }
        if (v.kind() == 1) {
            mc.setScreen(new CheckoutScreen(v.pos(), v.data()));
        } else if (mc.screen instanceof ShopScreen s && s.pos().equals(v.pos())) {
            s.update(v.data());
        } else {
            mc.setScreen(new ShopScreen(v.pos(), v.data()));
        }
    }
    private ClientHooks() {}
}
