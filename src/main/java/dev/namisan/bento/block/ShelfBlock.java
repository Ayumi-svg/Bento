package dev.namisan.bento.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ShelfBlock extends BaseEntityBlock {
    public enum Variant { SHELF, CRATE, CASE }
    public static final MapCodec<ShelfBlock> CODEC = simpleCodec(ShelfBlock::new);
    public static final DirectionProperty FACING = FacingBlock.FACING;
    private static final VoxelShape[] CRATE_SHAPES = FacingBlock.all(Shapes.or(Block.box(0, 0, 8.5, 16, 13, 16), Block.box(0, 0, 1, 16, 6, 8.5)));
    private static final VoxelShape[] CASE_SHAPES = FacingBlock.all(Block.box(0, 0, 0, 16, 16, 16));
    private static final VoxelShape[] SHAPES = FacingBlock.all(Shapes.or(
            Block.box(0, 0, 14, 16, 16, 16),
            Block.box(0, 0, 2, 2, 16, 16),
            Block.box(14, 0, 2, 16, 16, 16),
            Block.box(0, 14, 1, 16, 16, 16),
            Block.box(2, 0, 2, 14, 2, 14),
            Block.box(2, 7, 2, 14, 9, 14)));

    public final Variant variant;

    public ShelfBlock(Properties p) { this(p, Variant.SHELF); }

    public ShelfBlock(Properties p, Variant v) {
        super(p);
        this.variant = v;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { FacingBlock.define(b); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) { return FacingBlock.place(this, ctx); }
    @Override protected BlockState rotate(BlockState s, Rotation r) { return FacingBlock.rotate(s, r); }
    @Override protected BlockState mirror(BlockState s, Mirror m) { return FacingBlock.mirror(s, m); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        VoxelShape[] set = variant == Variant.CRATE ? CRATE_SHAPES : variant == Variant.CASE ? CASE_SHAPES : SHAPES;
        return set[s.getValue(FACING).get2DDataValue()];
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ShelfBlockEntity(pos, state); }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                                                  net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if(held.is(dev.namisan.bento.BentoRegistry.GUIDE_ICON.get())) return net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (held.isEmpty() || !(level.getBlockEntity(pos) instanceof ShelfBlockEntity be)) return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return net.minecraft.world.ItemInteractionResult.SUCCESS;
        net.minecraft.world.item.ItemStack left = be.stock(held.copy());
        if (left.getCount() == held.getCount()) return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!player.getAbilities().instabuild) player.setItemInHand(hand, left);
        be.bounce();
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_ADD_ITEM, net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, 1.1f);
        return net.minecraft.world.ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof ShelfBlockEntity be && player instanceof ServerPlayer sp)
            sp.openMenu(be, buf -> buf.writeBlockPos(pos));
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ShelfBlockEntity be) Containers.dropContents(level, pos, be);
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.triggerEvent(id, param);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) level.blockEvent(pos, this, 2, 0);
    }
}
