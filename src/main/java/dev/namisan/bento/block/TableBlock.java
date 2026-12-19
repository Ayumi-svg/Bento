package dev.namisan.bento.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Dining table that joins with its neighbours: shared top, rails only on open edges, legs only on outer corners. */
public class TableBlock extends Block {
    public static final MapCodec<TableBlock> CODEC = simpleCodec(TableBlock::new);
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH, EAST = BlockStateProperties.EAST,
            SOUTH = BlockStateProperties.SOUTH, WEST = BlockStateProperties.WEST;
    private static final VoxelShape TOP = Block.box(0, 11, 0, 16, 15, 16);
    private static final VoxelShape LEG_NW = Block.box(1, 0, 1, 3.5, 11, 3.5), LEG_NE = Block.box(12.5, 0, 1, 15, 11, 3.5),
            LEG_SE = Block.box(12.5, 0, 12.5, 15, 11, 15), LEG_SW = Block.box(1, 0, 12.5, 3.5, 11, 15);
    private static final VoxelShape[] SHAPES = new VoxelShape[16];
    static {
        for (int m = 0; m < 16; m++) {
            boolean n = (m & 1) != 0, e = (m & 2) != 0, s = (m & 4) != 0, w = (m & 8) != 0;
            VoxelShape v = TOP;
            if (!n && !w) v = Shapes.or(v, LEG_NW);
            if (!n && !e) v = Shapes.or(v, LEG_NE);
            if (!s && !e) v = Shapes.or(v, LEG_SE);
            if (!s && !w) v = Shapes.or(v, LEG_SW);
            SHAPES[m] = v;
        }
    }

    public TableBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
    }

    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(NORTH, EAST, SOUTH, WEST); }

    private static BooleanProperty prop(Direction d) {
        return switch (d) { case NORTH -> NORTH; case EAST -> EAST; case SOUTH -> SOUTH; default -> WEST; };
    }

    private BlockState connect(BlockState s, LevelAccessor l, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) s = s.setValue(prop(d), l.getBlockState(p.relative(d)).getBlock() instanceof TableBlock);
        return s;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) { return connect(defaultBlockState(), ctx.getLevel(), ctx.getClickedPos()); }

    @Override
    protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
        if (d.getAxis().isHorizontal()) return s.setValue(prop(d), n.getBlock() instanceof TableBlock);
        return s;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        int m = (s.getValue(NORTH) ? 1 : 0) | (s.getValue(EAST) ? 2 : 0) | (s.getValue(SOUTH) ? 4 : 0) | (s.getValue(WEST) ? 8 : 0);
        return SHAPES[m];
    }
}
