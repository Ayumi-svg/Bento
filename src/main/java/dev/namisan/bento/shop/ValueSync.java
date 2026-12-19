package dev.namisan.bento.shop;

import dev.namisan.bento.Bento;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

/** Computes item values on the server (start + /reload) and sends them to players. */
public final class ValueSync {
    public record Values(int[] ids, float[] vals, double mult, double food) implements CustomPacketPayload {
        public static final Type<Values> TYPE = new Type<>(Bento.id("values"));
        public static final StreamCodec<ByteBuf, Values> CODEC = StreamCodec.of((buf, p) -> {
            FriendlyByteBuf b = new FriendlyByteBuf(buf);
            b.writeVarInt(p.ids.length);
            for (int i = 0; i < p.ids.length; i++) { b.writeVarInt(p.ids[i]); b.writeFloat(p.vals[i]); }
            b.writeDouble(p.mult); b.writeDouble(p.food);
        }, buf -> {
            FriendlyByteBuf b = new FriendlyByteBuf(buf);
            int n = b.readVarInt();
            int[] ids = new int[n]; float[] vals = new float[n];
            for (int i = 0; i < n; i++) { ids[i] = b.readVarInt(); vals[i] = b.readFloat(); }
            double m = b.readDouble();
            return new Values(ids, vals, m, b.readDouble());
        });
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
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
        e.getRelevantPlayers().forEach(p -> send(p));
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
        if (p.connection != null && p.connection.hasChannel(Values.TYPE)) PacketDistributor.sendToPlayer(p, packet);
    }

    public static void onClient(Values v, IPayloadContext ctx) {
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
