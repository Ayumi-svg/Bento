package dev.namisan.bento.block;

import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.entity.BentoNpc;
import dev.namisan.bento.menu.ShelfMenu;
import dev.namisan.bento.shop.Pricing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** A display shelf: 6 slots, each sold as "bundle items for price emeralds". */
public class ShelfBlockEntity extends ShopContainerBlockEntity {
    BlockPos linkedTill;
    public void link(BlockPos pos) { linkedTill=pos; setChanged(); }
    public static final int SLOTS = 6;
    private final int[] price = new int[SLOTS];
    private final int[] bundle = new int[SLOTS];

    public final ContainerData data = new ContainerData() {
        @Override public int get(int i) { return i < SLOTS ? price[i] : bundle[i - SLOTS]; }
        @Override public void set(int i, int v) { if (i < SLOTS) price[i] = v; else bundle[i - SLOTS] = v; }
        @Override public int getCount() { return SLOTS * 2; }
    };

    public ShelfBlockEntity(BlockPos pos, BlockState state) {
        super(BentoRegistry.SHELF_BE.get(), pos, state, SLOTS);
    }

    public int price(int i) { return Math.max(1, price[i]); }
    public int bundle(int i) { return Math.max(1, bundle[i]); }

    @Override
    public boolean canPlaceItem(int i, ItemStack s) { return Pricing.sellable(s); }

    @Override
    public void setItem(int i, ItemStack s) {
        ItemStack old = items.get(i);
        boolean newKind = s.isEmpty() || old.isEmpty() || !ItemStack.isSameItemSameComponents(old, s);
        super.setItem(i, s);
        if (newKind && !s.isEmpty()) autoPrice(i);
    }

    public void autoPrice(int i) {
        ItemStack s = items.get(i);
        if (s.isEmpty()) return;
        bundle[i] = Pricing.autoBundle(s);
        price[i] = Pricing.autoPrice(s, bundle[i]);
        changed();
    }

    /** op: 0 price-, 1 price+, 2 bundle-, 3 bundle+, 4 auto */
    public void adjust(int i, int op) {
        if (i < 0 || i >= SLOTS || items.get(i).isEmpty()) return;
        int max = items.get(i).getMaxStackSize();
        switch (op) {
            case 0 -> price[i] = Math.max(1, price(i) - 1);
            case 1 -> price[i] = Math.min(999, price(i) + 1);
            case 2 -> bundle[i] = Math.max(1, bundle(i) - 1);
            case 3 -> bundle[i] = Math.min(max, bundle(i) + 1);
            case 4 -> autoPrice(i);
            default -> {}
        }
        changed();
    }

    public ItemStack take(int i, int n) {
        ItemStack s = items.get(i);
        if (s.getCount() < n) return ItemStack.EMPTY;
        ItemStack out = s.split(n);
        if (s.isEmpty()) { items.set(i, ItemStack.EMPTY); }
        changed();
        bounce();
        return out;
    }

    /** Returns what did not fit. */
    public ItemStack putBack(ItemStack s) {
        for (int pass = 0; pass < 2 && !s.isEmpty(); pass++) {
            for (int i = 0; i < SLOTS && !s.isEmpty(); i++) {
                ItemStack cur = items.get(i);
                if (pass == 0 && !cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, s)) {
                    int move = Math.min(s.getCount(), cur.getMaxStackSize() - cur.getCount());
                    cur.grow(move);
                    s.shrink(move);
                } else if (pass == 1 && cur.isEmpty()) {
                    items.set(i, s.copy());
                    autoPrice(i);
                    s = ItemStack.EMPTY;
                }
            }
        }
        changed();
        return s;
    }

    /** Stocks from a player's hand: tops up matching slots, then fills an empty one. Returns what didn't fit. */
    public ItemStack stock(ItemStack s) {
        if (!Pricing.sellable(s)) return s;
        for (int i = 0; i < SLOTS && !s.isEmpty(); i++) {
            ItemStack cur = items.get(i);
            if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, s)) {
                int move = Math.min(s.getCount(), cur.getMaxStackSize() - cur.getCount());
                cur.grow(move);
                s.shrink(move);
            }
        }
        for (int i = 0; i < SLOTS && !s.isEmpty(); i++) {
            if (items.get(i).isEmpty()) { setItem(i, s.copy()); s = ItemStack.EMPTY; }
        }
        changed();
        bounce();
        return s;
    }

    public boolean hasStock() {
        for (int i = 0; i < SLOTS; i++) if (items.get(i).getCount() >= bundle(i)) return true;
        return false;
    }

    public Direction facing() { return getBlockState().getValue(ShelfBlock.FACING); }

    public BlockPos standSpot() {
        if (level == null) return null;
        BlockPos front = worldPosition.relative(facing());
        if (BentoNpc.standable(level, front)) return front;
        if (BentoNpc.standable(level, front.below())) return front.below();
        return null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        if(linkedTill!=null) tag.putLong("BentoTill",linkedTill.asLong());
        tag.putIntArray("Price", price);
        tag.putIntArray("Bundle", bundle);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        linkedTill=tag.contains("BentoTill")?BlockPos.of(tag.getLong("BentoTill")):null;
        int[] p = tag.getIntArray("Price"), b = tag.getIntArray("Bundle");
        for (int i = 0; i < SLOTS; i++) {
            price[i] = i < p.length ? p[i] : 0;
            bundle[i] = i < b.length ? b[i] : 0;
        }
    }

    @Override public Component getDisplayName() { return Component.translatable(getBlockState().getBlock().getDescriptionId()); }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
        return new ShelfMenu(id, inv, this);
    }
}
