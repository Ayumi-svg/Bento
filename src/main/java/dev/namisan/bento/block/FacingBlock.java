package dev.namisan.bento.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Helpers for horizontal blocks whose front faces the player who placed them. */
final class FacingBlock {
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    static BlockState place(Block b, BlockPlaceContext ctx) {
        return b.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    static void define(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    static BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
    static BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }

    /** Rotates a shape authored facing north into the given direction. */
    static VoxelShape rotated(VoxelShape north, Direction to) {
        VoxelShape[] buf = {north, Shapes.empty()};
        int times = switch (to) { case EAST -> 1; case SOUTH -> 2; case WEST -> 3; default -> 0; };
        for (int i = 0; i < times; i++) {
            buf[0].forAllBoxes((x1, y1, z1, x2, y2, z2) -> buf[1] = Shapes.or(buf[1], Shapes.box(1 - z2, y1, x1, 1 - z1, y2, x2)));
            buf[0] = buf[1];
            buf[1] = Shapes.empty();
        }
        return buf[0];
    }

    @SuppressWarnings("unused")
    static VoxelShape shape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c, VoxelShape[] byDir) {
        return byDir[s.getValue(FACING).get2DDataValue()];
    }

    static VoxelShape[] all(VoxelShape north) {
        VoxelShape[] out = new VoxelShape[4];
        for (Direction d : Direction.Plane.HORIZONTAL) out[d.get2DDataValue()] = rotated(north, d);
        return out;
    }

    private FacingBlock() {}
}
