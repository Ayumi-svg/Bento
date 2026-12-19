package dev.namisan.bento.client;

import dev.namisan.bento.Bento;
import dev.namisan.bento.client.ui.WaiterHud;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Bento.MODID, value = Dist.CLIENT)
public final class ClientTicks {
    @SubscribeEvent
    static void commands(net.neoforged.neoforge.client.event.RegisterClientCommandsEvent e) {
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("bento")
            .then(net.minecraft.commands.Commands.literal("dev")
                .then(net.minecraft.commands.Commands.literal("preview")
                    .executes(ctx->dev.namisan.bento.client.ui.ReportScreen.preview()))));
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("bentoreport")
            .then(net.minecraft.commands.Commands.argument("id",com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                .executes(ctx->dev.namisan.bento.client.ui.ReportScreen.openNotice(ctx.getArgument("id",Integer.class)))));
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        dev.namisan.bento.client.ui.ReportScreen.checkMorning(mc);
        while (BentoClient.WARDROBE.consumeClick()) {
            if (mc.screen == null && mc.player != null) mc.setScreen(new WardrobeScreen(null, null));
        }
        while (BentoClient.HUD_KEY.consumeClick()) WaiterHud.toggle();
    }
    @SubscribeEvent
    static void inspect(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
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
