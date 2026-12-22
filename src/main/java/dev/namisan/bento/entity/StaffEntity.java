package dev.namisan.bento.entity;

import dev.namisan.bento.block.CounterBlockEntity;
import dev.namisan.bento.block.RegisterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.UUID;

/** A hired worker. Cashiers ring up the line at the register; waiters carry dishes to diners. */
public class StaffEntity extends BentoNpc {
    public enum Role { CASHIER, WAITER;
        public String title() { return this == CASHIER ? "Cashier" : "Waiter"; }
    }

    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(StaffEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ON_BREAK = SynchedEntityData.defineId(StaffEntity.class, EntityDataSerializers.BOOLEAN);

    public BlockPos shop;
    public java.util.UUID shopId;
    private int waitingTicks;
    public String debug() { return "staff " + role() + " pos=" + blockPosition() + " hand=" + getMainHandItem() + " diner=" + diner + " from=" + takenFrom + " break=" + onBreak() + " reg=" + (register() != null); }
    private int ringTicks;
    private UUID diner;
    private BlockPos takenFrom;
    private int idleTicks;

    public StaffEntity(EntityType<? extends StaffEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ROLE, 0);
        entityData.define(ON_BREAK, false);
    }

    public Role role() { return Role.values()[Math.floorMod(entityData.get(ROLE), 2)]; }
    public void setRole(Role r) { entityData.set(ROLE, r.ordinal()); }
    public boolean onBreak() { return entityData.get(ON_BREAK); }
    public void setOnBreak(boolean b) { entityData.set(ON_BREAK, b); }
    private int leaveAt = -1;
    private BlockPos wayOut;
    public boolean working() { return !onBreak() && !departing(); }
    public boolean departing() { return leaveAt>=0; }
    public boolean readyToLeave() { return departing() && tickCount>=leaveAt; }
    public void cancelDeparture() {
        if(departing()) { leaveAt=-1; wayOut=null; getNavigation().stop(); }
    }
    public void greet() { level().broadcastEntityEvent(this,(byte)-47); }
    public void endShift(RegisterBlockEntity reg) {
        release(reg);
        ringTicks=0;
        getNavigation().stop();
        leaveAt=tickCount+66+random.nextInt(24);
        wayOut=BentoNpc.findStandable(level(),reg.queueSpot(2),2);
        level().broadcastEntityEvent(this,(byte)-46);
    }

    @Override public boolean shouldShowName() { return hasCustomName(); }
    // Stable for existing hires too. Both sides already know the worker UUID.
    public enum Specialty {
        EFFICIENT("Efficient", "Takes 15% less time per checkout."),
        WELCOMING("Welcoming", "Boosts reputation at each checkout."),
        NIMBLE("Light-footed", "Walks about 16% faster between tables."),
        FRIENDLY("Friendly", "Boosts reputation with each delivery.");
        public final String title, detail;
        Specialty(String title, String detail) { this.title = title; this.detail = detail; }
    }
    public Specialty specialty() {
        boolean even = (getUUID().hashCode() & 1) == 0;
        return role() == Role.CASHIER ? (even ? Specialty.WELCOMING : Specialty.EFFICIENT)
            : (even ? Specialty.NIMBLE : Specialty.FRIENDLY);
    }
    @Override protected double walkSpeed() { return specialty()==Specialty.NIMBLE ? 0.81 : 0.7; }
    public int checkoutTicks() { return specialty()==Specialty.EFFICIENT ? 34 : 40; }

    // Transient events never replay old conversations when a chunk reloads.
    private int nextSpeech, spokeAt = -100, noddedAt = -100;
    private String line = "";
    public String speech() { return line; }
    public int speechAge() { return tickCount-spokeAt; }
    public int nodAge() { return tickCount-noddedAt; }
    private final net.minecraft.util.RandomSource chatter = net.minecraft.util.RandomSource.create();
    private static final Dialogue[] STAFF_LINES = {Dialogue.TILL, Dialogue.SERVE, Dialogue.PICKUP};
    private final String[] lastLines = {"","",""};
    private void react(int group) {
        if (tickCount >= nextSpeech) {
            Dialogue pool = STAFF_LINES[group];
            int choice = pool.index(chatter,lastLines[group]);
            lastLines[group] = pool.line(choice);
            level().broadcastEntityEvent(this,(byte)(-31-group*5-choice));
            nextSpeech = tickCount+SPEECH_TICKS+random.nextInt(50);
        } else level().broadcastEntityEvent(this,(byte)-30);
    }
    @Override public void handleEntityEvent(byte id) {
        if (id==-46 || id==-47) {
            line=id==-46 ? "Bye for now!" : "Hello, boss!";
            noddedAt=spokeAt=tickCount;
            return;
        }
        if (id == -30) { noddedAt = tickCount; return; }
        int code = -31-id;
        if (code<0 || code>=STAFF_LINES.length*5) { super.handleEntityEvent(id); return; }
        String text = STAFF_LINES[code/5].line(code%5);
        line = text;
        noddedAt = spokeAt = tickCount;
    }

    private RegisterBlockEntity register() {
        if (shop == null || !level().isLoaded(shop)) return null;
        return level().getBlockEntity(shop) instanceof RegisterBlockEntity r ? r : null;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        RegisterBlockEntity reg = register();
        if (reg == null) {
            // the register was picked up: wait patiently, and walk over once it's placed again
            var found = dev.namisan.bento.shop.ShopIndex.find(shopId);
            if (found != null && found.dimension() == level().dimension() && !found.pos().equals(shop)) {
                shop = found.pos();
                waitingTicks = 0;
                return;
            }
            release(null);
            getNavigation().stop();
            if (++waitingTicks % 100 == 1) sl.sendParticles(ParticleTypes.NOTE, getX(), getY() + 2.2, getZ(), 1, 0, 0, 0, 0.5);
            return;
        }
        if (reg.shopId.equals(shopId) && !reg.staff.contains(getUUID())) {
            resign(reg);
            return;
        }
        waitingTicks = 0;
        if (departing()) {
            if (reg.trading()) cancelDeparture();
            else {
                if (wayOut!=null && tickCount%20==0 && getNavigation().isDone())
                    getNavigation().moveTo(wayOut.getX()+0.5,wayOut.getY(),wayOut.getZ()+0.5,0.62);
                return;
            }
        }
        if (onBreak()) {
            release(reg);
            if (tickCount % 40 == 0) sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 2.1, getZ(), 1, 0.1, 0.05, 0.1, 0.0);
            return;
        }
        if (role() == Role.CASHIER) cashier(sl, reg); else waiter(sl, reg);
    }

    // ---- cashier -------------------------------------------------------------------------
    private void cashier(ServerLevel sl, RegisterBlockEntity reg) {
        BlockPos post = reg.cashierSpot();
        if (!walkTo(BentoNpc.center(post), 0.5)) { ringTicks = 0; return; }
        faceBlock(reg.getBlockPos());
        CustomerEntity front = reg.frontCustomer();
        if (front == null || !front.readyAtRegister(reg)) { ringTicks = 0; return; }
        ringTicks++;
        if (ringTicks == 1) setItemSlot(EquipmentSlot.MAINHAND, front.basket.isEmpty() ? ItemStack.EMPTY : front.basket.get(0).copyWithCount(1));
        if (ringTicks % 10 == 0) sl.playSound(null, reg.getBlockPos(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 0.4f, 1.6f);
        if (ringTicks >= checkoutTicks()) {
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            reg.completeSale(front, getName().getString());
            if (specialty()==Specialty.WELCOMING) reg.staffCare();
            react(0);
            ringTicks = 0;
        }
    }

    // ---- waiter ----------------------------------------------------------------------------
    private void waiter(ServerLevel sl, RegisterBlockEntity reg) {
        ItemStack carried = getMainHandItem();
        if (diner == null) {
            if (!carried.isEmpty()) dropCarried(reg);
            CustomerEntity next = reg.nextDinerFor(this);
            if (next == null) { idle(reg); return; }
            BlockPos counter = reg.counterWith(next.order());
            if (counter == null) { idle(reg); return; }
            idleTicks = 0;
            getNavigation().stop();
            diner = next.getUUID();
            next.waiter = getUUID();
            takenFrom = counter;
            return;
        }
        Entity e = sl.getEntity(diner);
        if (!(e instanceof CustomerEntity c) || !c.waitingForFood() || !getUUID().equals(c.waiter)) { release(reg); return; }
        if (carried.isEmpty()) {
            BlockPos stand = reg.counterSpot(takenFrom);
            if (stand==null) { release(reg); return; }
            if (!walkTo(BentoNpc.center(stand), 0.8)) return;
            faceBlock(takenFrom);
            if (sl.getBlockEntity(takenFrom) instanceof CounterBlockEntity counter) {
                ItemStack dish = counter.takeOne(c.order());
                if (dish.isEmpty()) { release(reg); return; }
                setItemSlot(EquipmentSlot.MAINHAND, dish);
                if (random.nextInt(4)==0) react(2);
                sl.playSound(null, takenFrom, SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.5f, 1.0f);
            } else release(reg);
            return;
        }
        if (walkTo(c.position(), 1.6)) {
            if (c.serve(carried)) {
                if (specialty()==Specialty.FRIENDLY) reg.staffCare();
                react(1);
                setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                sl.playSound(null, blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.4f, 1.3f);
            }
            diner = null;
            takenFrom = null;
        }
    }

    private void release(RegisterBlockEntity reg) {
        dropCarried(reg);
        Entity e = diner != null && level() instanceof ServerLevel sl ? sl.getEntity(diner) : null;
        if (e instanceof CustomerEntity c && getUUID().equals(c.waiter)) c.waiter = null;
        diner = null;
        takenFrom = null;
    }

    /** Puts a carried dish back on the counter it came from. */
    public void resign(RegisterBlockEntity reg) {
        release(reg);
        discard();
    }

    private void dropCarried(RegisterBlockEntity reg) {
        ItemStack carried = getMainHandItem();
        if (carried.isEmpty()) return;
        if (role() == Role.WAITER && reg != null) {
            ItemStack left = reg.returnToCounter(takenFrom, carried);
            if (!left.isEmpty()) spawnAtLocation(left);
        } else if (role() == Role.WAITER) {
            spawnAtLocation(carried);
        }
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    private void idle(RegisterBlockEntity reg) {
        BlockPos home = reg.waiterHome(this);
        if (home == null) return;
        idleTicks++;
        // A short local stroll only on a complete path. Never use stuck recovery for a stroll.
        int phase = idleTicks % 180;
        if (idleTicks>=180 && phase<60) {
            if (phase==0 && home.closerToCenterThan(position(),2.0)) {
                for (int i=0; i<4; i++) {
                    BlockPos target = home.offset(random.nextInt(5)-2,0,random.nextInt(5)-2);
                    if (target.equals(home) || target.equals(reg.cashierSpot()) || !level().isLoaded(target)
                        || !BentoNpc.standable(level(),target) || !level().getFluidState(target).isEmpty()) continue;
                    var path = getNavigation().createPath(target,0);
                    if (path!=null && path.canReach() && path.getNodeCount()<=5) {
                        getNavigation().moveTo(path,0.5);
                        break;
                    }
                }
            }
            return;
        }
        if (phase==60) getNavigation().stop();
        if (walkTo(BentoNpc.center(home),1.2) && idleTicks%40==0) {
            Player p = level().getNearestPlayer(this,8);
            if (p!=null) getLookControl().setLookAt(p);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide && register() == null && player.isShiftKeyDown()) {
            // a worker whose shop is gone for good can be sent home
            ((ServerLevel) level()).sendParticles(ParticleTypes.POOF, getX(), getY() + 0.8, getZ(), 8, 0.3, 0.5, 0.3, 0.01);
            player.displayClientMessage(Component.literal(getName().getString() + " heads home."), true);
            discard();
            return InteractionResult.SUCCESS;
        }
        if (!level().isClientSide && register() == null) {
            player.displayClientMessage(Component.literal(getName().getString() + " is waiting for the register to be placed again. (Sneak + use to send home)"), true);
            return InteractionResult.SUCCESS;
        }
        if (!level().isClientSide) {
            String status = onBreak() ? "on break (unpaid wages)" : role() == Role.CASHIER ? "ringing up customers" : "serving tables";
            player.displayClientMessage(Component.literal(getName().getString() + " - " + role().title() + ", " + status), true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (shop != null) tag.put("Shop", NbtUtils.writeBlockPos(shop));
        tag.putInt("Role", role().ordinal());
        if (shopId != null) tag.putUUID("ShopId", shopId);
        tag.putBoolean("OnBreak", onBreak());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        shop = tag.contains("Shop",10)?NbtUtils.readBlockPos(tag.getCompound("Shop")):null;
        setRole(Role.values()[Math.min(tag.getInt("Role"), 1)]);
        if (tag.hasUUID("ShopId")) shopId = tag.getUUID("ShopId");
        setOnBreak(tag.getBoolean("OnBreak"));
    }
}
