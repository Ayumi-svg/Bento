package dev.namisan.bento.test;

import dev.namisan.bento.Bento;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/** Opt in with BENTO_TEST_RARITY=1 on a disposable GameTest world. Excluded from JARs. */
@Mod.EventBusSubscriber(modid = Bento.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CustomRarityFixture {
    static Item probe;

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        if (!"1".equals(System.getenv("BENTO_TEST_RARITY"))) return;
        event.register(Registries.ITEM, Bento.id("rarity_probe"), () -> {
            Rarity custom = Rarity.create("BENTO_TEST_CUSTOM", ChatFormatting.AQUA);
            probe = new Item(new Item.Properties().rarity(custom));
            return probe;
        });
    }
}
