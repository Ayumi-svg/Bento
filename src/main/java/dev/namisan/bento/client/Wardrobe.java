package dev.namisan.bento.client;

import dev.namisan.bento.Bento;
import dev.namisan.bento.ClientConfig.Uniform;
import net.minecraft.resources.ResourceLocation;

public final class Wardrobe {
    public record Set(ResourceLocation waiter, ResourceLocation cashier, ResourceLocation extras) {}
    private static ResourceLocation texture(String name) {
        return Bento.id("textures/entity/" + name + ".png");
    }
    private static Set set(String folder) {
        return new Set(texture(folder+"staff/waiter"), texture(folder+"staff/cashier"), texture(folder+"staff/extras"));
    }
    private static final Set BERRY = set("berry/"), MARKET = set("market/"), CLASSIC = set("");
    private static final ResourceLocation[][] CUSTOMERS = new ResourceLocation[2][9];
    static {
        for (int i=0; i<9; i++) {
            CUSTOMERS[0][i] = texture("customer/outfit_"+i);
            CUSTOMERS[1][i] = texture("village/customer/outfit_"+i);
        }
    }
    public static Set staff(Uniform u) {
        return switch(u) { case BERRY -> BERRY; case MARKET -> MARKET; case CLASSIC -> CLASSIC; };
    }
    public static ResourceLocation customer(boolean village, int i) {
        return CUSTOMERS[village ? 1 : 0][Math.floorMod(i, 9)];
    }
}
