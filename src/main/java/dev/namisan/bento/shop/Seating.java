package dev.namisan.bento.shop;

import dev.namisan.bento.block.ChairBlock;
import dev.namisan.bento.block.TableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * What counts as a seat or a table, so chairs and tables from other furniture
 * mods work too. Uses the tags bento:seats / bento:tables, plus block names
 * ("..._chair", "..._stool", "..._bench", "..._table").
 */
public final class Seating {
    public static final TagKey<Block> SEATS = TagKey.create(Registries.BLOCK, dev.namisan.bento.Bento.id("seats"));
    public static final TagKey<Block> TABLES = TagKey.create(Registries.BLOCK, dev.namisan.bento.Bento.id("tables"));
    public static final TagKey<Block> NOT_SEATING = TagKey.create(Registries.BLOCK, dev.namisan.bento.Bento.id("not_furniture"));
    private static final String[] WORKSTATIONS = {"crafting", "enchant", "fletching", "smithing", "cartography", "loom", "potion",
            "brewing", "alchemy", "workbench", "craft", "anvil", "research", "infusion", "altar", "drafting", "sawmill", "cutting"};

    public static boolean isSeat(BlockState s) {
        if (s.getBlock() instanceof ChairBlock || s.is(SEATS)) return true;
        if (s.is(NOT_SEATING)) return false;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        for (String w : WORKSTATIONS) if (path.contains(w)) return false;
        return path.endsWith("chair") || path.endsWith("stool") || path.endsWith("bench") || path.endsWith("_seat")
                || path.contains("chair_") || path.contains("stool_");
    }

    public static boolean isTable(BlockState s) {
        if (s.getBlock() instanceof TableBlock || s.is(TABLES)) return true;
        if (s.is(NOT_SEATING)) return false;
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        if (!(path.endsWith("table") || path.contains("table_"))) return false;
        for (String w : WORKSTATIONS) if (path.contains(w)) return false;
        return true;
    }

    /** Is this a seat with a table right next to it? */
    public static boolean isDiningSeat(BlockGetter level, BlockPos pos) {
        return isSeat(level.getBlockState(pos)) && tableSide(level, pos) != null;
    }

    /** Direction from the seat to its table (Bento chairs: the way they face). */
    public static Direction tableSide(BlockGetter level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof ChairBlock && isTable(level.getBlockState(pos.relative(s.getValue(ChairBlock.FACING)))))
            return s.getValue(ChairBlock.FACING);
        if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            // most modded chairs face where you sit; try that way first, then its opposite
            Direction f = s.getValue(BlockStateProperties.HORIZONTAL_FACING);
            if (isTable(level.getBlockState(pos.relative(f)))) return f;
            if (isTable(level.getBlockState(pos.relative(f.getOpposite())))) return f.getOpposite();
        }
        for (Direction d : Direction.Plane.HORIZONTAL) if (isTable(level.getBlockState(pos.relative(d)))) return d;
        return null;
    }

    /** Height of the sitting surface above the block's bottom. */
    public static double seatHeight(BlockGetter level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof ChairBlock) return 9.5 / 16.0;
        var shape = s.getCollisionShape(level, pos);
        if (shape.isEmpty()) return 0.5;
        // take the highest flat part near the middle of the block (skips tall backrests)
        double best = 0;
        for (var box : shape.toAabbs()) {
            boolean central = box.minX <= 0.5 && box.maxX >= 0.5 && box.minZ <= 0.5 && box.maxZ >= 0.5;
            if (central && box.maxY <= 0.8) best = Math.max(best, box.maxY);
        }
        return best > 0 ? best : 0.5;
    }

    /** Someone (a player, a mob, another customer) is already sitting on this seat. */
    public static boolean occupied(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.entity.Entity except) {
        var box = new net.minecraft.world.phys.AABB(pos).inflate(0.05, 0.6, 0.05);
        for (var e : level.getEntities((net.minecraft.world.entity.Entity) null, box, net.minecraft.world.entity.Entity::isVehicle))
            for (var p : e.getPassengers()) if (p != except) return true;
        return false;
    }

    /** A Bento customer is sitting right here. */
    public static boolean customerSeated(net.minecraft.world.level.Level level, BlockPos pos) {
        var box = new net.minecraft.world.phys.AABB(pos).inflate(0.05, 0.6, 0.05);
        return !level.getEntitiesOfClass(dev.namisan.bento.entity.CustomerEntity.class, box, net.minecraft.world.entity.Entity::isPassenger).isEmpty();
    }

    private Seating() {}
}
