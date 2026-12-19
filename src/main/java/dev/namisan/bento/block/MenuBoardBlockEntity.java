package dev.namisan.bento.block;

import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.shop.Pricing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import net.minecraft.world.item.ItemStackLinkedSet;
import java.util.List;


public class MenuBoardBlockEntity extends BlockEntity {
    public record Entry(ItemStack item, int price) {}
    public final List<Entry> menu = new ArrayList<>();
    private int tick;
    private long pageStart;
    private int pageBase;
    private long shuffleSeed;
    private List<Entry> stockOrder = List.of();

    private MenuBoardBlockEntity neighbor(net.minecraft.core.Direction d) {
        BlockPos p = worldPosition.relative(d);
        if (level == null || !level.isLoaded(p) || !(level.getBlockEntity(p) instanceof MenuBoardBlockEntity other)) return null;
        return other.getBlockState().getValue(MenuBoardBlock.FACING)==getBlockState().getValue(MenuBoardBlock.FACING) ? other : null;
    }

    public record Spread(MenuBoardBlockEntity owner, boolean wide, boolean right) {
        public int capacity() { return wide ? 18 : 9; }
        public int pages() { return Math.max(1,(owner.menu.size()+capacity()-1)/capacity()); }
        public int page() {
            long elapsed = Math.max(0,owner.level.getGameTime()-owner.pageStart);
            return (int)Math.floorMod(owner.pageBase+elapsed/120,pages());
        }
        public int count() { return Math.min(capacity(),owner.menu.size()-page()*capacity()); }
        public int size() { return !wide ? count() : (count()+(right?0:1))/2; }
        public int start() { return page()*capacity()+(right ? (count()+1)/2 : 0); }
    }

    /** An isolated pair shares the viewer's left board. Longer rows remain independent. */
    public Spread spread() {
        var left = getBlockState().getValue(MenuBoardBlock.FACING).getClockWise();
        var right = left.getOpposite();
        var a = neighbor(left);
        var b = neighbor(right);
        if (a!=null && b==null && a.neighbor(left)==null) return new Spread(a,true,true);
        if (b!=null && a==null && b.neighbor(right)==null) return new Spread(this,true,false);
        return new Spread(this,false,false);
    }

    public void turn(boolean shuffle) {
        var view = spread();
        var owner = view.owner();
        if (owner.menu.size()<2) return;
        if (shuffle || view.pages()==1) {
            // Shuffle the last scan without searching thousands of blocks on every click.
            if (owner.stockOrder.isEmpty()) return;
            var oldFirst = owner.menu.get(0).item();
            for (int attempt=0; attempt<32; attempt++) {
                owner.shuffleSeed = level.random.nextLong();
                owner.menu.clear();
                owner.menu.addAll(owner.stockOrder);
                java.util.Collections.shuffle(owner.menu,new java.util.Random(owner.shuffleSeed));
                if (!ItemStack.isSameItemSameComponents(oldFirst,owner.menu.get(0).item())) break;
            }
            owner.pageBase = 0;
        } else owner.pageBase = (view.page()+1)%view.pages();
        owner.pageStart = level.getGameTime();
        owner.setChanged();
        level.sendBlockUpdated(owner.worldPosition,owner.getBlockState(),owner.getBlockState(),3);
        level.playSound(null,worldPosition,net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,net.minecraft.sounds.SoundSource.BLOCKS,0.6f,1f);
    }


    public MenuBoardBlockEntity(BlockPos pos, BlockState state) {
        super(BentoRegistry.MENU_BOARD_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MenuBoardBlockEntity be) {
        if (++be.tick % 40 != 1) return;
        var found = ItemStackLinkedSet.createTypeAndComponentsSet();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int r = RegisterBlockEntity.RANGE;
        for (int x = -r; x <= r; x++)
            for (int y = -3; y <= 3; y++)
                for (int z = -r; z <= r; z++) {
                    m.setWithOffset(pos, x, y, z);
                    if (!level.isLoaded(m) || !(level.getBlockState(m).getBlock() instanceof CounterBlock)) continue;
                    if (!(level.getBlockEntity(m) instanceof CounterBlockEntity c)) continue;
                    for (int i = 0; i < c.getContainerSize(); i++) {
                        ItemStack s = c.getItem(i);
                        if (Pricing.isServable(s)) found.add(s);
                    }
                }
        List<Entry> next = new ArrayList<>();
        for (ItemStack s : found) next.add(new Entry(s.copyWithCount(1), Pricing.mealPrice(s)));
        be.stockOrder = List.copyOf(next);
        if (be.shuffleSeed!=0) java.util.Collections.shuffle(next,new java.util.Random(be.shuffleSeed));
        boolean same = next.size() == be.menu.size();
        for (int i = 0; same && i < next.size(); i++)
            same = ItemStack.isSameItemSameComponents(next.get(i).item(), be.menu.get(i).item()) && next.get(i).price() == be.menu.get(i).price();
        if (!same) {
            be.menu.clear();
            be.menu.addAll(next);
            be.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        ListTag l = new ListTag();
        for (Entry e : menu) {
            CompoundTag t = new CompoundTag();
            t.put("Stack", e.item().save(reg));
            t.putInt("Price", e.price());
            l.add(t);
        }
        tag.putLong("PageStart",pageStart);
        tag.putInt("PageBase",pageBase);
        tag.putLong("Shuffle",shuffleSeed);
        tag.put("Menu", l);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        pageStart = tag.getLong("PageStart");
        pageBase = tag.getInt("PageBase");
        shuffleSeed = tag.getLong("Shuffle");
        menu.clear();
        for (Tag t : tag.getList("Menu", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            if (c.contains("Stack")) {
                ItemStack.parse(reg,c.getCompound("Stack")).ifPresent(stack -> menu.add(new Entry(stack,c.getInt("Price"))));
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(c.getString("Item"));
            if (id != null) menu.add(new Entry(new ItemStack(BuiltInRegistries.ITEM.get(id)), c.getInt("Price")));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag t = new CompoundTag();
        saveAdditional(t, reg);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
