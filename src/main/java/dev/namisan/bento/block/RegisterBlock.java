package dev.namisan.bento.block;

import com.mojang.serialization.MapCodec;
import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.net.BentoNet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RegisterBlock extends BaseEntityBlock {
    public static final MapCodec<RegisterBlock> CODEC = simpleCodec(RegisterBlock::new);
    public static final DirectionProperty FACING = FacingBlock.FACING;
    private static final VoxelShape[] SHAPES = FacingBlock.all(net.minecraft.world.phys.shapes.Shapes.or(Block.box(1, 0, 1.5, 15, 9.5, 15), Block.box(2.5, 9.5, 9.5, 13.5, 15.5, 13.5)));

    public RegisterBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { FacingBlock.define(b); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) { return FacingBlock.place(this, ctx); }
    @Override protected BlockState rotate(BlockState s, Rotation r) { return FacingBlock.rotate(s, r); }
    @Override protected BlockState mirror(BlockState s, Mirror m) { return FacingBlock.mirror(s, m); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPES[s.getValue(FACING).get2DDataValue()]; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new RegisterBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, BentoRegistry.REGISTER_BE.get(), RegisterBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player p && level.getBlockEntity(pos) instanceof RegisterBlockEntity r) {
            r.setOwner(p);
            if (stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) r.shopName = stack.getHoverName().getString();
            r.setChanged();
        }
        if (!level.isClientSide) level.blockEvent(pos, this, 2, 0);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof RegisterBlockEntity r && player instanceof ServerPlayer sp) {
            r.setOwner(player);
            if (!r.canUse(player)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(r.displayName() + " is run by its team. Ask them to invite you!"), true);
                return InteractionResult.CONSUME;
            }
            r.scan((ServerLevel) level);
            CompoundTag checkout = r.cashierWorking() ? null : r.checkoutData();
            if (checkout != null && !player.isShiftKeyDown()) BentoNet.sendCheckout(sp, r, checkout);
            else BentoNet.sendShop(sp, r);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof RegisterBlockEntity r)
            r.onBroken(sl);
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.triggerEvent(id, param);
    }
}
