package dev.namisan.bento.net;

import dev.namisan.bento.Bento;
import dev.namisan.bento.block.RegisterBlockEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.network.PacketDistributor;

public final class BentoNet {
    /** Server -> client: open or refresh a shop screen. kind 0 = shop, 1 = checkout. */
    public record ShopView(BlockPos pos, int kind, CompoundTag data) implements CustomPacketPayload {
        public static final Type<ShopView> TYPE = new Type<>(Bento.id("shop_view"));
        public static final StreamCodec<ByteBuf, ShopView> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, ShopView::pos,
                ByteBufCodecs.VAR_INT, ShopView::kind,
                ByteBufCodecs.COMPOUND_TAG, ShopView::data,
                ShopView::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client -> server: a button pressed in a shop screen. */
    public record ShopAction(BlockPos pos, int action, String arg) implements CustomPacketPayload {
        public static final Type<ShopAction> TYPE = new Type<>(Bento.id("shop_action"));
        public static final StreamCodec<ByteBuf, ShopAction> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, ShopAction::pos,
                ByteBufCodecs.VAR_INT, ShopAction::action,
                ByteBufCodecs.stringUtf8(64), ShopAction::arg,
                ShopAction::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("2");
        r.playToClient(ShopView.TYPE, ShopView.CODEC, BentoNet::onView);
        r.playToServer(ShopAction.TYPE, ShopAction.CODEC, BentoNet::onAction);
        r.playToClient(HudSync.Hud.TYPE, HudSync.Hud.CODEC, HudSync::onClient);
        r.playToClient(dev.namisan.bento.shop.ValueSync.Values.TYPE, dev.namisan.bento.shop.ValueSync.Values.CODEC, dev.namisan.bento.shop.ValueSync::onClient);
    }

    private static void onView(ShopView v, IPayloadContext ctx) {
        if (FMLEnvironment.dist.isClient()) ctx.enqueueWork(() -> dev.namisan.bento.client.ClientHooks.onShopView(v));
    }

    private static void onAction(ShopAction a, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            if (p.distanceToSqr(a.pos().getCenter()) > 64) return;
            if (!p.level().isLoaded(a.pos())) return;
            if (p.level().getBlockEntity(a.pos()) instanceof dev.namisan.bento.block.MenuBoardBlockEntity board)
                board.edit(p,a.action(),a.arg());
            else if (a.action()>=0 && p.level().getBlockEntity(a.pos()) instanceof RegisterBlockEntity r) r.action(p, a.action(), a.arg());
        });
    }

    private static boolean canReceive(ServerPlayer p) {
        return p.connection != null && p.connection.hasChannel(ShopView.TYPE);
    }

    public static void sendReport(ServerPlayer player,RegisterBlockEntity r,CompoundTag report) {
        if(canReceive(player)) PacketDistributor.sendToPlayer(player,new ShopView(r.getBlockPos(),3,report.copy()));
    }

    public static void refreshShop(ServerPlayer p,RegisterBlockEntity r) {
        if (canReceive(p)) PacketDistributor.sendToPlayer(p,new ShopView(r.getBlockPos(),2,r.snapshot(p.serverLevel(),p)));
    }
    public static void sendShop(ServerPlayer p, RegisterBlockEntity r) {
        if (!canReceive(p)) return;
        PacketDistributor.sendToPlayer(p, new ShopView(r.getBlockPos(), 0, r.snapshot(p.serverLevel(), p)));
    }

    public static void sendCheckout(ServerPlayer p, RegisterBlockEntity r, CompoundTag data) {
        if (!canReceive(p)) return;
        PacketDistributor.sendToPlayer(p, new ShopView(r.getBlockPos(), 1, data));
    }

    public static void sendMenu(ServerPlayer p,BlockPos pos) {
        if(canReceive(p)) PacketDistributor.sendToPlayer(p,new ShopView(pos,4,new CompoundTag()));
    }

    private BentoNet() {}
}
