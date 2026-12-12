package net.nexium.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The Infinite Lava Source: a Fluid Intake next to it pulls lava from it without ever using it up, one bucket every
 * {@value LavaSpringBlockEntity#TICKS_PER_BUCKET} ticks (25 seconds, what a Nexium Thermal Generator burns).
 */
public class LavaSpringBlock extends BaseEntityBlock {
    public LavaSpringBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LavaSpringBlockEntity(pos, state);
    }
}
