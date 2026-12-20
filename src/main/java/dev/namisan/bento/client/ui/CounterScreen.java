package dev.namisan.bento.client.ui;

import dev.namisan.bento.block.CounterBlockEntity;
import dev.namisan.bento.menu.CounterMenu;
import dev.namisan.bento.shop.Pricing;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Serving counter: prepared dishes for the waiters. */
public class CounterScreen extends AbstractContainerScreen<CounterMenu> {
    private long openedAt;

    public CounterScreen(CounterMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = CounterMenu.W;
        imageHeight = CounterMenu.H;
    }

    @Override
    protected void init() {
        super.init();
        if (openedAt == 0) openedAt = Util.getMillis();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.pose().pushPose();
        Cozy.popIn(g, openedAt, leftPos + imageWidth / 2, topPos + imageHeight / 2);
        super.render(g, mx, my, pt);
        g.pose().popPose();
        renderTooltip(g, mx, my);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        Cozy.wood(g, x, y, imageWidth, imageHeight);
        Cozy.title(g, font, "Serving Counter", x + 10, y + 10);
        Cozy.text(g, font, "Waiters collect orders here.", x + 10, y + 22, Cozy.CREAM_LO);
        Cozy.card(g, x + 6, y + 35, imageWidth - 12, 67);
        for (int i = 0; i < CounterBlockEntity.SLOTS; i++) Cozy.slot(g, x + CounterMenu.SLOTS_X + i%9 * 18, y + CounterMenu.SLOTS_Y + i/9 * 29);
        Cozy.well(g, x + CounterMenu.INV_X - 5, y + CounterMenu.INV_Y - 5, 172, 86, Cozy.WOOD_LO);
        for (Slot s : menu.slots) if (s.index >= CounterBlockEntity.SLOTS) Cozy.slot(g, x + s.x, y + s.y);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < CounterBlockEntity.SLOTS; i++) {
            ItemStack s = menu.getSlot(i).getItem();
            if (s.isEmpty()) continue;
            String p = String.valueOf(Pricing.mealPrice(s));
            int sx = CounterMenu.SLOTS_X + i%9 * 18;
            int sy = CounterMenu.SLOTS_Y + i/9 * 29;
            if(font.width(p)>11) { Cozy.gem(g,sx+5,sy+19); continue; }
            int w = font.width(p) + 7;
            Cozy.text(g, font, p, sx + (16 - w) / 2, sy + 18, Cozy.TEXT);
            Cozy.gem(g, sx + (16 - w) / 2 + w - 5, sy + 19);
        }
    }
}
