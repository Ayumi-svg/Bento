package dev.namisan.bento.entity;

import net.minecraft.world.item.*;
import net.minecraft.tags.ItemTags;
import static net.minecraft.world.item.Items.*;

/** Look IDs correspond to Wardrobe's saved village styles, even in Classic mode. */
public enum Personality {
    GROWER("Orchard Grower", APPLE, "Picks fruit, grains and vegetables first."),
    BAKER("Pie Baker", PUMPKIN_PIE, "Favors bread, cookies, cake and pumpkin pie."),
    DOCKHAND("Dockhand", COOKED_COD, "Prefers fish and hearty meals. Finishes in 25% less time."),
    BOOKWORM("Bookworm", BOOK, "Likes books, paper and cookies. Waits 40% longer and eats slowly."),
    CLIMBER("Mountaineer", IRON_PICKAXE, "Likes tools, torches and baked potatoes. Can buy one extra bundle per shelf."),
    FLORIST("Florist", POPPY, "Loves flowers and honey. A bloom near the till adds +1 reputation."),
    FORAGER("Forager", RED_MUSHROOM, "Hunts for mushrooms, berries and wild ingredients."),
    TRADER("Silk Trader", EMERALD, "Seeks luxury goods. Brings 50% more money and waits 20% less."),
    CRITIC("Food Critic", WRITABLE_BOOK, "Serve in under 40 seconds for triple pay. A longer wait costs 8 reputation.");

    public final String title, detail;
    public final Item icon;
    Personality(String title, Item icon, String detail) {
        this.title = title;
        this.icon = icon;
        this.detail = detail;
    }
    private static final Personality[] ALL = values();
    public static Personality of(CustomerEntity c) {
        return c.critic() ? CRITIC : ALL[Math.floorMod(c.look(), 8)];
    }
    public boolean likes(ItemStack s) {
        Item i = s.getItem();
        return switch (this) {
            case GROWER -> i == APPLE || i == WHEAT || i == CARROT || i == POTATO || i == BEETROOT || i == MELON_SLICE;
            case BAKER -> i == BREAD || i == COOKIE || i == CAKE || i == PUMPKIN_PIE;
            case DOCKHAND -> s.is(ItemTags.FISHES) || i == COOKED_BEEF || i == COOKED_PORKCHOP || i == RABBIT_STEW;
            case BOOKWORM -> i == BOOK || i == PAPER || i == ENCHANTED_BOOK || i == WRITABLE_BOOK || i == COOKIE;
            case CLIMBER -> s.is(ItemTags.PICKAXES) || s.is(ItemTags.AXES) || i == TORCH || i == LADDER || i == BAKED_POTATO;
            case FLORIST -> s.is(ItemTags.FLOWERS) || i == HONEY_BOTTLE;
            case FORAGER -> i == BROWN_MUSHROOM || i == RED_MUSHROOM || i == MUSHROOM_STEW || i == SWEET_BERRIES || i == GLOW_BERRIES || i == HONEY_BOTTLE;
            case TRADER -> i == DIAMOND || i == GOLD_INGOT || i == GOLDEN_APPLE || i == ENDER_PEARL;
            case CRITIC -> false;
        };
    }

    public enum Trait {
        PATIENT("Patient", "Waits 20% longer."),
        EAGER("Eager", "Browses shelves more quickly."),
        GENEROUS("Generous", "Tips +1 emerald for meals served in under 30 seconds."),
        HURRIED("Hurried", "Waits 10% less, but walks faster."),
        DISCERNING("Discerning", "More likely to pick a favorite item or dish."),
        EXACTING("Exacting", "Prefers higher-value dishes.");
        public final String title, detail;
        Trait(String title, String detail) { this.title = title; this.detail = detail; }
        private static final Trait[] SHOP = {PATIENT,EAGER,HURRIED,DISCERNING};
        private static final Trait[] TABLE = {PATIENT,GENEROUS,HURRIED,DISCERNING};
        public static Trait of(CustomerEntity c) {
            Trait[] pool = c.dining() ? TABLE : SHOP;
            return c.critic() ? EXACTING : pool[Math.floorMod(c.getUUID().hashCode(), pool.length)];
        }
    }
}
