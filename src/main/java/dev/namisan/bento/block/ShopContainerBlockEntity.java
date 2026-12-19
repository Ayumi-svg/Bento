package dev.namisan.bento.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Small synced inventory used by shelves and serving counters. */
public abstract class ShopContainerBlockEntity extends BlockEntity implements Container, MenuProvider {
    protected final NonNullList<ItemStack> items;

    protected ShopContainerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int size) {
        super(type, pos, state);
        items = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    @Override public int getContainerSize() { return items.size(); }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int i) { return items.get(i); }

    @Override
    public ItemStack removeItem(int i, int n) {
        ItemStack s = ContainerHelper.removeItem(items, i, n);
        if (!s.isEmpty()) changed();
        return s;
    }

    @Override public ItemStack removeItemNoUpdate(int i) { return ContainerHelper.takeItem(items, i); }

    @Override
    public void setItem(int i, ItemStack s) {
        items.set(i, s);
        s.limitSize(getMaxStackSize(s));
        changed();
    }

    @Override public boolean stillValid(Player p) { return Container.stillValidBlockEntity(this, p); }
    @Override public void clearContent() { items.clear(); changed(); }

    public final Bouncy bounce = new Bouncy();

    @Override
    public boolean triggerEvent(int id, int param) {
        return bounce.trigger(level, id) || super.triggerEvent(id, param);
    }

    /** Plays the squash on clients. */
    public void bounce() {
        if (level != null && !level.isClientSide) level.blockEvent(worldPosition, getBlockState().getBlock(), 1, 0);
    }

    public void changed() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        ContainerHelper.saveAllItems(tag, items, true, reg);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        items.clear();
        ContainerHelper.loadAllItems(tag, items, reg);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag t = new CompoundTag();
        saveAdditional(t, reg);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
