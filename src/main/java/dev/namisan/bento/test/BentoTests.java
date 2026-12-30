package dev.namisan.bento.test;

import dev.namisan.bento.Bento;
import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.block.*;
import dev.namisan.bento.entity.CustomerEntity;
import dev.namisan.bento.entity.StaffEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** End-to-end checks of the shop loop on a real server. Only loaded when game tests are enabled. */
@GameTestHolder(Bento.MODID)
@PrefixGameTestTemplate(false)
public class BentoTests {
    // Forge installs network handlers when a player joins. The vanilla test helper
    // passes a connection without a channel, which fails during the Forge handshake.
    private static net.minecraft.server.level.ServerPlayer connectedPlayer(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var profile=new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"test-mock-player");
        var player=new net.minecraft.server.level.ServerPlayer(server,h.getLevel(),profile);
        var connection=new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection,player);
        return player;
    }

    @GameTest(template="floor",timeoutTicks=100,batch="timber")
    public static void timberFinishes(GameTestHelper h) {
        int row=0;
        for(String prefix:List.of("","sage_","wine_")) {
            int col=0;
            for(String name:List.of("cash_register","display_shelf","market_crate","pastry_case","serving_counter","menu_board","shop_sign","dining_table","dining_chair")) {
                var id=Bento.id(prefix+name);
                var block=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(id).orElseThrow();
                var p=new BlockPos(2+col++,2,3+row*4);
                h.setBlock(p,block.defaultBlockState());
                if(block instanceof net.minecraft.world.level.block.EntityBlock) {
                    var entity=h.getLevel().getBlockEntity(h.absolutePos(p));
                    h.assertTrue(entity!=null && entity.getType().isValid(block.defaultBlockState()),"Invalid block entity for "+id);
                }
                if(name.equals("display_shelf")) {
                    var shape=block.defaultBlockState().getShape(h.getLevel(),h.absolutePos(p));
                    h.assertTrue(shape.max(Direction.Axis.Y)==1.0,"Shelf exceeds one block");
                }
                if(name.equals("cash_register")) {
                    RegisterBlockEntity r=(RegisterBlockEntity)h.getBlockEntity(p);
                    r.till=17;
                    h.destroyBlock(p);
                    var drops=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(h.absolutePos(p)).inflate(1));
                    h.assertTrue(drops.size()==1 && drops.get(0).getItem().is(block.asItem()),"Wrong finish dropped "+id);
                    var saved=net.minecraft.world.item.BlockItem.getBlockEntityData(drops.get(0).getItem());
                    h.assertTrue(saved!=null && saved.getInt("Till")==17,"Lost till "+id);
                }
            }
            row++;
        }
        h.succeed();
    }

    @GameTest(template="floor", timeoutTicks=80,batch="menu_permissions")
    public static void menuTeamAndStaleClicks(GameTestHelper h) {
        var p=new BlockPos(6,2,6);
        var r=shop(h,p);
        var owner=connectedPlayer(h);
        var guest=connectedPlayer(h);
        r.owner=owner.getUUID();
        r.membersOnly=true;
        h.setBlock(p.above(),BentoRegistry.MENU_BOARD.get().defaultBlockState());
        MenuBoardBlockEntity b=(MenuBoardBlockEntity)h.getBlockEntity(p.above());
        String bread=String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getId(Items.BREAD));
        b.edit(guest,-3,bread);
        h.assertTrue(b.menu.isEmpty(),"Locked board allowed outsider");
        b.edit(owner,-3,bread);
        h.assertTrue(b.menu.size()==1,"Owner could not list bread");
        var stamp=b.spread().stamp();
        b.addDish(new ItemStack(Items.CAKE));
        b.edit(owner,-4,stamp);
        h.assertTrue(b.menu.size()==2,"Removed from a stale screen");
        b.edit(owner,-4,b.spread().stamp());
        h.assertTrue(b.menu.size()==1 && b.menu.get(0).item().is(Items.CAKE),"Wrong removal");
        h.succeed();
    }

    @GameTest(template="floor", timeoutTicks=80)
    public static void oldBoardBecomesCurated(GameTestHelper h) {
        var pos=new BlockPos(7,2,7);
        h.setBlock(pos,BentoRegistry.MENU_BOARD.get().defaultBlockState());
        MenuBoardBlockEntity board=(MenuBoardBlockEntity)h.getBlockEntity(pos);
        board.addDish(new ItemStack(Items.BREAD));
        var reg=h.getLevel().registryAccess();
        var old=board.getUpdateTag();
        old.remove("Curated");
        board.load(old);
        board.onLoad();
        h.assertTrue(board.menu.size()==1 && board.getUpdateTag().getBoolean("Curated"),"Saved menu lost");
        h.assertTrue(!board.addDish(new ItemStack(Items.BREAD)),"Repeated a dish");
        h.succeed();
    }

    @GameTest(template="floor",batch="team_invite")
    public static void teamInvites(GameTestHelper h) {
        var r=shop(h,new BlockPos(5,2,5));
        var owner=connectedPlayer(h);
        var guest=connectedPlayer(h);
        var other=connectedPlayer(h);
        // GameTestHelper's mock overrides isSpectator() to always return false.
        var profile=new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Observer");
        var server=h.getLevel().getServer();
        var spectator=new net.minecraft.server.level.ServerPlayer(server,h.getLevel(),profile);
        var connection=new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection,spectator);
        var pos=r.getBlockPos().getCenter();
        owner.setPos(pos);
        guest.setPos(pos.add(10,0,0));
        other.setPos(pos.add(10.5,0,0));
        spectator.setPos(pos);
        spectator.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        h.assertTrue(spectator.isSpectator(),"Test player must be a spectator");
        r.setOwner(owner);
        r.action(owner,RegisterBlockEntity.A_TOGGLE_LOCK,"");
        h.assertTrue(!r.canUse(guest),"Team lock must stop auto-join");
        r.action(owner,RegisterBlockEntity.A_INVITE,"");
        h.assertTrue(r.isMember(guest) && r.canUse(guest),"Invite at ten blocks must grant access");
        h.assertTrue(!r.isMember(other),"Distant player joined");
        h.assertTrue(!r.isMember(spectator),"Spectator joined");
        server.getPlayerList().remove(spectator);
        r.contrib.put(guest.getUUID(),new int[]{23,7});
        int count=r.members.size();
        r.action(owner,RegisterBlockEntity.A_INVITE,"");
        h.assertTrue(r.members.size()==count,"Repeat invite duplicated a teammate");
        guest.setPos(pos);
        other.setPos(pos);
        r.action(guest,RegisterBlockEntity.A_INVITE,"");
        r.action(guest,RegisterBlockEntity.A_TOGGLE_LOCK,"");
        h.assertTrue(r.membersOnly && !r.isMember(other),"Only owners can expand the team or unlock");
        var access=h.getLevel().registryAccess();
        var saved=r.saveWithId();
        r.members.clear();
        r.load(saved);
        h.assertTrue(r.isOwner(owner) && r.membersOnly && r.isMember(guest)
            && r.contrib.get(guest.getUUID())[0]==23,"Reload lost membership or contributions");
        r.action(owner,RegisterBlockEntity.A_INVITE,"");
        h.assertTrue(r.isMember(other),"Newly nearby player was skipped");
        r.action(other,RegisterBlockEntity.A_REMOVE_MEMBER,guest.getUUID().toString());
        h.assertTrue(r.isMember(guest),"Member removed another player");
        r.action(owner,RegisterBlockEntity.A_REMOVE_MEMBER,guest.getUUID().toString());
        r.till=12;
        r.action(guest,RegisterBlockEntity.A_COLLECT,"");
        h.assertTrue(r.till==12 && !r.isMember(guest),"Removed member retained access");
        r.action(other,RegisterBlockEntity.A_COLLECT,"");
        h.assertTrue(r.till==0,"Invited teammate could not collect");
        for(var player:List.of(owner,guest,other)) server.getPlayerList().remove(player);
        h.succeed();
    }

    @GameTest(template="floor",batch="rep_dawn")
    public static void payrollAndQuietDays(GameTestHelper h) {
        var sl=h.getLevel();
        long original=sl.getDayTime();
        try {
            sl.setDayTime(23999);
            var r=shop(h,new BlockPos(5,2,5));
            r.score=100;
            r.bonus(0);
            sl.setDayTime(24000);
            r.bonus(0);
            h.assertTrue(r.score==100,"A quiet shop should not decay");
            r.staff.add(java.util.UUID.randomUUID());
            sl.setDayTime(48000);
            r.bonus(0);
            var t=r.reports.pages(r).getCompound(1);
            h.assertTrue(r.score==98 && t.getCompound("Service").getInt("WAGES")==-8 && t.getInt("Stars")==5,"Unpaid wages should affect the closing report once");
        } finally { sl.setDayTime(original); }
        h.succeed();
    }

    @GameTest(template="floor")
    public static void fastMealCredit(GameTestHelper h) {
        var r=shop(h,new BlockPos(5,2,5));
        var c=customer(h,new BlockPos(4,2,4));
        r.mealPaid(c,new ItemStack(Items.BREAD),3,1,CustomerEntity.HAPPY);
        var t=r.reports.summary(r).getCompound("Service");
        h.assertTrue(t.getInt("MEALS")==4 && t.getInt("SPEED")==4 && t.getInt("Happy")==1,"Quick meal should score two reasons but one visit");
        var old=r.saveWithId();
        old.remove("Service");
        r.load(old);
        h.assertTrue(r.score==old.getInt("Score") && r.service.snapshot(r.score).getBoolean("Partial"),"Preserve old scores and label incomplete history");
        h.succeed();
    }

    @GameTest(template="floor")
    public static void tierProgress(GameTestHelper h) {
        var r=shop(h,new BlockPos(5,2,5));
        r.score=49;
        r.service.apply(r,Reputation.Reason.SALES,3);
        h.assertTrue(r.score==51,"Crossing 50 must halve gains");
        r.score=99;
        r.staffCare();
        h.assertTrue(r.stars()==4 && r.score==99,"Four-star gains use quarters");
        var access=h.getLevel().registryAccess();
        var tag=r.saveWithId();
        r.service.close();
        r.load(tag);
        r.service.apply(r,Reputation.Reason.SALES,3);
        h.assertTrue(r.stars()==5 && r.score==100,"Fractional rewards must survive reload");
        r.missed(Reputation.Reason.QUEUE,5,"left");
        r.load(r.saveWithId());
        h.assertTrue(r.stars()==5 && r.score==95,"Retain five at 95 after saving");
        r.missed(Reputation.Reason.STOCK,1,"left");
        r.staffCare();
        h.assertTrue(r.stars()==4 && r.score==94,"Must earn fifth star again");
        h.succeed();
    }

    @GameTest(template="floor")
    public static void criticOutcomes(GameTestHelper h) {
        var r=shop(h,new BlockPos(5,2,5));
        var c=customer(h,new BlockPos(4,2,4));
        c.setCritic(true);
        var meal=new ItemStack(Items.BREAD);
        r.mealPaid(c,meal,2,1,CustomerEntity.OKAY);
        h.assertTrue(r.score==40,"Neutral critic cannot earn a speed or sale bonus");
        r.mealPaid(c,meal,2,0,CustomerEntity.ANGRY);
        r.mealPaid(c,meal,2,1,CustomerEntity.LOVE);
        var t=r.reports.close(r).getCompound("Service");
        h.assertTrue(r.score==38 && t.getInt("CRITIC")==-8,"Critic net must equal -2 points");
        h.assertTrue(t.getInt("Happy")==1 && t.getInt("Neutral")==1 && t.getInt("Unhappy")==1,"Count each visit once");
        var today=r.reports.summary(r).getCompound("Service");
        h.assertTrue(today.getInt("Happy")==0 && today.getInt("CRITIC")==0 && today.getInt("Score")==38,"Only daily counters reset");
        h.succeed();
    }

    @GameTest(template="floor")
    public static void tillMistakes(GameTestHelper h) {
        var r=shop(h,new BlockPos(5,2,5));
        r.completeSale(customer(h,new BlockPos(4,2,4)),"test",0,CustomerEntity.ANGRY);
        r.completeSale(customer(h,new BlockPos(4,2,4)),"test",-1,CustomerEntity.OKAY);
        var t=r.reports.summary(r).getCompound("Service");
        h.assertTrue(r.score==35 && t.getInt("ERRORS")==-20 && t.getInt("SALES")==0,"Wrong change cannot stack with positive sale rewards");
        h.assertTrue(t.getInt("Neutral")==1 && t.getInt("Unhappy")==1,"Till outcomes");
        h.succeed();
    }

    @GameTest(template="floor", batch="report_clock")
    public static void reportSchedules(GameTestHelper h) {
        var sl=h.getLevel();
        long original=sl.getDayTime();
        try {
            int x=2;
            for(String hours:List.of("day","night","custom","always")) {
                sl.setDayTime(23999);
                var r=shop(h,new BlockPos(x++,2,5));
                r.shifts.configure(hours);
                r.bonus(11);
                r.reports.deduction(3);
                var saved=r.saveWithId();
                sl.setDayTime(24000);
                r.load(saved);
                r.bonus(7);
                var pages=r.reports.pages(r);
                var closed=pages.getCompound(1);
                h.assertTrue(pages.size()==2 && closed.getInt("Gross")==11 && closed.getInt("Bills")==3
                    && !closed.getBoolean("Interrupted") && r.today==7 && pages.getCompound(0).getInt("Bills")==0,
                    "Dawn after reload: "+hours);
                var unloaded=r.saveWithId();
                sl.setDayTime(54000);
                r.load(unloaded);
                r.bonus(1);
                var late=r.reports.pages(r);
                h.assertTrue(late.size()==3 && late.getCompound(1).getBoolean("Interrupted")
                    && late.getCompound(1).getInt("Gross")==7 && r.today==1,"Late reload: "+hours);
            }
        } finally {
            sl.setDayTime(original);
        }
        h.succeed();
    }

    @GameTest(template="floor")
    public static void interruptedReports(GameTestHelper h) {
        var sl=h.getLevel();
        long original=sl.getDayTime();
        try {
            var r=shop(h,new BlockPos(5,2,5));
            sl.setDayTime(72001);
            r.staff.add(java.util.UUID.randomUUID());
            r.bonus(9);
            sl.setDayTime(18000);
            r.bonus(3);
            h.assertTrue(r.today==12 && r.reports.pages(r).size()==1,"Rewind settled the till");
            sl.setDayTime(24000);
            r.bonus(2);
            var first=r.reports.pages(r).getCompound(1);
            h.assertTrue(first.getBoolean("Interrupted") && first.getInt("Gross")==12,"Lost rewind totals");
            sl.setDayTime(120500);
            r.bonus(4);
            r.bonus(1);
            var pages=r.reports.pages(r);
            h.assertTrue(pages.size()==3 && pages.getCompound(1).getInt("Gross")==2
                && pages.getCompound(1).getBoolean("Interrupted") && r.today==5 && r.till==19-2*RegisterBlockEntity.WAGE,
                "Skipped days must settle just once");
        } finally {
            sl.setDayTime(original);
        }
        h.succeed();
    }

    @GameTest(template="floor")
    public static void dailyNumbers(GameTestHelper h) {
        var r=shop(h,new BlockPos(5,2,5));
        var c=customer(h,new BlockPos(4,2,4));
        var old=RegisterBlockEntity.economy;
        try {
            RegisterBlockEntity.economy=(reg,n)->reg==r?Math.min(n,3):0;
            r.mealPaid(c,new ItemStack(Items.BREAD),9,2);
        } finally { RegisterBlockEntity.economy=old; }
        r.staff.add(java.util.UUID.randomUUID());
        var t=r.reports.close(r);
        h.assertTrue(t.getInt("Gross")==11 && t.getInt("Tips")==2 && t.getInt("Meals")==1 && t.getInt("Guests")==1,"Tip or guest count");
        h.assertTrue(t.getLong("Net")==6 && t.getInt("Bills")==3 && r.till==8,"Deduction math");
        h.assertTrue(t.getList("Best",10).getCompound(0).getInt("Count")==1,"Missing bestseller");
        r.day++;r.today=0;
        var next=r.reports.summary(r);
        h.assertTrue(next.getInt("Previous")==11 && next.getInt("Tips")==0 && next.getLong("Net")==-2,"Daily reset");
        h.succeed();
    }

    @GameTest(template="floor")
    public static void reportHistory(GameTestHelper h) {
        var r=shop(h,new BlockPos(5,2,5));
        for(int i=0;i<10;i++) {r.day=i; r.today=i*12; r.score=100; r.reports.close(r);}
        r.score=0;
        r.reports.sale(true,4);
        var saved=r.saveWithId();
        var old=saved.getList("DailyReports",net.minecraft.nbt.Tag.TAG_COMPOUND);
        h.assertTrue(old.size()==5,"New reports must be bounded");
        for(int i=5;i>=4;i--) {
            var extra=new net.minecraft.nbt.CompoundTag();
            extra.putLong("Day",i);
            old.add(extra);
        }
        var copy=new ShopReports(); copy.load(saved);
        var list=copy.pages(r);
        h.assertTrue(list.size()==6 && list.getCompound(1).getLong("Day")==10 && list.getCompound(5).getLong("Day")==6,"History length/order");
        h.assertTrue(list.getCompound(0).getInt("Stars")==1 && list.getCompound(1).getInt("Stars")==5,"Closing stars must not change with live rating");
        h.assertTrue(list.getCompound(0).getInt("Tips")==4,"Current tips lost");
        saved.remove("DailyReports"); copy.load(saved);
        h.assertTrue(copy.summary(r).getBoolean("Partial"),"Old save should flag partial totals");
        h.succeed();
    }

    @GameTest(template="floor")
    public static void renameShop(GameTestHelper h) {
        var r=shop(h,new BlockPos(5,2,5));
        var p=connectedPlayer(h);
        r.setOwner(p);
        String original=r.displayName();
        r.action(p,RegisterBlockEntity.A_RENAME,"  Pumpkyy Café  ");
        h.assertTrue(r.displayName().equals("Pumpkyy Café"),"Rename or trimming failed");
        var other=connectedPlayer(h);
        r.action(other,RegisterBlockEntity.A_RENAME,"Other");
        for(String bad:List.of("a".repeat(33),"A\nB","§cStore"))
            r.action(p,RegisterBlockEntity.A_RENAME,bad);
        h.assertTrue(r.displayName().equals("Pumpkyy Café"),"Invalid rename accepted");
        h.assertTrue(r.saveWithId().getString("ShopName").equals("Pumpkyy Café"),"Name missing from save");
        r.action(p,RegisterBlockEntity.A_RENAME,"");
        h.assertTrue(r.displayName().equals(original),"Default name failed");
        h.succeed();
    }

    @GameTest(template="outdoor", timeoutTicks=1800, batch="night_shop")
    public static void afterDark(GameTestHelper h) {
        var sl=h.getLevel();
        sl.setDayTime(17800);
        // Give the isolated test shop level outdoor paths throughout the spawn radius.
        for (int x = 1;x<=62;x++) for(int z = 1;z<=62;z++)
            h.setBlock(new BlockPos(x,1,z),net.minecraft.world.level.block.Blocks.STONE);
        var r=shop(h,new BlockPos(32,2,32));
        var shelfPos=new BlockPos(32,2,37);
        h.setBlock(shelfPos,facing(BentoRegistry.SHELF.get().defaultBlockState(),Direction.NORTH));
        ShelfBlockEntity shelf=(ShelfBlockEntity)h.getBlockEntity(shelfPos);
        shelf.setItem(0,new ItemStack(Items.BREAD,64));
        var p=connectedPlayer(h);
        p.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(32,2,27)));
        r.setOwner(p);
        h.assertTrue(!r.trading(),"Default hours admitted guests at midnight");
        r.action(p,RegisterBlockEntity.A_HOURS,"night");
        h.assertTrue(r.trading() && r.rushHour(),"Midnight rush failed");
        h.succeedWhen(()->{
            h.assertTrue(!r.customerIds().isEmpty(),"No night customers");
            r.bonus(8);
            int before=r.today;
            sl.setDayTime(25000);
            r.bonus(5);
            var pages=r.reports.pages(r);
            h.assertTrue(pages.size()==2 && pages.getCompound(1).getInt("Gross")==before
                && r.history[0]==before && r.today==5, "Dawn sale assigned to wrong day");
            h.assertTrue(!r.trading(),"Night admission continued after dawn");
        });
    }

    @GameTest(template="floor",timeoutTicks=80)
    public static void lastGuestAndClosestShop(GameTestHelper h) {
        var sl=h.getLevel();
        var r=shop(h,new BlockPos(5,2,5));
        var other=shop(h,new BlockPos(13,2,5));
        // The test runs before the next chunk tick registers these shops.
        r.onLoad();
        other.onLoad();
        var owner=connectedPlayer(h);
        owner.setPos(r.getBlockPos().getCenter());
        h.assertTrue(dev.namisan.bento.shop.ShopIndex.closest(owner,r.getBlockPos())
            && !dev.namisan.bento.shop.ShopIndex.closest(owner,other.getBlockPos()),"Wrong shop card");
        r.setOwner(owner);
        r.till=100;
        r.action(owner,RegisterBlockEntity.A_HIRE_CASHIER,"");
        var worker=(StaffEntity)sl.getEntity(r.staff.get(0));
        var guest=customer(h,new BlockPos(4,2,4));
        guest.setup(r.getBlockPos(),CustomerEntity.Kind.SHOPPER,List.of(),null,5);
        sl.addFreshEntity(guest);
        r.track(guest,null);
        r.setOpen(sl,false);
        r.shifts.update(sl,r);
        h.assertTrue(!worker.departing(),"Left while a customer still needed service");
        guest.leave(r,null);
        r.shifts.update(sl,r);
        h.assertTrue(worker.departing(),"Not leaving after last guest");
        r.shifts.configure("always");
        r.setOpen(sl,true);
        r.shifts.update(sl,r);
        h.assertTrue(!worker.departing() && sl.getEntity(worker.getUUID())==worker,"Duplicate on quick reopening");
        h.succeed();
    }
    @GameTest(template="floor")
    public static void schedules(GameTestHelper h) {
        for(int i=0;i<24000;i++) {
            h.assertTrue(ShiftRoster.scheduled(0,6,19,i)==(i<13000),"Day boundary");
            h.assertTrue(ShiftRoster.scheduled(1,6,19,i)==(i>=13000),"Night boundary");
            h.assertTrue(ShiftRoster.scheduled(2,6,19,i),"All day");
            h.assertTrue(ShiftRoster.scheduled(3,22,4,i)==(i>=16000 && i<22000),"Midnight span");
            h.assertTrue(ShiftRoster.scheduled(3,23,8,i)==(i>=17000 || i<2000),"Dawn span");
        }
        var hours=new ShiftRoster();
        hours.configure("night");
        h.assertTrue(!hours.configure("bogus") && hours.mode==1,"Invalid action");
        h.succeed();
    }

    @GameTest(template="floor",timeoutTicks=240)
    public static void shiftRoundTrip(GameTestHelper h) {
        var sl=h.getLevel();
        var r=shop(h,new BlockPos(8,2,8));
        var owner=connectedPlayer(h);
        r.setOwner(owner);
        r.action(owner,RegisterBlockEntity.A_HOURS,"always");
        r.till=RegisterBlockEntity.HIRE_COST*3;
        r.action(owner,RegisterBlockEntity.A_HIRE_CASHIER,"");
        r.action(owner,RegisterBlockEntity.A_HIRE_WAITER,"");
        var ids=List.copyOf(r.staff);
        h.assertTrue(ids.size()==2,"Hires");
        var first=(StaffEntity)sl.getEntity(ids.get(0));
        String name=first.getName().getString();
        int look=first.look();
        r.setOpen(sl,false);
        h.runAfterDelay(130,()->{
            for(var id:ids) h.assertTrue(sl.getEntity(id)==null && r.shifts.away(id)!=null,"Worker did not clock out");
            var restored = new ShiftRoster();
            var tag=new net.minecraft.nbt.CompoundTag();
            r.shifts.save(tag);
            restored.load(tag);
            h.assertTrue(restored.mode==2 && restored.away(ids.get(0)).getString("Name").equals(name),"Lost roster on save");
            r.action(owner,RegisterBlockEntity.A_HIRE_CASHIER,"");
            h.assertTrue(r.staff.size()==2,"Duplicate cashier while off duty");
            r.setOpen(sl,true);
        });
        h.runAfterDelay(170,()->{
            var back=(StaffEntity)sl.getEntity(ids.get(0));
            h.assertTrue(back!=null && back.look()==look && name.equals(back.getName().getString()),"Identity changed");
            h.assertTrue(r.staff.equals(ids) && sl.getEntity(ids.get(1)) instanceof StaffEntity,"Missing waiter");
            h.assertTrue(r.shifts.away(ids.get(0))==null,"Duplicate roster");
            h.succeed();
        });
    }

    @GameTest(template = "floor", timeoutTicks = 40)
    public static void dialoguePools(GameTestHelper h) {
        var rng = net.minecraft.util.RandomSource.create(164);
        var seen = new java.util.HashSet<String>();
        for (var pool : dev.namisan.bento.entity.Dialogue.values()) {
            String last = "";
            for (int i=0;i<5;i++) h.assertTrue(seen.add(pool.line(i)), "Duplicate dialogue in "+pool);
            int rare = 0;
            for (int i=0;i<2048;i++) {
                int n = pool.index(rng,last);
                h.assertTrue(!last.equals(pool.line(n)), "Repeated line in "+pool);
                if (n==4) rare++;
                last = pool.line(n);
            }
            h.assertTrue(rare>0 && rare<150, "Rare line frequency in "+pool);
        }
        h.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 40)
    public static void walkingRecovery(GameTestHelper h) {
        class Probe extends CustomerEntity {
            boolean recovered;
            Probe() { super(BentoRegistry.CUSTOMER.get(),h.getLevel()); }
            @Override protected void hopTo(net.minecraft.world.phys.Vec3 t) { recovered=true; }
            void attempt(net.minecraft.world.phys.Vec3 goal) { walkTo(goal,0.5); }
        }
        var c = new Probe();
        c.setOnGround(true); // This probe is not spawned, so physics never sets the ground flag.
        c.moveTo(dev.namisan.bento.entity.BentoNpc.center(h.absolutePos(new BlockPos(4,2,4))));
        var goal = c.position().add(6,0,0);
        for (int i=0;i<39;i++) c.attempt(goal);
        h.assertTrue(!c.recovered,"Recovered too soon on a valid path");
        c.attempt(goal);
        h.assertTrue(c.recovered,"Stationary NPC missed the two-second fallback");
        h.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 150)
    public static void exitHasTimeToAnimate(GameTestHelper h) {
        var c = customer(h,new BlockPos(5,2,5));
        c.setup(BlockPos.ZERO,CustomerEntity.Kind.SHOPPER,List.of(),null,10);
        h.getLevel().addFreshEntity(c);
        c.leave(null,"Nothing I wanted...");
        h.assertTrue(!c.speech().isEmpty() && !c.speech().equals(c.wish()),"Missing departure request");
        h.runAfterDelay(90,()->h.assertTrue(!c.isRemoved() && c.exitAge()<0,"Cut off the last bubble"));
        h.runAfterDelay(105,()->h.assertTrue(!c.isRemoved() && c.exitAge()>=0,"Exit didn't animate"));
        h.runAfterDelay(126,()->{
            h.assertTrue(c.isRemoved(),"Customer did not leave");
            h.succeed();
        });
    }
    @GameTest(template = "floor", timeoutTicks = 60)
    public static void pairedChalkboards(GameTestHelper h) {
        BlockPos pos = new BlockPos(6,3,6);
        var state = BentoRegistry.MENU_BOARD.get().defaultBlockState().setValue(MenuBoardBlock.FACING,Direction.NORTH);
        h.setBlock(pos,state);
        h.setBlock(pos.west(),state);
        MenuBoardBlockEntity a=(MenuBoardBlockEntity)h.getBlockEntity(pos), b=(MenuBoardBlockEntity)h.getBlockEntity(pos.west());
        var owner = a.spread().owner();
        h.assertTrue(owner==b.spread().owner() && a.spread().wide(),"Pair not linked");
        for(int i=0;i<18;i++) {
            var sample=new ItemStack(Items.BREAD,5);
            sample.setHoverName(net.minecraft.network.chat.Component.literal("Bread "+i));
            h.assertTrue(a.addDish(sample) && sample.getCount()==5,"Sample consumed or variant rejected");
        }
        h.assertTrue(!b.addDish(new ItemStack(Items.APPLE)),"Exceeded paired capacity");
        h.assertTrue(a.menu.size()==9 && b.menu.size()==9,"Both halves should persist nine dishes");
        var first=a.spread().entries().get(0).item();
        b.shuffle();
        h.assertTrue(!ItemStack.isSameItemSameTags(first,a.spread().entries().get(0).item()),"Shuffle failed");
        h.setBlock(pos.west(),net.minecraft.world.level.block.Blocks.AIR);
        h.assertTrue(!a.spread().wide() && a.spread().capacity()==9,"Unpair");
        h.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 40)
    public static void dinerVerdicts(GameTestHelper h) {
        var c=customer(h,new BlockPos(2,2,2));
        c.setLook(1);
        var pie=new ItemStack(Items.PUMPKIN_PIE);
        h.assertTrue(c.verdict(pie,80,false).mood()==CustomerEntity.LOVE,"Favorite not recognized");
        h.assertTrue(c.verdict(pie,1300,false).mood()==CustomerEntity.OKAY,"Wait ignored");
        c.setCritic(true);
        h.assertTrue(c.verdict(pie,800,false).mood()==CustomerEntity.ANGRY,"Critic deadline ignored");
        h.assertTrue(c.verdict(new ItemStack(Items.GOLDEN_APPLE),20,false).mood()==CustomerEntity.LOVE,"Critic value ignored");
        h.succeed();
    }
    @GameTest(template = "floor", timeoutTicks = 40)
    public static void drinksOnTheMenu(GameTestHelper h) {
        BlockPos pos = new BlockPos(4,2,4);
        h.setBlock(pos,BentoRegistry.COUNTER.get().defaultBlockState());
        CounterBlockEntity counter = (CounterBlockEntity)h.getBlockEntity(pos);
        h.assertTrue(counter.canPlaceItem(0,new ItemStack(Items.MILK_BUCKET)), "Milk rejected");
        h.assertTrue(!counter.canPlaceItem(0,new ItemStack(Items.STONE)), "Stone accepted");
        if (net.minecraftforge.fml.ModList.get().isLoaded("legendarysurvivaloverhaul")) {
            for (String path : List.of("apple_juice","carrot_juice","purified_water_bottle")) {
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    new net.minecraft.resources.ResourceLocation("legendarysurvivaloverhaul",path));
                ItemStack drink = new ItemStack(item);
                h.assertTrue(counter.canPlaceItem(0,drink), "Rejected "+path);
                h.assertTrue(counter.insert(drink.copy()).isEmpty() && counter.has(drink), "Failed insertion "+path);
                h.assertTrue(counter.takeOne(drink).is(item), "Failed serving "+path);
                org.slf4j.LoggerFactory.getLogger("bento-test").info("Served LSO {}",path);
            }
        }
        h.succeed();
    }
    @GameTest(template = "floor", timeoutTicks = 60)
    public static void curatedMenuAndCapacity(GameTestHelper h) {
        BlockPos pos = new BlockPos(8,3,8);
        h.setBlock(pos,BentoRegistry.MENU_BOARD.get().defaultBlockState());
        h.setBlock(pos.below(),BentoRegistry.COUNTER.get().defaultBlockState());
        h.setBlock(pos.below().east(),BentoRegistry.COUNTER.get().defaultBlockState());
        CounterBlockEntity first = (CounterBlockEntity)h.getBlockEntity(pos.below());
        CounterBlockEntity second = (CounterBlockEntity)h.getBlockEntity(pos.below().east());
        MenuBoardBlockEntity board = (MenuBoardBlockEntity)h.getBlockEntity(pos);
        var dishes = List.of(Items.BREAD,Items.CARROT,Items.APPLE,Items.COOKIE,Items.PUMPKIN_PIE,
            Items.COOKED_BEEF,Items.MELON_SLICE,Items.BAKED_POTATO,Items.COOKED_COD);
        for (int i=0;i<9;i++) first.setItem(i,new ItemStack(dishes.get(i)));
        second.setItem(0,new ItemStack(Items.BREAD));
        second.setItem(1,new ItemStack(Items.COOKED_CHICKEN));
        h.assertTrue(board.menu.isEmpty(),"Counter stock leaked onto the board");
        h.assertTrue(!board.addDish(new ItemStack(Items.STONE)),"Stone on menu");
        for(var dish:dishes) h.assertTrue(board.addDish(new ItemStack(dish)),"Missing dish "+dish);
        h.assertTrue(!board.addDish(new ItemStack(Items.COOKED_CHICKEN)) && board.menu.size()==9,"Overflow");
        first.setItem(17,new ItemStack(Items.MILK_BUCKET));
        var saved=first.getUpdateTag();
        first.clearContent();
        first.load(saved);
        h.assertTrue(first.getItem(17).is(Items.MILK_BUCKET) && first.getItem(0).is(Items.BREAD),"Counter reload");
        var firstDish=board.menu.get(0).item();
        board.shuffle();
        h.assertTrue(!ItemStack.isSameItemSameTags(firstDish,board.menu.get(0).item()),"Shuffle did not change first dish");
        h.assertTrue(board.getUpdateTag().getList("Menu",10).size()==board.menu.size(),"Sync lost entries");
        h.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 40)
    public static void specialtiesMatchJobs(GameTestHelper h) {
        StaffEntity st = BentoRegistry.STAFF.get().create(h.getLevel());
        for (int i=0;i<8;i++) {
            var id = new java.util.UUID(0,i);
            st.setUUID(id);
            st.setRole(StaffEntity.Role.CASHIER);
            h.assertTrue(i%2==0 ? st.specialty()==StaffEntity.Specialty.WELCOMING : st.checkoutTicks()==34,"Checkout perk");
            st.setRole(StaffEntity.Role.WAITER);
            h.assertTrue(st.specialty()==(i%2==0 ? StaffEntity.Specialty.NIMBLE : StaffEntity.Specialty.FRIENDLY),"Table perk");
            for (var kind : CustomerEntity.Kind.values()) {
                var c = customer(h, new BlockPos(2,2,2));
                c.setUUID(id);
                c.setup(BlockPos.ZERO,kind,List.of(),null,10);
                h.assertTrue(!c.trait().name().equals(kind==CustomerEntity.Kind.DINER ? "EAGER" : "GENEROUS"),"Wrong visit trait");
            }
        }
        h.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 40)
    public static void personalities(GameTestHelper h) {
        CustomerEntity c = customer(h, new BlockPos(2,2,2));
        c.setLook(1);
        h.assertTrue(c.personality().likes(new ItemStack(Items.BREAD)), "Bread should attract bakers");
        h.assertTrue(!c.personality().likes(new ItemStack(Items.STONE)), "Stone is not baked");
        var trait = c.trait();
        c.setLook(7);
        c.setup(BlockPos.ZERO, CustomerEntity.Kind.SHOPPER, List.of(), null, 40);
        h.assertTrue(c.wallet == 60 && c.trait() == trait, "Trader budget and stable trait");
        c.setCritic(true);
        h.assertTrue(c.personality() == dev.namisan.bento.entity.Personality.CRITIC, "Critic priority");
        h.succeed();
    }

    private static BlockState facing(BlockState s, Direction d) {
        return s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, d);
    }

    private static RegisterBlockEntity shop(GameTestHelper h, BlockPos reg) {
        h.setBlock(reg, facing(BentoRegistry.REGISTER.get().defaultBlockState(), Direction.NORTH));
        RegisterBlockEntity r = (RegisterBlockEntity)h.getBlockEntity(reg);
        return r;
    }

    private static CustomerEntity customer(GameTestHelper h, BlockPos at) {
        ServerLevel l = h.getLevel();
        CustomerEntity c = BentoRegistry.CUSTOMER.get().create(l);
        BlockPos a = h.absolutePos(at);
        c.moveTo(a.getX() + 0.5, a.getY(), a.getZ() + 0.5, 0, 0);
        return c;
    }

    static void trace(GameTestHelper h, String name, CustomerEntity c, RegisterBlockEntity r) {
        h.onEachTick(() -> {
            if (h.getTick() % 100 == 0) {
                for (var st : h.getLevel().getEntitiesOfClass(StaffEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(20)))
                    org.slf4j.LoggerFactory.getLogger("bento-test").info("  {}", st.debug());
                org.slf4j.LoggerFactory.getLogger("bento-test").info("  leave: {}", c.lastLeave);
            }
            if (h.getTick() % 100 == 0)
                org.slf4j.LoggerFactory.getLogger("bento-test").info("{} t={} alive={} step={} pos={} basket={} queueIdx={} nav={} served={} till={} order={}",
                        name, h.getTick(), c.isAlive(), c.step, c.blockPosition().subtract(h.absolutePos(BlockPos.ZERO)), c.basket.size(),
                        r.queueIndex(c.getUUID()), c.getNavigation().isDone(), r.served, r.till, c.order());
        });
    }

    @GameTest(template = "floor", timeoutTicks = 1600)
    public static void shopperBuysAndCashierRingsUp(GameTestHelper h) {
        RegisterBlockEntity r = shop(h, new BlockPos(8, 2, 8));
        BlockPos shelfPos = new BlockPos(3, 2, 13);
        h.setBlock(shelfPos, facing(BentoRegistry.SHELF.get().defaultBlockState(), Direction.NORTH));
        ShelfBlockEntity shelf = (ShelfBlockEntity)h.getBlockEntity(shelfPos);
        shelf.setItem(0, new ItemStack(Items.BREAD, 32));
        shelf.adjust(0, 0); shelf.adjust(0, 3); shelf.adjust(0, 3); // a bargain: always sells
        r.scan(h.getLevel());
        r.till = RegisterBlockEntity.HIRE_COST;
        r.action(connectedPlayer(h), RegisterBlockEntity.A_HIRE_CASHIER, "");
        h.assertTrue(r.staff.size() == 1, "cashier was not hired");

        CustomerEntity c = customer(h, new BlockPos(14, 2, 2));
        c.setup(r.getBlockPos(), CustomerEntity.Kind.SHOPPER, List.of(h.absolutePos(shelfPos)), null, 40);
        h.getLevel().addFreshEntity(c);
        r.track(c, null);
        trace(h, "shopper", c, r);
        h.succeedWhen(() -> {
            h.assertTrue(r.served >= 1, "no sale yet");
            h.assertTrue(r.till > 0, "till still empty");
            h.assertTrue(shelf.getItem(0).getCount() < 32, "nothing taken from the shelf");
        });
    }

    @GameTest(template = "floor", timeoutTicks = 1600)
    public static void playerRingsUpWithoutCashier(GameTestHelper h) {
        RegisterBlockEntity r = shop(h, new BlockPos(8, 2, 8));
        BlockPos shelfPos = new BlockPos(13, 2, 13);
        h.setBlock(shelfPos, facing(BentoRegistry.SHELF.get().defaultBlockState(), Direction.NORTH));
        ShelfBlockEntity shelf = (ShelfBlockEntity)h.getBlockEntity(shelfPos);
        shelf.setItem(2, new ItemStack(Items.APPLE, 16));
        shelf.adjust(2, 0); shelf.adjust(2, 3); shelf.adjust(2, 3);
        r.scan(h.getLevel());
        CustomerEntity c = customer(h, new BlockPos(2, 2, 2));
        c.setup(r.getBlockPos(), CustomerEntity.Kind.SHOPPER, List.of(h.absolutePos(shelfPos)), null, 40);
        h.getLevel().addFreshEntity(c);
        r.track(c, null);
        var player = connectedPlayer(h);
        h.onEachTick(() -> {
            if (r.checkoutData() != null) r.action(player, RegisterBlockEntity.A_RING_UP, "");
        });
        h.succeedWhen(() -> h.assertTrue(r.served >= 1 && r.till > 0, "customer never got rung up"));
    }

    @GameTest(template = "floor", timeoutTicks = 2000, batch = "waiter_alone")
    public static void dinerIsServedByWaiterAndPays(GameTestHelper h) {
        RegisterBlockEntity r = shop(h, new BlockPos(7, 2, 3));
        h.setBlock(new BlockPos(8, 2, 8), BentoRegistry.TABLE.get().defaultBlockState());
        BlockPos chair = new BlockPos(8, 2, 9);
        h.setBlock(chair, facing(BentoRegistry.CHAIR.get().defaultBlockState(), Direction.NORTH));
        BlockPos counterPos = new BlockPos(13, 2, 13);
        h.setBlock(counterPos, facing(BentoRegistry.COUNTER.get().defaultBlockState(), Direction.NORTH));
        CounterBlockEntity counter = (CounterBlockEntity)h.getBlockEntity(counterPos);
        var boardPos=counterPos.above();
        h.setBlock(boardPos,BentoRegistry.MENU_BOARD.get().defaultBlockState());
        MenuBoardBlockEntity board=(MenuBoardBlockEntity)h.getBlockEntity(boardPos);
        board.addDish(new ItemStack(Items.COOKED_BEEF));
        counter.setItem(0,new ItemStack(Items.APPLE,4));
        r.range = 11; // stay inside this test's own area
        r.scan(h.getLevel());
        h.assertTrue(r.chairs().size() == 1, "chair next to the table was not found");
        r.till = RegisterBlockEntity.HIRE_COST;
        r.action(connectedPlayer(h), RegisterBlockEntity.A_HIRE_WAITER, "");

        CustomerEntity c = customer(h, new BlockPos(14, 2, 2));
        c.setup(r.getBlockPos(), CustomerEntity.Kind.DINER, List.of(), h.absolutePos(chair), 40);
        h.getLevel().addFreshEntity(c);
        r.track(c, h.absolutePos(chair));
        trace(h, "diner", c, r);
        java.util.function.IntSupplier dishes = () -> {
            int n = 0;
            for (BlockPos cp : r.counters()) if (h.getLevel().getBlockEntity(cp) instanceof CounterBlockEntity cb)
                for (int i = 0; i < cb.getContainerSize(); i++) n += cb.getItem(i).getCount();
            return n;
        };
        int[] before = {-1};
        h.onEachTick(()->{
            if(c.waitingForFood() && before[0]<0) {
                h.assertTrue(c.order().is(Items.COOKED_BEEF),"Diner chose an unlisted item");
                counter.setItem(17,new ItemStack(Items.COOKED_BEEF,4));
                before[0]=dishes.getAsInt();
            }
        });
        h.succeedWhen(() -> {
            if (r.served < 1) {
                StringBuilder sb = new StringBuilder("diner has not paid yet; staff=" + r.staff.size() + " till=" + r.till + " counters=" + r.counters().size() + " events=" + r.events);
                for (java.util.UUID u : r.staff) if (h.getLevel().getEntity(u) instanceof StaffEntity st) sb.append(" | ").append(st.debug());
                sb.append(" | dinerWaiter=").append(c.waiter).append(" order=").append(c.order()).append(" counterWith=").append(r.counterWith(c.order()));
                h.fail(sb.toString());
            }
            // (neighbouring test areas are within shop range, so count every counter this shop can see)
            h.assertTrue(dishes.getAsInt() == before[0] - 1, "waiter should take exactly one dish, " + before[0] + " -> " + dishes.getAsInt());
        });
    }

    @GameTest(template = "floor", timeoutTicks = 600)
    public static void registerKeepsEverythingWhenBroken(GameTestHelper h) {
        BlockPos regPos = new BlockPos(8, 2, 8);
        RegisterBlockEntity r = shop(h, regPos);
        r.till = 30;
        r.lifetime = 2000;
        java.util.UUID id = r.shopId;
        r.action(connectedPlayer(h), RegisterBlockEntity.A_HIRE_CASHIER, "");
        h.runAfterDelay(30, () -> h.destroyBlock(regPos));
        h.runAfterDelay(40, () -> {
            var drops = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(regPos)).inflate(3));
            h.assertTrue(drops.size() == 1, "exactly one register item should drop, got " + drops.size());
            ItemStack item = drops.get(0).getItem();
            var data = net.minecraft.world.item.BlockItem.getBlockEntityData(item);
            h.assertTrue(data != null && data.copy().getInt("Till") == 22 && data.copy().getLong("Lifetime") == 2000, "shop data missing from the dropped register");
            h.assertEntityPresent(BentoRegistry.STAFF.get());
            // place it again somewhere else
            BlockPos np = new BlockPos(3, 2, 12);
            h.setBlock(np, facing(BentoRegistry.REGISTER.get().defaultBlockState(), Direction.NORTH));
            RegisterBlockEntity r2 = (RegisterBlockEntity)h.getBlockEntity(np);
            r2.load(data);
            drops.get(0).discard();
            h.assertTrue(r2.shopId.equals(id) && r2.till == 22 && r2.staff.size() == 1, "re-placed register lost its data");
        });
        h.succeedWhen(() -> {
            var staff = h.getLevel().getEntitiesOfClass(StaffEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(regPos)).inflate(16));
            h.assertTrue(!staff.isEmpty() && staff.get(0).shop.equals(h.absolutePos(new BlockPos(3, 2, 12))), "cashier did not move to the new register");
        });
    }

    @GameTest(template = "floor", timeoutTicks = 20)
    public static void tablesJoinUp(GameTestHelper h) {
        h.setBlock(new BlockPos(5, 2, 5), BentoRegistry.TABLE.get().defaultBlockState());
        h.setBlock(new BlockPos(6, 2, 5), BentoRegistry.TABLE.get().defaultBlockState());
        h.getLevel().updateNeighborsAt(h.absolutePos(new BlockPos(5, 2, 5)), BentoRegistry.TABLE.get());
        BlockState a = h.getBlockState(new BlockPos(5, 2, 5));
        a = BentoRegistry.TABLE.get().getStateForPlacement(new net.minecraft.world.item.context.DirectionalPlaceContext(h.getLevel(), h.absolutePos(new BlockPos(5, 2, 5)), Direction.DOWN, ItemStack.EMPTY, Direction.UP));
        h.assertTrue(a.getValue(TableBlock.EAST) && !a.getValue(TableBlock.WEST), "table should join to the east neighbour only");
        h.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 20)
    public static void signFollowsRegisterAndLockKeepsStrangersOut(GameTestHelper h) {
        RegisterBlockEntity r = shop(h, new BlockPos(8, 2, 8));
        h.setBlock(new BlockPos(8, 2, 4), facing(BentoRegistry.SIGN.get().defaultBlockState(), Direction.NORTH));
        var owner = connectedPlayer(h);
        var stranger = connectedPlayer(h);
        r.setOwner(owner);
        r.action(owner, RegisterBlockEntity.A_TOGGLE_OPEN, "");
        h.assertTrue(!h.getBlockState(new BlockPos(8, 2, 4)).getValue(ShopSignBlock.OPEN), "sign should flip to CLOSED");
        r.action(owner, RegisterBlockEntity.A_TOGGLE_LOCK, "");
        h.assertTrue(r.membersOnly, "owner should be able to lock");
        r.till = 50;
        r.action(stranger, RegisterBlockEntity.A_COLLECT, "");
        h.assertTrue(r.till == 50, "a stranger must not collect from a locked shop");
        r.action(owner, RegisterBlockEntity.A_COLLECT, "");
        h.assertTrue(r.till == 0, "the owner can collect");
        h.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 1600)
    public static void raisedRegisterOnCounterStillWorks(GameTestHelper h) {
        h.setBlock(new BlockPos(8, 2, 8), facing(BentoRegistry.COUNTER.get().defaultBlockState(), Direction.NORTH));
        h.setBlock(new BlockPos(8, 3, 8), facing(BentoRegistry.REGISTER.get().defaultBlockState(), Direction.NORTH));
        RegisterBlockEntity r = (RegisterBlockEntity)h.getBlockEntity(new BlockPos(8, 3, 8));
        BlockPos shelfPos = new BlockPos(3, 2, 13);
        h.setBlock(shelfPos, facing(BentoRegistry.SHELF.get().defaultBlockState(), Direction.NORTH));
        ShelfBlockEntity shelf = (ShelfBlockEntity)h.getBlockEntity(shelfPos);
        shelf.setItem(1, new ItemStack(Items.TORCH, 64));
        shelf.adjust(1, 0); for (int k = 0; k < 15; k++) shelf.adjust(1, 3);
        r.scan(h.getLevel());
        r.till = RegisterBlockEntity.HIRE_COST;
        r.action(connectedPlayer(h), RegisterBlockEntity.A_HIRE_CASHIER, "");
        CustomerEntity c = customer(h, new BlockPos(14, 2, 2));
        c.setup(r.getBlockPos(), CustomerEntity.Kind.SHOPPER, List.of(h.absolutePos(shelfPos)), null, 40);
        h.getLevel().addFreshEntity(c);
        r.track(c, null);
        h.succeedWhen(() -> h.assertTrue(r.served >= 1, "raised register never made a sale"));
    }

    @GameTest(template="outdoor",timeoutTicks=3000,batch="day_shop")
    public static void customersArriveOnTheirOwn(GameTestHelper h) {
        h.getLevel().setDayTime(1000);
        // Spawn positions need open sky and a clear 16–28 block approach without other players.
        for(int x=1;x<=62;x++) for(int z=1;z<=62;z++)
            h.setBlock(new BlockPos(x,1,z),net.minecraft.world.level.block.Blocks.STONE);
        var r=shop(h,new BlockPos(32,2,32));
        var shelfPos=new BlockPos(32,2,37);
        h.setBlock(shelfPos,facing(BentoRegistry.SHELF.get().defaultBlockState(),Direction.NORTH));
        ShelfBlockEntity shelf=(ShelfBlockEntity)h.getBlockEntity(shelfPos);
        shelf.setItem(0,new ItemStack(Items.BREAD,64));
        var p=connectedPlayer(h);
        p.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(32,2,27)));
        h.succeedWhen(()->h.assertTrue(!r.customerIds().isEmpty(),"No daytime customer at this shop"));
    }

    @GameTest(template = "floor", timeoutTicks = 1600)
    public static void checkoutGameGivesTipForPerfectChange(GameTestHelper h) {
        RegisterBlockEntity r = shop(h, new BlockPos(8, 2, 8));
        r.minigame = true;
        BlockPos shelfPos = new BlockPos(13, 2, 13);
        h.setBlock(shelfPos, facing(BentoRegistry.SHELF.get().defaultBlockState(), Direction.NORTH));
        ShelfBlockEntity shelf = (ShelfBlockEntity)h.getBlockEntity(shelfPos);
        shelf.setItem(0, new ItemStack(Items.COOKED_BEEF, 16));
        shelf.adjust(0, 0); shelf.adjust(0, 3); shelf.adjust(0, 3);
        r.scan(h.getLevel());
        CustomerEntity c = customer(h, new BlockPos(2, 2, 2));
        c.setup(r.getBlockPos(), CustomerEntity.Kind.SHOPPER, List.of(h.absolutePos(shelfPos)), null, 40);
        h.getLevel().addFreshEntity(c);
        r.track(c, null);
        var player = connectedPlayer(h);
        int[] expected = {-1};
        h.onEachTick(() -> {
            var data = r.checkoutData();
            if (data != null && expected[0] < 0) {
                h.assertTrue(data.getBoolean("Game"), "checkout data should say game mode");
                int change = data.getInt("Cash") - data.getInt("Total");
                expected[0] = data.getInt("Total") + 1 + data.getInt("Total") / 10;
                r.action(player, RegisterBlockEntity.A_RING_UP, "g:" + change + ":5");
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(r.served >= 1, "not rung up yet");
            h.assertTrue(r.till == expected[0], "till " + r.till + " should be total + tip " + expected[0]);
            h.assertTrue(c.emote() == CustomerEntity.LOVE, "perfect fast change should earn a heart, got " + c.emote());
        });
    }

    @GameTest(template = "floor", timeoutTicks = 20)
    public static void valuesAreSensible(GameTestHelper h) {
        var log = org.slf4j.LoggerFactory.getLogger("bento-values");
        if ("1".equals(System.getenv("BENTO_TEST_RARITY"))) {
            var probe = CustomRarityFixture.probe;
            h.assertTrue(probe != null && new ItemStack(probe).getRarity().name().equals("BENTO_TEST_CUSTOM"),
                    "custom rarity must be registered before startup");
            Double price = dev.namisan.bento.shop.Valuation.VALUES.get(probe);
            h.assertTrue(price != null && Math.abs(price - dev.namisan.bento.BentoConfig.mult() / 20.0) < 1e-9,
                    "custom rarity gets the common fallback at startup");
            log.info("Custom rarity startup price verified: {}", price);
        }
        net.minecraft.world.item.Item[] items = {Items.BEEF, Items.COOKED_BEEF, Items.CHICKEN, Items.COOKED_CHICKEN, Items.BREAD, Items.APPLE,
                Items.CARROT, Items.BAKED_POTATO, Items.MUSHROOM_STEW, Items.RABBIT_STEW, Items.BEETROOT_SOUP, Items.CAKE, Items.PUMPKIN_PIE,
                Items.COOKIE, Items.GOLDEN_CARROT, Items.GOLDEN_APPLE, Items.HONEY_BOTTLE, Items.COOKED_SALMON, Items.IRON_INGOT, Items.GOLD_INGOT,
                Items.DIAMOND, Items.DIAMOND_BLOCK, Items.DIAMOND_PICKAXE, Items.IRON_PICKAXE, Items.TORCH, Items.LANTERN, Items.OAK_PLANKS,
                Items.STONE_BRICKS, Items.BOOKSHELF, Items.CHEST, Items.WHITE_BED, Items.BUCKET};
        for (var it : items) {
            ItemStack s = new ItemStack(it);
            log.info(String.format("%-26s value %7.3f  bundle %2d for %3d  meal %d  [%s]", it.toString(),
                    dev.namisan.bento.shop.Pricing.fairValue(s), dev.namisan.bento.shop.Pricing.autoBundle(s),
                    dev.namisan.bento.shop.Pricing.autoPrice(s, dev.namisan.bento.shop.Pricing.autoBundle(s)),
                    dev.namisan.bento.shop.Pricing.mealPrice(s), dev.namisan.bento.shop.Valuation.category(s).label));
        }
        double raw = dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.BEEF));
        double cooked = dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.COOKED_BEEF));
        double stew = dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.RABBIT_STEW));
        double block = dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.DIAMOND_BLOCK));
        h.assertTrue(cooked > raw * 2, "cooked beef should be worth much more than raw");
        h.assertTrue(stew > cooked, "rabbit stew (many ingredients) should beat a plain steak");
        double dia = dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.DIAMOND));
        h.assertTrue(Math.abs(block / dia - 9) < 0.5, "diamond block should be about 9 diamonds, got " + block + " vs " + dia);
        h.assertTrue(dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.NETHERITE_SWORD)) > dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.DIAMOND_SWORD)) * 2,
                "netherite gear should be worth much more than diamond gear");
        h.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 20)
    public static void whatFitsWhere(GameTestHelper h) {
        var log = org.slf4j.LoggerFactory.getLogger("bento-fit");
        h.setBlock(new BlockPos(2, 2, 2), facing(BentoRegistry.SHELF.get().defaultBlockState(), Direction.NORTH));
        h.setBlock(new BlockPos(4, 2, 2), facing(BentoRegistry.COUNTER.get().defaultBlockState(), Direction.NORTH));
        ShelfBlockEntity shelf = (ShelfBlockEntity)h.getBlockEntity(new BlockPos(2, 2, 2));
        CounterBlockEntity counter = (CounterBlockEntity)h.getBlockEntity(new BlockPos(4, 2, 2));
        var player = connectedPlayer(h);
        var sm = new dev.namisan.bento.menu.ShelfMenu(1, player.getInventory(), shelf);
        var cm = new dev.namisan.bento.menu.CounterMenu(2, player.getInventory(), counter);
        for (var it : new net.minecraft.world.item.Item[]{Items.CAKE, Items.PUMPKIN_PIE, Items.COOKIE, Items.HONEY_BOTTLE, Items.MILK_BUCKET,
                Items.SUSPICIOUS_STEW, Items.POTION, Items.GOLDEN_APPLE, Items.SWEET_BERRIES, Items.COOKED_BEEF, Items.EGG, Items.SUGAR}) {
            ItemStack st = new ItemStack(it);
            log.info(String.format("%-20s shelf=%s counter=%s", it, sm.getSlot(0).mayPlace(st), cm.getSlot(0).mayPlace(st)));
            h.assertTrue(sm.getSlot(0).mayPlace(st), it + " should fit on a shelf");
        }
        h.assertTrue(cm.getSlot(0).mayPlace(new ItemStack(Items.CAKE)), "cake should go on the serving counter");
        h.assertTrue(cm.getSlot(0).mayPlace(new ItemStack(Items.MILK_BUCKET)) || cm.getSlot(0).mayPlace(new ItemStack(Items.HONEY_BOTTLE)), "drinks should go on the counter");
        h.assertTrue(!cm.getSlot(0).mayPlace(new ItemStack(Items.SUGAR)), "plain sugar is not a dish");
        h.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 20)
    public static void biggerShopsMeanBiggerBusiness(GameTestHelper h) {
        var log = org.slf4j.LoggerFactory.getLogger("bento-levels");
        RegisterBlockEntity r = shop(h, new BlockPos(8, 2, 8));
        r.score = 60; // 3 stars
        var rnd = net.minecraft.util.RandomSource.create(7);
        ItemStack steak = new ItemStack(Items.COOKED_BEEF);
        double avgGoods = dev.namisan.bento.shop.Pricing.fairValue(steak); // a typical fairly priced bundle
        double prevIncome = 0;
        // Due Date "Normal" bills for comparison: 300 x 1.25^(n-1)
        for (int lv = 0; lv <= 12; lv++) {
            r.lifetime = RegisterBlockEntity.levelAt(lv);
            double wallet = 0, delay = 0;
            for (int i = 0; i < 4000; i++) { wallet += r.rollWallet(rnd); delay += r.rollSpawnDelay(rnd); }
            wallet /= 4000; delay /= 4000;
            double openSeconds = 13000 / 20.0;               // shop hours per day
            double bySpawns = openSeconds / delay;
            double byRoom = r.cap() * openSeconds / 55.0;     // a visit takes ~55 s
            double customers = Math.min(bySpawns, byRoom);
            double visits = (1 + r.maxShelfVisits()) / 2.0;
            double spend = Math.min(wallet * 0.85, r.picksPerShelf() * visits * avgGoods * 0.6 * r.premium());
            double income = customers * spend;
            int meal = dev.namisan.bento.shop.Pricing.mealPrice(steak, r.premium());
            log.info(String.format("%-11s from %,7d | at once %2d | wallet %6.1f | every %4.1fs | ~%3.0f customers/day | ~%,6.0f/day | ~%,7.0f per 7-day bill | steak meal %d",
                    RegisterBlockEntity.levelName(lv), RegisterBlockEntity.levelAt(lv), r.cap(), wallet, delay, customers, income, income * 7, meal));
            h.assertTrue(income > prevIncome, "income should keep growing with level (" + RegisterBlockEntity.levelName(lv) + ")");
            prevIncome = income;
        }
        for (var it : new net.minecraft.world.item.Item[]{Items.COOKED_BEEF, Items.RABBIT_STEW, Items.CAKE, Items.GOLDEN_CARROT, Items.DIAMOND,
                Items.DIAMOND_PICKAXE, Items.DIAMOND_CHESTPLATE, Items.NETHERITE_SWORD, Items.ELYTRA, Items.BOOKSHELF, Items.OAK_PLANKS}) {
            ItemStack st = new ItemStack(it);
            log.info(String.format("price %-22s %8.1f   meal %d", it, dev.namisan.bento.shop.Pricing.fairValue(st), dev.namisan.bento.shop.Pricing.mealPrice(st)));
        }
        ItemStack potion = net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.POTION), net.minecraft.world.item.alchemy.Potions.STRONG_STRENGTH);
        ItemStack book = net.minecraft.world.item.EnchantedBookItem.createForEnchantment(new net.minecraft.world.item.enchantment.EnchantmentInstance(
                net.minecraft.world.item.enchantment.Enchantments.MENDING, 1));
        log.info(String.format("price strength II potion   %8.1f", dev.namisan.bento.shop.Pricing.fairValue(potion)));
        log.info(String.format("price mending book         %8.1f", dev.namisan.bento.shop.Pricing.fairValue(book)));
        h.assertTrue(dev.namisan.bento.shop.Pricing.fairValue(potion) > 5, "potions should be worth something");
        h.assertTrue(dev.namisan.bento.shop.Pricing.fairValue(book) > 10, "a mending book should be valuable");
        h.assertTrue(!dev.namisan.bento.shop.Pricing.sellable(new ItemStack(Items.PIG_SPAWN_EGG)) && !dev.namisan.bento.shop.Pricing.sellable(new ItemStack(Items.COMMAND_BLOCK)),
                "creative-only items can't be sold");
        h.assertTrue(dev.namisan.bento.shop.Pricing.sellable(new ItemStack(Items.DIAMOND_CHESTPLATE)) && dev.namisan.bento.shop.Pricing.sellable(potion),
                "armor and potions can be sold");
        h.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 1600)
    public static void shortChangedCustomerIsAngry(GameTestHelper h) {
        RegisterBlockEntity r = shop(h, new BlockPos(8, 2, 8));
        r.minigame = true;
        BlockPos shelfPos = new BlockPos(13, 2, 13);
        h.setBlock(shelfPos, facing(BentoRegistry.SHELF.get().defaultBlockState(), Direction.NORTH));
        ShelfBlockEntity shelf = (ShelfBlockEntity)h.getBlockEntity(shelfPos);
        shelf.setItem(0, new ItemStack(Items.COOKED_BEEF, 16));
        shelf.adjust(0, 0); shelf.adjust(0, 3); shelf.adjust(0, 3);
        r.scan(h.getLevel());
        CustomerEntity c = customer(h, new BlockPos(2, 2, 2));
        c.setup(r.getBlockPos(), CustomerEntity.Kind.SHOPPER, List.of(h.absolutePos(shelfPos)), null, 40);
        h.getLevel().addFreshEntity(c);
        r.track(c, null);
        var player = connectedPlayer(h);
        boolean[] done = {false};
        h.onEachTick(() -> {
            var data = r.checkoutData();
            if (data != null && !done[0]) {
                done[0] = true;
                int change = data.getInt("Cash") - data.getInt("Total");
                // force a short-change: give one less (or pretend exact cash was owed change)
                r.action(player, RegisterBlockEntity.A_RING_UP, "g:" + (change - 1) + ":5");
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(r.served >= 1, "not rung up yet");
            h.assertTrue(c.emote() == CustomerEntity.ANGRY, "a short-changed customer should be angry, got " + c.emote());
        });
    }

    @GameTest(template = "floor", timeoutTicks = 1600)
    public static void dinerFindsAnotherSeatWhenTaken(GameTestHelper h) {
        RegisterBlockEntity r = shop(h, new BlockPos(2, 2, 2));
        h.setBlock(new BlockPos(8, 2, 8), BentoRegistry.TABLE.get().defaultBlockState());
        BlockPos taken = new BlockPos(8, 2, 9), free = new BlockPos(8, 2, 7);
        h.setBlock(taken, facing(BentoRegistry.CHAIR.get().defaultBlockState(), Direction.NORTH));
        h.setBlock(free, facing(BentoRegistry.CHAIR.get().defaultBlockState(), Direction.SOUTH));
        BlockPos counterPos = new BlockPos(13, 2, 13);
        h.setBlock(counterPos, facing(BentoRegistry.COUNTER.get().defaultBlockState(), Direction.NORTH));
        CounterBlockEntity counter = (CounterBlockEntity)h.getBlockEntity(counterPos);
        counter.setItem(0, new ItemStack(Items.BREAD, 8));
        r.scan(h.getLevel());
        // a player is sitting on the first chair
        var player = connectedPlayer(h);
        var seat = BentoRegistry.SEAT.get().create(h.getLevel());
        BlockPos at = h.absolutePos(taken);
        seat.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        h.getLevel().addFreshEntity(seat);
        player.startRiding(seat, true);
        CustomerEntity c = customer(h, new BlockPos(14, 2, 2));
        c.setup(r.getBlockPos(), CustomerEntity.Kind.DINER, List.of(), h.absolutePos(taken), 40);
        h.getLevel().addFreshEntity(c);
        r.track(c, h.absolutePos(taken));
        h.succeedWhen(() -> {
            h.assertTrue(c.isPassenger(), "diner should be seated");
            h.assertTrue(c.chair.equals(h.absolutePos(free)), "diner should have moved to the free chair");
            h.assertTrue(player.getVehicle() == seat && seat.getPassengers().size() == 1, "player keeps their seat alone");
        });
    }

    @GameTest(template = "floor", timeoutTicks = 20)
    public static void changingThePriceMultiplierUpdatesPricesRightAway(GameTestHelper h) {
        var server = h.getLevel().getServer();
        double before = dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.COOKED_BEEF));
        dev.namisan.bento.BentoConfig.PRICE_MULTIPLIER.set(6.0);
        dev.namisan.bento.shop.ValueSync.recomputeAll(server);
        double after = dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.COOKED_BEEF));
        dev.namisan.bento.BentoConfig.PRICE_MULTIPLIER.set(3.0);
        dev.namisan.bento.shop.ValueSync.recomputeAll(server);
        h.assertTrue(Math.abs(after / before - 2.0) < 0.01, "doubling the multiplier should double prices: " + before + " -> " + after);
        h.succeed();
    }

    @GameTest(template = "floor")
    public static void foodBoostOnlyRaisesFood(GameTestHelper h) {
        var server = h.getLevel().getServer();
        double beef = dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.COOKED_BEEF));
        double sword = dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.DIAMOND_SWORD));
        int meal = dev.namisan.bento.shop.Pricing.mealPrice(new ItemStack(Items.RABBIT_STEW), 1.0);
        dev.namisan.bento.BentoConfig.FOOD_BOOST.set(2.0);
        dev.namisan.bento.shop.ValueSync.recomputeAll(server);
        double beef2 = dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.COOKED_BEEF));
        double sword2 = dev.namisan.bento.shop.Pricing.fairValue(new ItemStack(Items.DIAMOND_SWORD));
        int meal2 = dev.namisan.bento.shop.Pricing.mealPrice(new ItemStack(Items.RABBIT_STEW), 1.0);
        dev.namisan.bento.BentoConfig.FOOD_BOOST.set(1.0);
        dev.namisan.bento.shop.ValueSync.recomputeAll(server);
        System.out.println("[foodBoost] steak " + beef + " -> " + beef2 + ", stew meal " + meal + " -> " + meal2 + ", sword " + sword + " -> " + sword2);
        h.assertTrue(Math.abs(beef2 / beef - 2.0) < 0.01, "boost 2 should double steak: " + beef + " -> " + beef2);
        h.assertTrue(Math.abs(sword2 - sword) < 0.01, "boost should not touch gear: " + sword + " -> " + sword2);
        h.succeed();
    }
    @GameTest(template="floor",timeoutTicks=40,batch="bento_links")
    public static void nearbyTillsKeepSeparateStock(GameTestHelper h) {
        var l=h.getLevel();
        var a=new BlockPos(3,2,5);
        var b=a.east(6);
        var p=a.east();
        h.setBlock(a,BentoRegistry.REGISTER.get().defaultBlockState());
        h.setBlock(b,BentoRegistry.REGISTER.get().defaultBlockState());
        h.setBlock(p,BentoRegistry.SHELF.get().defaultBlockState());
        h.setBlock(a.east(3),BentoRegistry.CRATE.get().defaultBlockState());
        RegisterBlockEntity left=(RegisterBlockEntity)h.getBlockEntity(a),right=(RegisterBlockEntity)h.getBlockEntity(b);
        ShelfBlockEntity shelf=(ShelfBlockEntity)h.getBlockEntity(p);
        var owner=connectedPlayer(h);
        left.owner=right.owner=owner.getUUID();
        left.scan(l); right.scan(l);
        h.assertTrue(left.shelves().size()==2 && right.shelves().isEmpty(),"Nearest or tie selection failed");
        ShopLinks.use(owner,right.getBlockPos());
        ShopLinks.use(owner,shelf.getBlockPos());
        h.assertTrue(!left.shelves().contains(shelf.getBlockPos()) && right.shelves().contains(shelf.getBlockPos()),"Pin did not transfer ownership");
        var saved=shelf.saveWithId();
        shelf.link(null);
        shelf.load(saved);
        h.assertTrue(ShopLinks.resolve(l,shelf)==right,"Pin lost on reload");
        ShopLinks.use(owner,right.getBlockPos());
        ShopLinks.use(owner,shelf.getBlockPos());
        h.assertTrue(ShopLinks.resolve(l,shelf)==left,"Reset did not restore nearest");
        h.succeed();
    }

    @GameTest(template="floor",timeoutTicks=40,batch="bento_goals")
    public static void shopGoalsSurviveReload(GameTestHelper h) {
        var l=h.getLevel();
        var pos=new BlockPos(4,2,4);
        h.setBlock(pos,BentoRegistry.REGISTER.get().defaultBlockState());
        RegisterBlockEntity r=(RegisterBlockEntity)h.getBlockEntity(pos);
        r.mealsPaid=10; r.bestStars=5; r.served=100; r.lifetime=40000;
        var owner=connectedPlayer(h);
        r.owner=owner.getUUID();
        var tag=r.saveWithId();
        r.mealsPaid=r.bestStars=0;
        r.load(tag);
        dev.namisan.bento.shop.Milestone.check(l,r);
        for(var m:dev.namisan.bento.shop.Milestone.values()) {
            h.assertTrue(m.progress(r.snapshot(l,null))==m.goal,"Progress missing for "+m.id);
            h.assertTrue(l.getServer().getAdvancements().getAdvancement(Bento.id("shop/"+m.id))!=null,"Award not loaded: "+m.id);
            var award=l.getServer().getAdvancements().getAdvancement(Bento.id("shop/"+m.id));
            h.assertTrue(owner.getAdvancements().getOrStartProgress(award).isDone(),"Award not granted: "+m.id);
        }
        h.succeed();
    }
}
