package dev.namisan.bento;

import net.minecraftforge.common.ForgeConfigSpec;

/** Economy settings (config/bento-common.toml). */
public final class BentoConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue PRICE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue FOOD_BOOST;
    public static final ForgeConfigSpec.IntValue MAX_CUSTOMERS;
    public enum Pace {
        FORGIVING(210), STANDARD(120), DEMANDING(75);
        public final int seconds;
        Pace(int seconds) { this.seconds=seconds; }
    }
    public static final ForgeConfigSpec.EnumValue<Pace> DINING;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        PRICE_MULTIPLIER = b.comment("Scales every price and customer wallet. 3.0 = steak ~4, stew meal ~10, diamond ~12.",
                "Raise it if your pack has expensive things to buy (houses...), lower it for a tighter economy.")
                .defineInRange("priceMultiplier", 3.0, 0.1, 100.0);
        FOOD_BOOST = b.comment("Extra multiplier for food, drinks, cakes and meals only (on top of priceMultiplier).",
                "2.0 = food sells for double, so cooking pays more than selling gear. Customers bring bigger wallets to match.")
                .defineInRange("foodPriceBoost", 1.0, 0.25, 10.0);
        MAX_CUSTOMERS = b.comment("Most customers one shop can have at the same time, however famous it gets.")
                .defineInRange("maxCustomersPerShop", 12, 2, 40);
        DINING=b.comment("Base time to serve a diner in seconds. Forgiving 210, Standard 120, Demanding 75. Personalities adjust this.")
            .defineEnum("diningPatience",Pace.STANDARD);
        SPEC = b.build();
    }

    /** Set on clients from the server, so price tags match the server's economy. */
    public static volatile double synced = -1;

    public static double mult() {
        if (synced > 0) return synced;
        try { return PRICE_MULTIPLIER.get(); } catch (Exception e) { return 3.0; }
    }

    public static volatile double syncedFood = -1;

    public static double foodBoost() {
        if (syncedFood > 0) return syncedFood;
        try { return FOOD_BOOST.get(); } catch (Exception e) { return 1.0; }
    }

    public static int maxCustomers() {
        try { return MAX_CUSTOMERS.get(); } catch (Exception e) { return 12; }
    }

    private BentoConfig() {}
}
