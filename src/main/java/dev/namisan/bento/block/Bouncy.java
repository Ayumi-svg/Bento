package dev.namisan.bento.block;

import net.minecraft.world.level.Level;

/** Client-side animation clock for bouncy blocks. Event 1 = used (squash), 2 = placed (pop). */
public final class Bouncy {
    private long usedAt = Long.MIN_VALUE / 2, placedAt = Long.MIN_VALUE / 2;

    public boolean trigger(Level level, int id) {
        if (level == null || !level.isClientSide) return id == 1 || id == 2;
        if (id == 1) usedAt = level.getGameTime();
        else if (id == 2) placedAt = level.getGameTime();
        else return false;
        return true;
    }

    /** 0..1 progress of the use squash (7 ticks), else -1. */
    public float used(Level level, float pt) { return progress(level, usedAt, pt, 7f); }
    /** 0..1 progress of the placement pop (6 ticks), else -1. */
    public float placed(Level level, float pt) { return progress(level, placedAt, pt, 6f); }

    private static float progress(Level level, long at, float pt, float len) {
        if (level == null) return -1;
        float t = (level.getGameTime() - at + pt) / len;
        return t >= 0 && t <= 1 ? t : -1;
    }
}
