package dev.namisan.bento.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Shared base for customers and staff: look variants, safe walking with
 * stuck recovery, and immunity to ordinary damage so shops never lose NPCs
 * to a stray arrow or a fall.
 */
public abstract class BentoNpc extends PathfinderMob {
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(BentoNpc.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BIOME = SynchedEntityData.defineId(BentoNpc.class, EntityDataSerializers.INT);

    public static final int SPEECH_TICKS = 100;
    private Vec3 walkTarget;
    private int repath;
    private int stuckCheck;
    private int stuck;
    private int failedPaths;
    private Vec3 lastCheckPos = Vec3.ZERO;

    protected BentoNpc(EntityType<? extends BentoNpc> type, Level level) {
        super(type, level);
        if (getNavigation() instanceof GroundPathNavigation nav) {
            nav.setCanOpenDoors(true);
            nav.setCanPassDoors(true);
            nav.setCanFloat(true);
        }
        setPathfindingMalus(BlockPathTypes.WATER, 8.0f);
        setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 16.0f);
        setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, -1.0f);
        setPathfindingMalus(BlockPathTypes.DANGER_OTHER, 8.0f);
        setPathfindingMalus(BlockPathTypes.DAMAGE_OTHER, -1.0f);
        setPathfindingMalus(BlockPathTypes.POWDER_SNOW, -1.0f);
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(LOOK, 0);
        entityData.define(BIOME, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
    }

    public int look() { return entityData.get(LOOK); }
    public void setLook(int v) { entityData.set(LOOK, v); }
    public int biome() { return entityData.get(BIOME); }
    public void setBiome(int v) { entityData.set(BIOME, v); }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Look", look());
        tag.putInt("Biome", biome());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setLook(tag.getInt("Look"));
        setBiome(tag.getInt("Biome"));
    }

    // ---- safety ---------------------------------------------------------
    @Override public boolean isInvulnerableTo(DamageSource src) { return !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY); }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canBeLeashed(net.minecraft.world.entity.player.Player player) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }

    // ---- walking ----------------------------------------------------------
    protected double walkSpeed() { return 0.6; }

    /** Keeps walking toward {@code t}; returns true once within reach. Recovers from getting stuck. */
    protected boolean walkTo(Vec3 t, double reach) {
        boolean changed = walkTarget == null || walkTarget.distanceToSqr(t)>0.01;
        if (changed) {
            stuckCheck = stuck = failedPaths = 0;
            lastCheckPos = position();
        }
        double dx = t.x - getX(), dz = t.z - getZ(), dy = t.y - getY();
        if (dx * dx + dz * dz < reach * reach && Math.abs(dy) < 1.3) {
            getNavigation().stop();
            stuckCheck = stuck = failedPaths = 0;
            lastCheckPos = position();
            walkTarget = t;
            return true;
        }
        if (changed || getNavigation().isDone() || --repath <= 0) {
            walkTarget = t;
            repath = 30;
            if (!getNavigation().moveTo(t.x, t.y, t.z, walkSpeed())) failedPaths++;
            else failedPaths = 0;
        }
        if (++stuckCheck >= 10) {
            stuckCheck = 0;
            // A recovery jump in place is not progress toward the destination.
            double moved = position().subtract(lastCheckPos).horizontalDistanceSqr();
            lastCheckPos = position();
            if (moved < 0.01) {
                stuck++;
                repath = 0;
                if (stuck == 2 && onGround()) jumpFromGround();
            } else {
                stuck = 0;
            }
        }
        if (stuck >= 4 || failedPaths >= 4) {
            hopTo(t);
            stuckCheck = stuck = failedPaths = 0;
            lastCheckPos = position();
        }
        return false;
    }

    /** Last-resort unstick: hop to the nearest free spot by the target, with a little poof. */
    protected void hopTo(Vec3 t) {
        BlockPos spot = findStandable(level(), BlockPos.containing(t), 2);
        if (spot == null) return;
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.8, getZ(), 6, 0.2, 0.4, 0.2, 0.01);
            sl.sendParticles(ParticleTypes.POOF, spot.getX() + 0.5, spot.getY() + 0.8, spot.getZ() + 0.5, 6, 0.2, 0.4, 0.2, 0.01);
        }
        getNavigation().stop();
        teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
    }

    protected void faceBlock(BlockPos p) {
        getLookControl().setLookAt(p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, 30f, 30f);
        double dx = p.getX() + 0.5 - getX(), dz = p.getZ() + 0.5 - getZ();
        float yaw = (float) (Math.atan2(dz, dx) * (180 / Math.PI)) - 90f;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    protected boolean playerNear(double r) {
        return level().getNearestPlayer(this, r) != null;
    }

    // ---- spots --------------------------------------------------------------
    public static boolean standable(BlockGetter level, BlockPos p) {
        BlockState at = level.getBlockState(p);
        BlockState head = level.getBlockState(p.above());
        BlockState under = level.getBlockState(p.below());
        if (!at.getFluidState().isEmpty() && !at.getFluidState().isSource()) return false;
        if (!at.getFluidState().isEmpty()) return false;
        double atTop = at.getCollisionShape(level, p).isEmpty() ? 0 : at.getCollisionShape(level, p).max(Direction.Axis.Y);
        if (atTop > 0.2) return false;
        if (!head.getCollisionShape(level, p.above()).isEmpty()) return false;
        return atTop > 0 || !under.getCollisionShape(level, p.below()).isEmpty();
    }

    public static BlockPos findStandable(BlockGetter level, BlockPos around, int radius) {
        List<BlockPos> list = new ArrayList<>();
        for (int y = -1; y <= 1; y++)
            for (int x = -radius; x <= radius; x++)
                for (int z = -radius; z <= radius; z++) {
                    BlockPos p = around.offset(x, y, z);
                    if (standable(level, p)) list.add(p);
                }
        return list.stream().min(Comparator.comparingDouble(p -> p.distSqr(around) + Math.abs(p.getY() - around.getY()) * 2)).orElse(null);
    }

    public static Vec3 center(BlockPos p) {
        return new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
    }

    @Override
    public boolean isPushable() { return !isPassenger(); }

    @Override
    public boolean canTrample(BlockState state, BlockPos pos, float fallDistance) { return false; }

    @Override
    public boolean shouldShowName() { return false; }

    @Override
    public boolean isPushedByFluid() { return true; }

}
