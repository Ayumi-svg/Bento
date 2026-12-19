package dev.namisan.bento.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A chair faces the way a diner sits. Place it facing a table. */
public class ChairBlock extends Block {
    public static final MapCodec<ChairBlock> CODEC = simpleCodec(ChairBlock::new);
    public static final DirectionProperty FACING = FacingBlock.FACING;
    private static final VoxelShape[] SHAPES = FacingBlock.all(Shapes.or(Block.box(2, 0, 2, 14, 9.5, 14), Block.box(2, 9.5, 11.5, 14, 19, 14.5)));

    public ChairBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { FacingBlock.define(b); }

    /** Faces away from the player, so placing it while looking at a table points it at the table. */
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        for (Direction d : Direction.Plane.HORIZONTAL)
            if (dev.namisan.bento.shop.Seating.isTable(ctx.getLevel().getBlockState(pos.relative(d))))
                return defaultBlockState().setValue(FACING, d);
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override protected BlockState rotate(BlockState s, Rotation r) { return FacingBlock.rotate(s, r); }
    @Override protected BlockState mirror(BlockState s, Mirror m) { return FacingBlock.mirror(s, m); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPES[s.getValue(FACING).get2DDataValue()]; }

    public static boolean byTable(BlockGetter level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL)
            if (dev.namisan.bento.shop.Seating.isTable(level.getBlockState(pos.relative(d)))) return true;
        return false;
    }
}
