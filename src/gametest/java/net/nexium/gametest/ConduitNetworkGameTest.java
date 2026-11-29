package net.nexium.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.nexium.conduit.ConduitBundleBlock;
import net.nexium.conduit.ConduitType;
import net.nexium.network.StorageNetwork;
import net.nexium.registry.ModBlocks;

import net.minecraft.core.Direction;

/** Every conduit is also a storage network cable: network blocks and conduits of any kind link up through them. */
public class ConduitNetworkGameTest {
    private static StorageNetwork network(GameTestHelper h, BlockPos at) {
        StorageNetwork.clearCache();
        return StorageNetwork.find(h.getLevel(), h.absolutePos(at));
    }

    @GameTest
    public void conduitsCarryAStorageNetworkAlong(GameTestHelper h) {
        // terminal - energy conduit - item conduit - fluid conduit - connector - chest: three kinds of conduit, one network
        BlockPos terminal = new BlockPos(1, 1, 1), connector = new BlockPos(5, 1, 1), chest = new BlockPos(6, 1, 1);
        h.setBlock(terminal, ModBlocks.CRAFTING_TERMINAL);
        TestConduits.place(h, new BlockPos(2, 1, 1), ConduitType.ENERGY);
        TestConduits.place(h, new BlockPos(3, 1, 1), ConduitType.ITEM);
        TestConduits.place(h, new BlockPos(4, 1, 1), ConduitType.FLUID);
        h.setBlock(connector, ModBlocks.STORAGE_CONNECTOR);
        h.setBlock(chest, Blocks.CHEST);
        h.getBlockEntity(chest, ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, 7));
        StorageNetwork net = network(h, terminal);
        h.assertTrue(net != null, "the terminal is on a network");
        h.assertValueEqual(net.countItem(ItemVariant.of(Items.DIAMOND)), 7L, "it reaches the chest through the three conduits");
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(net.insertItem(ItemVariant.of(Items.GOLD_INGOT), 5, tx), 5L, "and stores through them");
            tx.commit();
        }
        // The conduits grow an arm towards each other and the network blocks
        h.assertBlockProperty(new BlockPos(2, 1, 1), ConduitBundleBlock.CONNECTIONS.get(Direction.WEST), true);
        h.assertBlockProperty(new BlockPos(2, 1, 1), ConduitBundleBlock.CONNECTIONS.get(Direction.EAST), true);
        h.assertBlockProperty(new BlockPos(4, 1, 1), ConduitBundleBlock.CONNECTIONS.get(Direction.EAST), true);
        h.succeed();
    }

    @GameTest
    public void takingAConduitOutCutsTheNetwork(GameTestHelper h) {
        BlockPos terminal = new BlockPos(1, 1, 1), middle = new BlockPos(3, 1, 1), connector = new BlockPos(5, 1, 1), chest = new BlockPos(6, 1, 1);
        h.setBlock(terminal, ModBlocks.CRAFTING_TERMINAL);
        TestConduits.place(h, new BlockPos(2, 1, 1));
        TestConduits.place(h, middle);
        TestConduits.place(h, new BlockPos(4, 1, 1));
        h.setBlock(connector, ModBlocks.STORAGE_CONNECTOR);
        h.setBlock(chest, Blocks.CHEST);
        h.getBlockEntity(chest, ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, 7));
        h.assertValueEqual(network(h, terminal).countItem(ItemVariant.of(Items.DIAMOND)), 7L, "joined");
        h.setBlock(middle, Blocks.AIR);
        h.assertValueEqual(network(h, terminal).countItem(ItemVariant.of(Items.DIAMOND)), 0L, "cut when a conduit in the line is gone (no stale network)");
        TestConduits.place(h, middle);
        h.assertValueEqual(network(h, terminal).countItem(ItemVariant.of(Items.DIAMOND)), 7L, "and joined again when it is put back");
        h.succeed();
    }
}
