package dev.namisan.bento.block;

import net.minecraft.nbt.*;
import java.util.Map;

/** One register's open trading day and five immutable day-end snapshots. */
public final class ShopReports {
    private int meals,tips,bills;
    private boolean partial, interrupted;
    private static final int LIMIT=5;

    void interrupt() { interrupted=true; }

    private void trim() {
        while(days.size()>LIMIT) days.remove(LIMIT);
    }
    private ListTag days=new ListTag();

    public void sale(boolean meal,int tip) {
        if(meal) meals++;
        tips+=Math.max(0,tip);
    }
    public void deduction(int amount) { bills+=amount; }

    public CompoundTag summary(RegisterBlockEntity r) {
        var t=new CompoundTag();
        t.putLong("Day",Math.max(0,r.day)+1);
        t.putString("Name",r.displayName());
        t.putUUID("Shop",r.shopId);
        t.putInt("Gross",r.today);
        t.putInt("Stars",r.stars());
        t.put("Service",r.service.snapshot(r.score));
        t.putInt("Guests",r.servedToday);
        t.putInt("Meals",meals);
        t.putInt("Tips",tips);
        t.putInt("Bills",bills);
        t.putBoolean("Partial",partial);
        t.putBoolean("Interrupted",interrupted);
        int wages=r.staff.size()*RegisterBlockEntity.WAGE;
        t.putInt("Wages",wages);
        t.putLong("Net",(long)r.today-wages-bills);
        if(!interrupted && !days.isEmpty() && !days.getCompound(0).getBoolean("Interrupted")
                && days.getCompound(0).getLong("Day")==r.day)
            t.putInt("Previous",days.getCompound(0).getInt("Gross"));
        ListTag best=new ListTag();
        r.todayItems.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()
            .thenComparing(Map.Entry::getKey)).limit(3).forEach(entry->{
                var item=new CompoundTag();
                item.putString("Item",entry.getKey());
                item.putInt("Count",entry.getValue());
                best.add(item);
            });
        t.put("Best",best);
        return t;
    }

    public CompoundTag close(RegisterBlockEntity r) {
        var t=summary(r);
        days.add(0,t);
        r.service.close();
        trim();
        meals=tips=bills=0;
        interrupted=partial=false;
        return t;
    }

    public ListTag pages(RegisterBlockEntity r) {
        ListTag pages=days.copy();
        var live=summary(r);
        live.putBoolean("Live",true);
        pages.add(0,live);
        return pages;
    }
    public void save(CompoundTag tag) {
        tag.put("DailyReports",days.copy());
        tag.putInt("MealsToday",meals);
        tag.putInt("TipsToday",tips);
        tag.putInt("BillsToday",bills);
        tag.putBoolean("PartialDay",partial);
        tag.putBoolean("InterruptedDay",interrupted);
    }
    public void load(CompoundTag tag) {
        days=tag.getList("DailyReports",Tag.TAG_COMPOUND).copy();
        trim();
        interrupted=tag.getBoolean("InterruptedDay");
        meals=tag.getInt("MealsToday");
        tips=tag.getInt("TipsToday");
        bills=tag.getInt("BillsToday");
        partial=tag.getBoolean("PartialDay") || (!tag.contains("DailyReports") && tag.getInt("Today")>0);
    }
}
