package dev.namisan.bento.menu;

import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.block.CounterBlockEntity;
import dev.namisan.bento.shop.Pricing;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class CounterMenu extends BaseShopMenu {
    public static final int W = 186, H = 196;
    public static final int SLOTS_X = 12, SLOTS_Y = 42, INV_X = 12, INV_Y = 112;
    public final BlockPos pos;

    public CounterMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, new SimpleContainer(CounterBlockEntity.SLOTS) {
            @Override public boolean canPlaceItem(int i, ItemStack s) { return Pricing.isServable(s); }
        }, pos);
    }

    public CounterMenu(int id, Inventory inv, CounterBlockEntity be) {
        this(id, inv, be, be.getBlockPos());
    }

    private CounterMenu(int id, Inventory inv, Container c, BlockPos pos) {
        super(BentoRegistry.COUNTER_MENU.get(), id, c);
        this.pos = pos;
        for (int i = 0; i < CounterBlockEntity.SLOTS; i++) addSlot(new FilteredSlot(c, i, SLOTS_X + i%9 * 18, SLOTS_Y + i/9 * 29));
        addPlayerInv(inv, INV_X, INV_Y);
    }
}
