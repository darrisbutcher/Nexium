package net.nexium.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

/**
 * An infinite source of one fluid: the Infinite Lava Source and the Infinite Water Source. A Fluid Intake next to one pulls its fluid
 * from it without ever using it up, one bucket every {@value FluidSpringBlockEntity#TICKS_PER_BUCKET} ticks (10 seconds), shared by all
 * the intakes around it.
 */
public class FluidSpringBlock extends BaseEntityBlock {
    private final Fluid fluid;

    public FluidSpringBlock(Properties properties, Fluid fluid) {
        super(properties);
        this.fluid = fluid;
    }

    /** What it gives: lava or water. */
    public Fluid fluid() {
        return fluid;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidSpringBlockEntity(pos, state);
    }
}
