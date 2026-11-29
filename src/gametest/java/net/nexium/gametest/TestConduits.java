package net.nexium.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.nexium.conduit.ConduitBundleBlockEntity;
import net.nexium.conduit.ConduitType;
import net.nexium.registry.ModBlocks;

/** Placing a conduit in a game test: the bundle block, with one conduit of the given type in it. */
final class TestConduits {
    static void place(GameTestHelper h, BlockPos pos, ConduitType type) {
        h.setBlock(pos, ModBlocks.CONDUIT_BUNDLE);
        h.getBlockEntity(pos, ConduitBundleBlockEntity.class).addConduit(type, 1);
    }

    static void place(GameTestHelper h, BlockPos pos) {
        place(h, pos, ConduitType.ITEM);
    }

    private TestConduits() {}
}
