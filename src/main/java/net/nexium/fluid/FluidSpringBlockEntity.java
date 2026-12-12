package net.nexium.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.nexium.registry.ModBlockEntities;
import net.nexium.registry.ModBlocks;

/**
 * When an infinite source (lava or water, see {@link FluidSpringBlock}) has its next bucket: one every {@value #TICKS_PER_BUCKET} ticks,
 * for all the Fluid Intakes around it together. It never holds more than the one bucket, so a spring left alone does not save up.
 */
public class FluidSpringBlockEntity extends BlockEntity {
    /** 10 seconds. A Nexium Thermal Generator burns a bucket in 25, so one lava source keeps two of them running with some to spare. */
    public static final int TICKS_PER_BUCKET = 200;

    /** The game time the next bucket is ready. */
    private long readyAt;

    public FluidSpringBlockEntity(BlockPos pos, BlockState state) {
        super(state.is(ModBlocks.WATER_SPRING) ? ModBlockEntities.WATER_SPRING : ModBlockEntities.LAVA_SPRING, pos, state);
    }

    /** Whether a bucket is ready at this game time. */
    public boolean ready(long now) {
        return now >= readyAt;
    }

    /**
     * Takes the bucket if it is ready. The next one follows {@value #TICKS_PER_BUCKET} ticks after this one was due, so an intake that
     * looks only now and then loses no time, and {@value #TICKS_PER_BUCKET} ticks from now after a long wait.
     */
    public boolean take(long now) {
        if (!ready(now)) return false;
        readyAt = now - readyAt < TICKS_PER_BUCKET ? readyAt + TICKS_PER_BUCKET : now + TICKS_PER_BUCKET;
        setChanged();
        return true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("ready_at", readyAt);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        readyAt = input.getLongOr("ready_at", 0L);
    }
}
