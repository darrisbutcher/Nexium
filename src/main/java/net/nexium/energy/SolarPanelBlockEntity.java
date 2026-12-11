package net.nexium.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.nexium.registry.ModBlockEntities;

/**
 * Makes {@value #OUTPUT} NE a tick in daylight with open sky ({@value #RAIN_OUTPUT} in rain), and gives it to what touches
 * it. The Nexium Solar Panel (Tier 2) does the work of eight: {@value #NEXIUM_OUTPUT} NE a tick, {@value #NEXIUM_RAIN_OUTPUT} in rain.
 */
public class SolarPanelBlockEntity extends BlockEntity {
    public static final int OUTPUT = 30;
    public static final long CAPACITY = 5_000;
    /** In rain it still makes a little: a quarter of the daylight rate, rounded up. */
    public static final int RAIN_OUTPUT = 8;
    /** The Nexium Solar Panel: eight times the Solar Panel (and a quarter of that in rain). */
    public static final int NEXIUM_OUTPUT = 240, NEXIUM_RAIN_OUTPUT = 60;
    public static final long NEXIUM_CAPACITY = 40_000;

    private static final int[] TIER_OUTPUT = {OUTPUT, NEXIUM_OUTPUT}, TIER_RAIN_OUTPUT = {RAIN_OUTPUT, NEXIUM_RAIN_OUTPUT};
    private static final long[] TIER_CAPACITY = {CAPACITY, NEXIUM_CAPACITY};

    private final int tier;
    private final EnergyBuffer energy;

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOLAR_PANEL, pos, state);
        this.tier = state.getBlock() instanceof SolarPanelBlock block ? block.tier() : 1;
        this.energy = EnergyBuffer.generator(capacity(tier), this::setChanged);
    }

    public EnergyBuffer energy() { return energy; }

    public int tier() { return tier; }

    /** What a panel of this tier makes in full daylight. */
    public static int fullOutput(int tier) { return TIER_OUTPUT[tier - 1]; }

    /** What a panel of this tier makes in rain. */
    public static int rainOutput(int tier) { return TIER_RAIN_OUTPUT[tier - 1]; }

    public static long capacity(int tier) { return TIER_CAPACITY[tier - 1]; }

    /** What a Tier 1 panel makes now: all of it in daylight with open sky above, a little in rain, nothing at night or under a roof. */
    public static int output(Level level, BlockPos pos) {
        return output(level, pos, 1);
    }

    /** What a panel of this tier makes now. */
    public static int output(Level level, BlockPos pos, int tier) {
        if (!level.dimensionType().hasSkyLight() || !level.canSeeSky(pos.above())
                || !level.getBlockState(pos.above()).propagatesSkylightDown()) return 0;
        // Rain darkens the sky, so daylight is read from the time of day
        long time = level.getOverworldClockTime() % 24000L;
        if (level.dimensionType().hasFixedTime() || time >= 12500L && time < 23500L) return 0;
        return level.isRainingAt(pos.above()) ? rainOutput(tier) : fullOutput(tier);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SolarPanelBlockEntity panel) {
        int made = output(level, pos, panel.tier);
        if (made > 0) panel.energy.add(made, false);
        EnergyPush.push(level, pos, panel.energy, true);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("energy", energy.stored());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        energy.set(input.getLongOr("energy", 0L));
    }
}
