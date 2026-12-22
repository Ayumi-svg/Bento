package dev.namisan.bento;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client options (config/bento-client.toml). */
public final class ClientConfig {
    public enum Uniform { BERRY, MARKET, CLASSIC }
    public static final ForgeConfigSpec.EnumValue<Uniform> WAITER, CASHIER;
    public static final ForgeConfigSpec.BooleanValue VILLAGE;
    public enum Corner { TOP_LEFT, TOP_RIGHT, BOTTOM_RIGHT, BOTTOM_LEFT, CUSTOM }
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue HUD, MORNING;
    public static final ForgeConfigSpec.EnumValue<Corner> CORNER;
    public static final ForgeConfigSpec.DoubleValue HUD_SCALE, CARD_SCALE, POP_VOLUME, STAR_VOLUME;
    public static final ForgeConfigSpec.BooleanValue SHOW_STATS, SHOW_CARDS;
    public static final ForgeConfigSpec.IntValue HUD_X, HUD_Y, CARD_X, CARD_Y;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        MORNING=b.define("morningReports",true);
        HUD = b.comment("Show the waiter HUD near your shop (toggle in game with B).").define("waiterHud", true);
        CORNER = b.comment("Where the waiter HUD sits.").defineEnum("hudCorner", Corner.TOP_LEFT);
        HUD_SCALE = b.comment("Size of the waiter HUD. 1.0 = normal, 0.6 = small. It also shrinks by itself on narrow screens.")
                .defineInRange("hudScale", 1.0, 0.4, 1.5);
        SHOW_STATS = b.define("showShopPanel", true);
        SHOW_CARDS = b.define("showShiftCards", true);
        CARD_SCALE = b.defineInRange("shiftCardScale",1.0,0.4,1.5);
        HUD_X = b.comment("Custom position as a percentage of available space.").defineInRange("hudX",0,0,100);
        HUD_Y = b.defineInRange("hudY",0,0,100);
        CARD_X = b.defineInRange("shiftCardX",0,0,100);
        CARD_Y = b.defineInRange("shiftCardY",60,0,100);
        POP_VOLUME=b.comment("Bento interface pops. Set to zero to mute.").defineInRange("menuPopVolume",1.0,0.0,2.0);
        STAR_VOLUME=b.defineInRange("reportStarVolume",1.0,0.0,2.0);
        WAITER = b.defineEnum("waiterUniform", Uniform.BERRY);
        CASHIER = b.defineEnum("cashierUniform", Uniform.BERRY);
        VILLAGE = b.define("villageCustomers", true);
        SPEC = b.build();
    }
    private ClientConfig() {}
}
