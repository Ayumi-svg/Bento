package dev.namisan.bento.client;

import dev.namisan.bento.Bento;
import dev.namisan.bento.client.ui.WaiterHud;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent.ClientTickEvent;

@EventBusSubscriber(modid = Bento.MODID, value = Dist.CLIENT)
public final class ClientTicks {
    @SubscribeEvent
    static void commands(net.minecraftforge.client.event.RegisterClientCommandsEvent e) {
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("bento")
            .then(net.minecraft.commands.Commands.literal("dev")
                .then(net.minecraft.commands.Commands.literal("preview")
                    .executes(ctx->dev.namisan.bento.client.ui.ReportScreen.preview()))));
    }

    @SubscribeEvent
    static void tick(ClientTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        var mc = net.minecraft.client.Minecraft.getInstance();
        dev.namisan.bento.client.ui.ReportScreen.checkMorning(mc);
        while (BentoClient.WARDROBE.consumeClick()) {
            if (mc.screen == null && mc.player != null) mc.setScreen(new WardrobeScreen(null, null));
        }
        while (BentoClient.HUD_KEY.consumeClick()) WaiterHud.toggle();
    }
    @SubscribeEvent
    static void inspect(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (e.getEntity() != mc.player || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || !e.getItemStack().isEmpty() || mc.player.isShiftKeyDown() || mc.screen != null) return;
        if (e.getTarget() instanceof dev.namisan.bento.entity.BentoNpc npc) {
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            mc.player.playSound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,0.45f,1.1f);
            mc.setScreen(new ProfileScreen(npc));
        }
    }
    private ClientTicks() {}
}
