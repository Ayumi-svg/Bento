package dev.namisan.bento.shop;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Where each loaded shop's register currently is, so staff can find it after it moves. */
public final class ShopIndex {
    private static final Map<UUID, GlobalPos> SHOPS = new ConcurrentHashMap<>();

    public static void put(UUID id, ResourceKey<Level> dim, BlockPos pos) { SHOPS.put(id, GlobalPos.of(dim, pos)); }
    public static void remove(UUID id, BlockPos pos) { SHOPS.computeIfPresent(id, (k, v) -> v.pos().equals(pos) ? null : v); }
    public static GlobalPos find(UUID id) { return id == null ? null : SHOPS.get(id); }
    /** Resolve ties consistently with the HUD when a player stands between tills. */
    public static boolean closest(net.minecraft.server.level.ServerPlayer player,BlockPos selected) {
        double distance = player.distanceToSqr(selected.getCenter());
        for (var shop : SHOPS.values()) {
            if (shop.dimension()!=player.level().dimension() || shop.pos().equals(selected)) continue;
            BlockPos other=shop.pos();
            double d=player.distanceToSqr(other.getCenter());
            if ((d<distance || d==distance && other.compareTo(selected)<0)
                && player.level().isLoaded(other) && player.level().getBlockEntity(other) instanceof dev.namisan.bento.block.RegisterBlockEntity)
                return false;
        }
        return true;
    }

    private ShopIndex() {}
}
