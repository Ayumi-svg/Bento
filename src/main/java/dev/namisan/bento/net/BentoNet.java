package dev.namisan.bento.net;

import dev.namisan.bento.Bento;
import dev.namisan.bento.block.RegisterBlockEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLEnvironment;

public final class BentoNet {
    /** Server -> client: open or refresh a shop screen. kind 0 = shop, 1 = checkout. */
    public record ShopView(BlockPos pos, int kind, CompoundTag data) {}
    public record ShopAction(BlockPos pos, int action, String arg) {}
    public static final net.minecraftforge.network.simple.SimpleChannel CHANNEL =
        net.minecraftforge.network.NetworkRegistry.newSimpleChannel(Bento.id("main"),()->"1","1"::equals,"1"::equals);
    public static void send(ServerPlayer player,Object msg){
        CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(()->player),msg);
    }
    public static void register(){
        CHANNEL.messageBuilder(ShopView.class,0,net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->{b.writeBlockPos(m.pos);b.writeVarInt(m.kind);b.writeNbt(m.data);})
            .decoder(b->new ShopView(b.readBlockPos(),b.readVarInt(),b.readNbt()))
            .consumerMainThread((m,c)->onView(m,c.get())).add();
        CHANNEL.messageBuilder(ShopAction.class,1,net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->{b.writeBlockPos(m.pos);b.writeVarInt(m.action);b.writeUtf(m.arg);})
            .decoder(b->new ShopAction(b.readBlockPos(),b.readVarInt(),b.readUtf()))
            .consumerMainThread((m,c)->onAction(m,c.get())).add();
        CHANNEL.messageBuilder(HudSync.Hud.class,2,net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->{b.writeBlockPos(m.pos());b.writeNbt(m.data());})
            .decoder(b->new HudSync.Hud(b.readBlockPos(),b.readNbt()))
            .consumerMainThread((m,c)->HudSync.onClient(m,c.get())).add();
        CHANNEL.messageBuilder(dev.namisan.bento.shop.ValueSync.Values.class,3,net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
            .encoder(dev.namisan.bento.shop.ValueSync.Values::write)
            .decoder(dev.namisan.bento.shop.ValueSync.Values::read)
            .consumerMainThread((m,c)->dev.namisan.bento.shop.ValueSync.onClient(m,c.get())).add();
    }

    private static void onView(ShopView v, net.minecraftforge.network.NetworkEvent.Context ctx) {
        if (FMLEnvironment.dist.isClient()) ctx.enqueueWork(() -> dev.namisan.bento.client.ClientHooks.onShopView(v));
    }

    private static void onAction(ShopAction a, net.minecraftforge.network.NetworkEvent.Context ctx) {
        ctx.enqueueWork(() -> {
            ServerPlayer p=ctx.getSender(); if(p==null)return;
            if (p.distanceToSqr(a.pos().getCenter()) > 64) return;
            if (!p.level().isLoaded(a.pos())) return;
            if (p.level().getBlockEntity(a.pos()) instanceof dev.namisan.bento.block.MenuBoardBlockEntity board)
                board.edit(p,a.action(),a.arg());
            else if (a.action()>=0 && p.level().getBlockEntity(a.pos()) instanceof RegisterBlockEntity r) r.action(p, a.action(), a.arg());
        });
    }

    private static boolean canReceive(ServerPlayer p) {
        return p.connection != null;
    }

    public static void sendReport(ServerPlayer player,RegisterBlockEntity r,CompoundTag report) {
        if(canReceive(player)) dev.namisan.bento.net.BentoNet.send(player,new ShopView(r.getBlockPos(),3,report.copy()));
    }

    public static void refreshShop(ServerPlayer p,RegisterBlockEntity r) {
        if (canReceive(p)) dev.namisan.bento.net.BentoNet.send(p,new ShopView(r.getBlockPos(),2,r.snapshot(p.serverLevel(),p)));
    }
    public static void sendShop(ServerPlayer p, RegisterBlockEntity r) {
        if (!canReceive(p)) return;
        dev.namisan.bento.net.BentoNet.send(p, new ShopView(r.getBlockPos(), 0, r.snapshot(p.serverLevel(), p)));
    }

    public static void sendCheckout(ServerPlayer p, RegisterBlockEntity r, CompoundTag data) {
        if (!canReceive(p)) return;
        dev.namisan.bento.net.BentoNet.send(p, new ShopView(r.getBlockPos(), 1, data));
    }

    public static void sendMenu(ServerPlayer p,BlockPos pos) {
        if(canReceive(p)) dev.namisan.bento.net.BentoNet.send(p,new ShopView(pos,4,new CompoundTag()));
    }

    private BentoNet() {}
}
