package dev.namisan.bento;

import dev.namisan.bento.net.BentoNet;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.common.Mod;

@Mod(Bento.MODID)
public class Bento {
    public static final String MODID = "bento";

    public Bento(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        container.registerConfig(ModConfig.Type.COMMON, BentoConfig.SPEC);
        BentoRegistry.register(bus);
        // change the economy in-game: prices update right away
        bus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Reloading e) -> {
            if (e.getConfig().getSpec() != BentoConfig.SPEC) return;
            var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server != null) server.execute(() -> dev.namisan.bento.shop.ValueSync.recomputeAll(server));
        });
        NeoForge.EVENT_BUS.addListener(dev.namisan.bento.shop.ValueSync::onSync);
        // a seat with a customer on it is taken: players can't sit on top of them
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) -> {
            var level = e.getLevel();
            if (!dev.namisan.bento.shop.Seating.isSeat(level.getBlockState(e.getPos()))) return;
            if (!dev.namisan.bento.shop.Seating.customerSeated(level, e.getPos())) return;
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            if (!level.isClientSide) e.getEntity().displayClientMessage(net.minecraft.network.chat.Component.literal("Someone's already sitting here!"), true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent e) ->
                dev.namisan.bento.shop.Valuation.VALUES = dev.namisan.bento.shop.Valuation.compute(e.getServer()));
        bus.addListener(BentoNet::register);
        bus.addListener(BentoRegistry::attributes);
        bus.addListener(BentoRegistry::tabContents);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
