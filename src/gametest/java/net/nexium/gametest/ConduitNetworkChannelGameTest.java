package net.nexium.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.nexium.conduit.ConduitBundleBlockEntity;
import net.nexium.conduit.ConduitType;
import net.nexium.conduit.SideConfig;
import net.nexium.network.NetworkBusBlock;
import net.nexium.network.StorageNetwork;
import net.nexium.registry.ModBlocks;
import net.nexium.registry.ModItems;

/**
 * A conduit side can use the storage network as one more channel (it did the work of the Import/Export Bus, which is retired), and a side
 * inserts on several colours like it extracts on several.
 */
public class ConduitNetworkChannelGameTest {
    private static final BlockPos TERMINAL = new BlockPos(1, 1, 1), CONDUIT = new BlockPos(1, 1, 2), DRIVE = new BlockPos(2, 1, 1), CHEST = new BlockPos(1, 1, 3);

    private static StorageNetwork network(GameTestHelper h) {
        h.setBlock(TERMINAL, ModBlocks.CRAFTING_TERMINAL);
        h.setBlock(DRIVE, ModBlocks.DISK_DRIVE);
        h.getBlockEntity(DRIVE, net.nexium.disk.DiskDriveBlockEntity.class).disks().setItem(0, new ItemStack(ModItems.STORAGE_DISKS.get(net.nexium.disk.DiskTier.K16)));
        h.setBlock(CONDUIT, ModBlocks.CONDUIT_BUNDLE);
        h.setBlock(CHEST, Blocks.CHEST);
        StorageNetwork.clearCache();
        return StorageNetwork.find(h.getLevel(), h.absolutePos(TERMINAL));
    }

    @GameTest
    public void aSideInsertsOnSeveralColours(GameTestHelper h) {
        SideConfig cfg = new SideConfig(ConduitType.ITEM);
        cfg.channel = 3;
        h.assertTrue(cfg.insertsOn(3) && !cfg.insertsOn(5), "it inserts on its one colour");
        cfg.toggleInsertChannel(5);
        cfg.toggleInsertChannel(12);
        h.assertValueEqual(cfg.insertMask(), 1 << 3 | 1 << 5 | 1 << 12, "and on the ones switched on");
        cfg.toggleInsertChannel(3);
        h.assertValueEqual(cfg.insertMask(), 1 << 5 | 1 << 12, "the first can go off");
        h.assertValueEqual(cfg.channel, 5, "and the lowest one left is its colour");
        cfg.toggleInsertChannel(5);
        cfg.toggleInsertChannel(12);
        h.assertValueEqual(cfg.insertMask(), 1 << 12, "the last one stays on");
        cfg.toggleInsertChannel(2);
        cfg.network = true;
        var codec = SideConfig.codec(ConduitType.ITEM);
        var json = codec.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, cfg).getOrThrow();
        SideConfig back = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
        h.assertValueEqual(back.insertMask(), 1 << 2 | 1 << 12, "several insert colours survive a save");
        h.assertTrue(back.network, "and so does the network channel");
        var old = json.getAsJsonObject();
        old.remove("insert_extra");
        old.remove("network");
        SideConfig legacy = codec.parse(com.mojang.serialization.JsonOps.INSTANCE, old).getOrThrow();
        h.assertTrue(!legacy.network && legacy.insertMask() == 1 << legacy.channel, "an older side inserts on its one colour and not on the network");
        h.succeed();
    }

    @GameTest(maxTicks = 200)
    public void anInsertingSideOnSeveralColoursReceivesFromEach(GameTestHelper h) {
        BlockPos source = new BlockPos(1, 1, 1), middle = new BlockPos(2, 1, 1), sink = new BlockPos(3, 1, 1);
        h.setBlock(source.west(), Blocks.CHEST);
        h.setBlock(source, ModBlocks.CONDUIT_BUNDLE);
        h.setBlock(middle, Blocks.AIR);
        h.setBlock(sink, Blocks.CHEST);
        ((ChestBlockEntity) h.getBlockEntity(source.west(), ChestBlockEntity.class)).setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        ConduitBundleBlockEntity a = h.getBlockEntity(source, ConduitBundleBlockEntity.class);
        a.addConduit(ConduitType.ITEM, 2);
        a.config(ConduitType.ITEM, Direction.WEST).mode = SideConfig.Mode.EXTRACT;
        a.config(ConduitType.ITEM, Direction.WEST).setExtractChannel(7);
        a.config(ConduitType.ITEM, Direction.EAST).mode = SideConfig.Mode.DISABLED;
        BlockPos far = source.above();
        h.setBlock(far, ModBlocks.CONDUIT_BUNDLE);
        h.setBlock(far.east(), Blocks.CHEST);
        ConduitBundleBlockEntity b = h.getBlockEntity(far, ConduitBundleBlockEntity.class);
        b.addConduit(ConduitType.ITEM, 2);
        SideConfig in = b.config(ConduitType.ITEM, Direction.EAST);
        in.mode = SideConfig.Mode.INSERT;
        in.channel = 2;
        in.toggleInsertChannel(7); // inserts on 2 and 7: the source extracts on 7
        for (Direction d : Direction.values()) if (d != Direction.EAST && d != Direction.DOWN) b.config(ConduitType.ITEM, d).mode = SideConfig.Mode.DISABLED;
        a.changed();
        b.changed();
        h.succeedWhen(() -> {
            var chest = (ChestBlockEntity) h.getBlockEntity(far.east(), ChestBlockEntity.class);
            int n = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) n += chest.getItem(i).getCount();
            h.assertTrue(n == 8, "the cobblestone arrives through the second of its colours: " + n);
        });
    }

    @GameTest(maxTicks = 200)
    public void anExtractingSideOnTheNetworkImportsLikeABus(GameTestHelper h) {
        StorageNetwork net = network(h);
        ConduitBundleBlockEntity conduit = h.getBlockEntity(CONDUIT, ConduitBundleBlockEntity.class);
        conduit.addConduit(ConduitType.ITEM, 1);
        SideConfig side = conduit.config(ConduitType.ITEM, Direction.SOUTH);
        side.mode = SideConfig.Mode.EXTRACT;
        side.network = true;
        conduit.changed();
        ((ChestBlockEntity) h.getBlockEntity(CHEST, ChestBlockEntity.class)).setItem(0, new ItemStack(Items.OAK_PLANKS, 10));
        h.succeedWhen(() -> {
            StorageNetwork now = StorageNetwork.find(h.getLevel(), h.absolutePos(TERMINAL));
            h.assertValueEqual(now.countItem(ItemVariant.of(Items.OAK_PLANKS)), 10L, "the chest's planks went into the network");
        });
    }

    @GameTest(maxTicks = 200)
    public void anInsertingSideOnTheNetworkExportsLikeABus(GameTestHelper h) {
        StorageNetwork net = network(h);
        try (Transaction tx = Transaction.openOuter()) {
            net.insertItem(ItemVariant.of(Items.IRON_INGOT), 12, tx);
            tx.commit();
        }
        ConduitBundleBlockEntity conduit = h.getBlockEntity(CONDUIT, ConduitBundleBlockEntity.class);
        conduit.addConduit(ConduitType.ITEM, 1);
        SideConfig side = conduit.config(ConduitType.ITEM, Direction.SOUTH);
        side.mode = SideConfig.Mode.INSERT;
        side.network = true;
        conduit.changed();
        h.succeedWhen(() -> {
            var chest = (ChestBlockEntity) h.getBlockEntity(CHEST, ChestBlockEntity.class);
            int n = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) n += chest.getItem(i).getCount();
            h.assertTrue(n == 12, "the network's iron went into the chest: " + n);
        });
    }

    @GameTest(maxTicks = 200)
    public void aSideRespectsItsFilterOnTheNetwork(GameTestHelper h) {
        StorageNetwork store = network(h);
        try (Transaction tx = Transaction.openOuter()) {
            store.insertItem(ItemVariant.of(Items.IRON_INGOT), 6, tx);
            store.insertItem(ItemVariant.of(Items.GOLD_INGOT), 6, tx);
            tx.commit();
        }
        ConduitBundleBlockEntity conduit = h.getBlockEntity(CONDUIT, ConduitBundleBlockEntity.class);
        conduit.addConduit(ConduitType.ITEM, 1);
        SideConfig side = conduit.config(ConduitType.ITEM, Direction.SOUTH);
        side.mode = SideConfig.Mode.INSERT;
        side.network = true;
        ItemStack filter = new ItemStack(ModItems.BASIC_FILTER);
        filter.set(net.nexium.registry.ModComponents.FILTER, net.nexium.filter.FilterData.empty(false).withEntries(java.util.List.of(new ItemStack(Items.GOLD_INGOT))));
        side.filter = filter;
        conduit.changed();
        h.succeedWhen(() -> {
            var chest = (ChestBlockEntity) h.getBlockEntity(CHEST, ChestBlockEntity.class);
            int gold = 0, iron = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                if (chest.getItem(i).is(Items.GOLD_INGOT)) gold += chest.getItem(i).getCount();
                if (chest.getItem(i).is(Items.IRON_INGOT)) iron += chest.getItem(i).getCount();
            }
            h.assertTrue(gold == 6 && iron == 0, "only the filtered item moved: gold " + gold + ", iron " + iron);
        });
    }

    @GameTest(maxTicks = 100)
    public void aRetiredBusTurnsIntoAConduitWithItsSettings(GameTestHelper h) {
        BlockPos bus = new BlockPos(1, 1, 1);
        h.setBlock(bus.west(), Blocks.CHEST);
        h.setBlock(bus, ModBlocks.NETWORK_BUS.defaultBlockState().setValue(NetworkBusBlock.FACING, Direction.WEST).setValue(NetworkBusBlock.EXPORT, true));
        h.succeedWhen(() -> {
            ConduitBundleBlockEntity conduit = h.getBlockEntity(bus, ConduitBundleBlockEntity.class);
            h.assertTrue(conduit.has(ConduitType.ITEM) && conduit.has(ConduitType.FLUID) && conduit.has(ConduitType.ENERGY), "it is a conduit with an item, a fluid and an energy conduit");
            h.assertTrue(conduit.config(ConduitType.ENERGY, Direction.WEST).mode == SideConfig.Mode.BOTH, "whose energy side feeds the machine");
            SideConfig items = conduit.config(ConduitType.ITEM, Direction.WEST), fluids = conduit.config(ConduitType.FLUID, Direction.WEST);
            h.assertTrue(items.network && items.mode == SideConfig.Mode.INSERT, "an Export Bus is an inserting side on the network");
            h.assertTrue(fluids.network && fluids.mode == SideConfig.Mode.INSERT, "for fluids too when it had no filter");
        });
    }

    @GameTest(maxTicks = 200)
    public void aNexusFurnaceGivesItsOutputAndTakesInputThroughAnyFace(GameTestHelper h) {
        StorageNetwork store = network(h);
        // Two furnaces on one conduit: one on its west side (the furnace's east face) and one above it (the furnace's bottom face)
        h.setBlock(CHEST, Blocks.AIR);
        BlockPos side = CONDUIT.west(), above = CONDUIT.above();
        h.setBlock(side, ModBlocks.NEXUS_FURNACE);
        h.setBlock(above, ModBlocks.NEXUS_FURNACE);
        StorageNetwork.clearCache();
        for (BlockPos at : new BlockPos[]{side, above}) {
            var furnace = h.getBlockEntity(at, net.nexium.energy.NexusFurnaceBlockEntity.class);
            furnace.setItem(net.nexium.energy.NexusFurnaceBlockEntity.SLOTS, new ItemStack(Items.IRON_INGOT, 5)); // finished smelting
        }
        ConduitBundleBlockEntity conduit = h.getBlockEntity(CONDUIT, ConduitBundleBlockEntity.class);
        conduit.addConduit(ConduitType.ITEM, 2);
        for (Direction d : new Direction[]{Direction.WEST, Direction.UP}) {
            SideConfig cfg = conduit.config(ConduitType.ITEM, d);
            cfg.mode = SideConfig.Mode.EXTRACT;
            cfg.network = true;
        }
        conduit.changed();
        h.succeedWhen(() -> {
            StorageNetwork now = StorageNetwork.find(h.getLevel(), h.absolutePos(TERMINAL));
            h.assertValueEqual(now.countItem(ItemVariant.of(Items.IRON_INGOT)), 10L, "both furnaces' finished items went into the network");
        });
    }

    @GameTest
    public void aNexusFurnaceTakesInputFromAnyFaceToo(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, ModBlocks.NEXUS_FURNACE);
        var level = h.getLevel();
        for (Direction d : Direction.values()) {
            var storage = net.fabricmc.fabric.api.transfer.v1.item.ItemStorage.SIDED.find(level, h.absolutePos(at), d);
            h.assertTrue(storage != null, "the furnace has storage on " + d);
            try (Transaction tx = Transaction.openOuter()) {
                h.assertTrue(storage.insert(ItemVariant.of(Items.RAW_IRON), 1, tx) == 1, "raw iron goes in through " + d);
            }
        }
        h.succeed();
    }
}
