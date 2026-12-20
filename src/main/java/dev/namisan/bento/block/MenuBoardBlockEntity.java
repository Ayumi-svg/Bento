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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;


public class MenuBoardBlockEntity extends BlockEntity {
    public record Entry(ItemStack item, int price) {}
    public final List<Entry> menu = new ArrayList<>();
    private long revision;
    private List<Entry> legacy;

    @Override public void onLoad() {
        super.onLoad();
        if(legacy==null || level==null || level.isClientSide) return;
        // Neighbor queries are only safe after the chunk has finished loading.
        if(spread().right()) {
            menu.clear();
            menu.addAll(legacy.subList(Math.min(9,legacy.size()),legacy.size()));
        }
        legacy=null;
        setChanged();
    }

    private MenuBoardBlockEntity neighbor(net.minecraft.core.Direction d) {
        BlockPos p = worldPosition.relative(d);
        if (level == null || !level.isLoaded(p) || !(level.getBlockEntity(p) instanceof MenuBoardBlockEntity other)) return null;
        return other.getBlockState().getValue(MenuBoardBlock.FACING)==getBlockState().getValue(MenuBoardBlock.FACING) ? other : null;
    }

    public record Spread(MenuBoardBlockEntity owner, MenuBoardBlockEntity other, boolean right) {
        public boolean wide() { return other!=null; }
        public int capacity() { return wide()?18:9; }
        public List<Entry> entries() {
            if (!wide()) return List.copyOf(owner.menu);
            var all=new ArrayList<>(owner.menu);
            all.addAll(other.menu);
            return all;
        }
        public String stamp() {
            return owner.revision+"."+(wide()?other.revision:"s")+"."+owner.worldPosition.asLong();
        }
    }

    /** An isolated pair shares the viewer's left board. Longer rows remain independent. */
    public Spread spread() {
        var left = getBlockState().getValue(MenuBoardBlock.FACING).getClockWise();
        var right = left.getOpposite();
        var a = neighbor(left);
        var b = neighbor(right);
        if (a!=null && b==null && a.neighbor(left)==null) return new Spread(a,this,true);
        if (b!=null && a==null && b.neighbor(right)==null) return new Spread(this,b,false);
        return new Spread(this,null,false);
    }

    private void replace(List<Entry> list) {
        menu.clear();
        menu.addAll(list);
        revision++;
        setChanged();
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);
    }

    private void store(Spread view,List<Entry> all) {
        int split=Math.min(9,all.size());
        view.owner().replace(all.subList(0,split));
        if(view.wide()) view.other().replace(all.subList(split,all.size()));
    }

    public boolean addDish(ItemStack sample) {
        var view=spread();
        var all=new ArrayList<>(view.entries());
        if(all.size()>=view.capacity() || sample.isEmpty() || !Pricing.isServable(sample)
            || !sample.isItemEnabled(level.enabledFeatures())
            || all.stream().anyMatch(e->ItemStack.isSameItemSameComponents(e.item(),sample))) return false;
        var one=sample.copyWithCount(1);
        all.add(new Entry(one,Pricing.mealPrice(one)));
        store(view,all);
        return true;
    }

    public void shuffle() {
        var view=spread();
        var all=new ArrayList<>(view.entries());
        if(all.size()<2) return;
        var first=all.get(0);
        java.util.Collections.shuffle(all,new java.util.Random(level.random.nextLong()));
        if(first==all.get(0)) java.util.Collections.rotate(all,1);
        store(view,all);
        level.playSound(null,worldPosition,net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,net.minecraft.sounds.SoundSource.BLOCKS,0.6f,1f);
    }

    public boolean editable(net.minecraft.world.entity.player.Player player) {
        if(player.isSpectator() || !player.mayBuild()) return false;
        var view=spread();
        for(var board : view.wide()?List.of(view.owner(),view.other()):List.of(this)) {
            var r=RegisterBlockEntity.nearest(level,board.worldPosition,RegisterBlockEntity.RANGE);
            if(r!=null && !r.isMember(player) && !r.isOwner(player) && r.membersOnly) return false;
        }
        return true;
    }

    public void edit(net.minecraft.server.level.ServerPlayer player,int action,String arg) {
        if(!editable(player)) return;
        var view=spread();
        if(action==-1) shuffle();
        else if(action==-2) addDish(player.getMainHandItem());
        else if(action==-3) {
            int id;
            try { id=Integer.parseInt(arg); } catch(NumberFormatException invalid) { return; }
            if(id>=0 && id<BuiltInRegistries.ITEM.size()) addDish(BuiltInRegistries.ITEM.byId(id).getDefaultInstance());
        } else if(action<=-4 && action>=-21 && arg.equals(view.stamp())) {
            int slot=-4-action;
            var all=new ArrayList<>(view.entries());
            if(slot<all.size()) {
                all.remove(slot);
                store(view,all);
            }
        }
    }

    public MenuBoardBlockEntity(BlockPos pos, BlockState state) {
        super(BentoRegistry.MENU_BOARD_BE.get(), pos, state);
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
        tag.putLong("Revision",revision);
        tag.putBoolean("Curated",true);
        tag.put("Menu", l);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        revision=tag.getLong("Revision");
        menu.clear();
        // Old paired boards each cached the same stock. Split the saved list once.
        legacy=null;
        for (Tag t : tag.getList("Menu", Tag.TAG_COMPOUND)) {
            if(menu.size()==18) break;
            CompoundTag c = (CompoundTag) t;
            if (c.contains("Stack")) {
                ItemStack.parse(reg,c.getCompound("Stack")).ifPresent(stack -> menu.add(new Entry(stack,c.getInt("Price"))));
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(c.getString("Item"));
            if (id != null) menu.add(new Entry(new ItemStack(BuiltInRegistries.ITEM.get(id)), c.getInt("Price")));
        }
        if(!tag.getBoolean("Curated")) legacy=List.copyOf(menu);
        if(menu.size()>9) menu.subList(9,menu.size()).clear();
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
