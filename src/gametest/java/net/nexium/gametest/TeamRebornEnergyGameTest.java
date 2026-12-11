package net.nexium.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.nexium.conduit.ConduitBundleBlockEntity;
import net.nexium.conduit.ConduitType;
import net.nexium.conduit.EnergyNetwork;
import net.nexium.energy.BatteryBlockEntity;
import net.nexium.energy.NexusEnergy;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.essentials.farm.FarmBlockEntity;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.registry.ModBlocks;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;
import team.reborn.energy.api.base.SimpleEnergyStorage;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Team Reborn Energy (E) and Nexus Energy (NE) trade one for one: our blocks are Team Reborn Energy storages for their cables and
 * machines, and their storages are Nexus Energy for our conduits. The tests run with the Team Reborn Energy mod installed.
 */
public class TeamRebornEnergyGameTest {
    /** Stands in for another mod's machine: a plain block that has a Team Reborn Energy storage, found by its position. */
    private static final Map<BlockPos, SimpleEnergyStorage> THEIRS = new ConcurrentHashMap<>();

    static {
        EnergyStorage.SIDED.registerForBlocks((level, pos, state, blockEntity, side) -> THEIRS.get(pos), Blocks.RAW_GOLD_BLOCK);
    }

    private static final BlockPos POS = new BlockPos(2, 2, 2);

    private static BatteryBlockEntity battery(GameTestHelper h, BlockPos pos, long stored) {
        h.setBlock(pos, ModBlocks.IRON_BATTERY);
        BatteryBlockEntity b = h.getBlockEntity(pos, BatteryBlockEntity.class);
        b.energy().set(stored);
        return b;
    }

    /** Another mod's machine at this position, with a storage of this size. */
    private static SimpleEnergyStorage theirs(GameTestHelper h, BlockPos pos, long capacity, long maxInsert, long maxExtract, long amount) {
        SimpleEnergyStorage storage = new SimpleEnergyStorage(capacity, maxInsert, maxExtract);
        storage.amount = amount;
        // The storage is there before the block is, so a conduit that looks as the block goes up finds it
        THEIRS.put(h.absolutePos(pos), storage);
        h.setBlock(pos, Blocks.RAW_GOLD_BLOCK);
        return storage;
    }

    private static EnergyStorage ours(GameTestHelper h, BlockPos pos) {
        return EnergyStorage.SIDED.find(h.getLevel(), h.absolutePos(pos), null);
    }

    private static void nextTick(GameTestHelper h) {
        // The network runs once per game tick: the helper's level time doesn't move in a test, so ask it for a fresh network
        net.nexium.util.StorageEvents.conduitsChanged();
    }

    private static void netTick(GameTestHelper h, ConduitBundleBlockEntity c) {
        ConduitBundleBlockEntity.serverTick(h.getLevel(), c.getBlockPos(), c.getBlockState(), c);
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 40)
    public void ourBatteryIsATeamRebornStorageThatKeepsToTransactions(GameTestHelper h) {
        BatteryBlockEntity b = battery(h, POS, 1_000);
        EnergyStorage storage = ours(h, POS);
        h.assertTrue(storage != null && storage != EnergyStorage.EMPTY, "a Battery is a Team Reborn Energy storage");
        h.assertTrue(storage.supportsInsertion() && storage.supportsExtraction(), "a Battery takes energy and gives it");
        h.assertValueEqual(storage.getAmount(), 1_000L, "it holds what the Battery holds");
        h.assertValueEqual(storage.getCapacity(), 250_000L, "and is the same size");
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(storage.insert(5_000, tx), 5_000L, "5,000 E go in");
            h.assertValueEqual(b.energy().stored(), 1_000L, "nothing has happened yet inside the transaction");
            h.assertValueEqual(storage.getAmount(), 6_000L, "though the storage already counts it");
            tx.commit();
        }
        h.assertValueEqual(b.energy().stored(), 6_000L, "committed: 5,000 NE arrived");
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(storage.extract(2_500, tx), 2_500L, "2,500 E come out");
            tx.commit();
        }
        h.assertValueEqual(b.energy().stored(), 3_500L, "committed: 2,500 NE left");
        try (Transaction tx = Transaction.openOuter()) {
            storage.insert(1_000, tx);
            storage.extract(500, tx);
            // not committed
        }
        h.assertValueEqual(b.energy().stored(), 3_500L, "a cancelled transaction changes nothing");
        h.assertValueEqual(storage.getAmount(), 3_500L, "and the storage forgot it too");
        try (Transaction tx = Transaction.openOuter()) {
            long took = storage.insert(Long.MAX_VALUE, tx);
            h.assertValueEqual(took, 250_000L - 3_500L, "an unlimited offer is cut to the room there is");
            h.assertValueEqual(storage.insert(Long.MAX_VALUE, tx), 0L, "and what is left over gets no more");
            tx.commit();
        }
        h.assertValueEqual(b.energy().stored(), 250_000L, "full");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 40)
    public void twoOffersInOneTransactionShareTheRoomThereIs(GameTestHelper h) {
        BatteryBlockEntity b = battery(h, POS, 250_000L - 1_000);
        EnergyStorage first = ours(h, POS);
        h.assertTrue(first == ours(h, POS), "looked at twice, it is one storage while someone holds it");
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(first.insert(800, tx), 800L, "the first offer fits");
            h.assertValueEqual(ours(h, POS).insert(800, tx), 200L, "the second only gets what is left of the room");
            tx.commit();
        }
        h.assertValueEqual(b.energy().stored(), 250_000L, "the Battery is exactly full: nothing was lost or made");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 40)
    public void aMachineOnlyTakesEnergyAndAGeneratorOnlyGivesIt(GameTestHelper h) {
        BlockPos farmPos = POS, panelPos = POS.east(3);
        h.setBlock(farmPos, net.nexium.essentials.registry.ModBlocks.FARMS.get(FarmKind.SUGAR_CANE));
        FarmBlockEntity farm = h.getBlockEntity(farmPos, FarmBlockEntity.class);
        farm.energy().set(0);
        EnergyStorage machine = ours(h, farmPos);
        h.assertTrue(machine != null && machine.supportsInsertion() && !machine.supportsExtraction(), "a machine takes energy and gives none");
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(machine.extract(100, tx), 0L, "nothing can be drawn from it");
            h.assertValueEqual(machine.insert(300, tx), 300L, "but it takes energy");
            tx.commit();
        }
        h.assertValueEqual(farm.energy().stored(), 300L, "which it keeps");
        h.setBlock(panelPos, ModBlocks.SOLAR_PANEL);
        var panel = h.getBlockEntity(panelPos, net.nexium.energy.SolarPanelBlockEntity.class);
        panel.energy().add(1_000, false);
        EnergyStorage generator = ours(h, panelPos);
        h.assertTrue(generator != null && !generator.supportsInsertion() && generator.supportsExtraction(), "a generator gives energy and takes none");
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(generator.insert(100, tx), 0L, "nothing can be put into it");
            h.assertValueEqual(generator.extract(600, tx), 600L, "600 E come out");
            tx.commit();
        }
        h.assertValueEqual(panel.energy().stored(), 400L, "and 600 NE went");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 40)
    public void theirOwnMoveBetweenTheirStorageAndOursWorksBothWays(GameTestHelper h) {
        BatteryBlockEntity b = battery(h, POS, 10_000);
        SimpleEnergyStorage theirs = new SimpleEnergyStorage(50_000, 50_000, 50_000);
        theirs.amount = 20_000;
        EnergyStorage ours = ours(h, POS);
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(EnergyStorageUtil.move(theirs, ours, 15_000, tx), 15_000L, "15,000 E move from their storage into the Battery");
            tx.commit();
        }
        h.assertValueEqual(b.energy().stored(), 25_000L, "the Battery has them as NE");
        h.assertValueEqual(theirs.amount, 5_000L, "and their storage is that much down");
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(EnergyStorageUtil.move(ours, theirs, 100_000, tx), 25_000L, "all the Battery holds moves on");
            tx.commit();
        }
        h.assertValueEqual(b.energy().stored(), 0L, "emptied");
        h.assertValueEqual(theirs.amount, 30_000L, "into theirs");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 40)
    public void theirMachineIsNexusEnergyToo(GameTestHelper h) {
        SimpleEnergyStorage theirs = theirs(h, POS, 10_000, 600, 400, 0);
        NexusEnergy energy = NexusEnergy.SIDED.find(h.getLevel(), h.absolutePos(POS), null);
        h.assertTrue(energy != null && energy.foreign(), "another mod's storage is Nexus Energy, marked as theirs");
        h.assertTrue(energy.takesIn() && energy.givesOut() && energy.capacity() == 10_000L, "with their size and abilities");
        h.assertValueEqual(energy.insert(1_000, true), 600L, "a look says what it would take: their limit of 600 a go");
        h.assertValueEqual(theirs.amount, 0L, "and changes nothing");
        h.assertValueEqual(energy.insert(1_000, false), 600L, "600 NE go in");
        h.assertValueEqual(theirs.amount, 600L, "as 600 E");
        h.assertValueEqual(energy.stored(), 600L, "and it shows them");
        h.assertValueEqual(energy.extract(1_000, false), 400L, "400 come out, their limit");
        h.assertValueEqual(theirs.amount, 200L, "of the 600");
        // A storage that cannot do either is nothing to connect to
        THEIRS.put(h.absolutePos(POS.east(2)), new SimpleEnergyStorage(1_000, 0, 0));
        h.setBlock(POS.east(2), Blocks.RAW_GOLD_BLOCK);
        h.assertTrue(NexusEnergy.SIDED.find(h.getLevel(), h.absolutePos(POS.east(2)), null) == null, "one that neither takes nor gives is left out");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 60)
    public void aConduitFeedsTheirMachineFromOurBattery(GameTestHelper h) {
        BlockPos conduit = new BlockPos(3, 2, 3);
        h.setBlock(conduit, ModBlocks.CONDUIT_BUNDLE);
        ConduitBundleBlockEntity c = h.getBlockEntity(conduit, ConduitBundleBlockEntity.class);
        c.addConduit(ConduitType.ENERGY, 1);
        BatteryBlockEntity b = battery(h, conduit.west(), 100_000);
        SimpleEnergyStorage theirs = theirs(h, conduit.east(), 8_000, 1_000, 0, 0);
        h.assertTrue(c.connectsTo(ConduitType.ENERGY, net.minecraft.core.Direction.EAST), "the conduit joins their machine");
        for (int i = 0; i < 12; i++) {
            nextTick(h);
            netTick(h, c);
        }
        h.assertValueEqual(theirs.amount, 8_000L, "their machine is filled, a thousand at a time");
        h.assertValueEqual(100_000L - b.energy().stored() - theirs.amount, EnergyNetwork.of(c).stored(),
                "every NE the Battery lost is in their machine or waiting in the conduit");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 60)
    public void aConduitCarriesTheirGeneratorsEnergyToOurBattery(GameTestHelper h) {
        BlockPos conduit = new BlockPos(3, 2, 3);
        h.setBlock(conduit, ModBlocks.CONDUIT_BUNDLE);
        ConduitBundleBlockEntity c = h.getBlockEntity(conduit, ConduitBundleBlockEntity.class);
        c.addConduit(ConduitType.ENERGY, 1);
        BatteryBlockEntity b = battery(h, conduit.west(), 0);
        SimpleEnergyStorage theirs = theirs(h, conduit.east(), 100_000, 0, 1_000, 6_000);
        for (int i = 0; i < 12; i++) {
            nextTick(h);
            netTick(h, c);
        }
        h.assertValueEqual(theirs.amount, 0L, "their generator is emptied, a thousand at a time");
        h.assertValueEqual(b.energy().stored() + EnergyNetwork.of(c).stored(), 6_000L, "all 6,000 are in our Battery or waiting in the conduit");
        h.assertTrue(b.energy().stored() > 0, "the Battery has charge");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 40)
    public void theSettingTurnsTheBridgeOffAndEmptyAirNeverLoops(GameTestHelper h) {
        battery(h, POS, 5_000);
        theirs(h, POS.east(2), 10_000, 100, 100, 100);
        BlockPos air = POS.south(2);
        h.assertTrue(EnergyStorage.SIDED.find(h.getLevel(), h.absolutePos(air), null) == null, "nothing is a storage where there is only air");
        h.assertTrue(NexusEnergy.SIDED.find(h.getLevel(), h.absolutePos(air), null) == null, "and nothing is Nexus Energy there either");
        boolean was = NexusConfig.get().teamRebornEnergy;
        try {
            NexusConfig.get().teamRebornEnergy = false;
            h.assertTrue(ours(h, POS) == null, "with the bridge off our Battery is not one of theirs");
            h.assertTrue(NexusEnergy.SIDED.find(h.getLevel(), h.absolutePos(POS.east(2)), null) == null, "and their machine is not ours");
            h.assertTrue(NexusEnergy.SIDED.find(h.getLevel(), h.absolutePos(POS), null) != null, "our own energy is still our own");
        } finally {
            NexusConfig.get().teamRebornEnergy = was;
        }
        h.assertTrue(ours(h, POS) != null, "turned on again, it is there");
        h.succeed();
    }
}
