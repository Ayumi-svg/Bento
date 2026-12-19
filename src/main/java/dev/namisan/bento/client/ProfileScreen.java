package dev.namisan.bento.client;

import dev.namisan.bento.client.ui.Cozy;
import dev.namisan.bento.client.ui.CozyButton;
import dev.namisan.bento.entity.*;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

final class ProfileScreen extends Screen {
    private static final int W = 262, H = 182;
    private final BentoNpc npc;
    private final long start = Util.getMillis();
    private int x, y;

    ProfileScreen(BentoNpc npc) {
        super(Component.literal("Bento profile"));
        this.npc = npc;
    }

    @Override protected void init() {
        x = (width-W)/2;
        y = (height-H)/2;
        addRenderableWidget(new CozyButton(x+87,y+155,88,19,Component.literal("Done"),
            CozyButton.Style.GREEN,this::onClose));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if (npc.isRemoved() || minecraft.player == null || npc.distanceToSqr(minecraft.player)>100) onClose();
    }

    private String fit(String text) {
        int room = W-52;
        return font.width(text) <= room ? text : font.plainSubstrByWidth(text,room-font.width("..."))+"...";
    }

    private void section(GuiGraphics g, int top, String heading, String body, boolean trait) {
        int left = x+9;
        Cozy.card(g,left,top,W-18,54);
        if (trait) Cozy.star(g,left+10,top+7,true);
        else Cozy.gem(g,left+11,top+8);
        Cozy.text(g,font,heading,left+23,top+7,trait ? 0xFF864316 : Cozy.TEAL);
        g.fill(left+10,top+18,left+W-28,top+19,Cozy.CREAM_LO);
        var lines = font.split(Component.literal(body),W-40);
        int line = top+23;
        for (var part : lines) {
            g.drawString(font,part,left+11,line,Cozy.TEXT,false);
            line += 10;
        }
    }

    @Override public void render(GuiGraphics g,int mx,int my,float pt) {
        renderBackground(g,mx,my,pt);
        String title, sub, trait, detail, perk;
        Item icon;
        if (npc instanceof CustomerEntity c) {
            var p = c.personality();
            title = p.title;
            sub = c.order().isEmpty() ? (c.dining() ? "Diner" : "Shopper") : "Order  •  "+c.order().getHoverName().getString();
            icon = p.icon;
            detail = switch (p) {
                case CLIMBER -> c.dining() ? "Prefers baked potatoes after a long climb."
                    : "Likes tools and torches. Can buy one extra bundle per shelf.";
                case BOOKWORM -> c.dining() ? "Likes cookies. Waits 40% longer and eats slowly."
                    : "Looks for books, paper and cookies. Waits 40% longer in line.";
                case DOCKHAND -> c.dining() ? p.detail : "Looks for fish, steak and other hearty food.";
                case FLORIST -> c.dining() ? "Likes honey. Flowers near the till boost happy visits." : p.detail;
                case TRADER -> c.dining() ? "Loves golden apples. Brings 50% more money and waits 20% less." : p.detail;
                default -> p.detail;
            };
            trait = c.trait().title;
            perk = c.trait().detail;
        } else {
            StaffEntity s = (StaffEntity)npc;
            boolean cashier = s.role()==StaffEntity.Role.CASHIER;
            title = s.getName().getString();
            sub = s.role().title() + (s.onBreak() ? "  •  On break for unpaid wages" : "  •  Staff");
            icon = cashier ? Items.EMERALD : Items.MUSHROOM_STEW;
            detail = cashier ? "Rings up shoppers at the till in the order they arrive."
                : "Picks up meals at the counter and brings each dish to the right diner.";
            trait = s.specialty().title;
            perk = s.specialty().detail;
        }
        g.pose().pushPose();
        Cozy.popIn(g,start,x+W/2,y+H/2);
        Cozy.wood(g,x,y,W,H);
        Cozy.round(g,x+9,y+6,24,24,Cozy.WOOD_DEEP);
        Cozy.round(g,x+10,y+7,22,22,Cozy.CREAM);
        g.renderItem(new ItemStack(icon),x+13,y+10);
        Cozy.title(g,font,fit(title),x+38,y+8);
        Cozy.text(g,font,fit(sub),x+38,y+21,Cozy.CREAM);
        section(g,y+36,npc instanceof CustomerEntity guest ? (guest.dining() ? "At the table" : "Shopping habits") : "At work",detail,false);
        section(g,y+95,"Trait  •  "+trait,perk,true);
        // Screen.render draws the blurred background again. Only the widgets remain.
        for (var widget : renderables) widget.render(g,mx,my,pt);
        g.pose().popPose();
        if (mx>=x+38 && mx<x+W-8 && my>=y+6 && my<y+33) {
            String full = my<y+19 ? title : sub;
            if (!fit(full).equals(full)) g.renderTooltip(font,Component.literal(full),mx,my);
        }
    }
}
