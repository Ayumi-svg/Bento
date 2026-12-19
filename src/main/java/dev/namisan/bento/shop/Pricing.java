package dev.namisan.bento.shop;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * What things are worth to customers. Fair value comes from {@link Valuation}
 * (recipe-based, works for modded items). Customers compare your price with
 * fair value: bargains always sell, fair usually sells, pricey sells less,
 * three times fair never sells. Today's hot category is forgiving, and an
 * item sold over and over in one day gets less popular.
 */
public final class Pricing {
    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> UNSELLABLE =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, dev.namisan.bento.Bento.id("unsellable"));

    /** Anything can be sold except money, creative-only items, and things in the bento:unsellable tag. */
    public static boolean sellable(ItemStack s) {
        if (s.isEmpty()) return false;
        var i = s.getItem();
        if (i == Items.EMERALD || i == Items.EMERALD_BLOCK || s.is(UNSELLABLE)) return false;
        if (i instanceof net.minecraft.world.item.SpawnEggItem || i instanceof net.minecraft.world.item.GameMasterBlockItem
                || i instanceof net.minecraft.world.item.DebugStickItem || i instanceof net.minecraft.world.item.KnowledgeBookItem) return false;
        return true;
    }

    public static boolean isFood(ItemStack s) {
        return s.get(DataComponents.FOOD) != null;
    }

    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> EXTRA =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, dev.namisan.bento.Bento.id("servable"));
    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> EXCLUDED =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, dev.namisan.bento.Bento.id("not_servable"));

    /** Anything a diner can order: food, drinks, and placeable foods like cakes, pies and feasts. */
    public static boolean isServable(ItemStack s) {
        if (!sellable(s) || s.is(EXCLUDED)) return false;
        if (s.is(EXTRA)) return true;
        var use = s.getUseAnimation();
        return use == net.minecraft.world.item.UseAnim.EAT || use == net.minecraft.world.item.UseAnim.DRINK
                || s.is(net.neoforged.neoforge.common.Tags.Items.FOODS)
                || isFood(s) || s.is(net.neoforged.neoforge.common.Tags.Items.DRINKS)
                || s.is(net.neoforged.neoforge.common.Tags.Items.FOODS_EDIBLE_WHEN_PLACED)
                || Valuation.category(s) == Valuation.Category.SWEETS;
    }

    /** Fair value of one item in emeralds (often well under 1). */
    public static double fairValue(ItemStack s) {
        if (!sellable(s)) return 0;
        double v = Valuation.get(s.getItem());
        if (v < 0) v = Valuation.fallback(s);
        if (s.isDamageableItem() && s.getMaxDamage() > 0)
            v *= Math.max(0.2, 1.0 - (double) s.getDamageValue() / s.getMaxDamage());
        double m = dev.namisan.bento.BentoConfig.mult();
        // enchantments (on gear) and stored enchantments (books): rarer enchantments are worth more
        for (var comp : new ItemEnchantments[]{s.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY),
                s.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY)})
            for (var e : comp.entrySet()) {
                int cost = e.getKey().value().getAnvilCost();
                v += m * e.getIntValue() * (1.0 + cost) * 0.8;
            }
        // potions: by strength and length of every effect; splash and lingering are worth more
        var pot = s.get(DataComponents.POTION_CONTENTS);
        if (pot != null) {
            double pv = 0;
            for (var eff : pot.getAllEffects()) {
                double minutes = eff.getEffect().value().isInstantenous() ? 1.0 : eff.getDuration() / 1200.0;
                pv += (eff.getAmplifier() + 1) * (1.0 + minutes) * 1.2;
            }
            if (s.is(Items.SPLASH_POTION)) pv *= 1.2;
            if (s.is(Items.LINGERING_POTION)) pv *= 1.6;
            if (s.is(Items.TIPPED_ARROW)) pv *= 0.15;
            v += pv * m;
        }
        return v;
    }

    /** Price of a plated meal served at a table (service adds value). */
    public static int mealPrice(ItemStack s) { return mealPrice(s, 1.0); }

    /** Table price; premium is the shop's reputation bonus (1.0 to 1.2). */
    public static int mealPrice(ItemStack s, double premium) {
        if (!isFood(s) && isServable(s) && Valuation.category(s) == Valuation.Category.SWEETS)
            return Math.max(2, (int) Math.round((fairValue(s) * 1.4 + 0.6 * dev.namisan.bento.BentoConfig.mult()) * premium)); // a whole cake or feast
        return Math.max(1, (int) Math.round((fairValue(s) * 1.6 + 0.4 * dev.namisan.bento.BentoConfig.mult()) * premium));
    }

    public static double foodValue(FoodProperties f) { return Valuation.fillingValue(f) * dev.namisan.bento.BentoConfig.mult() * dev.namisan.bento.BentoConfig.foodBoost(); }

    /** Smallest bundle worth at least one emerald. */
    public static int autoBundle(ItemStack s) {
        double v = fairValue(s);
        if (v <= 0) return 1;
        int n = (int) Math.ceil(1.0 / v - 1e-9);
        return Math.max(1, Math.min(n, s.getMaxStackSize()));
    }

    public static int autoPrice(ItemStack s, int bundle) {
        return Math.max(1, (int) Math.round(fairValue(s) * bundle));
    }

    public static double acceptChance(ItemStack s, int bundle, int price) {
        return acceptChance(s, bundle, price, false, 0);
    }

    /**
     * @param hot        item is in today's hot category (customers pay up to 40% more)
     * @param soldToday  how many of this item the shop already sold today
     */
    public static double acceptChance(ItemStack s, int bundle, int price, boolean hot, int soldToday) {
        return acceptChance(s, bundle, price, hot, soldToday, 1.0);
    }

    /** @param premium how much more a shop's reputation lets it charge (1.0 = none, 1.2 = Famous) */
    public static double acceptChance(ItemStack s, int bundle, int price, boolean hot, int soldToday, double premium) {
        double fair = Math.max(0.01, fairValue(s) * bundle) * (hot ? 1.4 : 1.0) * premium;
        double ratio = price / fair;
        double c;
        if (ratio <= 0.8) c = 1.0;
        else if (ratio <= 1.05) c = 0.85;
        else if (ratio >= 3.0) c = 0.0;
        else c = 0.85 * (3.0 - ratio) / 1.95;
        double fatigue = Math.max(0.35, 1.0 - 0.015 * soldToday);
        return c * fatigue;
    }

    private Pricing() {}
}
