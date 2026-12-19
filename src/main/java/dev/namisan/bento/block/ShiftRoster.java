package dev.namisan.bento.block;

import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.entity.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** The staff UUID list stays authoritative for payroll, including off-duty employees. */
public final class ShiftRoster {
    private final Map<UUID,CompoundTag> home = new LinkedHashMap<>();
    private final Queue<CompoundTag> notices = new ArrayDeque<>();
    private long nextNotice;
    private Boolean active;
    public int mode, start=6, end=19;
    public static boolean scheduled(int mode, int start, int end, long ticks) {
        int hour = (int)((Math.floorMod(ticks,24000L)/1000+6)%24);
        return switch(mode) {
            case 1 -> hour>=19 || hour<6;
            case 2 -> true;
            case 3 -> start<end ? hour>=start && hour<end : hour>=start || hour<end;
            default -> hour>=6 && hour<19;
        };
    }
    public boolean scheduled(long ticks) { return scheduled(mode,start,end,ticks); }
    public String opens() { return clock(mode==3 ? start : mode==1 ? 19 : 6); }
    public static String clock(int hour) { return (hour%12==0 ? 12 : hour%12)+(hour<12 ? " am" : " pm"); }

    public boolean configure(String arg) {
        switch (arg) {
            case "day" -> mode=0;
            case "night" -> mode=1;
            case "always" -> mode=2;
            case "custom" -> mode=3;
            case "start+", "start-", "end+", "end-" -> {
                int d = arg.endsWith("+") ? 1 : -1;
                if (arg.startsWith("start")) {
                    start=Math.floorMod(start+d,24);
                    if(start==end) start=Math.floorMod(start+d,24);
                } else {
                    end=Math.floorMod(end+d,24);
                    if(end==start) end=Math.floorMod(end+d,24);
                }
                mode=3;
            }
            default -> { return false; }
        }
        return true;
    }
    public CompoundTag away(UUID id) { return home.get(id); }
    public void remove(UUID id) {
        home.remove(id);
        notices.removeIf(n -> n.getUUID("Id").equals(id));
    }
    public void clear() { home.clear(); notices.clear(); }
    public void save(CompoundTag t) {
        t.putInt("Hours",mode);
        t.putInt("FromHour",start);
        t.putInt("ToHour",end);
        ListTag list=new ListTag();
        for (var entry : home.values()) list.add(entry.copy());
        t.put("OffDuty",list);
    }
    public void load(CompoundTag t) {
        mode=Math.floorMod(t.getInt("Hours"),4);
        start=t.contains("FromHour") ? Math.floorMod(t.getInt("FromHour"),24) : 6;
        end=t.contains("ToHour") ? Math.floorMod(t.getInt("ToHour"),24) : 19;
        if(start==end) end=(start+1)%24;
        clear();
        active=null;
        for(Tag tag:t.getList("OffDuty",Tag.TAG_COMPOUND)) {
            CompoundTag data=(CompoundTag)tag;
            if(data.hasUUID("Id")) home.put(data.getUUID("Id"),data.copy());
        }
    }

    private static CompoundTag identity(StaffEntity s) {
        CompoundTag n=new CompoundTag();
        n.putUUID("Id",s.getUUID());
        n.putInt("Role",s.role().ordinal());
        n.putString("Name",s.getName().getString());
        n.putInt("Look",s.look());
        n.putInt("Biome",s.biome());
        return n;
    }
    private void announce(StaffEntity s,boolean arriving,ServerLevel sl) {
        var n=identity(s);
        n.putBoolean("Arrival",arriving);
        n.putBoolean("Night",Math.floorMod(sl.getDayTime(),24000L)>=13000);
        n.putInt("Variant",sl.random.nextInt(3));
        n.putLong("Time",sl.getGameTime());
        notices.add(n);
    }
    public CompoundTag poll(long now) {
        while (!notices.isEmpty() && now-notices.peek().getLong("Time")>800) notices.remove();
        if(now<nextNotice || notices.isEmpty()) return null;
        nextNotice=now+100;
        return notices.remove();
    }

    public void update(ServerLevel sl,RegisterBlockEntity r) {
        boolean trading=r.trading();
        if(active==null || active!=trading) {
            active=trading;
            notices.clear();
            nextNotice=0;
            r.syncSigns(sl);
        }
        if(!trading) {
            for (UUID id:r.customerIds()) {
                if(sl.getEntity(id) instanceof CustomerEntity c && c.step!=CustomerEntity.Step.LEAVE) return;
            }
        }
        for (UUID id:r.staff) {
            if(sl.getEntity(id) instanceof StaffEntity s) {
                if(!r.shopId.equals(s.shopId)) continue;
                if(home.remove(id)!=null) r.setChanged();
                if(trading) { s.cancelDeparture(); continue; }
                if(!s.departing()) {
                    s.endShift(r);
                    announce(s,false,sl);
                } else if(s.readyToLeave()) {
                    home.put(id,identity(s));
                    sl.sendParticles(ParticleTypes.POOF,s.getX(),s.getY()+0.9,s.getZ(),9,0.26,0.4,0.26,0.02);
                    s.discard();
                    r.setChanged();
                }
            } else if(trading && home.containsKey(id) && sl.getEntity(id)==null) {
                var n=home.get(id);
                var role=n.getInt("Role")==0 ? StaffEntity.Role.CASHIER : StaffEntity.Role.WAITER;
                BlockPos at=BentoNpc.findStandable(sl,role==StaffEntity.Role.CASHIER ? r.cashierSpot() : r.getBlockPos(),3);
                if(at==null || !sl.isLoaded(at)) continue;
                StaffEntity worker=BentoRegistry.STAFF.get().create(sl);
                if(worker==null) continue;
                worker.setUUID(id);
                worker.setCustomName(Component.literal(n.getString("Name")));
                worker.setLook(n.getInt("Look"));
                worker.setBiome(n.getInt("Biome"));
                worker.setRole(role);
                worker.setOnBreak(r.owed>0);
                worker.shop=r.getBlockPos();
                worker.shopId=r.shopId;
                worker.moveTo(BentoNpc.center(at));
                if(!sl.addFreshEntity(worker)) continue;
                home.remove(id);
                r.setChanged();
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,worker.getX(),worker.getY()+1.8,worker.getZ(),5,0.25,0.25,0.25,0);
                worker.greet();
                announce(worker,true,sl);
            }
        }
    }
}
