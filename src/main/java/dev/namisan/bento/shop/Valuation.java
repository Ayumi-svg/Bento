package dev.namisan.bento.shop;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraftforge.common.Tags;

import java.util.*;

/**
 * Prices every item in the game, modded ones included. Raw materials get a
 * base value; everything else is worked out through its recipes (the cheapest
 * way to make it), plus a little for the work, especially cooking. Food never
 * drops below what its filling value is worth, and meals made from many
 * ingredients earn a bonus. Values are in emeralds per single item.
 */
public final class Valuation {
    static boolean foodTag(ItemStack stack, String path) {
        for (String namespace : new String[]{"forge","c"}) {
            if(stack.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                    new net.minecraft.resources.ResourceLocation(namespace,path)))) return true;
        }
        return false;
    }
    /** Computed on the server, synced to clients. */
    public static volatile Map<Item, Double> VALUES = Map.of();

    public static double get(Item i) {
        Double v = VALUES.get(i);
        return v == null ? -1 : v;
    }

    // ---------------------------------------------------------------------
    public static Map<Item, Double> compute(MinecraftServer server) {
        // the server always uses its own config (in single player the client copy shares these fields)
        dev.namisan.bento.BentoConfig.synced = -1; dev.namisan.bento.BentoConfig.syncedFood = -1;
        Map<Item, Double> v = new HashMap<>();
        Set<Item> fixed = new HashSet<>();
        List<Recipe<?>> recipes = new ArrayList<>(server.getRecipeManager().getRecipes());
        Map<Item, Integer> bestDistinct = new HashMap<>();
        Set<Item> guessed = new HashSet<>();
        var access = server.registryAccess();
        // things that can be made: raw-food tags don't count as "raw" for these (golden apples etc.)
        Set<Item> craftable = new HashSet<>();
        for (Recipe<?> h : recipes) {
            try {
                ItemStack o = h.getResultItem(access);
                if (o != null && !o.isEmpty() && !h.getIngredients().isEmpty()) craftable.add(o.getItem());
            } catch (Exception ignored) {}
        }
        for (Item item : BuiltInRegistries.ITEM) {
            double b = base(new ItemStack(item), craftable.contains(item));
            if (b > 0) { v.put(item, b); fixed.add(item); }
        }

        // smithing recipes hide their ingredients: find which items fit each slot (once)
        List<ItemStack> allStacks = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) if (item != Items.AIR) allStacks.add(new ItemStack(item));
        Map<Recipe<?>, List<List<Item>>> smithSlots = new HashMap<>();
        for (Recipe<?> h : recipes) {
            if (!(h instanceof net.minecraft.world.item.crafting.SmithingRecipe sr)) continue;
            List<Item> t = new ArrayList<>(), b = new ArrayList<>(), a = new ArrayList<>();
            for (ItemStack st : allStacks) {
                try {
                    if (sr.isTemplateIngredient(st)) t.add(st.getItem());
                    if (sr.isBaseIngredient(st)) b.add(st.getItem());
                    if (sr.isAdditionIngredient(st)) a.add(st.getItem());
                } catch (Exception ignored) {}
            }
            smithSlots.put(h, List.of(t, b, a));
        }

        Runnable passes = () -> {
            for (int pass = 0; pass < 14; pass++) {
                boolean changed = false;
                for (Recipe<?> h : recipes) {
                    Recipe<?> r = h;
                    ItemStack out;
                    try { out = r.getResultItem(access); } catch (Exception e) { continue; }
                    if (out == null || out.isEmpty() || fixed.contains(out.getItem())) continue;
                    if (smithSlots.containsKey(h)) {
                        // template + base + addition, each the cheapest item that fits
                        double cost = 0;
                        boolean ok = true;
                        for (List<Item> slot : smithSlots.get(h)) {
                            if (slot.isEmpty()) continue;
                            double best = Double.MAX_VALUE;
                            for (Item it : slot) { Double iv = v.get(it); if (iv != null && it != out.getItem()) best = Math.min(best, iv); }
                            if (best == Double.MAX_VALUE) { ok = false; break; }
                            cost += best;
                        }
                        if (!ok) continue;
                        double value = (cost * 1.12 + 0.04) / Math.max(1, out.getCount());
                        Double cur = v.get(out.getItem());
                        if (cur == null || guessed.remove(out.getItem()) || value < cur - 1e-6) { v.put(out.getItem(), value); changed = true; }
                        continue;
                    }
                    List<Ingredient> ings;
                    try { ings = r.getIngredients(); } catch (Exception e) { continue; }
                    if (ings == null || ings.isEmpty()) continue;
                    double cost = 0;
                    Set<Item> distinct = new HashSet<>();
                    boolean ok = true, selfLoop = false;
                    for (Ingredient ing : ings) {
                        if (ing == null || ing.isEmpty()) continue;
                        double best = Double.MAX_VALUE;
                        Item bestItem = null;
                        ItemStack[] opts;
                        try { opts = ing.getItems(); } catch (Exception e) { opts = new ItemStack[0]; }
                        for (ItemStack o : opts) {
                            if (o.getItem() == out.getItem()) { selfLoop = true; continue; }
                            Double ov = v.get(o.getItem());
                            if (ov == null) continue;
                            double rem = 0;
                            ItemStack remainder = o.getCraftingRemainingItem();
                            if (!remainder.isEmpty()) rem = v.getOrDefault(remainder.getItem(), 0.0);
                            double c = Math.max(0.01, ov - rem) * Math.max(1, o.getCount());
                            if (c < best) { best = c; bestItem = o.getItem(); }
                        }
                        if (bestItem == null) { ok = false; break; }
                        cost += best;
                        distinct.add(bestItem);
                    }
                    if (!ok || selfLoop || distinct.isEmpty()) continue;
                    double value;
                    // work adds value: cooking the most, then crafting things from several parts
                    if (r instanceof AbstractCookingRecipe || isCookingType(h)) value = cost * 1.25 + 0.12;
                    else if (r instanceof StonecutterRecipe) value = cost;
                    else if (distinct.size() >= 2) value = cost * 1.12 + 0.04;
                    else value = cost;
                    value /= Math.max(1, out.getCount());
                    Double cur = v.get(out.getItem());
                    if (cur == null || guessed.remove(out.getItem()) || value < cur - 1e-6) {
                        v.put(out.getItem(), value);
                        bestDistinct.put(out.getItem(), distinct.size());
                        changed = true;
                    }
                }
                if (!changed) break;
            }
        };
        passes.run();
        // filled containers (milk bucket, modded bottles): the container plus a little for the contents
        for (Item item : BuiltInRegistries.ITEM) {
            if (v.containsKey(item)) continue;
            ItemStack rem = new ItemStack(item).getCraftingRemainingItem();
            if (!rem.isEmpty() && v.containsKey(rem.getItem())) { v.put(item, v.get(rem.getItem()) + 0.15); fixed.add(item); }
        }
        // anything still unknown (no recipe, or part of a loop): a sensible guess, then resolve again
        for (Item item : BuiltInRegistries.ITEM) if (!v.containsKey(item)) { v.put(item, rawFallback(new ItemStack(item))); guessed.add(item); }
        passes.run();

        // food polish: never below its filling value, category flavour, bonus for rich dishes
        Map<Item, Double> out = new HashMap<>();
        for (var e : v.entrySet()) {
            ItemStack s = new ItemStack(e.getKey());
            double val = e.getValue();
            FoodProperties f = s.getFoodProperties(null);
            if (Valuation.foodTag(s,"foods/edible_when_placed") || (f == null && category(s) == Category.SWEETS)) {
                val *= 1.6; // a whole cake / feast serves many
            } else if (f != null) {
                val = Math.max(val, fillingValue(f));
                val *= category(s).multiplier;
                int d = bestDistinct.getOrDefault(e.getKey(), 0);
                if (d >= 3) val *= 1.0 + Math.min(1.0, 0.25 * (d - 2)); // rich dishes: up to double
            }
            double boost = Pricing.isServable(s) ? dev.namisan.bento.BentoConfig.foodBoost() : 1.0;
            out.put(e.getKey(), Math.max(0.005, val) * dev.namisan.bento.BentoConfig.mult() * boost);
        }
        out.put(Items.EMERALD, 1.0);
        out.put(Items.EMERALD_BLOCK, 9.0);
        return out;
    }

    private static boolean isCookingType(Recipe<?> h) {
        String t = BuiltInRegistries.RECIPE_TYPE.getKey(h.getType()) + "";
        return t.contains("cook") || t.contains("smok") || t.contains("bak") || t.contains("fry") || t.contains("roast")
                || t.contains("boil") || t.contains("grill") || t.contains("oven") || t.contains("campfire") || t.contains("ferment");
    }

    /** Filling value of food: steak ~1, bread ~0.55, apple ~0.3. */
    public static double fillingValue(FoodProperties f) {
        return Math.max(0.06, (f.getNutrition() + (2*f.getNutrition()*f.getSaturationModifier())) / 20.0);
    }

    /** Base values for raw materials (things you gather rather than make). Returns -1 if not raw. */
    static double base(ItemStack s) { return base(s, false); }

    static double base(ItemStack s, boolean craftable) {
        Item i = s.getItem();
        if (i == Items.AIR) return -1;
        if (i == Items.EMERALD) return 1;
        if (i == Items.ANCIENT_DEBRIS) return 8;
        if (i == Items.DIAMOND) return 4;
        if (i == Items.NETHER_STAR) return 60;
        if (i == Items.ECHO_SHARD) return 3;
        if (i == Items.HEART_OF_THE_SEA) return 20;
        if (i == Items.NAUTILUS_SHELL) return 2;
        if (i == Items.TOTEM_OF_UNDYING) return 25;
        if (i == Items.SHULKER_SHELL) return 4;
        if (i == Items.ELYTRA) return 80;
        if (i == Items.TRIDENT) return 20;
        if (i == Items.DRAGON_BREATH) return 3;
        if (i == Items.PHANTOM_MEMBRANE) return 0.8;
        if (i == Items.GHAST_TEAR) return 2;
        if (i == Items.RABBIT_FOOT) return 0.8;
        if (i == Items.SADDLE) return 6;
        if (i == Items.HONEYCOMB) return 0.25;
        if (i == Items.HONEY_BOTTLE) return 0.4;
        if (i == Items.SUGAR_CANE) return 0.04;
        if (i == Items.COCOA_BEANS) return 0.1;
        if (i == Items.MILK_BUCKET) return -1; // resolved through its bucket below
        if (i == Items.INK_SAC || i == Items.GLOW_INK_SAC) return i == Items.INK_SAC ? 0.1 : 0.25;
        if (i == Items.CLAY_BALL) return 0.03;
        if (i == Items.FLINT) return 0.03;
        if (i == Items.SNOWBALL || i == Items.ICE) return 0.01;
        if (i == Items.NETHER_WART) return 0.08;
        if (i == Items.CHORUS_FRUIT) return 0.1;
        if (i == Items.PRISMARINE_SHARD || i == Items.PRISMARINE_CRYSTALS) return 0.15;
        if (s.is(Tags.Items.RODS_BLAZE)) return 1.2;
        if (s.is(Tags.Items.ENDER_PEARLS)) return 1.0;
        if (s.is(Tags.Items.RAW_MATERIALS)) return i == Items.RAW_GOLD ? 0.6 : i == Items.RAW_COPPER ? 0.12 : 0.4;
        if (s.is(Tags.Items.ORES)) return 0.6;
        if (s.is(Tags.Items.GEMS)) {
            if (i == Items.LAPIS_LAZULI || i == Items.QUARTZ || i == Items.AMETHYST_SHARD) return 0.15;
            return 1.5;
        }
        if (s.is(Tags.Items.DUSTS_REDSTONE)) return 0.08;
        if (s.is(Tags.Items.DUSTS_GLOWSTONE)) return 0.12;
        if (s.is(ItemTags.LOGS)) return 0.06;
        if (s.is(ItemTags.SAPLINGS) || s.is(ItemTags.LEAVES)) return 0.02;
        if (s.is(ItemTags.FLOWERS) || s.is(ItemTags.SMALL_FLOWERS)) return 0.03;
        if (s.is(Tags.Items.SEEDS)) return 0.02;
        if (s.is(Tags.Items.CROPS)) return 0.06;
        if (s.is(Tags.Items.EGGS)) return 0.1;
        if (s.is(Tags.Items.MUSHROOMS)) return 0.08;
        if (s.is(Tags.Items.LEATHER)) return 0.25;
        if (s.is(Tags.Items.STRING)) return 0.05;
        if (s.is(Tags.Items.FEATHERS)) return 0.05;
        if (s.is(Tags.Items.BONES)) return 0.05;
        if (s.is(Tags.Items.SLIMEBALLS)) return 0.2;
        if (s.is(Tags.Items.GUNPOWDER)) return 0.2;
        if (s.is(Tags.Items.COBBLESTONE)) return 0.01;
        if (s.is(Tags.Items.STONE)) return 0.015;
        if (s.is(Tags.Items.SAND) || s.is(Tags.Items.GRAVEL)) return 0.01;
        if (i == Items.DIRT || i == Items.GRASS_BLOCK || i == Items.COARSE_DIRT || i == Items.NETHERRACK) return 0.005;
        if (s.is(ItemTags.WOOL)) return 0.1;
        // raw food straight from animals, fish or plants
        FoodProperties f = s.getFoodProperties(null);
        if (f != null && !craftable && !Valuation.foodTag(s,"foods/golden") && (Valuation.foodTag(s,"foods/raw_meat") || Valuation.foodTag(s,"foods/raw_fish") || Valuation.foodTag(s,"foods/berry")
                || Valuation.foodTag(s,"foods/fruit") || Valuation.foodTag(s,"foods/vegetable")))
            return fillingValue(f);
        return -1;
    }

    /** For items with no usable recipe and no base value. */
    static double fallback(ItemStack s) {
        return rawFallback(s) * dev.namisan.bento.BentoConfig.mult() * (Pricing.isServable(s) ? dev.namisan.bento.BentoConfig.foodBoost() : 1.0);
    }

    static double rawFallback(ItemStack s) {
        FoodProperties f = s.getFoodProperties(null);
        if (f != null) return fillingValue(f);
        if (s.isDamageableItem()) return Math.max(0.5, s.getMaxDamage() / 80.0);
        if (s.getItem() == Items.MILK_BUCKET || s.getItem() == Items.WATER_BUCKET) return 1.3;
        // Mods can extend Rarity. Unknown tiers use the same baseline as COMMON.
        Rarity rarity = s.getRarity();
        if (rarity == Rarity.UNCOMMON) return 1.0;
        if (rarity == Rarity.RARE) return 4.0;
        if (rarity == Rarity.EPIC) return 10.0;
        return 1.0 / 20.0;
    }

    // ---- categories --------------------------------------------------------------------
    public enum Category {
        MEAT("Meat", 1.25), FISH("Seafood", 1.2), SOUP("Soups & stews", 1.2), BREAD("Baked goods", 1.1),
        SWEETS("Sweets", 1.15), PRODUCE("Fruit & veg", 1.0), MEALS("Meals", 1.15),
        TOOLS("Tools & gear", 1.0), BLOCKS("Building blocks", 1.0), GOODS("Goods", 1.0);
        public final String label;
        public final double multiplier;
        Category(String l, double m) { label = l; multiplier = m; }
    }

    public static Category category(ItemStack s) {
        String pid = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        boolean placedFood = Valuation.foodTag(s,"foods/edible_when_placed") || pid.contains("cake") || pid.endsWith("_pie") || pid.contains("feast");
        if (s.getFoodProperties(null) == null && placedFood) return Category.SWEETS;
        if (s.getFoodProperties(null) != null) {
            String id = pid;
            if (Valuation.foodTag(s,"foods/raw_meat") || Valuation.foodTag(s,"foods/cooked_meat")
                    || id.contains("beef") || id.contains("pork") || id.contains("chicken") || id.contains("mutton")
                    || id.contains("bacon") || id.contains("steak") || id.contains("ham") || id.contains("sausage") || id.contains("rabbit")) return Category.MEAT;
            if (Valuation.foodTag(s,"foods/raw_fish") || Valuation.foodTag(s,"foods/cooked_fish") || id.contains("cod") || id.contains("salmon")
                    || id.contains("fish") || id.contains("shrimp") || id.contains("squid") || id.contains("crab")) return Category.FISH;
            if (Valuation.foodTag(s,"foods/soup") || id.contains("stew") || id.contains("soup") || id.contains("broth")) return Category.SOUP;
            if (Valuation.foodTag(s,"foods/cookie") || Valuation.foodTag(s,"foods/candy") || Valuation.foodTag(s,"foods/pie")
                    || id.contains("cake") || id.contains("pie") || id.contains("cookie") || id.contains("sweet") || id.contains("honey")
                    || id.contains("chocolate") || id.contains("tart") || id.contains("pudding") || id.contains("ice_cream")) return Category.SWEETS;
            if (Valuation.foodTag(s,"foods/bread") || id.contains("bread") || id.contains("bun") || id.contains("toast")) return Category.BREAD;
            if (Valuation.foodTag(s,"foods/fruit") || Valuation.foodTag(s,"foods/vegetable") || Valuation.foodTag(s,"foods/berry")
                    || id.contains("apple") || id.contains("carrot") || id.contains("potato") || id.contains("melon") || id.contains("berr")) return Category.PRODUCE;
            return Category.MEALS;
        }
        if (s.isDamageableItem()) return Category.TOOLS;
        if (s.getItem() instanceof net.minecraft.world.item.BlockItem) return Category.BLOCKS;
        return Category.GOODS;
    }

    private Valuation() {}
}
