package dev.namisan.bento.client;

import dev.namisan.bento.Bento;
import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.client.render.DisplayRenderer;
import dev.namisan.bento.client.render.NpcRenderer;
import dev.namisan.bento.client.render.RegisterRenderer;
import dev.namisan.bento.client.render.StaffExtrasModel;
import dev.namisan.bento.client.ui.CounterScreen;
import dev.namisan.bento.client.ui.ShelfScreen;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Bento.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BentoClient {
    public static final ModelLayerLocation NPC_LAYER = new ModelLayerLocation(Bento.id("npc"), "main");
    public static final ModelLayerLocation EXTRAS_LAYER = new ModelLayerLocation(Bento.id("staff_extras"), "main");

    public static final KeyMapping WARDROBE = new KeyMapping("key.bento.wardrobe", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.bento");
    public static final KeyMapping REPORT = new KeyMapping("key.bento.report", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.bento");
    public static final KeyMapping HUD_KEY = new KeyMapping("key.bento.hud", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.bento");

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent e) { e.register(REPORT); e.register(HUD_KEY); e.register(WARDROBE); }

    @SubscribeEvent
    static void layers(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("waiter_hud", (gui,g,partial,w,h) -> dev.namisan.bento.client.ui.WaiterHud.render(g,partial));
    }

    @SubscribeEvent
    static void screens(FMLClientSetupEvent e) {
        e.enqueueWork(() -> net.minecraft.client.gui.screens.MenuScreens.register(BentoRegistry.SHELF_MENU.get(), ShelfScreen::new));
        e.enqueueWork(() -> net.minecraft.client.gui.screens.MenuScreens.register(BentoRegistry.COUNTER_MENU.get(), CounterScreen::new));
    }

    @SubscribeEvent
    static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(NPC_LAYER, () -> LayerDefinition.create(VillagerModel.createBodyModel(), 64, 64));
        e.registerLayerDefinition(EXTRAS_LAYER, StaffExtrasModel::create);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(BentoRegistry.CUSTOMER.get(), NpcRenderer::new);
        e.registerEntityRenderer(BentoRegistry.STAFF.get(), NpcRenderer::new);
        e.registerEntityRenderer(BentoRegistry.SEAT.get(), NoopRenderer::new);
        e.registerBlockEntityRenderer(BentoRegistry.REGISTER_BE.get(), RegisterRenderer::new);
        e.registerBlockEntityRenderer(BentoRegistry.SHELF_BE.get(), DisplayRenderer::new);
        e.registerBlockEntityRenderer(BentoRegistry.COUNTER_BE.get(), DisplayRenderer::new);
        e.registerBlockEntityRenderer(BentoRegistry.MENU_BOARD_BE.get(), dev.namisan.bento.client.render.MenuBoardRenderer::new);
    }

    private BentoClient() {}
}
