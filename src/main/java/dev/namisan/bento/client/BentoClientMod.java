package dev.namisan.bento.client;

import dev.namisan.bento.Bento;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Client-only entry: adds the "Config" button in the Mods menu. */
@Mod(value = Bento.MODID, dist = Dist.CLIENT)
public class BentoClientMod {
    public BentoClientMod(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new WardrobeScreen(parent, mod));
    }
}
