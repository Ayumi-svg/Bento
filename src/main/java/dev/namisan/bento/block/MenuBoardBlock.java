package dev.namisan.bento.block;

import com.mojang.serialization.MapCodec;
import dev.namisan.bento.BentoRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Wall menu: shows what's on the nearby serving counters, with prices. */
public class MenuBoardBlock extends BaseEntityBlock {
    public static final MapCodec<MenuBoardBlock> CODEC = simpleCodec(MenuBoardBlock::new);
    public static final DirectionProperty FACING = FacingBlock.FACING;
    private static final VoxelShape[] SHAPES = FacingBlock.all(Block.box(0, 2, 13, 16, 16, 16));

    public MenuBoardBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override protected BlockState rotate(BlockState s, Rotation r) { return FacingBlock.rotate(s, r); }
    @Override protected BlockState mirror(BlockState s, Mirror m) { return FacingBlock.mirror(s, m); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPES[s.getValue(FACING).get2DDataValue()]; }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MenuBoardBlockEntity board)
            board.turn(player.isShiftKeyDown());
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Hangs on the wall you click: faces away from it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction d = ctx.getClickedFace().getAxis().isHorizontal() ? ctx.getClickedFace() : ctx.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, d);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new MenuBoardBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, BentoRegistry.MENU_BOARD_BE.get(), MenuBoardBlockEntity::serverTick);
    }
}
