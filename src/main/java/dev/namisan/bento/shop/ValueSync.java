package dev.namisan.bento.shop;

import dev.namisan.bento.Bento;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.OnDatapackSyncEvent;

import java.util.HashMap;
import java.util.Map;

/** Computes item values on the server (start + /reload) and sends them to players. */
public final class ValueSync {
    public record Values(int[] ids, float[] vals, double mult, double food) {
        public static void write(Values p,FriendlyByteBuf b){
            b.writeVarInt(p.ids.length);
            for (int i = 0; i < p.ids.length; i++) { b.writeVarInt(p.ids[i]); b.writeFloat(p.vals[i]); }
            b.writeDouble(p.mult); b.writeDouble(p.food);
        }
        public static Values read(FriendlyByteBuf b){
            int n=b.readVarInt();
            if(n<0 || n>b.readableBytes()/5)throw new IllegalArgumentException("Invalid item count");
            int[] ids = new int[n]; float[] vals = new float[n];
            for (int i = 0; i < n; i++) { ids[i] = b.readVarInt(); vals[i] = b.readFloat(); }
            double m = b.readDouble();
            return new Values(ids, vals, m, b.readDouble());
        }

    }

    private static Values packet;

    public static void onSync(OnDatapackSyncEvent e) {
        if (e.getPlayer() == null || packet == null) {
            Valuation.VALUES = Valuation.compute(e.getPlayerList().getServer());
            Map<Item, Double> v = Valuation.VALUES;
            int[] ids = new int[v.size()]; float[] vals = new float[v.size()];
            int k = 0;
            for (var en : v.entrySet()) { ids[k] = BuiltInRegistries.ITEM.getId(en.getKey()); vals[k] = en.getValue().floatValue(); k++; }
            packet = new Values(ids, vals, dev.namisan.bento.BentoConfig.mult(), dev.namisan.bento.BentoConfig.foodBoost());
        }
        if(e.getPlayer()!=null)send(e.getPlayer()); else e.getPlayerList().getPlayers().forEach(ValueSync::send);
    }

    /** Recompute prices now and send them to everyone (used when the config changes in-game). */
    public static void recomputeAll(net.minecraft.server.MinecraftServer server) {
        packet = null;
        Valuation.VALUES = Valuation.compute(server);
        Map<Item, Double> v = Valuation.VALUES;
        int[] ids = new int[v.size()]; float[] vals = new float[v.size()];
        int k = 0;
        for (var en : v.entrySet()) { ids[k] = BuiltInRegistries.ITEM.getId(en.getKey()); vals[k] = en.getValue().floatValue(); k++; }
        packet = new Values(ids, vals, dev.namisan.bento.BentoConfig.mult(), dev.namisan.bento.BentoConfig.foodBoost());
        server.getPlayerList().getPlayers().forEach(ValueSync::send);
    }

    private static void send(ServerPlayer p) {
        if (p.connection != null) dev.namisan.bento.net.BentoNet.send(p, packet);
    }

    public static void onClient(Values v, net.minecraftforge.network.NetworkEvent.Context ctx) {
        ctx.enqueueWork(() -> {
            // in single player the integrated server already filled VALUES; same data either way
            Map<Item, Double> m = new HashMap<>();
            for (int i = 0; i < v.ids.length; i++) m.put(BuiltInRegistries.ITEM.byId(v.ids[i]), (double) v.vals[i]);
            Valuation.VALUES = m;
            dev.namisan.bento.BentoConfig.synced = v.mult; dev.namisan.bento.BentoConfig.syncedFood = v.food;
        });
    }

    private ValueSync() {}
}
