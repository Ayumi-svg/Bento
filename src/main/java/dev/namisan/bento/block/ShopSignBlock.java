package dev.namisan.bento.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** OPEN / CLOSED sign. Flipping it opens or closes the nearest shop; it follows the register too. */
public class ShopSignBlock extends Block {
    public static final MapCodec<ShopSignBlock> CODEC = simpleCodec(ShopSignBlock::new);
    public static final DirectionProperty FACING = FacingBlock.FACING;
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    private static final VoxelShape[] SHAPES = FacingBlock.all(Shapes.or(Block.box(7, 0, 7, 9, 10, 9), Block.box(1, 10, 7, 15, 16.5, 9)));

    public ShopSignBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, true));
    }

    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, OPEN); }
    @Override protected BlockState rotate(BlockState s, Rotation r) { return FacingBlock.rotate(s, r); }
    @Override protected BlockState mirror(BlockState s, Mirror m) { return FacingBlock.mirror(s, m); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPES[s.getValue(FACING).get2DDataValue()]; }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = FacingBlock.place(this, ctx);
        RegisterBlockEntity r = RegisterBlockEntity.nearest(ctx.getLevel(), ctx.getClickedPos(), RegisterBlockEntity.RANGE);
        return r == null ? s : s.setValue(OPEN, r.trading());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        RegisterBlockEntity r = RegisterBlockEntity.nearest(level, pos, RegisterBlockEntity.RANGE);
        if (r == null) {
            level.setBlockAndUpdate(pos, state.cycle(OPEN));
        } else if (r.canUse(player)) {
            r.setOpen((ServerLevel) level, !r.open);
            player.displayClientMessage(Component.literal(r.shiftStatus()),true);
        } else {
            player.displayClientMessage(Component.literal("Only " + r.displayName() + "'s team can flip the sign."), true);
            return InteractionResult.CONSUME;
        }
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.6f, level.getBlockState(pos).getValue(OPEN) ? 1.6f : 1.0f);
        return InteractionResult.CONSUME;
    }
}
