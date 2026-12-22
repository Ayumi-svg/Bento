package dev.namisan.bento.net;

import dev.namisan.bento.Bento;
import dev.namisan.bento.block.RegisterBlockEntity;
import dev.namisan.bento.block.ShelfBlockEntity;
import dev.namisan.bento.entity.CustomerEntity;
import dev.namisan.bento.entity.StaffEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLEnvironment;

import java.util.UUID;

/** Once a second, each shop tells nearby players how it's doing (for the waiter HUD). */
public final class HudSync {
    public static final double RANGE = 24;

    public record Hud(BlockPos pos, CompoundTag data) {}

    public static void broadcast(ServerLevel sl, RegisterBlockEntity r) {
        ServerPlayer[] near = sl.players().stream()
                .filter(p -> p.distanceToSqr(r.getBlockPos().getCenter()) < RANGE * RANGE)
                .filter(p -> p.connection != null)
                .toArray(ServerPlayer[]::new);
        CompoundTag notice=r.shifts.poll(sl.getGameTime());
        if (near.length == 0) return;
        CompoundTag t = new CompoundTag();
        int shoppers = 0, diners = 0, waiting = 0;
        boolean critic = false;
        String wantDish = null, missing = null;
        int urgent=Integer.MAX_VALUE;
        for (UUID u : r.customerIds()) {
            if (!(sl.getEntity(u) instanceof CustomerEntity c)) continue;
            if (c.kind == CustomerEntity.Kind.DINER) diners++; else shoppers++;
            if (c.waitingForFood()) {
                waiting++;
                if (wantDish==null) wantDish=c.order().getHoverName().getString();
                if(c.waiter==null && c.patience<urgent && r.counterWith(c.order())==null) {
                    urgent=c.patience;
                    missing=c.order().getHoverName().getString();
                }
            }
            if (c.critic()) critic = true;
        }
        boolean waiterWorking = false;
        for (UUID u : r.staff) if (sl.getEntity(u) instanceof StaffEntity s && s.role() == StaffEntity.Role.WAITER && s.working()) waiterWorking = true;
        CustomerEntity front = r.frontCustomer();
        boolean atTill = front != null && front.readyAtRegister(r) && !r.cashierWorking();
        long time = sl.getDayTime() % 24000L;
        boolean night = time >= 13000L;
        boolean stocked = false;
        for (BlockPos p : r.shelves()) if (sl.getBlockEntity(p) instanceof ShelfBlockEntity s && s.hasStock()) stocked = true;

        String alert = "";
        int kind = 0;
        if (atTill) { alert = "Customer at the register!"; kind = 2; }
        else if (waiting > 0 && !waiterWorking) { alert = "A table wants " + wantDish + "!"; kind = 2; }
        else if (missing!=null) { alert="Prepare "+missing; kind=2; }
        else if (critic) { alert = "A food critic is here!"; kind = 1; }
        else if (r.rushHour() && r.trading()) { alert = "Rush hour!"; kind = 1; }
        else if (r.trading() && !stocked && r.dishes().isEmpty()) { alert = "Stock shelves or set a menu."; kind = 1; }

        t.putInt("Stars", r.stars());
        t.putString("Name",r.displayName());
        t.putString("Level", RegisterBlockEntity.levelName(r.level()));
        t.putBoolean("Open", r.open);
        t.putBoolean("Trading",r.trading());
        t.putString("Status",r.shiftStatus());
        t.putUUID("ShopId",r.shopId);

        t.putBoolean("Night", night);
        t.putInt("Till", r.till);
        t.putInt("Today", r.today);
        t.putInt("Shoppers", shoppers);
        t.putInt("Queue", r.queueSize());
        t.putInt("Diners", diners);
        t.putInt("Waiting", waiting);
        t.putString("Hot", r.hotCategory() == null ? "" : r.hotCategory().label);
        t.putString("Alert", alert);
        t.putInt("AlertKind", kind);
        Hud hud = new Hud(r.getBlockPos(), t);
        Hud withCard = hud;
        if (notice!=null) {
            CompoundTag copy = t.copy();
            copy.put("ShiftCard",notice);
            withCard = new Hud(r.getBlockPos(),copy);
        }
        for (ServerPlayer p : near) {
            boolean show = notice!=null && dev.namisan.bento.shop.ShopIndex.closest(p,r.getBlockPos());
            dev.namisan.bento.net.BentoNet.send(p,show ? withCard : hud);
        }
    }

    public static void onClient(Hud h, net.minecraftforge.network.NetworkEvent.Context ctx) {
        if (FMLEnvironment.dist.isClient()) ctx.enqueueWork(() -> dev.namisan.bento.client.ui.WaiterHud.receive(h.pos(), h.data()));
    }

    private HudSync() {}
}
