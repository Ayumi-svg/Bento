package dev.namisan.bento.entity;

import dev.namisan.bento.BentoRegistry;

import dev.namisan.bento.block.RegisterBlockEntity;
import dev.namisan.bento.block.ShelfBlockEntity;
import dev.namisan.bento.block.ChairBlock;
import dev.namisan.bento.shop.Pricing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import dev.namisan.bento.entity.Personality.Trait;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * A shop visitor. Shoppers walk to shelves, pick goods they like at prices
 * they accept, queue at the register and pay. Diners sit at a chair by a
 * table, order a dish from the menu board, eat it and pay at the table.
 */
public class CustomerEntity extends BentoNpc {
    public enum Kind { SHOPPER, DINER }
    public enum Step { BROWSE, QUEUE, TO_SEAT, SEATED, WAITING_FOOD, EATING, LEAVE }

    private static final EntityDataAccessor<ItemStack> ORDER = SynchedEntityData.defineId(CustomerEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> MOOD = SynchedEntityData.defineId(CustomerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EMOTE = SynchedEntityData.defineId(CustomerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EMOTE_AT = SynchedEntityData.defineId(CustomerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> EATING = SynchedEntityData.defineId(CustomerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CRITIC = SynchedEntityData.defineId(CustomerEntity.class, EntityDataSerializers.BOOLEAN);

    public BlockPos shop;
    private static final EntityDataAccessor<Boolean> DINING = SynchedEntityData.defineId(CustomerEntity.class,EntityDataSerializers.BOOLEAN);
    public boolean dining() { return entityData.get(DINING); }
    public Kind kind = Kind.SHOPPER;
    public Step step = Step.BROWSE;
    public int wallet;
    public int basketPrice;
    public final List<ItemStack> basket = new ArrayList<>();
    public final List<BlockPos> basketFrom = new ArrayList<>();
    public final List<Integer> basketPrices = new ArrayList<>();
    public boolean rushed;
    public double patienceScale = 1.0;
    private int cash;
    private final List<BlockPos> plan = new ArrayList<>();
    private int planIndex;
    private int browseTicks;
    public BlockPos chair;
    public UUID waiter;
    public int patience;
    private int waited;
    private int eatTicks;
    private int stepTicks;
    private Vec3 home;
    private boolean paid;
    private boolean pendingLeave;

    public CustomerEntity(EntityType<? extends CustomerEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(LINE,"");
        entityData.define(SAID,-200L);
        entityData.define(EXIT,-1L);
        entityData.define(ORDER, ItemStack.EMPTY);
        entityData.define(MOOD, 0);
        entityData.define(CRITIC, false);
        entityData.define(DINING,false);
        entityData.define(EATING, false);
        entityData.define(EMOTE, 0);
        entityData.define(EMOTE_AT, -100);
    }

    public static final int LOVE = 1, HAPPY = 2, OKAY = 3, ANGRY = 4, SWEAT = 5;
    private static final EntityDataAccessor<String> LINE = SynchedEntityData.defineId(CustomerEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Long> SAID = SynchedEntityData.defineId(CustomerEntity.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> EXIT = SynchedEntityData.defineId(CustomerEntity.class,EntityDataSerializers.LONG);
    public String speech() { return entityData.get(LINE); }
    public long speechAge() { return level().getGameTime()-entityData.get(SAID); }
    public long exitAge() { return entityData.get(EXIT)<0 ? -1 : level().getGameTime()-entityData.get(EXIT); }
    private void say(String line) {
        entityData.set(LINE,line);
        entityData.set(SAID,level().getGameTime());
    }
    private final net.minecraft.util.RandomSource chatter = net.minecraft.util.RandomSource.create();
    private String lastWish = "";
    private String pick(Dialogue pool) { return pool.line(pool.index(chatter,speech())); }
    public String wish() {
        Dialogue pool = switch (personality()) {
            case GROWER -> Dialogue.ORCHARD;
            case BAKER -> Dialogue.BAKERY;
            case DOCKHAND -> Dialogue.PIER;
            case BOOKWORM -> dining() ? Dialogue.BISCUIT : Dialogue.READ;
            case CLIMBER -> dining() ? Dialogue.POTATO : Dialogue.HIKE;
            case FLORIST -> dining() ? Dialogue.NECTAR : Dialogue.BLOOMS;
            case FORAGER -> Dialogue.WOODS;
            case TRADER -> dining() ? Dialogue.GOLD : Dialogue.GEMS;
            case CRITIC -> Dialogue.JUDGE;
        };
        lastWish = pool.line(pool.index(chatter,lastWish));
        return lastWish;
    }

    public record Verdict(int mood,String line) {}
    public Verdict verdict(ItemStack dish,int ticks,boolean hot) {
        boolean premium = Pricing.fairValue(dish)>=1.0;
        if (critic()) {
            if (ticks>=800) return new Verdict(ANGRY,pick(premium ? Dialogue.CRIT_LATE : Dialogue.CRIT_BAD));
            return premium ? new Verdict(LOVE,pick(Dialogue.CRIT_WIN)) : new Verdict(OKAY,pick(Dialogue.CRIT_PLAIN));
        }
        boolean favorite = personality().likes(dish);
        if (ticks>=1200) return new Verdict(OKAY,pick(favorite ? Dialogue.LATE_FAV : Dialogue.LATE));
        if (favorite) return new Verdict(LOVE,pick(switch(personality()) {
            case BAKER -> Dialogue.PIE_WIN;
            case BOOKWORM -> Dialogue.BOOK_WIN;
            case CLIMBER -> Dialogue.HIKE_WIN;
            case DOCKHAND -> Dialogue.PIER_WIN;
            case TRADER -> Dialogue.GOLD_WIN;
            case FLORIST -> Dialogue.BLOOM_WIN;
            case FORAGER -> Dialogue.WOODS_WIN;
            default -> Dialogue.FRUIT_WIN;
        }));
        if (personality()==Personality.TRADER && !premium) return new Verdict(OKAY,pick(Dialogue.FANCY));
        if (trait()==Trait.DISCERNING) return new Verdict(OKAY,"Next time... "+wish());
        if (ticks<600 && (premium || hot)) return new Verdict(LOVE,pick(hot ? Dialogue.CRAVING : Dialogue.FINE));
        return new Verdict(HAPPY,pick(ticks<600 ? Dialogue.FAST : Dialogue.GOOD));
    }
    public boolean extraChange;
    private String shoppingReview(int feel) {
        if (extraChange) return pick(Dialogue.EXTRA);
        if (feel==ANGRY) return pick(Dialogue.SHORT);
        if (feel==OKAY) return pick(Dialogue.QUEUE);
        if (basket.stream().anyMatch(personality()::likes)) return pick(Dialogue.FOUND);
        return pick(feel==LOVE ? Dialogue.PERFECT : Dialogue.BOUGHT);
    }

    public int emote() { return entityData.get(EMOTE); }
    /** Age in ticks of the current emote. */
    public int emoteAge() { return (int) level().getGameTime() - entityData.get(EMOTE_AT); }
    public void emote(int e) { entityData.set(EMOTE, e); entityData.set(EMOTE_AT, (int) level().getGameTime()); }
    private boolean hopNext, sweated;

    public boolean eating() { return entityData.get(EATING); }

    public boolean critic() { return entityData.get(CRITIC); }
    public void setCritic(boolean b) { entityData.set(CRITIC, b); }

    /** Cash the shopper hands over at the till (for the change-counting game). */
    public int cash() {
        if (cash <= 0) {
            int t = Math.max(1, basketPrice);
            float r = random.nextFloat();
            if (r < 0.3f) cash = t;
            else if (r < 0.75f) cash = (t / 5 + 1) * 5;
            else cash = (t / 10 + 1) * 10;
            cash = Math.min(cash, Math.max(t, wallet));
        }
        return cash;
    }

    public Personality personality() { return Personality.of(this); }
    public Trait trait() { return Trait.of(this); }

    private int patienceFor(int seconds) {
        double m = (critic() ? 0.6 : 1.0) * (rushed ? 0.8 : 1.0) * patienceScale;
        if (personality() == Personality.BOOKWORM) m *= 1.4;
        if (personality() == Personality.TRADER) m *= 0.8;
        if (trait() == Trait.PATIENT) m *= 1.2;
        if (trait() == Trait.HURRIED) m *= 0.9;
        return (int) (20 * seconds * m);
    }

    public ItemStack order() { return entityData.get(ORDER); }
    private void setOrder(ItemStack s) { entityData.set(ORDER, s); }
    /** 0 calm, 1 impatient, 2 happy. Shown as a little icon over the head. */
    public int mood() { return entityData.get(MOOD); }
    private void setMood(int m) { entityData.set(MOOD, m); }

    public boolean waitingForFood() { return step == Step.WAITING_FOOD && !order().isEmpty(); }
    public boolean readyAtRegister(RegisterBlockEntity reg) {
        if (step != Step.QUEUE || reg.queueIndex(getUUID()) != 0) return false;
        var spot = BentoNpc.center(reg.queueSpot(0));
        double dx = spot.x - getX(), dz = spot.z - getZ();
        return dx * dx + dz * dz < 0.8 && Math.abs(spot.y - getY()) < 1.3;
    }

    public void setup(BlockPos shop, Kind kind, List<BlockPos> plan, BlockPos chair, int wallet) {
        this.shop = shop;
        this.kind = kind;
        entityData.set(DINING,kind==Kind.DINER);
        this.wallet = personality() == Personality.TRADER ? wallet + wallet / 2 : wallet;
        this.plan.addAll(plan);
        this.chair = chair;
        this.step = kind == Kind.DINER ? Step.TO_SEAT : Step.BROWSE;
        this.home = position();
        this.browseTicks = 0;
    }

    @Override
    protected double walkSpeed() { return step == Step.LEAVE ? 0.55 : trait() == Trait.HURRIED ? 0.70 : 0.62; }

    private RegisterBlockEntity register() {
        if (shop == null || !level().isLoaded(shop)) return null;
        return level().getBlockEntity(shop) instanceof RegisterBlockEntity r ? r : null;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        stepTicks++;
        if (tickCount==8 && (step==Step.BROWSE || step==Step.TO_SEAT) && !pendingLeave) say(wish());
        RegisterBlockEntity reg = register();
        if (pendingLeave) { pendingLeave = false; leave(reg, null); return; }
        if (reg == null && step != Step.LEAVE) { leave(null, null); return; }
        switch (step) {
            case BROWSE -> browse(sl, reg);
            case QUEUE -> queue(reg);
            case TO_SEAT -> toSeat(sl, reg);
            case SEATED -> seated(reg);
            case WAITING_FOOD -> waitFood(reg);
            case EATING -> eat(sl, reg);
            case LEAVE -> leaving();
        }
    }

    // ---- shopping ---------------------------------------------------------------
    private void browse(ServerLevel sl, RegisterBlockEntity reg) {
        if (planIndex >= plan.size()) {
            if (basket.isEmpty()) {
                reg.missed(dev.namisan.bento.block.Reputation.Reason.STOCK, 1, "left empty-handed");
                leave(reg, "Nothing I wanted...");
            } else {
                reg.joinQueue(getUUID());
                patience = patienceFor(90);
                step = Step.QUEUE;
                setMainHand();
            }
            return;
        }
        BlockPos shelfPos = plan.get(planIndex);
        if (!(sl.getBlockEntity(shelfPos) instanceof ShelfBlockEntity shelf)) { planIndex++; return; }
        if (!reg.shelves().contains(shelfPos) && dev.namisan.bento.block.ShopLinks.resolve(sl,shelf)!=reg) { planIndex++; browseTicks=0; return; }
        BlockPos stand = shelf.standSpot();
        if (stand == null) { planIndex++; return; }
        if (!walkTo(BentoNpc.center(stand), 0.7)) { browseTicks = 0; return; }
        faceBlock(shelfPos);
        if (++browseTicks < (trait() == Trait.EAGER ? 18 : 30) + random.nextInt(10)) return;
        if (dev.namisan.bento.block.ShopLinks.resolve(sl,shelf)==reg) pickFrom(sl, shelf, reg);
        planIndex++;
        browseTicks = 0;
    }

    private void pickFrom(ServerLevel sl, ShelfBlockEntity shelf, RegisterBlockEntity reg) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < ShelfBlockEntity.SLOTS; i++) slots.add(i);
        Collections.shuffle(slots, new java.util.Random(random.nextLong()));
        // Stable sorting preserves the random order among equally preferred slots.
        slots.sort(java.util.Comparator.comparing(i -> !personality().likes(shelf.getItem(i))));
        int picked = 0;
        for (int i : slots) {
            if (picked >= reg.picksPerShelf() + (personality() == Personality.CLIMBER ? 1 : 0)) break;
            ItemStack s = shelf.getItem(i);
            if (s.isEmpty()) continue;
            int bundle = shelf.bundle(i), price = shelf.price(i);
            if (s.getCount() < bundle || price > wallet - basketPrice) continue;
            double chance = Pricing.acceptChance(s, bundle, price, reg.isHot(s), reg.soldToday(s), reg.premium());
            if (personality().likes(s)) chance = Math.min(1, chance * (trait() == Trait.DISCERNING ? 1.5 : 1.2));
            if (random.nextDouble() > chance) continue;
            ItemStack took = shelf.take(i, bundle);
            if (took.isEmpty()) continue;
            basket.add(took);
            basketFrom.add(shelf.getBlockPos());
            basketPrice += price;
            basketPrices.add(price);
            picked++;
            sl.playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.5f, 1.2f);
        }
        setMainHand();
    }

    private void setMainHand() {
        setItemSlot(EquipmentSlot.MAINHAND, basket.isEmpty() ? ItemStack.EMPTY : basket.get(0).copyWithCount(1));
    }

    private void queue(RegisterBlockEntity reg) {
        int idx = reg.queueIndex(getUUID());
        if (idx < 0) { reg.joinQueue(getUUID()); idx = reg.queueIndex(getUUID()); }
        BlockPos spot = reg.queueSpot(idx);
        if (walkTo(BentoNpc.center(spot), 0.45)) faceBlock(reg.getBlockPos());
        if (--patience <= 0) {
            reg.missed(dev.namisan.bento.block.Reputation.Reason.QUEUE, 4, "got tired of waiting in line");
            leave(reg, pick(Dialogue.NO_QUEUE));
            return;
        }
        setMood(patience < 20 * 30 ? 1 : 0);
        if (patience < 20 * 30 && !sweated) { sweated = true; emote(SWEAT); }
    }

    /** Called by the register when the sale goes through. */
    public void completePurchase(RegisterBlockEntity reg) { completePurchase(reg, HAPPY); }

    public void completePurchase(RegisterBlockEntity reg, int feel) {
        say(shoppingReview(feel));
        if (!basket.isEmpty()) reg.review(this,basket.get(0),feel);
        paid = true;
        basket.clear();
        basketFrom.clear();
        basketPrices.clear();
        basketPrice = 0;
        setMood(feel == ANGRY ? 1 : 2);
        emote(feel);
        if (onGround() && (feel == LOVE || feel == HAPPY)) jumpFromGround();
        level().playSound(null, blockPosition(), feel == ANGRY ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.6f, 1.1f);
        if (level() instanceof ServerLevel sl && feel != ANGRY)
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 2.0, getZ(), 5, 0.3, 0.2, 0.3, 0);
        if (level() instanceof ServerLevel sl && feel == ANGRY)
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 2.0, getZ(), 3, 0.3, 0.2, 0.3, 0);
        reg.leaveQueue(getUUID());
        step = Step.LEAVE;
        stepTicks = 0;
    }

    // ---- dining -------------------------------------------------------------
    private void toSeat(ServerLevel sl, RegisterBlockEntity reg) {
        if (chair == null || !dev.namisan.bento.shop.Seating.isDiningSeat(sl, chair)) {
            leave(reg, null);
            return;
        }
        Vec3 c = BentoNpc.center(chair);
        BlockPos side = besideChair(sl);
        Vec3 target = side != null ? BentoNpc.center(side) : c;
        if (walkTo(target, 0.8) || position().distanceToSqr(c) < 2.2) {
            if (dev.namisan.bento.shop.Seating.occupied(sl, chair, this)) {
                BlockPos other = reg.reassignChair(this);
                if (other == null) { emote(OKAY); leave(reg, pick(Dialogue.NO_SEAT)); return; }
                chair = other;
                return;
            }
            SeatEntity seat = BentoRegistry.SEAT.get().create(sl);
            if (seat == null) { leave(reg, null); return; }
            seat.setPos(c.x, chair.getY() + dev.namisan.bento.shop.Seating.seatHeight(sl, chair) - 0.72, c.z);
            sl.addFreshEntity(seat);
            getNavigation().stop();
            startRiding(seat, true);
            Direction f = dev.namisan.bento.shop.Seating.tableSide(sl, chair);
            float yaw = f == null ? getYRot() : f.toYRot();
            setYRot(yaw); yBodyRot = yaw; yHeadRot = yaw;
            browseMenuTicks=(trait()==Trait.HURRIED?60:100)+random.nextInt(61);
            step = Step.SEATED;
            stepTicks = 0;
        }
    }

    private BlockPos besideChair(ServerLevel sl) {
        Direction f = dev.namisan.bento.shop.Seating.tableSide(sl, chair);
        if (f == null) f = Direction.NORTH;
        for (Direction d : new Direction[]{f.getOpposite(), f.getClockWise(), f.getCounterClockWise()}) {
            BlockPos p = chair.relative(d);
            if (BentoNpc.standable(sl, p)) return p;
        }
        return null;
    }

    private int lingering, browseMenuTicks, mealDuration, waiterDelay;
    public boolean readyForWaiter() { return waitingForFood() && waited>=waiterDelay; }

    private void seated(RegisterBlockEntity reg) {
        keepSeatedFacing();
        if (lingering > 0) { if (--lingering == 0) leave(reg, null); return; }
        if (step!=Step.SEATED || stepTicks < browseMenuTicks) return;
        List<ItemStack> menu = new ArrayList<>();
        for (ItemStack s:reg.dishes()) {
            int price=Pricing.mealPrice(s,reg.premium());
            if(reg.isHot(s)) price=(int)Math.ceil(price*1.25);
            if(price>wallet) continue;
            menu.add(s);
            if(personality().likes(s)) {
                menu.add(s);
                if(trait()==Trait.DISCERNING) menu.add(s);
            }
            if(reg.isHot(s)) { menu.add(s); menu.add(s); }
            if(critic() && Pricing.fairValue(s)>=1.0) { menu.add(s); menu.add(s); }
        }
        if (menu.isEmpty()) {
            reg.missed(dev.namisan.bento.block.Reputation.Reason.STOCK, 2, "found nothing on the menu");
            leave(reg, "Nothing on the menu for me.");
            return;
        }
        ItemStack choice = menu.get(random.nextInt(menu.size())).copyWithCount(1);
        setOrder(choice);
        if (critic()) say(pick(Pricing.fairValue(choice)>=1 ? Dialogue.FINE_ORDER : Dialogue.PLAIN_ORDER));
        else if (personality().likes(choice)) say(pick(Dialogue.FAV_ORDER));
        else say(wish());
        patience = patienceFor(dev.namisan.bento.BentoConfig.DINING.get().seconds);
        waiterDelay=40+random.nextInt(41);
        waited = 0;
        step = Step.WAITING_FOOD;
        level().playSound(null, blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.5f, 1.2f);
    }

    private void keepSeatedFacing() {
        if (chair != null) {
            Direction f = dev.namisan.bento.shop.Seating.tableSide(level(), chair);
            if (f != null) yBodyRot = f.toYRot();
        }
        if (!isPassenger() && step != Step.LEAVE && step!=Step.EATING && !paid) {
            waiter=null;
            // knocked off the seat somehow: sit back down
            step = Step.TO_SEAT;
            if (!order().isEmpty()) setOrder(ItemStack.EMPTY);
        }
    }

    private void waitFood(RegisterBlockEntity reg) {
        keepSeatedFacing();
        if(step!=Step.WAITING_FOOD) return;
        waited++;
        setMood(patience < 20 * 40 ? 1 : 0);
        if (patience < 20 * 40 && !sweated) { sweated = true; emote(SWEAT); say(pick(Dialogue.WAIT)); }
        if (--patience <= 0) {
            setOrder(ItemStack.EMPTY);
            reg.missed(dev.namisan.bento.block.Reputation.Reason.QUEUE, 5, "waited too long for food");
            leave(reg, pick(Dialogue.NO_MEAL));
        }
    }

    /** Hand the ordered dish over (by a waiter or a player). */
    public boolean serve(ItemStack food) {
        if (!waitingForFood() || !ItemStack.isSameItemSameTags(food, order())) return false;
        setItemSlot(EquipmentSlot.MAINHAND, food.copyWithCount(1));
        setOrder(ItemStack.EMPTY);
        waiter = null;
        mealDuration=(personality()==Personality.DOCKHAND?150:personality()==Personality.BOOKWORM?270:210)+random.nextInt(81);
        eatTicks = 0;
        step = Step.EATING;
        entityData.set(EATING, true);
        setMood(2);
        return true;
    }

    private void eat(ServerLevel sl, RegisterBlockEntity reg) {
        keepSeatedFacing();
        ItemStack food = getMainHandItem();
        if (++eatTicks % 16 == 0 && !food.isEmpty()) {
            sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food), getX(), getEyeY() - 0.2, getZ(), 4, 0.15, 0.05, 0.15, 0.05);
            sl.playSound(null, blockPosition(), food.getUseAnimation()==net.minecraft.world.item.UseAnim.DRINK ? SoundEvents.GENERIC_DRINK : SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.5f, 0.9f + random.nextFloat() * 0.2f);
        }
        if (eatTicks < mealDuration) return;
        entityData.set(EATING, false);
        int price = Pricing.mealPrice(food, reg.premium());
        int tip = waited < 20 * 30 ? 1 + price / 5 : 0;
        if (tip > 0 && trait() == Trait.GENEROUS) tip++;
        if (reg.isHot(food)) price = (int) Math.ceil(price * 1.25);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        Verdict result = verdict(food,waited,reg.isHot(food));
        if (critic()) {
            if (waited < 800) {
                price *= 3;
                reg.addEvent("Quick service! The critic paid triple.");
            } else {
                reg.addEvent("The critic waited too long.");
            }
        }
        say(result.line());
        emote(result.mood());
        reg.review(this,food,result.mood());
        reg.mealPaid(this, food, price, tip,result.mood());
        paid = true;
        step = Step.SEATED; // linger a moment to show how it felt
        stepTicks = -1000;
        lingering = 60+random.nextInt(61);
    }

    // ---- leaving -------------------------------------------------------------------
    public String lastLeave = "";

    public void leave(RegisterBlockEntity reg, String line) {
        if (step == Step.LEAVE) return;
        lastLeave = step + " reg=" + (reg != null) + " line=" + line + " plan=" + planIndex + "/" + plan.size();
        if(!paid && kind==Kind.DINER && !getMainHandItem().isEmpty()) {
            var left=getMainHandItem().copy();
            setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            if(reg!=null) left=reg.returnToCounter(null,left);
            if(!left.isEmpty()) spawnAtLocation(left);
        }
        if (!paid) returnBasket();
        if (reg != null) {
            reg.leaveQueue(getUUID());
            reg.releaseChair(getUUID());
        }
        if (isPassenger()) stopRiding();
        setOrder(ItemStack.EMPTY);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        if (line != null) {
            emote(ANGRY);
            say(line.startsWith("Nothing") ? wish() : line);
        }
        step = Step.LEAVE;
        stepTicks = 0;
    }

    private void leaving() {
        if (hopNext && !isPassenger() && onGround()) {
            hopNext = false;
            setDeltaMovement(getDeltaMovement().add(0, 0.42, 0));
            level().playSound(null, blockPosition(), net.minecraft.sounds.SoundEvents.VILLAGER_CELEBRATE, net.minecraft.sounds.SoundSource.NEUTRAL, 0.5f, 1.3f);
        }
        if (exitAge()>=0) {
            if (exitAge()>=14 && level() instanceof ServerLevel sl) {
                var effect = switch (emote()) {
                    case LOVE -> ParticleTypes.HEART;
                    case HAPPY -> ParticleTypes.HAPPY_VILLAGER;
                    case ANGRY -> ParticleTypes.ANGRY_VILLAGER;
                    case OKAY -> ParticleTypes.CLOUD;
                    default -> ParticleTypes.SMOKE;
                };
                sl.sendParticles(effect,getX(),getY()+0.7,getZ(),6,0.25,0.3,0.25,0.01);
                sl.sendParticles(ParticleTypes.POOF,getX(),getY()+0.25,getZ(),5,0.2,0.15,0.2,0.02);
                discard();
            }
            return;
        }
        if (home == null) home = position().add(20, 0, 0);
        boolean there = walkTo(home, 1.5);
        if ((there && speechAge()>=SPEECH_TICKS) || stepTicks > 1200 || (stepTicks > 100 && !playerNear(28))) {
            getNavigation().stop();
            entityData.set(EXIT,level().getGameTime());
        }
    }

    /** Unpaid goods go back where they came from (or drop by the shelf if it's full). */
    private void returnBasket() {
        for (int i = 0; i < basket.size(); i++) {
            ItemStack s = basket.get(i);
            BlockPos from = basketFrom.get(i);
            BlockEntity be = level().isLoaded(from) ? level().getBlockEntity(from) : null;
            if (be instanceof ShelfBlockEntity shelf) s = shelf.putBack(s);
            if (!s.isEmpty()) {
                Vec3 at = be != null ? Vec3.atCenterOf(from) : position();
                level().addFreshEntity(new ItemEntity(level(), at.x, at.y + 0.6, at.z, s));
            }
        }
        basket.clear();
        basketFrom.clear();
        basketPrices.clear();
        basketPrice = 0;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy() && !paid) {
            returnBasket();
            RegisterBlockEntity reg = register();
            if (reg != null) { reg.leaveQueue(getUUID()); reg.releaseChair(getUUID()); }
        }
        super.remove(reason);
    }

    // ---- player interaction ------------------------------------------------------------
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (waitingForFood()) {
            if (!level().isClientSide && serve(held)) {
                if (!player.getAbilities().instabuild) held.shrink(1);
                level().playSound(null, blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.6f, 1.2f);
            } else if (!level().isClientSide) {
                player.displayClientMessage(Component.literal("They ordered ").append(order().getHoverName()), true);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return InteractionResult.PASS;
    }

    // ---- saving ----------------------------------------------------------------------
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (shop != null) tag.put("Shop", NbtUtils.writeBlockPos(shop));
        tag.putInt("Kind", kind.ordinal());
        tag.putBoolean("Critic", critic());
        ListTag items = new ListTag();
        for (int i = 0; i < basket.size(); i++) {
            CompoundTag t = new CompoundTag();
            t.put("Item", basket.get(i).save(new CompoundTag()));
            t.put("From", NbtUtils.writeBlockPos(basketFrom.get(i)));
            items.add(t);
        }
        tag.put("Basket", items);
        if (home != null) { tag.putDouble("HomeX", home.x); tag.putDouble("HomeY", home.y); tag.putDouble("HomeZ", home.z); }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        shop = tag.contains("Shop",10)?NbtUtils.readBlockPos(tag.getCompound("Shop")):null;
        kind = Kind.values()[Math.min(tag.getInt("Kind"), 1)];
        entityData.set(DINING,kind==Kind.DINER);
        setCritic(tag.getBoolean("Critic"));
        for (Tag t : tag.getList("Basket", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ItemStack s = ItemStack.of(c.getCompound("Item"));
            if (!s.isEmpty()) {
                basket.add(s);
                basketFrom.add(c.contains("From",10)?NbtUtils.readBlockPos(c.getCompound("From")):blockPosition());
                basketPrices.add(0);
            }
        }
        if (tag.contains("HomeX")) home = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
        // after a reload, a visit in progress simply wraps up
        paid = false;
        step = Step.BROWSE;
        pendingLeave = true;
    }
}
