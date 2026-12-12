package net.nexium.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nexium.essentials.farm.FarmBlockEntity;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.essentials.farm.FarmMenu;
import net.nexium.essentials.farm.Overclock;
import net.nexium.essentials.ironfarm.IronFarmBlockEntity;
import net.nexium.essentials.ironfarm.IronFarmMenu;
import net.nexium.essentials.registry.ModBlocks;
import net.nexium.essentials.registry.ModComponents;
import net.nexium.essentials.registry.ModItems;
import net.nexium.essentials.xpfarm.XpFarmBlockEntity;
import net.nexium.essentials.xpfarm.XpFarmMenu;

/**
 * Overclock: a farm set to 2x, 4x, 8x, 16x or 32x does that many ticks of work a tick for that many times the energy, so a
 * cycle costs the same at any speed; short of energy it runs as fast as it can pay for; its buffer grows with the
 * setting; and the setting survives saving and the dropped item.
 */
public class OverclockGameTest {
    private static final BlockPos POS = new BlockPos(2, 2, 2);

    private static FarmBlockEntity farm(GameTestHelper h, FarmKind kind) {
        h.setBlock(POS, ModBlocks.FARMS.get(kind));
        return h.getBlockEntity(POS, FarmBlockEntity.class);
    }

    private static void tick(GameTestHelper h, FarmBlockEntity f, int ticks) {
        for (int i = 0; i < ticks; i++) FarmBlockEntity.serverTick(h.getLevel(), f.getBlockPos(), f.getBlockState(), f);
    }

    @GameTest
    public void theLevelsAreOffThenTwoFourEightSixteenAndThirtyTwoTimes(GameTestHelper h) {
        h.assertValueEqual(Overclock.LEVELS, 6, "six settings");
        h.assertValueEqual(Overclock.multiplier(0), 1, "off is normal speed");
        h.assertValueEqual(Overclock.multiplier(1), 2, "2x");
        h.assertValueEqual(Overclock.multiplier(2), 4, "4x");
        h.assertValueEqual(Overclock.multiplier(3), 8, "8x");
        h.assertValueEqual(Overclock.multiplier(4), 16, "16x");
        h.assertValueEqual(Overclock.multiplier(5), 32, "32x");
        h.assertValueEqual(Overclock.clamp(9), 5, "out of range is held at 32x");
        h.assertValueEqual(Overclock.clamp(-2), 0, "and at off");
        h.assertValueEqual(Overclock.next(3), 4, "after 8x comes 16x");
        h.assertValueEqual(Overclock.next(5), 0, "after 32x comes off");
        h.assertValueEqual(Overclock.previous(0), 5, "before off comes 32x");
        long[] draws = {100, 250, 600, 1_400, 3_200, 7_200};
        for (int level = 0; level < Overclock.LEVELS; level++) {
            h.assertValueEqual(Overclock.drawPerTick(100, level), draws[level], "a 100 NE/t machine draws " + draws[level] + " at level " + level);
        }
        h.assertValueEqual(Overclock.energyFor(3, 50, 1), 88L, "a part of an NE is rounded up (87.5 for one tick of work at 8x)");
        h.assertValueEqual(Overclock.energyFor(3, 50, 2), 175L, "once for the lot, so nothing is lost over more ticks");
        h.succeed();
    }

    @GameTest
    public void anOverclockedFarmWorksFasterAndEachStepCostsAQuarterMore(GameTestHelper h) {
        FarmBlockEntity f = farm(h, FarmKind.SUGAR_CANE);
        int perTick = FarmKind.SUGAR_CANE.energyPerTick();
        for (int level = 0; level < Overclock.LEVELS; level++) {
            int mult = Overclock.multiplier(level);
            f.setOverclock(level);
            f.setProgress(0);
            f.energy().set(f.energy().capacity());
            long before = f.energy().stored();
            tick(h, f, 3);
            h.assertValueEqual(f.progress(), 3 * mult, "3 ticks at " + mult + "x");
            h.assertValueEqual(before - f.energy().stored(), 3L * Overclock.drawPerTick(perTick, level), "and " + Overclock.drawPerTick(perTick, level) + " NE a tick at " + mult + "x");
        }
        h.succeed();
    }

    @GameTest
    public void aCycleCostsAQuarterMoreEachStepAndTakesLessTime(GameTestHelper h) {
        FarmKind kind = FarmKind.ZOMBIFIED_PIGLIN;
        int cycle = kind.cycleTicks();
        long perCycle = (long) cycle * kind.energyPerTick();
        for (int level = 0; level < Overclock.LEVELS; level++) {
            int mult = Overclock.multiplier(level);
            FarmBlockEntity f = farm(h, kind);
            f.setOverclock(level);
            f.energy().set(f.energy().capacity());
            long before = f.energy().stored();
            int ticks = (cycle + mult - 1) / mult; // the last tick may carry past the end of the cycle
            if (ticks > 1) {
                tick(h, f, ticks - 1);
                h.assertTrue(f.progress() > 0 && f.progress() < cycle, "not finished one tick early at level " + level);
            }
            tick(h, f, 1);
            h.assertValueEqual(f.progress(), ticks * mult - cycle, "finished after " + ticks + " ticks at level " + level + ", what is past the end counts for the next");
            h.assertValueEqual(before - f.energy().stored(), (long) ticks * Overclock.drawPerTick(kind.energyPerTick(), level), "and paid for the work it did at level " + level);
            if (cycle % mult == 0) h.assertValueEqual(before - f.energy().stored(), perCycle * (4 + level) / 4, "a cycle costs a quarter more for each step, at level " + level);
        }
        h.succeed();
    }

    @GameTest
    public void whatGoesPastTheEndOfACycleCountsTowardsTheNext(GameTestHelper h) {
        FarmBlockEntity f = farm(h, FarmKind.SUGAR_CANE);
        f.setOverclock(3);
        f.energy().set(f.energy().capacity());
        f.setProgress(f.cycleTicks() - 3);
        tick(h, f, 1);
        h.assertValueEqual(f.progress(), 5, "8 ticks of work with 3 to go leaves 5 for the next cycle");
        h.succeed();
    }

    @GameTest
    public void shortOfEnergyItRunsAsFastAsItCanPayFor(GameTestHelper h) {
        FarmBlockEntity f = farm(h, FarmKind.SUGAR_CANE);
        long perTick = FarmKind.SUGAR_CANE.energyPerTick();
        long half = Overclock.energyFor(3, perTick, 1) / 2;
        f.setOverclock(3);
        f.energy().set(Overclock.energyFor(3, perTick, 2) + half);
        tick(h, f, 1);
        h.assertValueEqual(f.progress(), 2, "two and a half ticks' worth of energy pays for 2 ticks of work, not 8");
        h.assertValueEqual(f.energy().stored(), half, "and 2 ticks' worth is used");
        h.assertTrue(!f.isUnpowered(), "it still ran");
        tick(h, f, 1);
        h.assertValueEqual(f.progress(), 2, "half a tick's worth pays for nothing");
        h.assertTrue(f.isUnpowered(), "so it says it has no power");
        h.succeed();
    }

    @GameTest
    public void theBufferGrowsWithTheSettingAndShrinksBack(GameTestHelper h) {
        FarmBlockEntity f = farm(h, FarmKind.SUGAR_CANE);
        long normal = FarmKind.SUGAR_CANE.energyPerTick() * 200L;
        h.assertValueEqual(f.energy().capacity(), normal, "ten seconds of work when off");
        f.setOverclock(1);
        h.assertValueEqual(f.energy().capacity(), normal * 5 / 2, "ten seconds of what it draws at 2x");
        f.setOverclock(3);
        h.assertValueEqual(f.energy().capacity(), Overclock.drawPerTick(FarmKind.SUGAR_CANE.energyPerTick(), 3) * 200L, "and at 8x");
        f.setOverclock(5);
        h.assertValueEqual(f.energy().capacity(), normal * 72, "72 times at 32x");
        h.assertValueEqual(f.energy().insert(normal * 100, false), normal * 72, "and it fills to that");
        f.setOverclock(0);
        h.assertValueEqual(f.energy().capacity(), normal, "back to normal");
        h.assertValueEqual(f.energy().stored(), normal, "what was stored is cut to fit");
        h.succeed();
    }

    @GameTest
    public void theSettingIsSavedAndStaysInTheDroppedItem(GameTestHelper h) {
        FarmBlockEntity f = farm(h, FarmKind.SUGAR_CANE);
        long normal = FarmKind.SUGAR_CANE.energyPerTick() * 200L;
        f.setOverclock(2);
        f.energy().set(normal * 3);
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, h.getLevel().registryAccess());
        f.saveWithFullMetadata(out);
        FarmBlockEntity loaded = new FarmBlockEntity(f.getBlockPos(), f.getBlockState());
        loaded.setLevel(h.getLevel());
        loaded.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, h.getLevel().registryAccess(), out.buildResult()));
        h.assertValueEqual(loaded.overclock(), 2, "the level is saved");
        h.assertValueEqual(loaded.energy().capacity(), normal * 6, "with its bigger buffer");
        h.assertValueEqual(loaded.energy().stored(), normal * 3, "and what it held, which is more than a normal buffer");

        Integer kept = f.collectComponents().get(ModComponents.OVERCLOCK);
        h.assertTrue(kept != null && kept == 2, "the level goes into the item");
        ItemStack item = new ItemStack(ModItems.FARMS.get(FarmKind.SUGAR_CANE));
        item.set(ModComponents.OVERCLOCK, kept);
        h.setBlock(POS.east(), ModBlocks.FARMS.get(FarmKind.SUGAR_CANE));
        FarmBlockEntity placed = h.getBlockEntity(POS.east(), FarmBlockEntity.class);
        placed.applyComponentsFromItemStack(item);
        h.assertValueEqual(placed.overclock(), 2, "and comes back when placed");
        h.assertValueEqual(placed.energy().capacity(), normal * 6, "with the bigger buffer");
        h.setBlock(POS.west(), ModBlocks.FARMS.get(FarmKind.SUGAR_CANE));
        h.assertTrue(h.getBlockEntity(POS.west(), FarmBlockEntity.class).collectComponents().get(ModComponents.OVERCLOCK) == null,
                "a farm that is not overclocked leaves its item plain, so it stacks");
        h.succeed();
    }

    @GameTest
    public void theButtonStepsTheSettingForwardAndBack(GameTestHelper h) {
        FarmBlockEntity f = farm(h, FarmKind.SUGAR_CANE);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        FarmMenu menu = new FarmMenu(1, player.getInventory(), f);
        for (int expected : new int[] {1, 2, 3, 4, 5, 0}) {
            h.assertTrue(menu.clickMenuButton(player, FarmMenu.BTN_OVERCLOCK), "the button works");
            h.assertValueEqual(f.overclock(), expected, "forward to " + expected);
        }
        h.assertTrue(menu.clickMenuButton(player, FarmMenu.BTN_OVERCLOCK_BACK), "the back button works");
        h.assertValueEqual(f.overclock(), 5, "back from off is 32x");
        h.assertValueEqual(menu.overclock(), 5, "and the menu reads it for the screen");
        h.succeed();
    }

    @GameTest
    public void theIronFarmOverclocks(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.IRON_FARM);
        IronFarmBlockEntity f = h.getBlockEntity(POS, IronFarmBlockEntity.class);
        int golem = net.nexium.essentials.config.NexusConfig.get().ironFarmGolemTicks;
        f.setOverclock(2); // 4x
        h.assertValueEqual(f.energy().capacity(), IronFarmBlockEntity.energyPerTick() * 200L * 6, "a 4x buffer (six times the NE/t)");
        f.energy().set(f.energy().capacity());
        long before = f.energy().stored();
        int ticks = (golem + 3) / 4; // 4 ticks of work a tick, so a golem takes this many
        for (int i = 0; i < ticks; i++) IronFarmBlockEntity.serverTick(h.getLevel(), f.getBlockPos(), f.getBlockState(), f);
        int iron = 0;
        for (int i = 0; i < IronFarmBlockEntity.OUTPUT_SLOTS; i++) if (f.getItem(i).is(Items.IRON_INGOT)) iron += f.getItem(i).getCount();
        h.assertTrue(iron >= 3 && iron <= 5, "a golem in a quarter of the time, got " + iron);
        h.assertValueEqual(before - f.energy().stored(), ticks * 6L * IronFarmBlockEntity.energyPerTick(), "for 6x the energy a tick");

        ServerPlayer player = h.makeMockServerPlayerInLevel();
        IronFarmMenu menu = new IronFarmMenu(1, player.getInventory(), f);
        h.assertTrue(menu.clickMenuButton(player, IronFarmMenu.BTN_OVERCLOCK), "its button works");
        h.assertValueEqual(f.overclock(), 3, "2 steps on to 8x");
        h.assertValueEqual(menu.overclock(), 3, "and the screen reads it");
        h.succeed();
    }

    @GameTest
    public void theExperienceFarmOverclocks(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.XP_FARM);
        XpFarmBlockEntity f = h.getBlockEntity(POS, XpFarmBlockEntity.class);
        f.setOverclock(3);
        h.assertValueEqual(f.energy().capacity(), XpFarmBlockEntity.energyPerTick() * 200L * 14, "an 8x buffer (14 times the NE/t)");
        f.energy().set(f.energy().capacity());
        XpFarmBlockEntity.serverTick(h.getLevel(), f.getBlockPos(), f.getBlockState(), f);
        h.assertValueEqual(f.experience(), (long) XpFarmBlockEntity.XP_PER_TICK * 8, "8 ticks of experience in one");
        h.assertValueEqual(f.energy().capacity() - f.energy().stored(), XpFarmBlockEntity.energyPerTick() * 14L, "for 14 ticks of energy");

        ServerPlayer player = h.makeMockServerPlayerInLevel();
        XpFarmMenu menu = new XpFarmMenu(1, player.getInventory(), f);
        f.setOverclock(Overclock.MAX_LEVEL);
        h.assertTrue(menu.clickMenuButton(player, XpFarmMenu.BTN_OVERCLOCK), "its button works");
        h.assertValueEqual(f.overclock(), 0, "32x steps on to off");
        h.assertTrue(menu.clickMenuButton(player, XpFarmMenu.BTN_OVERCLOCK_BACK), "and back");
        h.assertValueEqual(menu.overclock(), 5, "the screen reads 32x");
        h.succeed();
    }

    // ---------------------------------------------------------------- the Freezer

    private static net.nexium.freezer.FreezerBlockEntity freezer(GameTestHelper h) {
        return freezer(h, POS);
    }

    /** A Freezer with a full tank at this spot (a block set again over the same block keeps its block entity, so each one needs a spot of its own). */
    private static net.nexium.freezer.FreezerBlockEntity freezer(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, net.nexium.registry.ModBlocks.FREEZER);
        var f = h.getBlockEntity(pos, net.nexium.freezer.FreezerBlockEntity.class);
        f.setWater(net.nexium.freezer.FreezerBlockEntity.CAPACITY);
        return f;
    }

    private static void tick(GameTestHelper h, net.nexium.freezer.FreezerBlockEntity f, int ticks) {
        for (int i = 0; i < ticks; i++) net.nexium.freezer.FreezerBlockEntity.serverTick(h.getLevel(), f.getBlockPos(), f.getBlockState(), f);
    }

    private static int ice(net.nexium.freezer.FreezerBlockEntity f) {
        int n = 0;
        for (int i = 0; i < f.getContainerSize(); i++) if (f.getItem(i).is(Items.ICE)) n += f.getItem(i).getCount();
        return n;
    }

    @GameTest
    public void packedAndBlueIceTakeHalfAsLongAsTheyDid(GameTestHelper h) {
        h.assertValueEqual(new net.nexium.essentials.config.NexusConfig().freezerPackedIceTicks, 450, "packed ice: 22.5 seconds");
        h.assertValueEqual(new net.nexium.essentials.config.NexusConfig().freezerBlueIceTicks, 900, "blue ice: 45 seconds");
        h.assertValueEqual(new net.nexium.essentials.config.NexusConfig().freezerIceTicks, 100, "ice is as it was");
        // A file written by an older version moves down once, only if it is still on the old numbers
        var old = new net.nexium.essentials.config.NexusConfig();
        old.configVersion = 3;
        old.freezerPackedIceTicks = 900;
        old.freezerBlueIceTicks = 1800;
        net.nexium.essentials.config.NexusConfig.migrate(old, true);
        h.assertValueEqual(old.freezerPackedIceTicks, 450, "an old packed ice time is halved");
        h.assertValueEqual(old.freezerBlueIceTicks, 900, "and an old blue ice time");
        var custom = new net.nexium.essentials.config.NexusConfig();
        custom.configVersion = 3;
        custom.freezerPackedIceTicks = 1000;
        custom.freezerBlueIceTicks = 2000;
        net.nexium.essentials.config.NexusConfig.migrate(custom, true);
        h.assertValueEqual(custom.freezerPackedIceTicks, 1000, "a time the owner chose stays");
        h.assertValueEqual(custom.freezerBlueIceTicks, 2000, "and the other");
        var current = new net.nexium.essentials.config.NexusConfig();
        current.configVersion = 4;
        current.freezerPackedIceTicks = 900;
        net.nexium.essentials.config.NexusConfig.migrate(current, true);
        h.assertValueEqual(current.freezerPackedIceTicks, 900, "a file already on this version is left alone, so 900 can be chosen again");
        h.succeed();
    }

    @GameTest
    public void anOverclockedFreezerWorksFasterOnMoreEnergyAndWater(GameTestHelper h) {
        var f = freezer(h);
        long perTick = net.nexium.freezer.FreezerBlockEntity.energyPerTick();
        f.setOverclock(3); // 8x
        h.assertValueEqual(f.energy().capacity(), perTick * 200 * 14, "an 8x buffer (14 times the NE/t)");
        f.energy().set(f.energy().capacity());
        long before = f.energy().stored();
        long waterBefore = f.water();
        tick(h, f, 12);
        h.assertValueEqual(f.progress(), 96, "12 ticks at 8x");
        h.assertValueEqual(ice(f), 0, "not an ice yet");
        h.assertValueEqual(before - f.energy().stored(), 12L * 14 * perTick, "14x the energy a tick");
        tick(h, f, 1);
        h.assertValueEqual(ice(f), 1, "the thirteenth tick makes it: 100 ticks of work in 13");
        h.assertValueEqual(f.progress(), 4, "and the 4 ticks past the end count towards the next");
        h.assertValueEqual(waterBefore - f.water(), net.nexium.freezer.FreezerMode.ICE.cost() * 104 / 100, "water for 104 ticks of work, paid up to the next ice");
        h.succeed();
    }

    @GameTest
    public void anOverclockedFreezerRunsAsFastAsTheWaterAndEnergyAllow(GameTestHelper h) {
        var f = freezer(h);
        long perTick = net.nexium.freezer.FreezerBlockEntity.energyPerTick();
        f.setOverclock(3);
        f.energy().set(Overclock.energyFor(3, perTick, 2) + Overclock.energyFor(3, perTick, 1) / 2);
        tick(h, f, 1);
        h.assertValueEqual(f.progress(), 2, "two and a half ticks' worth of energy pays for 2 ticks of work");

        var g = freezer(h, POS.east());
        g.setOverclock(3);
        g.energy().set(g.energy().capacity());
        g.setWater(2_500); // 810 droplets a tick of ice
        tick(h, g, 1);
        h.assertValueEqual(g.progress(), 3, "2,500 droplets of water last 3 ticks of work");
        h.assertValueEqual(g.water(), 2_500L - 3 * 810, "and exactly that is used");
        h.succeed();
    }

    @GameTest
    public void theFreezersSettingIsSavedKeptInTheItemAndStepsWithItsButton(GameTestHelper h) {
        var f = freezer(h);
        long normal = net.nexium.freezer.FreezerBlockEntity.energyPerTick() * 200L;
        f.setOverclock(2);
        f.energy().set(normal * 3);
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, h.getLevel().registryAccess());
        f.saveWithFullMetadata(out);
        var loaded = new net.nexium.freezer.FreezerBlockEntity(f.getBlockPos(), f.getBlockState());
        loaded.setLevel(h.getLevel());
        loaded.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, h.getLevel().registryAccess(), out.buildResult()));
        h.assertValueEqual(loaded.overclock(), 2, "the level is saved");
        h.assertValueEqual(loaded.energy().stored(), normal * 3, "with the energy it held, more than a normal buffer");

        Integer kept = f.collectComponents().get(ModComponents.OVERCLOCK);
        h.assertTrue(kept != null && kept == 2, "the level goes into the item");
        h.assertTrue(freezer(h, POS.west()).collectComponents().get(ModComponents.OVERCLOCK) == null, "a Freezer that is not overclocked leaves its item plain");

        var g = freezer(h, POS.east());
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        var menu = new net.nexium.freezer.FreezerMenu(1, player.getInventory(), g);
        h.assertTrue(menu.clickMenuButton(player, net.nexium.freezer.FreezerMenu.BTN_OVERCLOCK), "its button works");
        h.assertValueEqual(g.overclock(), 1, "forward to 2x");
        h.assertTrue(menu.clickMenuButton(player, net.nexium.freezer.FreezerMenu.BTN_OVERCLOCK_BACK), "and back");
        h.assertTrue(menu.clickMenuButton(player, net.nexium.freezer.FreezerMenu.BTN_OVERCLOCK_BACK), "back past off");
        h.assertValueEqual(menu.overclock(), 5, "to 32x, which the screen reads");
        h.succeed();
    }

    // ---------------------------------------------------------------- conduits reach them from any face

    /** The machines conduits pull the output of, each with an item in its first output slot. */
    private static net.minecraft.world.WorldlyContainer machine(GameTestHelper h, int which, BlockPos pos) {
        switch (which) {
            case 0 -> h.setBlock(pos, ModBlocks.FARMS.get(FarmKind.SUGAR_CANE));
            case 1 -> h.setBlock(pos, ModBlocks.IRON_FARM);
            default -> h.setBlock(pos, net.nexium.registry.ModBlocks.FREEZER);
        }
        var machine = (net.minecraft.world.WorldlyContainer) h.getBlockEntity(pos, net.minecraft.world.level.block.entity.BlockEntity.class);
        machine.setItem(0, new ItemStack(Items.COBBLESTONE, 8));
        return machine;
    }

    @GameTest
    public void everyFaceOfAFarmTheIronFarmAndTheFreezerGivesItsOutputAndTakesNothing(GameTestHelper h) {
        for (int which = 0; which < 3; which++) {
            BlockPos pos = new BlockPos(1 + which * 2, 1, 2);
            var machine = machine(h, which, pos);
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                var storage = net.fabricmc.fabric.api.transfer.v1.item.ItemStorage.SIDED.find(h.getLevel(), h.absolutePos(pos), side);
                h.assertTrue(storage != null, "machine " + which + " has item storage on " + side);
                try (var t = net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.openOuter()) {
                    long taken = storage.extract(net.fabricmc.fabric.api.transfer.v1.item.ItemVariant.of(Items.COBBLESTONE), 64, t);
                    h.assertValueEqual(taken, 8L, "machine " + which + " gives its output on " + side);
                }
                try (var t = net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.openOuter()) {
                    long put = storage.insert(net.fabricmc.fabric.api.transfer.v1.item.ItemVariant.of(Items.COBBLESTONE), 64, t);
                    h.assertValueEqual(put, 0L, "machine " + which + " takes nothing on " + side);
                }
            }
            // Hoppers use the container itself, and are as before: the bottom only
            h.assertValueEqual(machine.getSlotsForFace(net.minecraft.core.Direction.UP).length, 0, "a hopper above gets nothing from machine " + which);
            h.assertValueEqual(machine.getSlotsForFace(net.minecraft.core.Direction.EAST).length, 0, "nor one at the side");
            h.assertTrue(machine.getSlotsForFace(net.minecraft.core.Direction.DOWN).length > 0, "a hopper below still takes the output of machine " + which);
        }
        h.succeed();
    }

    @GameTest(maxTicks = 200)
    public void aConduitOnTheSideOfEachMachinePullsItsOutput(GameTestHelper h) {
        BlockPos[] chests = new BlockPos[3];
        for (int which = 0; which < 3; which++) {
            BlockPos pos = new BlockPos(1, 1, 1 + which * 2), conduit = pos.east(), chest = conduit.east();
            machine(h, which, pos);
            h.setBlock(chest, net.minecraft.world.level.block.Blocks.CHEST);
            h.setBlock(conduit, net.nexium.registry.ModBlocks.CONDUIT_BUNDLE);
            var bundle = h.getBlockEntity(conduit, net.nexium.conduit.ConduitBundleBlockEntity.class);
            bundle.addConduit(net.nexium.conduit.ConduitType.ITEM, 1);
            // The side facing the machine takes from it; the side facing the chest (insert, as it starts) fills it
            bundle.config(net.nexium.conduit.ConduitType.ITEM, net.minecraft.core.Direction.WEST).mode = net.nexium.conduit.SideConfig.Mode.EXTRACT;
            bundle.changed();
            chests[which] = chest;
        }
        h.succeedWhen(() -> {
            for (int which = 0; which < 3; which++) {
                h.assertValueEqual(h.getBlockEntity(chests[which], net.minecraft.world.level.block.entity.ChestBlockEntity.class).countItem(Items.COBBLESTONE), 8,
                        "machine " + which + "'s output reached the chest through a side conduit");
            }
        });
    }

    // ---------------------------------------------------------------- the item a broken machine drops

    /**
     * Breaking a machine in survival goes through its loot table, which has to list the components it keeps: the item the dropped machine
     * is placed from has to carry its overclock and its Off switch, or a farm set to 32x comes back at normal speed.
     */
    private static void dropKeeps(GameTestHelper h, StringBuilder lost, net.minecraft.world.level.block.entity.BlockEntity machine, net.minecraft.world.item.Item item,
                                  String name, boolean overclocked) {
        ItemStack dropped = ItemStack.EMPTY;
        for (ItemStack drop : net.minecraft.world.level.block.Block.getDrops(machine.getBlockState(), h.getLevel(), machine.getBlockPos(), machine)) {
            if (drop.is(item)) dropped = drop;
        }
        if (dropped.isEmpty()) {
            lost.append(name).append(" drops nothing; ");
            return;
        }
        if (overclocked && !Integer.valueOf(3).equals(dropped.get(ModComponents.OVERCLOCK))) lost.append(name).append(" loses its overclock; ");
        if (dropped.get(ModComponents.MACHINE_OFF) == null) lost.append(name).append(" loses its Off switch; ");
    }

    @GameTest
    public void everyMachineKeepsItsOverclockAndItsSwitchWhenItIsBroken(GameTestHelper h) {
        StringBuilder lost = new StringBuilder();
        for (FarmKind kind : FarmKind.values()) {
            FarmBlockEntity f = farm(h, kind);
            f.setOverclock(3);
            f.setOff(true);
            dropKeeps(h, lost, f, ModItems.FARMS.get(kind), kind.id(), true);
        }
        h.setBlock(POS, ModBlocks.IRON_FARM);
        IronFarmBlockEntity iron = h.getBlockEntity(POS, IronFarmBlockEntity.class);
        iron.setOverclock(3);
        iron.setOff(true);
        dropKeeps(h, lost, iron, ModItems.IRON_FARM, "iron_farm", true);
        h.setBlock(POS, ModBlocks.XP_FARM);
        XpFarmBlockEntity xp = h.getBlockEntity(POS, XpFarmBlockEntity.class);
        xp.setOverclock(3);
        xp.setOff(true);
        dropKeeps(h, lost, xp, ModItems.XP_FARM, "xp_farm", true);
        var freezer = freezer(h);
        freezer.setOverclock(3);
        freezer.setOff(true);
        dropKeeps(h, lost, freezer, net.nexium.registry.ModBlocks.FREEZER.asItem(), "freezer", true);
        h.setBlock(POS, net.nexium.registry.ModBlocks.NEXUS_FURNACE);
        var furnace = h.getBlockEntity(POS, net.nexium.energy.NexusFurnaceBlockEntity.class);
        furnace.setOff(true);
        dropKeeps(h, lost, furnace, net.nexium.registry.ModBlocks.NEXUS_FURNACE.asItem(), "nexus_furnace", false);
        h.setBlock(POS, net.nexium.registry.ModBlocks.CHARGING_STATION);
        var charger = h.getBlockEntity(POS, net.nexium.energy.ChargingStationBlockEntity.class);
        charger.setOff(true);
        dropKeeps(h, lost, charger, net.nexium.registry.ModBlocks.CHARGING_STATION.asItem(), "charging_station", false);
        h.assertTrue(lost.isEmpty(), "a broken machine keeps what it was set to: " + lost);
        h.succeed();
    }
}
