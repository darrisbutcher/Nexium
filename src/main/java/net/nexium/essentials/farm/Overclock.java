package net.nexium.essentials.farm;

/**
 * The overclock setting of a farm: off, 2x, 4x, 8x, 16x or 32x. A farm on a setting does that many ticks of work each
 * tick, and each step up makes a tick of work cost a quarter more: at x2 it draws 2.5 times the energy, at x4 6 times,
 * x8 14, x16 32 and x32 72 times, so speed costs extra (a cycle at x32 costs 2.25 times what it does off). Short of
 * energy it still works, as fast as what it holds can pay for. Its energy buffer grows with the setting to keep holding
 * ten seconds' worth.
 */
public final class Overclock {
    /** Off, 2x, 4x, 8x, 16x and 32x. */
    public static final int LEVELS = 6;
    public static final int MAX_LEVEL = LEVELS - 1;
    public static final int MAX_MULTIPLIER = 1 << MAX_LEVEL;

    /** Keeps a stored or received level in range. */
    public static int clamp(int level) {
        return Math.max(0, Math.min(MAX_LEVEL, level));
    }

    /** Ticks of work done each tick on this level: 1, 2, 4, 8, 16 or 32. */
    public static int multiplier(int level) {
        return 1 << clamp(level);
    }

    public static int next(int level) {
        return (clamp(level) + 1) % LEVELS;
    }

    public static int previous(int level) {
        return (clamp(level) + LEVELS - 1) % LEVELS;
    }

    /**
     * The energy these ticks of work cost on this level, for a machine that uses {@code energyPerTick} when it is off: each step up
     * makes a tick of work cost a quarter more (x1, x1.25, x1.5, x1.75, x2, x2.25), rounded up once for the lot.
     */
    public static long energyFor(int level, long energyPerTick, int ticksOfWork) {
        return (energyPerTick * (4 + clamp(level)) * ticksOfWork + 3) / 4;
    }

    /** What the machine draws each tick at full speed on this level: 1, 2.5, 6, 14, 32 or 72 times what it uses off. */
    public static long drawPerTick(long energyPerTick, int level) {
        return energyFor(level, energyPerTick, multiplier(level));
    }

    /** How many ticks of work this tick can be paid for: up to the level's multiplier, as far as the energy goes. */
    public static int ticksOfWork(int level, long stored, long energyPerTick) {
        long quarters = energyPerTick * (4 + clamp(level)); // what a tick of work costs, in quarter NE
        if (quarters <= 0) return multiplier(level);
        return (int) Math.min(multiplier(level), stored * 4 / quarters);
    }

    /** The size of a machine's energy buffer: ten seconds of work at this level. */
    public static long capacity(long energyPerTick, int level) {
        return drawPerTick(energyPerTick, level) * FarmBlockEntity.ENERGY_TICKS;
    }

    private Overclock() {}
}
