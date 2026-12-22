package dev.namisan.bento.shop;

import dev.namisan.bento.Bento;
import dev.namisan.bento.block.RegisterBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public enum Milestone {
    FIRST("first","First customer",Items.EMERALD,"Served",1,"customer"),
    DINNER("dinner","Table for ten",Items.COOKED_CHICKEN,"MealsPaid",10,"meals paid for"),
    SHOP("shop","Moving up",Items.CHEST,"Lifetime",1000,"emeralds"),
    CROWD("crowd","Local favorite",Items.BELL,"Served",100,"customers"),
    STARS("stars","Five-star service",Items.NETHER_STAR,"BestStars",5,"stars reached"),
    FAMOUS("famous","Household name",Items.BEACON,"Lifetime",40000,"emeralds");

    public final String id,title,key,unit;
    public final Item icon;
    public final int goal;
    Milestone(String id,String title,Item icon,String key,int goal,String unit) {
        this.id=id; this.title=title; this.icon=icon; this.key=key; this.goal=goal; this.unit=unit;
    }

    public long progress(CompoundTag data) { return Math.min(goal,Math.max(0L,data.getLong(key))); }

    public static void check(ServerLevel level,RegisterBlockEntity shop) {
        var server=level.getServer();
        for(var player:server.getPlayerList().getPlayers()) {
            if(!shop.isMember(player)) continue;
            for(var m:values()) {
                long count=switch(m) {
                    case FIRST,CROWD -> shop.served;
                    case SHOP,FAMOUS -> shop.lifetime;
                    case DINNER -> shop.mealsPaid;
                    case STARS -> shop.bestStars;
                };
                if(count<m.goal) continue;
                var a=server.getAdvancements().getAdvancement(Bento.id("shop/"+m.id));
                if(a!=null && !player.getAdvancements().getOrStartProgress(a).isDone())
                    player.getAdvancements().award(a,"done");
            }
        }
    }
}
