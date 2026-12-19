package dev.namisan.bento.shop;

import net.minecraft.util.RandomSource;

public final class Names {
    private static final String[] NAMES = {
        "Mika", "Tobi", "Juno", "Pip", "Rina", "Bo", "Lani", "Kit", "Mochi", "Nori", "Suki", "Ollie",
        "Hana", "Rio", "Tala", "Benny", "Momo", "Yuki", "Dani", "Lulu", "Ken", "Maya", "Toto", "Ivy"
    };
    public static String random(RandomSource r) { return NAMES[r.nextInt(NAMES.length)]; }
    private Names() {}
}
