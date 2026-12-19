package dev.namisan.bento.client.ui;

import dev.namisan.bento.block.ShelfBlockEntity;
import dev.namisan.bento.menu.ShelfMenu;
import dev.namisan.bento.shop.Pricing;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Display shelf: six price-tag cards. Green tag = fair, gold = a bit pricey, red = nobody will buy. */
public class ShelfScreen extends AbstractContainerScreen<ShelfMenu> {
    private long openedAt;
    private final long[] bump = new long[ShelfBlockEntity.SLOTS];

    public ShelfScreen(ShelfMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = ShelfMenu.W;
        imageHeight = ShelfMenu.H;
    }

    @Override
    protected void init() {
        super.init();
        if (openedAt == 0) openedAt = Util.getMillis();
    }

    private int cardX(int i) { return leftPos + ShelfMenu.CARDS_X + (i % 3) * (ShelfMenu.CARD_W + 4); }
    private int cardY(int i) { return topPos + ShelfMenu.CARDS_Y + (i / 3) * (ShelfMenu.CARD_H + 4); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.pose().pushPose();
        Cozy.popIn(g, openedAt, leftPos + imageWidth / 2, topPos + imageHeight / 2);
        super.render(g, mx, my, pt);
        g.pose().popPose();
        renderTooltip(g, mx, my);
        // price tag tooltip: chance to sell + fair price
        for (int i = 0; i < ShelfBlockEntity.SLOTS; i++) {
            ItemStack s = menu.getSlot(i).getItem();
            int x = cardX(i), y = cardY(i);
            if (s.isEmpty() || mx < x + 4 || mx >= x + ShelfMenu.CARD_W - 4 || my < y + 23 || my >= y + 35) continue;
            int bundle = menu.bundle(i), price = menu.price(i);
            int pct = (int) Math.round(Pricing.acceptChance(s, bundle, price) * 100);
            int fair = Pricing.autoPrice(s, bundle);
            java.util.List<net.minecraft.network.chat.Component> lines = java.util.List.of(
                    net.minecraft.network.chat.Component.literal("About " + pct + "% of shoppers buy this"),
                    net.minecraft.network.chat.Component.literal("Fair price: " + bundle + " for " + fair).withStyle(net.minecraft.ChatFormatting.GRAY),
                    net.minecraft.network.chat.Component.literal("Higher shop levels and today's craving help").withStyle(net.minecraft.ChatFormatting.DARK_GRAY),
                    net.minecraft.network.chat.Component.literal("Click to reset to fair").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            g.renderComponentTooltip(font, lines, mx, my);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        Cozy.wood(g, x, y, imageWidth, imageHeight);
        Cozy.title(g,font,font.plainSubstrByWidth(title.getString(),75),x+9,y+9);
        Cozy.round(g,x+87,y+5,109,15,Cozy.WOOD_DEEP);
        Cozy.gem(g,x+92,y+9);
        Cozy.center(g,font,"Tap for fair price",x+146,y+9,Cozy.CREAM);
        for (int i = 0; i < ShelfBlockEntity.SLOTS; i++) card(g, i, mx, my);
        // player inventory well
        Cozy.well(g, x + ShelfMenu.INV_X - 5, y + ShelfMenu.INV_Y - 5, 172, 86, Cozy.WOOD_LO);
        for (Slot s : menu.slots) if (s.index >= ShelfBlockEntity.SLOTS) Cozy.slot(g, x + s.x, y + s.y);
    }

    private void card(GuiGraphics g, int i, int mx, int my) {
        int x = cardX(i), y = cardY(i), w = ShelfMenu.CARD_W, h = ShelfMenu.CARD_H;
        float t = (Util.getMillis() - bump[i]) / 140f;
        int dy = t < 1 ? (int) Math.round(-2 * Math.sin(t * Math.PI)) : 0;
        Cozy.card(g, x, y, w, h);
        Cozy.slot(g, x + (w - 16) / 2, y + 4);
        ItemStack s = menu.getSlot(i).getItem();
        if (s.isEmpty()) {
            Cozy.center(g, font, "empty", x + w / 2, y + 32, Cozy.CREAM_LO);
            return;
        }
        int bundle = menu.bundle(i), price = menu.price(i);
        double chance = Pricing.acceptChance(s, bundle, price);
        int tag = chance >= 0.8 ? Cozy.GREEN : chance > 0.25 ? Cozy.GOLD : Cozy.RED;
        int tagLo = chance >= 0.8 ? Cozy.GREEN_LO : chance > 0.25 ? Cozy.GOLD_LO : Cozy.RED_LO;
        // price tag: "<bundle> for <price>"
        int tx = x + 4, ty = y + 23 + dy, tw = w - 8;
        Cozy.round(g, tx, ty + 1, tw, 12, tagLo);
        Cozy.round(g, tx, ty, tw, 11, tag);
        String label = bundle + " for " + price;
        int lw = font.width(label) + 7;
        float fit=Math.min(1f,(tw-4f)/lw);
        g.pose().pushPose();
        g.pose().translate(x+w/2f,ty+5.5f,0);
        g.pose().scale(fit,fit,1);
        Cozy.text(g,font,label,-lw/2,-4,Cozy.TEXT_LIGHT);
        Cozy.gem(g,lw-lw/2-5,-3);
        g.pose().popPose();
        // steppers
        stepper(g, x + 4, y + 43, "qty", mx, my);
        stepper(g, x + 32, y + 43, "price", mx, my);
    }

    private void stepper(GuiGraphics g, int x, int y, String what, int mx, int my) {
        mini(g, x, y, "-", mx, my);
        mini(g, x + 14, y, "+", mx, my);
    }

    private void mini(GuiGraphics g, int x, int y, String s, int mx, int my) {
        boolean hover = mx >= x && mx < x + 11 && my >= y && my < y + 11;
        UiPops.hover(x,y,hover);
        Cozy.round(g, x, y, 11, 11, Cozy.OUT);
        Cozy.round(g, x + 1, y + 1, 9, 9, hover ? Cozy.WOOD_HI : Cozy.WOOD);
        Cozy.center(g, font, s, x + 6, y + 2, Cozy.TEXT_LIGHT);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        // Labels are centered above each pair, within the card.
        for(int i=0;i<ShelfBlockEntity.SLOTS;i++) {
            if(menu.getSlot(i).getItem().isEmpty()) continue;
            for(int j=0;j<2;j++) {
                g.pose().pushPose();
                g.pose().translate(cardX(i)-leftPos+16.5f+j*28,cardY(i)-topPos+36.5f,0);
                g.pose().scale(.67f,.67f,1);
                Cozy.center(g,font,j==0?"Qty":"Price",0,0,Cozy.TEXT_SOFT);
                g.pose().popPose();
            }
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < ShelfBlockEntity.SLOTS; i++) {
            if (menu.getSlot(i).getItem().isEmpty()) continue;
            int x = cardX(i), y = cardY(i);
            int op = -1;
            if (in(mx, my, x + 4, y + 43)) op = 2;
            else if (in(mx, my, x + 18, y + 43)) op = 3;
            else if (in(mx, my, x + 32, y + 43)) op = 0;
            else if (in(mx, my, x + 46, y + 43)) op = 1;
            else if (mx >= x + 4 && mx < x + ShelfMenu.CARD_W - 4 && my >= y + 23 && my < y + 35) op = 4;
            if (op >= 0) {
                int times = hasShiftDown() && op < 4 ? 5 : 1;
                for (int k = 0; k < times; k++) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i * 5 + op);
                bump[i] = Util.getMillis();
                UiPops.press();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private static boolean in(double mx, double my, int x, int y) { return mx >= x && mx < x + 11 && my >= y && my < y + 11; }
}
