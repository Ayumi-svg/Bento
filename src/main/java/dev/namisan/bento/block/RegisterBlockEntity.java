package dev.namisan.bento.block;

import dev.namisan.bento.shop.Pricing;
import dev.namisan.bento.block.Reputation.Reason;

import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.entity.BentoNpc;
import dev.namisan.bento.entity.CustomerEntity;
import dev.namisan.bento.entity.StaffEntity;
import dev.namisan.bento.net.BentoNet;
import dev.namisan.bento.shop.Names;
import dev.namisan.bento.shop.Valuation;
import dev.namisan.bento.net.HudSync;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.core.Holder;

import java.util.*;

/**
 * The register scans for dining furniture and resolves shelf links within {@link #RANGE} blocks.
 * It brings in
 * customers, keeps the till, pays staff and tracks the shop's star rating.
 */
public class RegisterBlockEntity extends BlockEntity {
    public static final int RANGE = 12;
    /** How far this shop reaches (tests shrink it so neighbouring test areas don't leak in). */
    public int range = RANGE;
    public static final int HIRE_COST = 8;
    public static final int WAGE = 2;
    public static final int MAX_WAITERS = 3;

    // saved
    public UUID owner;
    public String ownerName = "";
    public boolean open = true;
    public final ShiftRoster shifts = new ShiftRoster();
    public boolean trading() { return open && level!=null && shifts.scheduled(level.getDayTime()); }
    public String shiftStatus() {
        if(!open) return "Closed";
        if(!trading()) return "Opens at "+shifts.opens();
        if(rushHour()) return "Rush hour!";
        return Math.floorMod(level.getDayTime(),24000L)>=13000 ? "Night shift" : "Open for business";
    }
    public int till;
    // Optional world economy integration. Zero means reconcile only, no sale.
    public static volatile java.util.function.ToIntBiFunction<RegisterBlockEntity,Integer> economy;
    public int seizureEpoch, resignationEpoch;
    public void reconcile() {
        if (economy != null && level instanceof ServerLevel) economy.applyAsInt(this, 0);
    }
    public void resignAll(ServerLevel sl) {
        for (UUID id : new ArrayList<>(staff))
            if (sl.getEntity(id) instanceof StaffEntity worker) worker.resign(this);
        if (!staff.isEmpty()) addEvent("Staff resigned after bankruptcy.");
        staff.clear();
        shifts.clear();
        owed = 0;
        setChanged();
    }
    public int score = 40;
    public final Reputation service=new Reputation();
    public long day = -1;
    private long lastClock=-1, lastTick=-1;
    public int today;
    public int[] history = new int[7];
    public long lifetime;
    public int served;
    public int mealsPaid, bestStars;
    public int owed;
    public final Map<String, Integer> todayItems = new LinkedHashMap<>();
    public final List<UUID> staff = new ArrayList<>();
    public final Deque<String> events = new ArrayDeque<>();
    public boolean minigame;
    public UUID shopId = UUID.randomUUID();
    public String shopName = "";
    public boolean membersOnly;
    public final Map<UUID, String> members = new LinkedHashMap<>();
    public final Map<UUID, int[]> contrib = new HashMap<>(); // [rung up emeralds, collected emeralds]
    public final ShopReports reports=new ShopReports();
    public int servedToday;
    public int hot = -1;

    public static final String[] LEVELS = {"Stall", "Shop", "Bistro", "Restaurant", "Famous"};
    /** Lifetime earnings needed for the first five levels; after Famous it keeps going (x1.6 each). */
    public static final int[] LEVEL_AT = {0, 1000, 5000, 15000, 40000};
    public static final int MAX_LEVEL = 40;

    public static long levelAt(int n) {
        if (n <= 0) return 0;
        if (n < LEVEL_AT.length) return LEVEL_AT[n];
        return Math.round(LEVEL_AT[LEVEL_AT.length - 1] * Math.pow(1.6, n - (LEVEL_AT.length - 1)));
    }

    public static int levelFor(long lifetime) {
        int l = 0;
        while (l < MAX_LEVEL && lifetime >= levelAt(l + 1)) l++;
        return l;
    }

    /** Stall, Shop, Bistro, Restaurant, Famous, then Famous ★ 2, ★ 3 ... */
    public static String levelName(int n) {
        if (n < LEVELS.length) return LEVELS[n];
        return "Famous \u2605" + (n - LEVELS.length + 2);
    }
    public static final Valuation.Category[] HOT_CHOICES = {
            Valuation.Category.MEAT, Valuation.Category.FISH, Valuation.Category.SOUP, Valuation.Category.BREAD,
            Valuation.Category.SWEETS, Valuation.Category.PRODUCE, Valuation.Category.MEALS, Valuation.Category.TOOLS, Valuation.Category.BLOCKS};

    // runtime
    private final List<UUID> customers = new ArrayList<>();
    private final List<UUID> queue = new ArrayList<>();
    private final Map<BlockPos, UUID> chairsTaken = new HashMap<>();
    private List<BlockPos> shelves = List.of(), counters = List.of(), chairs = List.of();
    private int spawnCooldown = 10;
    private int tick;
    public int saleAnim;

    public RegisterBlockEntity(BlockPos pos, BlockState state) {
        super(BentoRegistry.REGISTER_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) dev.namisan.bento.shop.ShopIndex.put(shopId, level.dimension(), worldPosition);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) dev.namisan.bento.shop.ShopIndex.remove(shopId, worldPosition);
    }

    public String displayName() { return shopName.isEmpty() ? (ownerName.isEmpty() ? "Bento Shop" : ownerName + "'s shop") : shopName; }

    /** Opens/closes the shop and flips every shop sign in range to match. */
    public void setOpen(ServerLevel sl, boolean value) {
        open = value;
        addEvent(open ? "Schedule enabled. "+shiftStatus() : "The shop is closed.");
        syncSigns(sl);
        setChanged();
    }

    void syncSigns(ServerLevel sl) {
        boolean showOpen=trading();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -RANGE; x <= RANGE; x++)
            for (int y = -4; y <= 4; y++)
                for (int z = -RANGE; z <= RANGE; z++) {
                    m.setWithOffset(worldPosition, x, y, z);
                    if(!sl.isLoaded(m)) continue;
                    BlockState st = sl.getBlockState(m);
                    if (st.getBlock() instanceof ShopSignBlock && st.getValue(ShopSignBlock.OPEN) != showOpen && nearest(sl,m.immutable(),RANGE)==this)
                        sl.setBlockAndUpdate(m.immutable(), st.setValue(ShopSignBlock.OPEN, showOpen));
                }
        setChanged();
    }

    /** Closest register within range of a position, or null. */
    public static RegisterBlockEntity nearest(Level level, BlockPos pos, int range) {
        RegisterBlockEntity best = null;
        double bd = Double.MAX_VALUE;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -range; x <= range; x++)
            for (int y = -4; y <= 4; y++)
                for (int z = -range; z <= range; z++) {
                    m.setWithOffset(pos, x, y, z);
                    if (level.isLoaded(m) && level.getBlockState(m).getBlock() instanceof RegisterBlock && level.getBlockEntity(m) instanceof RegisterBlockEntity r) {
                        double d = m.distSqr(pos);
                        if (d < bd) { bd = d; best = r; }
                    }
                }
        return best;
    }

    public boolean isMember(Player p) { return members.containsKey(p.getUUID()) || p.getUUID().equals(owner); }
    public boolean isOwner(Player p) { return owner == null || p.getUUID().equals(owner); }

    /** Can this player run the shop? Unlocked shops welcome everyone (and add them to the team). */
    public boolean canUse(Player p) {
        if (isMember(p)) return true;
        if (membersOnly) return false;
        members.put(p.getUUID(), p.getGameProfile().getName());
        setChanged();
        return true;
    }

    private void tellTeam(ServerLevel sl, Component msg) {
        var server = sl.getServer();
        java.util.Set<UUID> told = new java.util.HashSet<>();
        for (UUID u : members.keySet()) {
            var p = server.getPlayerList().getPlayer(u);
            if (p != null) { p.displayClientMessage(msg, false); told.add(u); }
        }
        if (owner != null && !told.contains(owner)) {
            var p = server.getPlayerList().getPlayer(owner);
            if (p != null) p.displayClientMessage(msg, false);
        }
    }

    public Direction facing() { return getBlockState().getValue(RegisterBlock.FACING); }
    public int stars() { return service.stars(score); }
    public int level() { return levelFor(lifetime); }
    /** Customers at once: 2 at a Stall, +1 per level, capped by the config. */
    public int cap() { return Math.min(dev.namisan.bento.BentoConfig.maxCustomers(), 2 + level() + (stars() >= 4 ? 1 : 0)); }
    public int maxWaiters() { return Math.min(6, 1 + level() / 2); }
    /** Famous shops can charge more: +5% per level (up to +100%). */
    public double premium() { return Math.min(2.0, 1.0 + 0.05 * level()); }
    public int picksPerShelf() { return Math.min(6, 2 + level() / 2); }
    public int maxShelfVisits() { return Math.min(6, 3 + level() / 2); }
    /** Customers get richer forever: wallets scale with the economy and grow 15% per level past Famous. */
    public int rollWallet(net.minecraft.util.RandomSource r) {
        double base = 4 + r.nextInt(4 + stars() * 3 + Math.min(level(), 4) * 5);
        double growth = Math.pow(1.15, Math.max(0, level() - 4));
        return (int) Math.round(base * dev.namisan.bento.BentoConfig.mult() * growth * Math.max(1.0, dev.namisan.bento.BentoConfig.foodBoost()));
    }
    /** Seconds until the next customer (before rush hour halving). */
    public int rollSpawnDelay(net.minecraft.util.RandomSource r) { return Math.max(6, 42 - stars() * 4 - level() * 3) + r.nextInt(Math.max(6, 18 - level())); }
    /** Bigger shops get pickier customers: less patience (down to 60%). */
    public double patienceFactor() { return Math.max(0.6, 1.0 - 0.04 * level()); }
    /** Food critics show up more as you get famous. */
    public double criticChance() { return Math.min(0.2, 0.06 + 0.015 * level()); }
    public Valuation.Category hotCategory() { return hot >= 0 && hot < HOT_CHOICES.length ? HOT_CHOICES[hot] : null; }
    public boolean isHot(ItemStack s) { return hotCategory() != null && Valuation.category(s) == hotCategory(); }
    public int soldToday(ItemStack s) { return todayItems.getOrDefault(BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), 0); }
    public boolean rushHour() { if(!trading()) return false;
        long time=Math.floorMod(level.getDayTime(),24000L);
        return (time>=5000 && time<=7500) || (time>=17500 && time<=19500); }
    public List<BlockPos> shelves() { return shelves; }
    public List<BlockPos> counters() { return counters; }
    public List<BlockPos> chairs() { return chairs; }

    // ---- spots ------------------------------------------------------------------
    public BlockPos queueSpot(int i) {
        return floorAt(worldPosition.relative(facing().getOpposite(), 1 + Math.max(0, i)));
    }

    public BlockPos cashierSpot() {
        return floorAt(worldPosition.relative(facing()));
    }

    /** Registers often sit on top of a counter: find the floor spot under/near a position. */
    private BlockPos floorAt(BlockPos p) {
        if (level == null) return p;
        for (int dy : new int[]{0, -1, -2, 1})
            if (BentoNpc.standable(level, p.above(dy))) return p.above(dy);
        return p;
    }

    public BlockPos counterSpot(BlockPos counter) {
        if (counter == null || level == null) return null;
        BlockPos best = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = counter.relative(d);
            if (BentoNpc.standable(level, p) && (best == null || p.distSqr(worldPosition) < best.distSqr(worldPosition))) best = p;
            if (BentoNpc.standable(level, p.below()) && best == null) best = p.below();
        }
        return best;
    }

    /** Waiters wait by the serving counter nearest the register. */
    public BlockPos waiterHome(StaffEntity s) {
        if (counters.isEmpty()) return cashierSpot();
        BlockPos best = counters.get(0);
        for (BlockPos p : counters) if (p.distSqr(worldPosition) < best.distSqr(worldPosition)) best = p;
        return counterSpot(best);
    }

    // ---- ticking -----------------------------------------------------------------
    public static void serverTick(Level level, BlockPos pos, BlockState state, RegisterBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        be.alignDay();
        be.tick++;
        if(be.stars()>be.bestStars) { be.bestStars=be.stars(); be.setChanged(); }
        if(be.tick%100==1) dev.namisan.bento.shop.Milestone.check(sl,be);
        if (be.tick % 20 == 1) be.reconcile();
        if (be.saleAnim > 0) be.saleAnim--;
        if (be.tick % 100 == 1) be.scan(sl);
        if (be.tick % 20 == 0) { be.everySecond(sl); HudSync.broadcast(sl, be); }
    }

    // Entity checkouts can tick before block entities on the first tick of dawn.
    private void alignDay() {
        if(!(level instanceof ServerLevel sl)) return;
        long clock=sl.getDayTime(), now=sl.getGameTime();
        long d=clock/24000L;
        boolean gap=lastTick>=0 && now-lastTick>1;
        boolean rewind=d<day || (lastClock>=0 && clock<lastClock);
        lastClock=clock;
        lastTick=now;
        if(day<0) {
            day=d;
            if(hot<0) hot=sl.random.nextInt(HOT_CHOICES.length);
            setChanged();
        } else if(rewind) {
            // Carry the same open till across a reset. Only a forward dawn settles it.
            day=d;
            reports.interrupt();
            setChanged();
        } else if(d>day) {
            if(gap || d>day+1 || clock%24000L>=1200) reports.interrupt();
            reconcile();
            newDay(sl,d);
        } else if(gap) {
            reports.interrupt();
            setChanged();
        }
    }

    private void everySecond(ServerLevel sl) {
        prune(sl);
        if (owed > 0 && till >= owed) { till -= owed; owed = 0; setStaffBreak(sl, false); addEvent("Paid back wages. Staff are back to work!"); }
        shifts.update(sl,this);
        if (!trading()) return;
        if (sl.getNearestPlayer(worldPosition.getX() + .5, worldPosition.getY(), worldPosition.getZ() + .5, 48, false) == null) return;
        if (customers.size() >= cap()) return;
        if (--spawnCooldown > 0) return;
        spawnCooldown = rollSpawnDelay(sl.random);
        if (rushHour()) spawnCooldown = Math.max(6, spawnCooldown / 2);
        trySpawn(sl);
    }

    private void newDay(ServerLevel sl, long d) {
        if(owed>0 || till<staff.size()*WAGE) service.apply(this,Reason.WAGES,-2);
        var report=reports.close(this);
        for(ServerPlayer player:sl.players())
            if(isMember(player)) BentoNet.sendReport(player,this,report);
        servedToday = 0;
        System.arraycopy(history, 0, history, 1, history.length - 1);
        history[0] = today;
        today = 0;
        todayItems.clear();
        day = d;
        hot = sl.random.nextInt(HOT_CHOICES.length);
        addEvent("New day! Today's craving: " + HOT_CHOICES[hot].label + ".");
        int wages = 0;
        for (UUID u : staff) wages += WAGE;
        if (wages > 0) {
            if (till >= wages) { till -= wages; addEvent("Paid " + wages + " emeralds in wages."); }
            else { owed += wages - till; till = 0; setStaffBreak(sl, true); addEvent("Couldn't pay wages! Staff are on break."); }
        }
        setChanged();
    }

    private void setStaffBreak(ServerLevel sl, boolean b) {
        for (UUID u : staff) if (sl.getEntity(u) instanceof StaffEntity s) s.setOnBreak(b);
    }

    private void prune(ServerLevel sl) {
        customers.removeIf(u -> !(sl.getEntity(u) instanceof CustomerEntity c) || !c.isAlive());
        queue.removeIf(u -> !customers.contains(u));
        chairsTaken.values().removeIf(u -> !customers.contains(u));
    }

    private List<BlockPos> boards=List.of();

    public java.util.Set<ItemStack> dishes() {
        var choices=net.minecraft.world.item.ItemStackLinkedSet.createTypeAndComponentsSet();
        for(var pos:boards) {
            if(!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof MenuBoardBlockEntity board)) continue;
            for(var entry:board.menu) if(Pricing.isServable(entry.item())) choices.add(entry.item());
        }
        return choices;
    }

    public void scan(ServerLevel sl) {
        var menus=new ArrayList<BlockPos>();
        List<BlockPos> sh = new ArrayList<>(), co = new ArrayList<>(), ch = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -range; x <= range; x++)
            for (int y = -4; y <= 4; y++)
                for (int z = -range; z <= range; z++) {
                    m.setWithOffset(worldPosition, x, y, z);
                    if (!sl.isLoaded(m)) continue;
                    BlockState s = sl.getBlockState(m);
                    if (s.getBlock() instanceof MenuBoardBlock) menus.add(m.immutable());
                    else if (s.getBlock() instanceof ShelfBlock && sl.getBlockEntity(m) instanceof ShelfBlockEntity shelf && ShopLinks.resolve(sl,shelf)==this) sh.add(m.immutable());
                    else if (s.getBlock() instanceof CounterBlock) co.add(m.immutable());
                    else if (dev.namisan.bento.shop.Seating.isSeat(s) && dev.namisan.bento.shop.Seating.isDiningSeat(sl, m)) ch.add(m.immutable());
                }
        boards=menus; shelves = sh; counters = co; chairs = ch;
    }

    // ---- customers ---------------------------------------------------------------------
    private void trySpawn(ServerLevel sl) {
        List<BlockPos> stocked = new ArrayList<>();
        for (BlockPos p : shelves) if (sl.getBlockEntity(p) instanceof ShelfBlockEntity s && s.hasStock() && ShopLinks.resolve(sl,s)==this) stocked.add(p);
        BlockPos freeChair = null;
        if (!chairs.isEmpty() && !dishes().isEmpty()) {
            List<BlockPos> free = new ArrayList<>();
            for (BlockPos c : chairs) if (!chairsTaken.containsKey(c) && !dev.namisan.bento.shop.Seating.occupied(sl, c, null)) free.add(c);
            if (!free.isEmpty()) freeChair = free.get(sl.random.nextInt(free.size()));
        }
        boolean canShop = !stocked.isEmpty();
        boolean canDine = freeChair != null;
        if (!canShop && !canDine) return;
        boolean dine = canDine && (!canShop || sl.random.nextInt(3)!=0);

        BlockPos target = dine ? freeChair : queueSpot(0);
        BlockPos spawn = findSpawn(sl, target);
        if (spawn == null) return;
        CustomerEntity c = BentoRegistry.CUSTOMER.get().create(sl);
        if (c == null) return;
        c.moveTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, sl.random.nextFloat() * 360f, 0);
        c.setLook(sl.random.nextInt(8));
        c.setBiome(biomeIndex(sl.getBiome(spawn)));
        int wallet = rollWallet(sl.random);
        boolean critic = dine && stars() >= 3 && sl.random.nextFloat() < criticChance();
        if (critic) { c.setCritic(true); wallet = Math.max(wallet * 3, (int) (60 * dev.namisan.bento.BentoConfig.mult())); c.setLook(8); addEvent("A food critic just walked in!"); }
        c.patienceScale = patienceFactor();
        if (dine) {
            c.setup(worldPosition, CustomerEntity.Kind.DINER, List.of(), freeChair, wallet);
        } else {
            Collections.shuffle(stocked, new Random(sl.random.nextLong()));
            int visits = 1 + sl.random.nextInt(Math.min(maxShelfVisits(), stocked.size()));
            c.setup(worldPosition, CustomerEntity.Kind.SHOPPER, stocked.subList(0, visits), null, wallet);
        }
        c.rushed = rushHour();
        if (!sl.addFreshEntity(c)) return;
        customers.add(c.getUUID());
        if (dine) chairsTaken.put(freeChair, c.getUUID());
    }

    /** A walkable outdoor spot 16-28 blocks away that has a path to the shop. */
    private BlockPos findSpawn(ServerLevel sl, BlockPos target) {
        CustomerEntity probe = BentoRegistry.CUSTOMER.get().create(sl);
        if (probe == null) return null;
        for (int attempt = 0; attempt < 14; attempt++) {
            double a = sl.random.nextDouble() * Math.PI * 2;
            int dist = 16 + sl.random.nextInt(13);
            int x = worldPosition.getX() + (int) Math.round(Math.cos(a) * dist);
            int z = worldPosition.getZ() + (int) Math.round(Math.sin(a) * dist);
            for (int y = worldPosition.getY() + 8; y >= worldPosition.getY() - 8; y--) {
                BlockPos p = new BlockPos(x, y, z);
                if (!sl.isLoaded(p)) break;
                if (!BentoNpc.standable(sl, p)) continue;
                if (!sl.canSeeSky(p)) break;
                if (sl.getNearestPlayer(p.getX(), p.getY(), p.getZ(), 10, false) != null) break;
                probe.setPos(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                probe.setOnGround(true);
                Path path = probe.getNavigation().createPath(target, 1);
                if (path != null && path.canReach()) return p;
                break;
            }
        }
        return null;
    }

    private static int biomeIndex(Holder<Biome> b) {
        if (b.is(Biomes.DESERT) || b.is(BiomeTags.IS_BADLANDS)) return 1;
        if (b.is(BiomeTags.IS_SAVANNA)) return 2;
        if (b.is(Biomes.SNOWY_PLAINS) || b.is(Biomes.SNOWY_TAIGA) || b.is(Biomes.ICE_SPIKES) || b.is(Biomes.FROZEN_RIVER)) return 3;
        if (b.is(BiomeTags.IS_TAIGA)) return 4;
        if (b.is(BiomeTags.IS_JUNGLE)) return 5;
        if (b.is(Biomes.SWAMP) || b.is(Biomes.MANGROVE_SWAMP)) return 6;
        return 0;
    }

    /** Registers a customer that was spawned elsewhere (tests, commands). */
    public void track(CustomerEntity c, BlockPos chair) {
        if (!customers.contains(c.getUUID())) customers.add(c.getUUID());
        if (chair != null) chairsTaken.put(chair, c.getUUID());
    }

    public void joinQueue(UUID u) { if (!queue.contains(u)) queue.add(u); }
    public void leaveQueue(UUID u) { queue.remove(u); }
    public int queueIndex(UUID u) { return queue.indexOf(u); }
    /** Finds another free seat for a diner whose seat got taken. */
    public BlockPos reassignChair(CustomerEntity c) {
        if (!(level instanceof ServerLevel sl)) return null;
        chairsTaken.values().removeIf(c.getUUID()::equals);
        for (BlockPos p : chairs)
            if (!chairsTaken.containsKey(p) && !dev.namisan.bento.shop.Seating.occupied(sl, p, c)) {
                chairsTaken.put(p, c.getUUID());
                return p;
            }
        return null;
    }

    public void releaseChair(UUID u) { chairsTaken.values().removeIf(u::equals); customers.remove(u); }

    public List<UUID> customerIds() { return customers; }
    public int queueSize() { return queue.size(); }

    public CustomerEntity frontCustomer() {
        if (queue.isEmpty() || !(level instanceof ServerLevel sl)) return null;
        return sl.getEntity(queue.get(0)) instanceof CustomerEntity c ? c : null;
    }

    public boolean cashierWorking() {
        if (!(level instanceof ServerLevel sl)) return false;
        for (UUID u : staff)
            if (sl.getEntity(u) instanceof StaffEntity s && s.role() == StaffEntity.Role.CASHIER && s.working()) return true;
        return false;
    }

    public CustomerEntity nextDinerFor(StaffEntity w) {
        if (!(level instanceof ServerLevel sl)) return null;
        CustomerEntity best = null;
        for (UUID u : customers) {
            if (sl.getEntity(u) instanceof CustomerEntity c && c.readyForWaiter()
                    && (c.waiter == null || c.waiter.equals(w.getUUID()) || !(sl.getEntity(c.waiter) instanceof StaffEntity))
                    && counterWith(c.order()) != null) {
                if (best == null || c.patience < best.patience) best = c;
            }
        }
        return best;
    }

    /** Nearest counter (to the register) that has this dish. */
    public BlockPos counterWith(ItemStack food) {
        BlockPos best = null;
        for (BlockPos p : counters)
            if (level.getBlockEntity(p) instanceof CounterBlockEntity c && c.has(food)
                    && (best == null || p.distSqr(worldPosition) < best.distSqr(worldPosition))) best = p;
        return best;
    }

    public ItemStack returnToCounter(BlockPos preferred, ItemStack s) {
        if (preferred != null && level.getBlockEntity(preferred) instanceof CounterBlockEntity c) s = c.insert(s);
        for (BlockPos p : counters) if (!s.isEmpty() && level.getBlockEntity(p) instanceof CounterBlockEntity c) s = c.insert(s);
        return s;
    }

    // ---- money -----------------------------------------------------------------------------
    public void completeSale(CustomerEntity c, String by) { completeSale(c, by, 0, 0); }

    public void completeSale(CustomerEntity c, String by, int adjust) { completeSale(c, by, adjust, 0); }

    /** feel: 0 = decide from how long they waited, otherwise a CustomerEntity emote. */
    public void completeSale(CustomerEntity c, String by, int adjust, int feel) {
        alignDay();
        c.extraChange = adjust < 0;
        int price = Math.max(0, c.basketPrice + adjust);
        for (ItemStack s : c.basket) {
            String key = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
            todayItems.merge(key, s.getCount(), Integer::sum);
        }
        reports.sale(false,adjust);
        earn(price);
        served++;
        servedToday++;
        if (feel == 0) feel = c.patience < 20 * 30 ? CustomerEntity.OKAY : CustomerEntity.HAPPY;
        service.mood(feel);
        if(feel==CustomerEntity.ANGRY) service.apply(this,Reason.ERRORS,-4);
        else if(adjust<0) service.apply(this,Reason.ERRORS,-1);
        else if(feel!=CustomerEntity.OKAY) {
            service.apply(this,Reason.SALES,1);
            if(c.basket.stream().anyMatch(this::isHot)) service.apply(this,Reason.CRAVING,1);
            flowers(c);
        }
        addEvent(by + " sold goods for " + price + " emerald" + (price == 1 ? "" : "s") + ".");
        c.completePurchase(this, feel);
        ring();
    }

    public void mealPaid(CustomerEntity c, ItemStack food, int price, int tip) {
        mealPaid(c,food,price,tip,CustomerEntity.HAPPY);
    }

    public void mealPaid(CustomerEntity c, ItemStack food, int price, int tip, int mood) {
        alignDay();
        String key = BuiltInRegistries.ITEM.getKey(food.getItem()).toString();
        todayItems.merge(key, 1, Integer::sum);
        reports.sale(true,tip);
        mealsPaid++;
        earn(price + tip);
        served++;
        servedToday++;
        service.mood(mood);
        if(c.critic()) {
            service.apply(this,Reason.CRITIC,mood==CustomerEntity.LOVE?5:mood==CustomerEntity.ANGRY?-7:0);
        } else if(mood==CustomerEntity.HAPPY || mood==CustomerEntity.LOVE) {
            service.apply(this,Reason.MEALS,1);
            if(tip>0) service.apply(this,Reason.SPEED,1);
            if(c.personality().likes(food)) service.apply(this,Reason.FAVORITE,1);
            if(isHot(food)) service.apply(this,Reason.CRAVING,1);
            flowers(c);
        }
        addEvent("A diner finished " + food.getHoverName().getString() + " and paid " + (price + tip) + (tip > 0 ? " (with a tip!)" : "") + ".");
        ring();
    }

    private void earn(int n) {
        int before = level();
        int deduction = economy != null && level instanceof ServerLevel && n > 0
                ? Math.clamp(economy.applyAsInt(this, n), 0, n) : 0;
        reports.deduction(deduction);
        till += n - deduction;
        if (deduction > 0) addEvent("Bill payment: " + deduction + " of " + n + " emeralds.");
        today += n;
        lifetime += n;
        if (level() > before && level instanceof ServerLevel sl) {
            String name = levelName(level());
            addEvent("Level up! Your shop is now a " + name + ".");
            sl.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8f, 1.0f);
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, worldPosition.getX() + .5, worldPosition.getY() + 1.2, worldPosition.getZ() + .5, 30, 0.4, 0.4, 0.4, 0.3);
            tellTeam(sl, Component.literal("\u2605 " + displayName() + " is now a " + name + "! More customers will come.").withStyle(net.minecraft.ChatFormatting.GOLD));
        }
        setChanged();
    }

    public void bonus(int n) { alignDay(); earn(n); }

    private void ring() {
        saleAnim = 12;
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.7f, 1.5f);
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6f, 1.2f);
            if (level instanceof ServerLevel sl)
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, worldPosition.getX() + .5, worldPosition.getY() + 1.0, worldPosition.getZ() + .5, 6, 0.3, 0.2, 0.3, 0);
            level.blockEvent(worldPosition, getBlockState().getBlock(), 1, 0);
        }
    }

    public final Deque<String> reviews = new ArrayDeque<>();

    public void review(CustomerEntity c, ItemStack food, int feel) {
        if (feel < 1 || feel > 4 || level == null) return;
        String line = food.getHoverName().getString()+" - "+c.speech();
        reviews.addFirst((feel == 1 ? "\u2665 " : feel == 2 ? "\u263a " : feel == 3 ? "~ " : "\u2639 ") + line);
        while (reviews.size() > 4) reviews.removeLast();
        setChanged();
    }

    public void staffCare() {
        alignDay();
        service.apply(this,Reason.CARE,1);
        setChanged();
    }

    public void missed(Reason reason,int penalty,String note) {
        alignDay();
        service.apply(this,reason,-penalty);
        service.mood(CustomerEntity.ANGRY);
        addEvent("A customer " + note + ".");
        setChanged();
    }

    private void flowers(CustomerEntity c) {
        if (c != null && c.personality() == dev.namisan.bento.entity.Personality.FLORIST) {
            for (BlockPos pos : BlockPos.betweenClosed(worldPosition.offset(-3,-1,-3), worldPosition.offset(3,2,3))) {
                if (!level.isLoaded(pos)) continue;
                var flower = level.getBlockState(pos);
                if (flower.is(net.minecraft.tags.BlockTags.FLOWERS) ||
                    (flower.getBlock() instanceof net.minecraft.world.level.block.FlowerPotBlock pot
                        && pot.getPotted().defaultBlockState().is(net.minecraft.tags.BlockTags.FLOWERS))) {
                    service.apply(this,Reason.CARE,1);
                    addEvent("The florist admired your flowers!");
                    break;
                }
            }
        }

        setChanged();
    }

    public void addEvent(String s) {
        events.addFirst(s);
        while (events.size() > 6) events.removeLast();
        setChanged();
    }

    // ---- player actions ------------------------------------------------------------------------
    public static final int A_TOGGLE_OPEN = 0, A_COLLECT = 1, A_HIRE_CASHIER = 2, A_HIRE_WAITER = 3, A_FIRE = 4, A_RING_UP = 5, A_REFRESH = 6, A_TOGGLE_GAME = 7,
            A_INVITE = 8, A_REMOVE_MEMBER = 9, A_TOGGLE_LOCK = 10, A_HOURS = 11, A_RENAME = 12;

    public static boolean validShopName(String name) {
        return name.length() <= 32 && name.codePoints().noneMatch(c ->
            Character.isISOControl(c) || c == 167 || Character.getType(c) == Character.FORMAT
            || Character.getType(c) == Character.SURROGATE || c == 0x2028 || c == 0x2029);
    }

    public void action(ServerPlayer p, int action, String arg) {
        if (action==A_REFRESH && !canUse(p)) return;
        reconcile();
        ServerLevel sl = p.serverLevel();
        if (!canUse(p)) {
            p.displayClientMessage(Component.literal("Only " + displayName() + "'s team can do that."), true);
            return;
        }
        switch (action) {
            case A_REFRESH -> { BentoNet.refreshShop(p,this); return; }
            case A_INVITE -> {
                if(owner==null || !isOwner(p)) {
                    p.displayClientMessage(Component.literal("Only the shop owner can invite players."),true);
                    break;
                }
                int n = 0;
                for (ServerPlayer o : sl.players())
                    if (o != p && o.isAlive() && !o.isSpectator() && o.distanceToSqr(p) <= 10 * 10 && members.putIfAbsent(o.getUUID(), o.getGameProfile().getName()) == null) {
                        n++;
                        o.displayClientMessage(Component.literal(p.getGameProfile().getName() + " added you to " + displayName() + "'s team!").withStyle(net.minecraft.ChatFormatting.GREEN), false);
                    }
                p.displayClientMessage(Component.literal(n == 0 ? "Nobody new nearby to invite." : "Added " + n + " to the team."), true);
            }
            case A_REMOVE_MEMBER -> {
                if (!isOwner(p)) { p.displayClientMessage(Component.literal("Only the owner can remove members."), true); break; }
                try { UUID u = UUID.fromString(arg); if (!u.equals(owner)) { members.remove(u); contrib.remove(u); } } catch (IllegalArgumentException ignored) {}
            }
            case A_TOGGLE_LOCK -> {
                if (!isOwner(p)) { p.displayClientMessage(Component.literal("Only the owner can change this."), true); break; }
                membersOnly = !membersOnly;
                addEvent(membersOnly ? "Only the team can run the shop now." : "Anyone can help run the shop.");
            }
            case A_RENAME -> {
                if (owner == null || !isOwner(p)) {
                    p.displayClientMessage(Component.literal("Only the shop owner can rename it."), true);
                    return;
                }
                if (!validShopName(arg)) return;
                shopName = arg.strip();
            }
            case A_HOURS -> {
                if (!shifts.configure(arg)) return;
                addEvent("Hours updated. "+shiftStatus());
                syncSigns(sl);
            }
            case A_TOGGLE_OPEN -> setOpen(sl, !open);
            case A_COLLECT -> collect(p);
            case A_HIRE_CASHIER -> hire(sl, p, StaffEntity.Role.CASHIER);
            case A_HIRE_WAITER -> hire(sl, p, StaffEntity.Role.WAITER);
            case A_FIRE -> fire(sl, arg);
            case A_TOGGLE_GAME -> { minigame = !minigame; addEvent(minigame ? "Checkout game is on. Count that change!" : "Checkout game is off."); }
            case A_RING_UP -> {
                CustomerEntity c = frontCustomer();
                if (c != null && c.readyAtRegister(this) && !cashierWorking()) ringUp(p, c, arg);
                return;
            }
            default -> {}
        }
        setChanged();
        BentoNet.sendShop(p, this);
    }

    /** Player checkout. arg "g:<change>:<seconds>" when the checkout game was played. */
    private void ringUp(ServerPlayer p, CustomerEntity c, String arg) {
        String who = p.getGameProfile().getName();
        contrib.computeIfAbsent(p.getUUID(), k -> new int[2])[0] += c.basketPrice;
        if (!arg.startsWith("g:")) { completeSale(c, who, 0, 0); return; }
        String[] parts = arg.split(":");
        int given, secs;
        try { given = Integer.parseInt(parts[1]); secs = Integer.parseInt(parts[2]); } catch (Exception e) { completeSale(c, who, 0, 0); return; }
        int correct = c.cash() - c.basketPrice;
        Component msg;
        int adjust = 0, feel;
        if (given == correct) {
            boolean fast = secs <= 12;
            adjust = fast ? 1 + c.basketPrice / 10 : 0;
            alignDay();
            service.apply(this,Reason.CHANGE,fast?2:1);
            msg = Component.literal(fast ? "Perfect change! Tip +" + adjust : "Correct change!").withStyle(net.minecraft.ChatFormatting.GREEN);
            feel = fast ? CustomerEntity.LOVE : CustomerEntity.HAPPY;
        } else if (given > correct) {
            adjust = -(given - correct);
            msg = Component.literal("Oops, you gave " + (given - correct) + " too much.").withStyle(net.minecraft.ChatFormatting.GOLD);
            feel = CustomerEntity.OKAY; // pleased but puzzled
        } else {
            msg = Component.literal("Short-changed! The customer is not happy.").withStyle(net.minecraft.ChatFormatting.RED);
            feel = CustomerEntity.ANGRY;
        }
        p.displayClientMessage(msg, true);
        completeSale(c, who, adjust, feel);
    }

    private void collect(ServerPlayer p) {
        int n = till;
        if (n <= 0) return;
        till = 0;
        contrib.computeIfAbsent(p.getUUID(), k -> new int[2])[1] += n;
        int blocks = n / 9 >= 4 ? n / 9 : 0;
        int loose = n - blocks * 9;
        if (blocks > 0) give(p, new ItemStack(Items.EMERALD_BLOCK), blocks);
        give(p, new ItemStack(Items.EMERALD), loose);
        p.level().playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.2f);
        addEvent(p.getGameProfile().getName() + " collected " + n + " emeralds.");
    }

    private static void give(ServerPlayer p, ItemStack type, int count) {
        while (count > 0) {
            int n = Math.min(count, type.getMaxStackSize());
            ItemStack s = type.copyWithCount(n);
            if (!p.getInventory().add(s)) p.drop(s, false);
            count -= n;
        }
    }

    private int countRole(ServerLevel sl, StaffEntity.Role r) {
        int n = 0;
        for (UUID u : staff) {
            var off=shifts.away(u);
            if (off!=null ? off.getInt("Role")==r.ordinal() : sl.getEntity(u) instanceof StaffEntity s && s.role()==r) n++;
        }
        return n;
    }

    private void hire(ServerLevel sl, ServerPlayer p, StaffEntity.Role role) {
        if (till < HIRE_COST) { p.displayClientMessage(Component.literal("Not enough emeralds in the till to hire."), true); return; }
        if (role == StaffEntity.Role.CASHIER && countRole(sl, role) >= 1) return;
        if (role == StaffEntity.Role.WAITER && countRole(sl, role) >= maxWaiters()) {
            p.displayClientMessage(Component.literal("Level up your shop to hire more waiters."), true);
            return;
        }
        StaffEntity s = BentoRegistry.STAFF.get().create(sl);
        if (s == null) return;
        BlockPos at = BentoNpc.findStandable(sl, role == StaffEntity.Role.CASHIER ? cashierSpot() : worldPosition.relative(facing().getOpposite()), 3);
        if (at == null) at = p.blockPosition();
        s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, facing().toYRot(), 0);
        s.shop = worldPosition;
        s.shopId = shopId;
        s.setRole(role);
        s.setLook(sl.random.nextInt(4));
        s.setBiome(biomeIndex(sl.getBiome(at)));
        s.setCustomName(Component.literal(Names.random(sl.random)));
        sl.addFreshEntity(s);
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, s.getX(), s.getY() + 1.2, s.getZ(), 10, 0.3, 0.5, 0.3, 0);
        till -= HIRE_COST;
        staff.add(s.getUUID());
        addEvent("Hired " + s.getName().getString() + " as " + role.title().toLowerCase() + ".");
    }

    private void fire(ServerLevel sl, String uuid) {
        UUID u;
        try { u = UUID.fromString(uuid); } catch (IllegalArgumentException e) { return; }
        if (!staff.remove(u)) return;
        shifts.remove(u);
        Entity e = sl.getEntity(u);
        if (e instanceof StaffEntity worker) {
            sl.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.8, e.getZ(), 8, 0.3, 0.5, 0.3, 0.01);
            addEvent(e.getName().getString() + " was let go.");
            worker.resign(this);
        }
    }

    /** Called when the register block is broken. */
    public void onBroken(ServerLevel sl) {
        // the whole shop travels inside the dropped register: till, level, stats, team, staff
        for (UUID u : new ArrayList<>(customers))
            if (sl.getEntity(u) instanceof CustomerEntity c) c.leave(null, null);
        customers.clear();
        queue.clear();
        chairsTaken.clear();
        ItemStack drop = new ItemStack(getBlockState().getBlock());
        CompoundTag data = saveWithId(sl.registryAccess());
        drop.set(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA, net.minecraft.world.item.component.CustomData.of(data));
        if (!shopName.isEmpty()) drop.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal(shopName));
        net.minecraft.world.Containers.dropItemStack(sl, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), drop);
        dev.namisan.bento.shop.ShopIndex.remove(shopId, worldPosition);
    }

    // ---- client sync & ui ---------------------------------------------------------------------
    public CompoundTag snapshot(ServerLevel sl) { return snapshot(sl, null); }

    public CompoundTag snapshot(ServerLevel sl, ServerPlayer viewer) {
        reconcile();
        prune(sl);
        CompoundTag t = new CompoundTag();
        t.putString("Name", displayName());
        t.putString("CustomName",shopName);
        t.putBoolean("CanRename",owner!=null && (viewer==null || isOwner(viewer)));
        t.putBoolean("Locked", membersOnly);
        t.putBoolean("IsOwner", viewer == null || isOwner(viewer));
        ListTag mem = new ListTag();
        java.util.LinkedHashMap<UUID, String> all = new java.util.LinkedHashMap<>();
        if (owner != null) all.put(owner, ownerName);
        all.putAll(members);
        for (var e : all.entrySet()) {
            CompoundTag m = new CompoundTag();
            m.putString("Id", e.getKey().toString());
            m.putString("Name", e.getValue());
            m.putBoolean("Owner", e.getKey().equals(owner));
            m.putBoolean("Online", sl.getServer().getPlayerList().getPlayer(e.getKey()) != null);
            int[] c = contrib.getOrDefault(e.getKey(), new int[2]);
            m.putInt("Rung", c[0]);
            m.putInt("Collected", c[1]);
            mem.add(m);
        }
        t.put("Members", mem);
        t.putBoolean("Open", open);
        t.putBoolean("Trading",trading());
        t.putString("ShiftStatus",shiftStatus());
        t.putInt("Hours",shifts.mode);
        t.putInt("FromHour",shifts.start);
        t.putInt("ToHour",shifts.end);
        t.putInt("Till", till);
        t.putInt("Score", score);
        t.putInt("Stars", stars());
        t.putInt("Today", today);
        t.putIntArray("History", history);
        t.put("Reports",reports.pages(this));
        t.putLong("Lifetime", lifetime);
        t.putInt("MealsPaid", mealsPaid); t.putInt("BestStars", Math.max(stars(),bestStars));
        t.putInt("Served", served);
        t.putInt("Owed", owed);
        t.putString("Owner", ownerName);
        t.putInt("Level", level());
        t.putLong("NextAt", level() < MAX_LEVEL ? levelAt(level() + 1) : -1);
        t.putLong("LevelAt", levelAt(level()));
        t.putString("LevelName", levelName(level()));
        t.putString("NextName", level() < MAX_LEVEL ? levelName(level() + 1) : "");
        t.putInt("MaxWaiters", maxWaiters());
        t.putString("Hot", hotCategory() == null ? "" : hotCategory().label);
        t.putBoolean("Rush", rushHour());
        t.putBoolean("Game", minigame);
        int shoppers = 0, diners = 0, waiting = 0;
        for (UUID u : customers)
            if (sl.getEntity(u) instanceof CustomerEntity c) {
                if (c.kind == CustomerEntity.Kind.DINER) diners++; else shoppers++;
                if (c.waitingForFood()) waiting++;
            }
        t.putInt("Shoppers", shoppers);
        t.putInt("Diners", diners);
        t.putInt("WaitingFood", waiting);
        t.putInt("Queue", queue.size());
        t.putInt("Shelves", shelves.size());
        t.putInt("Boards",boards.size());
        t.putInt("Counters", counters.size());
        t.putInt("Seats", chairs.size());
        long time = sl.getDayTime() % 24000L;
        t.putBoolean("Night", time > 13000L);
        ListTag st = new ListTag();
        for (UUID u : staff) {
            CompoundTag s = new CompoundTag();
            s.putString("Id", u.toString());
            if (sl.getEntity(u) instanceof StaffEntity e) {
                s.putString("Name", e.getName().getString());
                s.putInt("Role", e.role().ordinal());
                s.putBoolean("Break", e.onBreak());
                s.putBoolean("Leaving",e.departing());
            } else if(shifts.away(u)!=null) {
                s.putString("Name",shifts.away(u).getString("Name"));
                s.putInt("Role",shifts.away(u).getInt("Role"));
                s.putBoolean("Home",true);
            } else {
                s.putString("Name", "(away)");
                s.putInt("Role", -1);
            }
            st.add(s);
        }
        t.put("Staff", st);
        ListTag ev = new ListTag();
        for (String e : events) ev.add(StringTag.valueOf(e));
        t.put("Events", ev);
        ListTag rv = new ListTag();
        for (String e : reviews) rv.add(StringTag.valueOf(e));
        t.put("Reviews", rv);
        CompoundTag top = new CompoundTag();
        todayItems.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(4).forEach(e -> top.putInt(e.getKey(), e.getValue()));
        t.put("Top", top);
        return t;
    }

    /** Basket for the checkout screen, or null if nobody is ready. */
    public CompoundTag checkoutData() {
        CustomerEntity c = frontCustomer();
        if (c == null || !c.readyAtRegister(this)) return null;
        CompoundTag t = new CompoundTag();
        ListTag lines = new ListTag();
        for (int i = 0; i < c.basket.size(); i++) {
            ItemStack s = c.basket.get(i);
            CompoundTag l = new CompoundTag();
            l.putString("Item", BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
            l.putInt("Count", s.getCount());
            l.putInt("Price", i < c.basketPrices.size() ? c.basketPrices.get(i) : 0);
            lines.add(l);
        }
        t.put("Lines", lines);
        t.putInt("Total", c.basketPrice);
        t.putInt("Cash", c.cash());
        t.putBoolean("Game", minigame);
        t.putInt("Queue", queue.size());
        return t;
    }

    public final Bouncy bounce = new Bouncy();

    @Override
    public boolean triggerEvent(int id, int param) {
        return bounce.trigger(level, id) || super.triggerEvent(id, param);
    }

    // ---- save ----------------------------------------------------------------------------------
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putString("OwnerName", ownerName);
        tag.putBoolean("Open", open);
        shifts.save(tag);
        tag.putInt("SeizureEpoch", seizureEpoch);
        tag.putInt("ResignationEpoch", resignationEpoch);
        tag.putInt("Till", till);
        tag.putInt("Score", score);
        tag.put("Service",service.snapshot(score));
        tag.putLong("Day", day);
        tag.putLong("ReportClock",lastClock);
        tag.putLong("ReportTick",lastTick);
        tag.putInt("Today", today);
        tag.putIntArray("History", history);
        reports.save(tag);
        tag.putLong("Lifetime", lifetime);
        tag.putInt("MealsPaid", mealsPaid); tag.putInt("BestStars", Math.max(stars(),bestStars));
        tag.putInt("Served", served);
        tag.putInt("Owed", owed);
        tag.putBoolean("Minigame", minigame);
        tag.putUUID("ShopId", shopId);
        tag.putString("ShopName", shopName);
        tag.putBoolean("MembersOnly", membersOnly);
        tag.putInt("ServedToday", servedToday);
        ListTag mem = new ListTag();
        for (var e : members.entrySet()) {
            CompoundTag m = new CompoundTag();
            m.putUUID("Id", e.getKey());
            m.putString("Name", e.getValue());
            int[] c = contrib.getOrDefault(e.getKey(), new int[2]);
            m.putIntArray("Contrib", c);
            mem.add(m);
        }
        if (owner != null && contrib.containsKey(owner) && !members.containsKey(owner)) {
            CompoundTag m = new CompoundTag();
            m.putUUID("Id", owner); m.putString("Name", ownerName); m.putIntArray("Contrib", contrib.get(owner)); m.putBoolean("OwnerOnly", true);
            mem.add(m);
        }
        tag.put("Members", mem);
        ListTag rv = new ListTag();
        for (String e : reviews) rv.add(StringTag.valueOf(e));
        tag.put("Reviews", rv);
        tag.putInt("Hot", hot);
        CompoundTag items = new CompoundTag();
        todayItems.forEach(items::putInt);
        tag.put("TodayItems", items);
        ListTag st = new ListTag();
        for (UUID u : staff) st.add(NbtUtils.createUUID(u));
        tag.put("Staff", st);
        ListTag ev = new ListTag();
        for (String e : events) ev.add(StringTag.valueOf(e));
        tag.put("Events", ev);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        reports.load(tag);
        service.load(tag);
        lastClock=tag.contains("ReportClock") ? tag.getLong("ReportClock") : -1;
        lastTick=tag.contains("ReportTick") ? tag.getLong("ReportTick") : -1;
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        shifts.load(tag);
        open = !tag.contains("Open") || tag.getBoolean("Open");
        seizureEpoch = tag.getInt("SeizureEpoch");
        resignationEpoch = tag.getInt("ResignationEpoch");
        till = tag.getInt("Till");
        score = tag.contains("Score") ? tag.getInt("Score") : 40;
        day = tag.contains("Day") ? tag.getLong("Day") : -1;
        today = tag.getInt("Today");
        int[] h = tag.getIntArray("History");
        for (int i = 0; i < history.length; i++) history[i] = i < h.length ? h[i] : 0;
        lifetime = tag.getLong("Lifetime");
        mealsPaid=tag.getInt("MealsPaid"); bestStars=tag.getInt("BestStars");
        served = tag.getInt("Served");
        owed = tag.getInt("Owed");
        minigame = tag.getBoolean("Minigame");
        if (tag.hasUUID("ShopId")) shopId = tag.getUUID("ShopId");
        if (level != null && !level.isClientSide) dev.namisan.bento.shop.ShopIndex.put(shopId, level.dimension(), worldPosition);
        shopName = tag.getString("ShopName");
        membersOnly = tag.getBoolean("MembersOnly");
        servedToday = tag.getInt("ServedToday");
        members.clear(); contrib.clear();
        for (Tag tt : tag.getList("Members", Tag.TAG_COMPOUND)) {
            CompoundTag m = (CompoundTag) tt;
            UUID u = m.getUUID("Id");
            if (!m.getBoolean("OwnerOnly")) members.put(u, m.getString("Name"));
            int[] c = m.getIntArray("Contrib");
            if (c.length == 2) contrib.put(u, c);
        }
        reviews.clear();
        for (Tag tt : tag.getList("Reviews", Tag.TAG_STRING)) reviews.addLast(tt.getAsString());
        hot = tag.contains("Hot") ? tag.getInt("Hot") : -1;
        todayItems.clear();
        CompoundTag items = tag.getCompound("TodayItems");
        for (String k : items.getAllKeys()) todayItems.put(k, items.getInt(k));
        staff.clear();
        for (Tag t : tag.getList("Staff", Tag.TAG_INT_ARRAY)) staff.add(NbtUtils.loadUUID(t));
        events.clear();
        for (Tag t : tag.getList("Events", Tag.TAG_STRING)) events.addLast(t.getAsString());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) { return new CompoundTag(); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    public void setOwner(Player p) {
        if (owner == null) { owner = p.getUUID(); ownerName = p.getGameProfile().getName(); setChanged(); }
    }
}
