package dev.namisan.bento.menu;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public abstract class BaseShopMenu extends AbstractContainerMenu {
    protected final Container container;
    protected final int size;

    protected BaseShopMenu(MenuType<?> type, int id, Container container) {
        super(type, id);
        this.container = container;
        this.size = container.getContainerSize();
    }

    protected void addPlayerInv(Inventory inv, int x, int y) {
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++)
                addSlot(new Slot(inv, c + r * 9 + 9, x + c * 18, y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, x + c * 18, y + 58));
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem();
        ItemStack copy = s.copy();
        if (index < size) {
            if (!moveItemStackTo(s, size, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            if (!container.canPlaceItem(0, s) || !moveItemStackTo(s, 0, size, false)) return ItemStack.EMPTY;
        }
        if (s.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player p) { return container.stillValid(p); }

    public Container container() { return container; }

    /** Slot that only accepts what the container allows. */
    protected static class FilteredSlot extends Slot {
        public FilteredSlot(Container c, int i, int x, int y) { super(c, i, x, y); }
        @Override public boolean mayPlace(ItemStack s) { return container.canPlaceItem(getContainerSlot(), s); }
    }
}
