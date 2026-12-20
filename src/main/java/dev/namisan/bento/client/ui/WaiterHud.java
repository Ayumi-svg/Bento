package dev.namisan.bento.client.ui;

import dev.namisan.bento.Bento;
import dev.namisan.bento.ClientConfig;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Little waiter in the corner who keeps you posted about the nearest shop:
 * stars, till, who's shopping, the line, tables waiting, today's craving and
 * an alert when something needs you. Slides in, bounces on news. Toggle with B.
 */
public final class WaiterHud {
    private static final ResourceLocation MASCOT = Bento.id("textures/gui/waiter.png");
    /** On-screen size of the chef mascot (texture is 48x48 pixel art). */
    private static final int MS = 48;
    private static CompoundTag data;
    private static BlockPos pos;
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static long lastUpdate, shownAt, hiddenAt = -10000, alertAt = -10000;
    private static String lastAlert = "";
    private static final int[] lastNums = new int[6];
    private static final long[] bumpAt = new long[6];
    private static boolean visible;

    public static void receive(BlockPos p, CompoundTag d) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if(world!=mc.level) {
            world=mc.level;
            pos=null;
            data=null;
            ShiftCard.reset();
        }
        // with several shops around, follow the closest one
        if (pos != null && !pos.equals(p) && Util.getMillis() - lastUpdate < 1500
                && (mc.player.distanceToSqr(p.getCenter()) > mc.player.distanceToSqr(pos.getCenter())
                    || mc.player.distanceToSqr(p.getCenter()) == mc.player.distanceToSqr(pos.getCenter()) && p.compareTo(pos)>0)) return;
        ShiftCard.accept(d,Util.getMillis());
        String alert = d.getString("Alert");
        if (!alert.isEmpty() && !alert.equals(lastAlert)) alertAt = Util.getMillis();
        lastAlert = alert;
        int[] nums = {d.getInt("Till"), d.getInt("Shoppers"), d.getInt("Queue"), d.getInt("Diners"), d.getInt("Waiting"), d.getInt("Stars")};
        for (int i = 0; i < nums.length; i++) {
            if (data != null && nums[i] != lastNums[i]) bumpAt[i] = Util.getMillis();
            lastNums[i] = nums[i];
        }
        data = d;
        pos = p;
        lastUpdate = Util.getMillis();
    }

    public static void toggle() {
        boolean on = !ClientConfig.HUD.get();
        ClientConfig.HUD.set(on);
        ClientConfig.SPEC.save();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null)
            mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal("Waiter HUD " + (on ? "on" : "off")), true);
    }

    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if(world!=mc.level) {
            world=mc.level; data=null; pos=null; visible=false; ShiftCard.reset();
        }
        if (mc.options.hideGui || mc.player == null) return;
        long now = Util.getMillis();
        boolean want = ClientConfig.HUD.get() && data != null && now - lastUpdate < 3000 && mc.screen == null;
        if(mc.screen instanceof HudEditor) return;
        if(want && ClientConfig.SHOW_CARDS.get()) ShiftCard.render(g,now,pos);
        if(mc.screen==null) ReportCard.render(g,now,want && ShiftCard.busy());
        want &= ClientConfig.SHOW_STATS.get();
        if (want && !visible) { visible = true; shownAt = now; }
        if (!want && visible) { visible = false; hiddenAt = now; }
        float slide;
        if (visible) slide = Cozy.easeOutBack(Math.min(1f, (now - shownAt) / 260f));
        else slide = 1f - Math.min(1f, (now - hiddenAt) / 180f);
        if (slide <= 0.001f || data == null) return;

        draw(g,now,slide,data);
    }

    static HudBox preview(GuiGraphics g) {
        CompoundTag sample=new CompoundTag();
        sample.putString("Name","Pumpkyy Café");
        sample.putString("Level","Stall");
        sample.putInt("Stars",4);
        sample.putBoolean("Open",true);
        sample.putBoolean("Trading",true);
        sample.putString("Hot","Fresh bread");
        return draw(g,Util.getMillis(),1,data==null ? sample : data);
    }

    private static HudBox draw(GuiGraphics g,long now,float slide,CompoundTag data) {
        Font font=Minecraft.getInstance().font;
        // grow the panel to fit long cravings ("Building blocks", modded names) and alerts
        String hot0 = data.getString("Hot");
        if (hot0.isEmpty() && Boolean.getBoolean("bento.hudtest")) hot0 = "Building blocks";
        int need = 158;
        if (!hot0.isEmpty()) need = Math.max(need, font.width("♨ Craving: " + hot0) + 26);
        need = Math.max(need, font.width(data.getString("Alert")) + 22);
        need = Math.max(need, font.width(data.getString("Level")) + 75);
        String name=data.getString("Name");
        if(name.isBlank()) name="Bento Shop";
        int w=Math.min(260,Math.max(need,font.width(name)+21)), h=106;
        if(font.width(name)>w-21) name=font.plainSubstrByWidth(name,w-21-font.width("..."))+"...";
        HudBox box=HudBox.place(g,false,w+MS,h);
        int x=MS,y=0;
        box.begin(g,slide,200);
        // panel
        Cozy.panel(g, x, y, w, h, Cozy.WOOD, Cozy.WOOD_HI, Cozy.WOOD_LO);
        Cozy.title(g,font,name,x+(w-font.width(name))/2,y+6);
        y+=12;
        Cozy.round(g, x + 4, y + 16, w - 8, h - 33, Cozy.CREAM);
        Cozy.round(g, x + 12, y + 55, w - 24, 1, Cozy.WOOD_HI);
        // header: level, open state, stars
        boolean open = data.getBoolean("Open"), night = data.getBoolean("Night");
        String head = data.getString("Level");
        Cozy.text(g, font, head, x + 10, y + 5, Cozy.CREAM);
        Cozy.stars(g, x + w - 53, y + 5, data.getInt("Stars"));
        int dot = !open ? Cozy.RED : !data.getBoolean("Trading") || night ? Cozy.STEEL : Cozy.GREEN;
        Cozy.round(g, x + 12 + font.width(head), y + 6, 5, 5, dot);

        // rows: icon + number with a little bump when it changes
        row(g, font, x + 12, y + 22, new ItemStack(Items.EMERALD), 0, now);
        row(g, font, x + 12 + (w-20)/3, y + 22, new ItemStack(Items.BUNDLE), 1, now);
        row(g, font, x + 12 + 2*(w-20)/3, y + 22, new ItemStack(dev.namisan.bento.BentoRegistry.REGISTER.get()), 2, now);
        row(g, font, x + 12, y + 38, new ItemStack(dev.namisan.bento.BentoRegistry.CHAIR.get()), 3, now);
        row(g, font, x + 12 + (w-20)/3, y + 38, new ItemStack(Items.BOWL), 4, now);
        // today's craving gets its own full-width line; very long names scroll gently
        String hot = hot0;
        if (!hot.isEmpty()) {
            String t = "♨ Craving: " + hot;
            int lx = x + 12, lw = w - 24, ly = y + 62, tw = font.width(t);
            if (tw <= lw) Cozy.text(g, font, t, lx, ly, Cozy.GOLD_LO);
            else {
                int extra = tw - lw;
                // pause, scroll to the end, pause, scroll back (about 30 px per second)
                long period = 1500L * 2 + extra * 66L;
                long ph = now % period;
                int sc;
                if (ph < 1500) sc = 0;
                else if (ph < 1500 + extra * 33L) sc = (int) ((ph - 1500) / 33);
                else if (ph < 3000 + extra * 33L) sc = extra;
                else sc = extra - (int) ((ph - 3000 - extra * 33L) / 33);
                HudBox.clip(g,lx, ly - 1, lx + lw, ly + 10);
                Cozy.text(g, font, t, lx - Math.max(0, Math.min(extra, sc)), ly, Cozy.GOLD_LO);
                g.disableScissor();
            }
        }
        // alert line
        String alert = data.getString("Alert");
        int ay = y + 74;
        if (!alert.isEmpty()) {
            int kind = data.getInt("AlertKind");
            float ta = (now - alertAt) / 300f;
            int jig = ta < 1 ? (int) Math.round(Math.sin(ta * Math.PI * 2) * 2 * (1 - ta)) : 0;
            Cozy.round(g, x + 6 + jig, ay, w - 12, 11, kind == 2 ? Cozy.RED : Cozy.GOLD);
            String a = font.plainSubstrByWidth(alert, w - 18);
            Cozy.center(g, font, a, x + w / 2 + jig, ay + 2, kind == 2 ? Cozy.TEXT_LIGHT : Cozy.TEXT);
        } else {
            String s = !open ? "Shop is closed" : !data.getBoolean("Trading") || night ? data.getString("Status") : "All good!";
            Cozy.center(g, font, s, x + w / 2, ay + 2, Cozy.TEXT_SOFT);
        }

        // mascot with a quick squash-and-stretch hop when news arrives
        float t = (now - alertAt) / 420f;
        float hop = 0, sx = 1, sy = 1;
        if (t < 1) {
            if (t < 0.18f) { float k = t / 0.18f; sx = 1 + 0.12f * k; sy = 1 - 0.14f * k; }
            else { float k = (t - 0.18f) / 0.82f; hop = (float) Math.sin(k * Math.PI) * 7; float st = (float) Math.sin(k * Math.PI) * (1 - k);
                sx = 1 - 0.08f * st; sy = 1 + 0.12f * st; }
        }
        // the chef peeks out from the panel's left side, feet on the panel's bottom edge
        int mx = x - MS + 2, my = h - MS - 2;
        g.pose().pushPose();
        g.pose().translate(mx + MS / 2f, my + MS - hop, 0);
        g.pose().scale(sx, sy, 1);
        g.blit(MASCOT, -MS / 2, -MS, MS, MS, 0, 0, 48, 48, 48, 48);
        g.pose().popPose();
        g.pose().popPose();
        return box;
    }

    private static void row(GuiGraphics g, Font font, int x, int y, ItemStack icon, int idx, long now) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75f, 0.75f, 1);
        g.renderItem(icon, 0, 0);
        g.pose().popPose();
        float t = (now - bumpAt[idx]) / 260f;
        float s = t < 1 ? 1 + 0.35f * (float) Math.sin(t * Math.PI) * (1 - t * 0.5f) : 1;
        String n = String.valueOf(lastNums[idx]);
        s=Math.min(s,28f/Math.max(1,font.width(n)));
        g.pose().pushPose();
        g.pose().translate(x + 16, y + 6, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, n, 0, -4, idx == 4 && lastNums[4] > 0 ? Cozy.RED_LO : Cozy.TEXT, false);
        g.pose().popPose();
    }

    private WaiterHud() {}
}
