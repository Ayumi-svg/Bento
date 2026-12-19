package dev.namisan.bento.menu;

import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.block.ShelfBlockEntity;
import dev.namisan.bento.shop.Pricing;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public class ShelfMenu extends BaseShopMenu {
    public static final int W = 204, H = 236;
    public static final int CARD_W = 60, CARD_H = 56, CARDS_X = 8, CARDS_Y = 24;
    public static final int INV_X = 21, INV_Y = 152;
    private final ContainerData data;
    private final ShelfBlockEntity be;
    public final BlockPos pos;

    /** Client side. */
    public ShelfMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, new ShelfClientContainer(), new SimpleContainerData(ShelfBlockEntity.SLOTS * 2), null, pos);
    }

    /** Server side. */
    public ShelfMenu(int id, Inventory inv, ShelfBlockEntity be) {
        this(id, inv, be, be.data, be, be.getBlockPos());
    }

    private ShelfMenu(int id, Inventory inv, Container c, ContainerData data, ShelfBlockEntity be, BlockPos pos) {
        super(BentoRegistry.SHELF_MENU.get(), id, c);
        this.data = data;
        this.be = be;
        this.pos = pos;
        for (int i = 0; i < ShelfBlockEntity.SLOTS; i++) {
            int cx = CARDS_X + (i % 3) * (CARD_W + 4), cy = CARDS_Y + (i / 3) * (CARD_H + 4);
            addSlot(new FilteredSlot(c, i, cx + (CARD_W - 16) / 2, cy + 4));
        }
        addPlayerInv(inv, INV_X, INV_Y);
        addDataSlots(data);
    }

    public int price(int i) { return Math.max(1, data.get(i)); }
    public int bundle(int i) { return Math.max(1, data.get(ShelfBlockEntity.SLOTS + i)); }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (be == null) return true;
        be.adjust(id / 5, id % 5);
        return true;
    }

    private static class ShelfClientContainer extends SimpleContainer {
        ShelfClientContainer() { super(ShelfBlockEntity.SLOTS); }
        @Override public boolean canPlaceItem(int i, ItemStack s) { return Pricing.sellable(s); }
    }
}
