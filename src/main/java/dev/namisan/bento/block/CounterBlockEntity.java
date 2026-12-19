package dev.namisan.bento.block;

import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.menu.CounterMenu;
import dev.namisan.bento.shop.Pricing;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Serving counter: the kitchen pass. Cooked food placed here is the restaurant menu. */
public class CounterBlockEntity extends ShopContainerBlockEntity {
    public static final int SLOTS = 9;

    public CounterBlockEntity(BlockPos pos, BlockState state) {
        super(BentoRegistry.COUNTER_BE.get(), pos, state, SLOTS);
    }

    @Override public boolean canPlaceItem(int i, ItemStack s) { return Pricing.isServable(s); }

    public boolean has(ItemStack like) {
        for (ItemStack s : items) if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, like)) return true;
        return false;
    }

    public ItemStack takeOne(ItemStack like) {
        for (int i = 0; i < items.size(); i++) {
            ItemStack s = items.get(i);
            if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, like)) { bounce(); return removeItem(i, 1); }
        }
        return ItemStack.EMPTY;
    }

    public ItemStack insert(ItemStack s) {
        if (!canPlaceItem(0, s)) return s;
        for (int i = 0; i < items.size() && !s.isEmpty(); i++) {
            ItemStack cur = items.get(i);
            if (cur.isEmpty()) { items.set(i, s.copy()); s = ItemStack.EMPTY; }
            else if (ItemStack.isSameItemSameComponents(cur, s)) {
                int move = Math.min(s.getCount(), cur.getMaxStackSize() - cur.getCount());
                cur.grow(move); s.shrink(move);
            }
        }
        changed();
        return s;
    }

    public boolean hasFood() {
        for (ItemStack s : items) if (!s.isEmpty()) return true;
        return false;
    }

    @Override public Component getDisplayName() { return Component.translatable("block.bento.serving_counter"); }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
        return new CounterMenu(id, inv, this);
    }
}
