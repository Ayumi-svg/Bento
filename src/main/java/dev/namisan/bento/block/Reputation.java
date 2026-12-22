package dev.namisan.bento.block;

import net.minecraft.nbt.CompoundTag;
import dev.namisan.bento.entity.CustomerEntity;

/** Bounded daily counters. Only the earned fifth star and fractional credit span days. */
public final class Reputation {
    public enum Reason {
        SALES("Shopping"), MEALS("Meals"), SPEED("Speed"), FAVORITE("Favorites"),
        CRAVING("Cravings"), CHANGE("Exact till"), CARE("Extra care"),
        ERRORS("Till errors"), QUEUE("Walkouts"), STOCK("No match"),
        CRITIC("Critics"), WAGES("Wage debt");
        public final String label;
        Reason(String label) { this.label=label; }
    }

    private final int[] delta=new int[Reason.values().length];
    private int credit, happy, neutral, unhappy;
    private boolean crown, partial;

    public int stars(int score) {
        return score>=100 || (crown && score>=95) ? 5 : 1+net.minecraft.util.Mth.clamp(score,0,99)/25;
    }

    public void mood(int feel) {
        switch(feel) {
            case CustomerEntity.LOVE, CustomerEntity.HAPPY -> happy++;
            case CustomerEntity.OKAY -> neutral++;
            case CustomerEntity.ANGRY -> unhappy++;
        }
    }

    public void apply(RegisterBlockEntity r,Reason reason,int points) {
        int before=r.score;
        int previousCredit=credit;
        crown=stars(before)==5;
        // One positive unit buys four quarters at first, then two, then one.
        // Apply each unit separately so crossing a tier cannot skip the slowdown.
        for(int i=0;i<points && r.score<100;i++) {
            credit+=r.score<50?4:r.score<75?2:1;
            r.score+=credit/4;
            credit%=4;
        }
        if(points<0) r.score=Math.max(0,r.score+points);
        if(r.score==0 && points<0) credit=0;
        if(r.score==100) { crown=true; credit=0; }
        if(r.score<95) crown=false;
        delta[reason.ordinal()]+=(r.score-before)*4+credit-previousCredit;
    }

    public CompoundTag snapshot(int score) {
        CompoundTag t=new CompoundTag();
        t.putInt("Score",score);
        t.putInt("Credit",credit);
        t.putBoolean("Crown",stars(score)==5);
        t.putBoolean("Partial",partial);
        t.putInt("Happy",happy);
        t.putInt("Neutral",neutral);
        t.putInt("Unhappy",unhappy);
        for(var reason:Reason.values()) t.putInt(reason.name(),delta[reason.ordinal()]);
        return t;
    }

    public void close() {
        java.util.Arrays.fill(delta,0);
        happy=neutral=unhappy=0;
        partial=false;
    }

    public void load(CompoundTag root) {
        CompoundTag t=root.getCompound("Service");
        credit=net.minecraft.util.Mth.clamp(t.getInt("Credit"),0,3);
        crown=t.getBoolean("Crown");
        partial=t.getBoolean("Partial") || !root.contains("Service");
        happy=t.getInt("Happy");
        neutral=t.getInt("Neutral");
        unhappy=t.getInt("Unhappy");
        for(var reason:Reason.values()) delta[reason.ordinal()]=t.getInt(reason.name());
    }
}
