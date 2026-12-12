package net.nexium.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nexium.energy.MachineEnergy;
import net.nexium.essentials.farm.FarmBlockEntity;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.essentials.farm.FarmMenu;
import net.nexium.essentials.farm.FarmOutputs;
import net.nexium.essentials.registry.ModBlocks;
import net.nexium.essentials.registry.ModComponents;
import net.nexium.essentials.registry.ModItems;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/**
 * The Outputs menu of the farms that make more than one thing: what each lists, what the Generator and the Tree Farm make for each pick
 * and what they cost, what the other farms keep, and that the picks are saved, kept in the item and carried by the menu.
 */
public class FarmOutputsGameTest {
    private static final BlockPos FARM = new BlockPos(4, 2, 4);

    private static FarmBlockEntity farm(GameTestHelper h, FarmKind kind) {
        h.setBlock(FARM, ModBlocks.FARMS.get(kind));
        return h.getBlockEntity(FARM, FarmBlockEntity.class);
    }

    private static int output(FarmKind kind, String id) {
        for (int i = 0; i < kind.outputs().size(); i++) if (kind.outputs().get(i).id().equals(id)) return i;
        throw new IllegalArgumentException(kind + " has no output " + id);
    }

    /** The picks that are these outputs, as a mask. */
    private static int bits(FarmKind kind, String... ids) {
        int mask = 0;
        for (String id : ids) mask |= 1 << output(kind, id);
        return mask;
    }

    private static int count(FarmBlockEntity farm, Item item) {
        int n = 0;
        for (int i = 0; i < FarmBlockEntity.OUTPUT_SLOTS; i++) if (farm.getItem(i).is(item)) n += farm.getItem(i).getCount();
        return n;
    }

    private static void empty(FarmBlockEntity farm) {
        for (int i = 0; i < FarmBlockEntity.OUTPUT_SLOTS; i++) farm.setItem(i, ItemStack.EMPTY);
    }

    private static void cycles(GameTestHelper h, FarmBlockEntity farm, int n) {
        for (int i = 0; i < n; i++) farm.cycle(h.getLevel(), farm.kind(), h.getLevel().getRandom());
    }

    private static void tick(GameTestHelper h, FarmBlockEntity farm, int ticks) {
        for (int i = 0; i < ticks; i++) FarmBlockEntity.serverTick(h.getLevel(), farm.getBlockPos(), farm.getBlockState(), farm);
    }

    // ---------------------------------------------------------------- what is listed

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void everyFarmThatMakesSeveralThingsListsThemExceptTheBarterFarm(GameTestHelper h) {
        Set<FarmKind> several = EnumSet.of(FarmKind.ZOMBIFIED_PIGLIN, FarmKind.WITHER_SKELETON, FarmKind.WITCH, FarmKind.MONSTER, FarmKind.NETHER_MOB,
                FarmKind.OCEAN, FarmKind.LIVESTOCK, FarmKind.CROP, FarmKind.GOURD, FarmKind.GENERATOR, FarmKind.BEE, FarmKind.MOSS,
                FarmKind.FROGLIGHT, FarmKind.TREE, FarmKind.GEM);
        for (FarmKind kind : FarmKind.values()) {
            h.assertTrue(kind.hasOutputs() == several.contains(kind), kind + (several.contains(kind) ? " has an Outputs menu" : " has none"));
            if (!kind.hasOutputs()) continue;
            h.assertTrue(kind.outputs().size() >= 2 && kind.outputs().size() <= FarmOutputs.MAX_ENTRIES, kind + " lists 2 to 15 outputs");
            Set<String> ids = new HashSet<>();
            for (FarmOutputs.Entry e : kind.outputs()) h.assertTrue(ids.add(e.id()), kind + " lists " + e.id() + " once");
            h.assertTrue(kind.byPick() == (kind == FarmKind.GENERATOR || kind == FarmKind.TREE), kind + (kind.byPick() ? " makes what is picked" : " keeps what is picked"));
            if (kind.byPick()) for (FarmOutputs.Entry e : kind.outputs()) h.assertTrue(e.count() > 0, kind + " makes some " + e.id() + " a cycle");
        }
        h.assertTrue(!FarmKind.PIGLIN_BARTER.hasOutputs(), "the Piglin Barter Farm has none");
        h.assertValueEqual(FarmKind.GENERATOR.outputs().size(), 8, "the Generator makes eight things, dirt among them");
        h.assertValueEqual(FarmKind.MONSTER.outputs().size(), 12, "the Monster Farm lists twelve");
        h.assertTrue(FarmKind.MONSTER.outputs().getLast().gear() && FarmKind.OCEAN.outputs().getLast().gear(), "the Monster and Ocean Farms end with their worn gear");
        h.assertTrue(FarmOutputs.gearIndex(FarmKind.CROP) < 0 && FarmOutputs.gearIndex(FarmKind.MONSTER) == 11, "and only they have it");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void aNewFarmStartsOnItsDefault(GameTestHelper h) {
        h.assertValueEqual(farm(h, FarmKind.GENERATOR).picked(), 1, "a new Generator makes cobblestone, as it always did");
        h.assertValueEqual(farm(h, FarmKind.TREE).picked(), 1, "a new Tree Farm makes oak");
        FarmBlockEntity crop = farm(h, FarmKind.CROP);
        h.assertValueEqual(crop.picked(), FarmKind.CROP.allPicked(), "the others keep everything");
        h.assertValueEqual(FarmKind.CROP.allPicked(), 63, "six crops");
        h.assertTrue(crop.isPicked(0) && crop.isPicked(5) && !crop.isPicked(6) && !crop.isPicked(-1), "the picks are by place");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void dropsAreMatchedToTheirEntries(GameTestHelper h) {
        h.assertValueEqual(FarmOutputs.entryOf(FarmKind.OCEAN, new ItemStack(Items.SALMON)), output(FarmKind.OCEAN, "fish"), "every fish is the Fish entry");
        h.assertValueEqual(FarmOutputs.entryOf(FarmKind.OCEAN, new ItemStack(Items.PUFFERFISH)), output(FarmKind.OCEAN, "fish"), "pufferfish too");
        h.assertValueEqual(FarmOutputs.entryOf(FarmKind.LIVESTOCK, new ItemStack(Items.WOOL.pick(net.minecraft.world.item.DyeColor.BLUE))), output(FarmKind.LIVESTOCK, "wool"), "wool of any colour");
        h.assertValueEqual(FarmOutputs.entryOf(FarmKind.MOSS, new ItemStack(Items.FLOWERING_AZALEA)), output(FarmKind.MOSS, "azalea"), "both azaleas");
        h.assertValueEqual(FarmOutputs.entryOf(FarmKind.TREE, new ItemStack(Items.CHORUS_FLOWER)), output(FarmKind.TREE, "chorus"), "the chorus flower is chorus");
        h.assertValueEqual(FarmOutputs.entryOf(FarmKind.MONSTER, new ItemStack(Items.ARROW)), output(FarmKind.MONSTER, "arrow"), "an arrow");
        for (FarmKind kind : FarmKind.values()) {
            h.assertValueEqual(FarmOutputs.entryOf(kind, new ItemStack(Items.DIAMOND_BLOCK)), -1, kind + " has no entry for what it never makes");
        }
        h.assertValueEqual(FarmOutputs.entryOf(FarmKind.MONSTER, new ItemStack(Items.IRON_CHESTPLATE)), -1, "gear is not matched by what it is");
        h.succeed();
    }

    // ---------------------------------------------------------------- the Generator and the Tree Farm make what is picked

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void theGeneratorMakesEveryPickEveryCycleAndDirtToo(GameTestHelper h) {
        FarmBlockEntity gen = farm(h, FarmKind.GENERATOR);
        gen.setPicked(bits(FarmKind.GENERATOR, "cobblestone", "clay", "dirt", "obsidian"));
        cycles(h, gen, 3);
        h.assertValueEqual(count(gen, Items.COBBLESTONE), 24, "8 cobblestone a cycle");
        h.assertValueEqual(count(gen, Items.CLAY), 12, "4 clay a cycle");
        h.assertValueEqual(count(gen, Items.DIRT), 24, "8 dirt a cycle");
        h.assertValueEqual(count(gen, Items.OBSIDIAN), 3, "1 obsidian a cycle");
        h.assertValueEqual(count(gen, Items.STONE) + count(gen, Items.GRAVEL) + count(gen, Items.SAND) + count(gen, Items.BASALT), 0, "and nothing that was not picked");
        gen.setPicked(FarmKind.GENERATOR.allPicked());
        empty(gen);
        cycles(h, gen, 1);
        h.assertValueEqual(count(gen, Items.STONE), 8, "all of them: stone");
        h.assertValueEqual(count(gen, Items.GRAVEL), 8, "gravel");
        h.assertValueEqual(count(gen, Items.SAND), 8, "sand");
        h.assertValueEqual(count(gen, Items.BASALT), 2, "basalt");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void theTreeFarmMakesTheLogsOfEveryTreePicked(GameTestHelper h) {
        FarmBlockEntity trees = farm(h, FarmKind.TREE);
        trees.setPicked(bits(FarmKind.TREE, "oak_log", "cherry_log", "warped_stem", "chorus"));
        cycles(h, trees, 2);
        h.assertValueEqual(count(trees, Items.OAK_LOG), 16, "8 oak logs a cycle");
        h.assertValueEqual(count(trees, Items.CHERRY_LOG), 16, "8 cherry logs");
        h.assertValueEqual(count(trees, Items.WARPED_STEM), 16, "8 warped stems");
        h.assertValueEqual(count(trees, Items.CHORUS_FRUIT), 8, "4 chorus fruit");
        h.assertValueEqual(count(trees, Items.SPRUCE_LOG) + count(trees, Items.CRIMSON_STEM), 0, "and no tree that was not picked");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void eachPickCostsItsOwnPowerAndObsidianTwoPicks(GameTestHelper h) {
        int multiplier = MachineEnergy.multiplier();
        FarmBlockEntity gen = farm(h, FarmKind.GENERATOR);
        h.assertValueEqual(gen.energyPerTick(), 10 * multiplier, "one pick costs the base 10 NE a tick, times the machine multiplier");
        gen.setPicked(bits(FarmKind.GENERATOR, "cobblestone", "stone", "gravel"));
        h.assertValueEqual(gen.energyPerTick(), 30 * multiplier, "three picks cost three times that");
        gen.setPicked(bits(FarmKind.GENERATOR, "obsidian"));
        h.assertValueEqual(gen.energyPerTick(), 20 * multiplier, "obsidian counts as two picks");
        gen.setPicked(FarmKind.GENERATOR.allPicked());
        h.assertValueEqual(gen.energyPerTick(), 90 * multiplier, "all eight: seven picks and obsidian's two");
        h.assertValueEqual(gen.energy().capacity(), 90L * multiplier * FarmBlockEntity.ENERGY_TICKS, "the buffer holds ten seconds of that");
        gen.setOverclock(2);
        h.assertValueEqual(gen.energy().capacity(), 90L * multiplier * FarmBlockEntity.ENERGY_TICKS * 6, "and six times that at x4 (each step costs a quarter more)");
        gen.setOverclock(0);
        gen.setPicked(1);
        h.assertValueEqual(gen.energy().capacity(), 10L * multiplier * FarmBlockEntity.ENERGY_TICKS, "back to one pick, the buffer shrinks");
        FarmBlockEntity trees = farm(h, FarmKind.TREE);
        trees.setPicked(FarmKind.TREE.allPicked());
        h.assertValueEqual(trees.energyPerTick(), 130 * multiplier, "the Tree Farm with its thirteen picks");
        h.assertValueEqual(FarmKind.TREE.energyPerTick(), 10 * multiplier, "the kind's own cost is that of one pick");
        h.assertValueEqual(FarmKind.TREE.energyPerTick(0b11), 20 * multiplier, "and of two picks");
        // The others keep what they make and cost the same whatever they keep
        FarmBlockEntity monster = farm(h, FarmKind.MONSTER);
        monster.setPicked(1);
        h.assertValueEqual(monster.energyPerTick(), 20 * multiplier, "a Monster Farm costs what it always did");
        monster.setPicked(FarmKind.MONSTER.allPicked());
        h.assertValueEqual(monster.energyPerTick(), 20 * multiplier, "whatever is picked");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void aGeneratorPaysForEachPickWhileItWorks(GameTestHelper h) {
        FarmBlockEntity gen = farm(h, FarmKind.GENERATOR);
        gen.setPicked(bits(FarmKind.GENERATOR, "cobblestone", "obsidian"));
        long perTick = gen.energyPerTick();
        gen.energy().set(perTick * 100);
        tick(h, gen, 40);
        h.assertValueEqual(gen.energy().stored(), perTick * 60, "40 ticks of work cost 40 ticks of three picks' power");
        h.assertValueEqual(gen.progress(), 40, "and 40 ticks of progress");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void withNothingPickedAFarmIdlesAndUsesNoPower(GameTestHelper h) {
        FarmBlockEntity gen = farm(h, FarmKind.GENERATOR);
        gen.setPicked(0);
        long full = gen.energy().capacity();
        gen.energy().set(full);
        tick(h, gen, 100);
        h.assertValueEqual(gen.energy().stored(), full, "no power used");
        h.assertValueEqual(gen.progress(), 0, "no progress");
        h.assertTrue(gen.isNothingPicked() && !gen.isUnpowered(), "it says nothing is picked");
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        h.assertTrue(new FarmMenu(1, player.getInventory(), gen).nothingPicked(), "and so does its menu");
        gen.energy().set(0);
        tick(h, gen, 5);
        h.assertTrue(gen.isNothingPicked() && !gen.isUnpowered(), "without power too: that is the thing it waits for");
        gen.setPicked(1);
        gen.energy().set(gen.energyPerTick() * 10L);
        tick(h, gen, 10);
        h.assertValueEqual(gen.progress(), 10, "pick one and it works again");
        h.assertTrue(!gen.isNothingPicked(), "and is not idle");
        // A farm that keeps what it makes idles the same way
        FarmBlockEntity crop = farm(h, FarmKind.CROP);
        crop.setPicked(0);
        crop.energy().set(crop.energy().capacity());
        tick(h, crop, 20);
        h.assertTrue(crop.energy().stored() == crop.energy().capacity() && crop.progress() == 0 && crop.isNothingPicked(), "the Crop Farm too");
        h.succeed();
    }

    // ---------------------------------------------------------------- the other farms keep what is picked

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void aFarmThatKeepsWhatIsPickedThrowsTheRestAway(GameTestHelper h) {
        FarmBlockEntity crop = farm(h, FarmKind.CROP);
        crop.setPicked(bits(FarmKind.CROP, "wheat", "carrot"));
        cycles(h, crop, 4);
        h.assertValueEqual(count(crop, Items.WHEAT), 12, "the wheat is kept");
        h.assertValueEqual(count(crop, Items.CARROT), 12, "and the carrots");
        h.assertValueEqual(count(crop, Items.POTATO) + count(crop, Items.BEETROOT) + count(crop, Items.WHEAT_SEEDS) + count(crop, Items.BEETROOT_SEEDS), 0,
                "the rest is thrown away");
        h.assertValueEqual(crop.overflow(), 0, "which is not the same as being lost for want of room");
        h.assertValueEqual(crop.energyPerTick(), FarmKind.CROP.energyPerTick(), "and the power use is the same");
        crop.setPicked(FarmKind.CROP.allPicked());
        empty(crop);
        cycles(h, crop, 1);
        h.assertValueEqual(count(crop, Items.POTATO), 3, "everything picked again: the potatoes are back");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 100)
    public void aMobFarmKeepsOnlyTheDropsPicked(GameTestHelper h) {
        FarmBlockEntity monster = farm(h, FarmKind.MONSTER);
        monster.setPicked(bits(FarmKind.MONSTER, "rotten_flesh", "bone"));
        cycles(h, monster, 300);
        int flesh = 0, bone = 0, other = 0;
        for (int i = 0; i < FarmBlockEntity.OUTPUT_SLOTS; i++) {
            ItemStack s = monster.getItem(i);
            if (s.isEmpty()) continue;
            if (s.is(Items.ROTTEN_FLESH)) flesh += s.getCount();
            else if (s.is(Items.BONE)) bone += s.getCount();
            else other++;
        }
        h.assertTrue(flesh > 0 && bone > 0, "flesh and bones are kept");
        h.assertValueEqual(other, 0, "and nothing else: no arrows, string, gunpowder or gear");
        monster.setPicked(FarmKind.MONSTER.allPicked());
        empty(monster);
        cycles(h, monster, 300);
        h.assertTrue(count(monster, Items.ARROW) > 0 && count(monster, Items.STRING) > 0 && count(monster, Items.GUNPOWDER) > 0, "with everything picked the rest is back");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 100)
    public void wornGearIsItsOwnEntry(GameTestHelper h) {
        FarmBlockEntity monster = farm(h, FarmKind.MONSTER);
        monster.setPicked(bits(FarmKind.MONSTER, "gear"));
        cycles(h, monster, 600);
        // What belongs to no other entry is what the mobs wore: the gear
        StringBuilder listed = new StringBuilder();
        int gear = 0, plain = 0;
        for (int i = 0; i < FarmBlockEntity.OUTPUT_SLOTS; i++) {
            ItemStack s = monster.getItem(i);
            if (s.isEmpty()) continue;
            if (FarmOutputs.entryOf(FarmKind.MONSTER, s) < 0) gear++;
            else {
                plain++;
                listed.append(s.getItem()).append(' ');
            }
        }
        h.assertTrue(gear > 0, "the worn gear is kept: bows, swords, armour");
        h.assertTrue(plain == 0, "and only that, but also kept: " + listed);
        monster.setPicked(FarmKind.MONSTER.allPicked() & ~(1 << output(FarmKind.MONSTER, "gear")));
        empty(monster);
        cycles(h, monster, 600);
        StringBuilder unlisted = new StringBuilder();
        for (int i = 0; i < FarmBlockEntity.OUTPUT_SLOTS; i++) {
            ItemStack s = monster.getItem(i);
            if (!s.isEmpty() && FarmOutputs.entryOf(FarmKind.MONSTER, s) < 0) unlisted.append(s.getItem()).append(' ');
        }
        h.assertTrue(unlisted.isEmpty(), "with the gear dropped from the picks, none is kept: " + unlisted);
        h.succeed();
    }

    // ---------------------------------------------------------------- saving

    private static FarmBlockEntity reloaded(GameTestHelper h, FarmBlockEntity farm, java.util.function.Consumer<net.minecraft.world.level.storage.ValueOutput> edit) {
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, h.getLevel().registryAccess());
        farm.saveWithFullMetadata(out);
        edit.accept(out);
        FarmBlockEntity loaded = new FarmBlockEntity(farm.getBlockPos(), farm.getBlockState());
        loaded.setLevel(h.getLevel());
        loaded.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,
                h.getLevel().registryAccess(), out.buildResult()));
        return loaded;
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void thePicksAreSavedAndKeptInTheItem(GameTestHelper h) {
        int multiplier = MachineEnergy.multiplier();
        FarmBlockEntity gen = farm(h, FarmKind.GENERATOR);
        int picks = bits(FarmKind.GENERATOR, "stone", "dirt", "obsidian");
        gen.setPicked(picks);
        FarmBlockEntity loaded = reloaded(h, gen, out -> {});
        h.assertValueEqual(loaded.picked(), picks, "the picks are saved with the farm");
        h.assertValueEqual(loaded.energy().capacity(), 40L * multiplier * FarmBlockEntity.ENERGY_TICKS, "and the buffer is the size they need");
        FarmBlockEntity none = farm(h, FarmKind.CROP);
        none.setPicked(0);
        h.assertValueEqual(reloaded(h, none, out -> {}).picked(), 0, "nothing picked is saved too, not read as the default");

        Integer kept = gen.collectComponents().get(ModComponents.FARM_OUTPUTS);
        h.assertTrue(kept != null && kept == picks, "the picks go into the item");
        ItemStack item = new ItemStack(ModItems.FARMS.get(FarmKind.GENERATOR));
        item.set(ModComponents.FARM_OUTPUTS, kept);
        h.setBlock(FARM.east(), ModBlocks.FARMS.get(FarmKind.GENERATOR));
        FarmBlockEntity placed = h.getBlockEntity(FARM.east(), FarmBlockEntity.class);
        placed.applyComponentsFromItemStack(item);
        h.assertValueEqual(placed.picked(), picks, "and come back when it is placed");
        h.assertValueEqual(placed.energy().capacity(), 40L * multiplier * FarmBlockEntity.ENERGY_TICKS, "with the buffer they need");
        h.setBlock(FARM.west(), ModBlocks.FARMS.get(FarmKind.GENERATOR));
        h.assertTrue(h.getBlockEntity(FARM.west(), FarmBlockEntity.class).collectComponents().get(ModComponents.FARM_OUTPUTS) == null,
                "a farm on its default leaves its item plain, so it stacks");
        h.setBlock(FARM.west(), ModBlocks.FARMS.get(FarmKind.MOSS));
        FarmBlockEntity moss = h.getBlockEntity(FARM.west(), FarmBlockEntity.class);
        h.assertTrue(moss.collectComponents().get(ModComponents.FARM_OUTPUTS) == null, "so does one that keeps everything");
        moss.setPicked(0);
        Integer nothing = moss.collectComponents().get(ModComponents.FARM_OUTPUTS);
        h.assertTrue(nothing != null && nothing == 0, "and one with nothing picked remembers that");
        h.succeed();
    }

    /** Breaking a farm in survival goes through its loot table, which has to list the picks among the components it copies. */
    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void everyFarmKeepsItsPicksWhenItIsBroken(GameTestHelper h) {
        for (FarmKind kind : FarmKind.values()) {
            if (!kind.hasOutputs()) continue;
            FarmBlockEntity farm = farm(h, kind);
            // Picks that are not the ones a new farm starts with
            int picks = kind.byPick() ? 1 << (kind.outputs().size() - 1) : kind.allPicked() & ~1;
            farm.setPicked(picks);
            ItemStack dropped = ItemStack.EMPTY;
            for (ItemStack drop : net.minecraft.world.level.block.Block.getDrops(farm.getBlockState(), h.getLevel(), farm.getBlockPos(), farm)) {
                if (drop.is(ModItems.FARMS.get(kind))) dropped = drop;
            }
            h.assertTrue(!dropped.isEmpty(), kind + " drops itself when broken");
            Integer kept = dropped.get(ModComponents.FARM_OUTPUTS);
            h.assertTrue(kept != null && kept == picks, kind + " keeps its picks in the item it drops, not " + kept);
            h.setBlock(FARM.east(), ModBlocks.FARMS.get(kind));
            FarmBlockEntity placed = h.getBlockEntity(FARM.east(), FarmBlockEntity.class);
            placed.applyComponentsFromItemStack(dropped);
            h.assertValueEqual(placed.picked(), picks, kind + " has them again when it is placed");
        }
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void anOlderFarmsModeBecomesItsOnePick(GameTestHelper h) {
        FarmBlockEntity gen = farm(h, FarmKind.GENERATOR);
        FarmBlockEntity obsidian = reloaded(h, gen, out -> out.putInt("mode", 6));
        h.assertValueEqual(obsidian.picked(), 1 << 6, "a Generator saved on its seventh mode is on obsidian");
        h.assertValueEqual(obsidian.energyPerTick(), 20 * MachineEnergy.multiplier(), "which costs its two picks");
        FarmBlockEntity trees = farm(h, FarmKind.TREE);
        h.assertValueEqual(reloaded(h, trees, out -> out.putInt("mode", 7)).picked(), 1 << 7, "a Tree Farm saved on its eighth mode is on cherry");
        h.assertValueEqual(reloaded(h, trees, out -> out.putInt("mode", 40)).picked(), 1 << Math.floorMod(40, 13), "a mode that is out of range wraps as it used to");
        h.assertValueEqual(reloaded(h, gen, out -> { out.putInt("mode", 3); out.putInt("outputs", 5); }).picked(), 5, "the new picks win over an old mode");
        FarmBlockEntity crop = farm(h, FarmKind.CROP);
        h.assertValueEqual(reloaded(h, crop, out -> out.putInt("mode", 3)).picked(), FarmKind.CROP.allPicked(), "a farm that keeps what it makes ignores a mode");

        ItemStack item = new ItemStack(ModItems.FARMS.get(FarmKind.GENERATOR));
        item.set(ModComponents.FARM_MODE, 7);
        h.setBlock(FARM.east(), ModBlocks.FARMS.get(FarmKind.GENERATOR));
        FarmBlockEntity placed = h.getBlockEntity(FARM.east(), FarmBlockEntity.class);
        placed.applyComponentsFromItemStack(item);
        h.assertValueEqual(placed.picked(), 1 << 7, "an old Generator item on its eighth mode is placed on dirt");
        h.succeed();
    }

    // ---------------------------------------------------------------- the menu

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void theMenuButtonsPickAndDropOutputs(GameTestHelper h) {
        FarmBlockEntity gen = farm(h, FarmKind.GENERATOR);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        FarmMenu menu = new FarmMenu(1, player.getInventory(), gen);
        h.assertTrue(menu.isPicked(0) && !menu.isPicked(7) && menu.pickedCount() == 1, "the menu starts on cobblestone");
        h.assertTrue(menu.clickMenuButton(player, FarmMenu.BTN_PICK + 7), "a click picks dirt");
        h.assertTrue(gen.isPicked(7) && menu.isPicked(7) && menu.pickedCount() == 2, "the farm and the menu both have it");
        h.assertValueEqual(menu.shownEnergyPerTick(), 20 * MachineEnergy.shownMultiplier(), "and the menu says what two picks cost");
        h.assertTrue(menu.clickMenuButton(player, FarmMenu.BTN_PICK + 7) && !gen.isPicked(7), "another click drops it");
        h.assertTrue(menu.clickMenuButton(player, FarmMenu.BTN_PICK_ALL) && gen.picked() == 255, "All picks every one");
        h.assertTrue(menu.clickMenuButton(player, FarmMenu.BTN_PICK_NONE) && gen.picked() == 0, "None drops every one");
        h.assertTrue(!menu.clickMenuButton(player, FarmMenu.BTN_PICK + 8) && gen.picked() == 0, "there is no ninth output to click");
        h.assertTrue(!menu.clickMenuButton(player, FarmMenu.BTN_PICK - 1), "and no button before the first");
        FarmBlockEntity cane = farm(h, FarmKind.SUGAR_CANE);
        FarmMenu caneMenu = new FarmMenu(2, player.getInventory(), cane);
        h.assertTrue(!caneMenu.clickMenuButton(player, FarmMenu.BTN_PICK) && !caneMenu.clickMenuButton(player, FarmMenu.BTN_PICK_ALL),
                "a farm that makes one thing has no Outputs to click");
        h.succeed();
    }
}
