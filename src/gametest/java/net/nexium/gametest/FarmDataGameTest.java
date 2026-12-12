package net.nexium.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.nexium.Nexium;
import net.nexium.essentials.assembler.AssemblyTarget;
import net.nexium.essentials.assembler.Buildable;
import net.nexium.essentials.assembler.DataFarmTarget;
import net.nexium.essentials.assembler.FarmAssemblerBlockEntity;
import net.nexium.essentials.assembler.FarmAssemblerMenu;
import net.nexium.essentials.assembler.Requirement;
import net.nexium.essentials.capture.CapturedMob;
import net.nexium.essentials.capture.MobCapture;
import net.nexium.essentials.farm.FarmBlockEntity;
import net.nexium.essentials.farm.FarmData;
import net.nexium.essentials.farm.FarmDataPayload;
import net.nexium.essentials.farm.FarmDefinition;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.essentials.farm.FarmMenu;
import net.nexium.essentials.registry.ModBlocks;
import net.nexium.essentials.registry.ModComponents;
import net.nexium.essentials.registry.ModItems;
import net.nexium.registry.ModTab;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Farms from data: what every farm costs at the Farm Assembler is a file in the mod ({@code data/nexium/nexium_farms}), a data pack can
 * change it, and can add farms (the test mod's own pack adds {@code nexium_test:ruby_farm} and {@code nexium_test:broken_farm}, which are
 * loaded by the real data pack reload).
 * <p>
 * Tests that need other data swap it with {@link FarmData#received} inside one call and put it back, so the other tests, which are
 * running on the same server a tick at a time, never see it.
 */
public class FarmDataGameTest {
    private static final Identifier RUBY = Identifier.parse("nexium_test:ruby_farm");
    private static final Identifier BROKEN = Identifier.parse("nexium_test:broken_farm");
    private static final BlockPos FARM = new BlockPos(4, 2, 4);
    private static final BlockPos AT = new BlockPos(2, 1, 2);

    // ---------------------------------------------------------------- helpers

    private static FarmDefinition parse(String json) {
        return FarmDefinition.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow(IllegalStateException::new);
    }

    private static DataResult<FarmDefinition> tryParse(String json) {
        return FarmDefinition.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    /** Runs {@code body} with the game having these files, and puts back what it had. */
    private static void with(Map<Identifier, FarmDefinition> files, Runnable body) {
        Map<Identifier, FarmDefinition> before = Map.copyOf(FarmData.files());
        FarmData.received(files);
        try {
            body.run();
        } finally {
            FarmData.received(before);
        }
    }

    /** What the game has now, to change. */
    private static Map<Identifier, FarmDefinition> now() {
        return new HashMap<>(FarmData.files());
    }

    private static Buildable ruby() {
        Buildable ruby = FarmData.buildable(RUBY.toString());
        if (ruby == null) throw new AssertionError("the test mod's data pack farm is not loaded");
        return ruby;
    }

    private static FarmAssemblerBlockEntity assembler(GameTestHelper h) {
        h.setBlock(AT, ModBlocks.FARM_ASSEMBLER);
        return h.getBlockEntity(AT, FarmAssemblerBlockEntity.class);
    }

    /** A placed Custom Farm of this farm, the way placing its item makes it. */
    private static FarmBlockEntity placed(GameTestHelper h, BlockPos pos, Identifier id) {
        h.setBlock(pos, ModBlocks.FARMS.get(FarmKind.CUSTOM));
        FarmBlockEntity farm = h.getBlockEntity(pos, FarmBlockEntity.class);
        farm.applyComponentsFromItemStack(new DataFarmTarget(id).icon());
        return farm;
    }

    private static void tick(GameTestHelper h, FarmBlockEntity farm, int ticks) {
        for (int i = 0; i < ticks; i++) {
            farm.energy().set(Long.MAX_VALUE);
            FarmBlockEntity.serverTick(h.getLevel(), farm.getBlockPos(), farm.getBlockState(), farm);
        }
    }

    private static int count(FarmBlockEntity farm, Item item) {
        int n = 0;
        for (int i = 0; i < FarmBlockEntity.OUTPUT_SLOTS; i++) if (farm.getItem(i).is(item)) n += farm.getItem(i).getCount();
        return n;
    }

    private static ItemStack captured(EntityType<?> type) {
        return MobCapture.toItem(new CapturedMob(type, new CompoundTag(), Optional.empty(), 20.0F, 20.0F, false));
    }

    /** Something that counts for this line: an item, or a Captured Mob. */
    private static ItemStack sampleFor(Requirement line) {
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (line.matches().test(stack)) return stack;
        }
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            ItemStack stack = captured(type);
            if (line.matches().test(stack)) return stack;
        }
        throw new AssertionError("nothing counts for " + line.name().getString());
    }

    /** Puts everything its target asks for into the Assembler. */
    private static void fill(FarmAssemblerBlockEntity a) {
        List<Requirement> lines = a.target().requirements();
        for (int i = 0; i < lines.size(); i++) {
            ItemStack sample = sampleFor(lines.get(i));
            while (a.counts()[i] < lines.get(i).needed()) {
                int took = a.accept(sample.copyWithCount(Math.min(sample.getMaxStackSize(), lines.get(i).needed() - a.counts()[i])));
                if (took == 0) throw new AssertionError("the assembler would not take " + sample + " for line " + i);
            }
        }
    }

    private static FarmBlockEntity reloaded(GameTestHelper h, FarmBlockEntity farm) {
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, h.getLevel().registryAccess());
        farm.saveWithFullMetadata(out);
        FarmBlockEntity loaded = new FarmBlockEntity(farm.getBlockPos(), farm.getBlockState());
        loaded.setLevel(h.getLevel());
        loaded.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,
                h.getLevel().registryAccess(), out.buildResult()));
        return loaded;
    }

    // ---------------------------------------------------------------- Nexium's own farms: a file each

    @GameTest(environment = EssentialsEnvironment.ID)
    public void everyFarmOfTheModHasItsCostInAFile(GameTestHelper h) {
        for (FarmKind kind : FarmKind.values()) {
            if (kind == FarmKind.CUSTOM) {
                h.assertTrue(FarmData.requirements(kind).isEmpty(), "the Custom Farm costs nothing of its own: every farm in it has its own cost");
                h.assertFalse(FarmData.files().containsKey(FarmData.fileOf(kind)), "and has no file");
                continue;
            }
            h.assertTrue(FarmData.files().containsKey(FarmData.fileOf(kind)), kind + " has a file");
            List<Requirement> lines = FarmData.requirements(kind);
            h.assertTrue(!lines.isEmpty() && lines.size() <= AssemblyTarget.MAX_REQUIREMENTS, kind + " has one to eight lines, not " + lines.size());
            for (Requirement line : lines) {
                h.assertTrue(line.needed() >= 1 && line.needed() <= 4096, kind + " asks for a sensible amount of each: " + line.needed());
                h.assertTrue(!line.name().getString().isEmpty() && line.icon() != null, kind + " names and shows every line");
            }
            h.assertFalse(lines.get(lines.size() - 1).mob(), kind + " ends with its filler block, which is no mob");
        }
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void withNoDataPackTheModsOwnFilesAreAllThereIs(GameTestHelper h) {
        Map<Identifier, FarmDefinition> before = Map.copyOf(FarmData.files());
        try {
            FarmData.reset();
            h.assertTrue(FarmData.farmIds().isEmpty(), "no data pack farms");
            h.assertValueEqual(Buildable.all().size(), AssemblyTarget.values().length, "the Assembler lists only what the mod has");
            h.assertTrue(FarmData.requirements(FarmKind.SHULKER).size() > 1, "and every farm costs what the mod says");
        } finally {
            FarmData.received(before);
        }
        h.assertTrue(FarmData.farm(RUBY) != null, "the test mod's pack farm is back");
        h.succeed();
    }

    // ---------------------------------------------------------------- a data pack adds a farm

    @GameTest(environment = EssentialsEnvironment.ID)
    public void aDataPacksFarmsAreLoadedByTheRealReload(GameTestHelper h) {
        h.assertTrue(FarmData.farm(RUBY) != null && FarmData.farm(BROKEN) != null, "both of the test pack's farms are there");
        h.assertTrue(FarmData.farmIds().indexOf(BROKEN) < FarmData.farmIds().indexOf(RUBY), "listed by name");
        List<Buildable> all = Buildable.all();
        int builtIn = AssemblyTarget.values().length;
        for (int i = 0; i < builtIn; i++) h.assertTrue(all.get(i) == AssemblyTarget.values()[i], "Nexium's own come first, in their old order");
        h.assertTrue(all.size() >= builtIn + 2, "then the data pack farms");
        for (int i = builtIn; i < all.size(); i++) h.assertTrue(all.get(i) instanceof DataFarmTarget, "all of them data pack farms");
        Buildable ruby = ruby();
        h.assertValueEqual(ruby.id(), "nexium_test:ruby_farm", "saved as its name");
        h.assertTrue(Buildable.byId(ruby.id()) == ruby || Buildable.byId(ruby.id()).equals(ruby), "found by it");
        h.assertTrue(Buildable.byId("nexium_test:no_such_farm") == AssemblyTarget.IRON_FARM, "a name nothing has any more is the Iron Farm");
        h.assertTrue(Buildable.byId("iron_farm") == AssemblyTarget.IRON_FARM && Buildable.byId("gem") == AssemblyTarget.GEM, "Nexium's own by their old names");
        int place = Buildable.indexOf(ruby);
        h.assertTrue(place >= builtIn, "after Nexium's own: " + place);
        h.assertTrue(Buildable.byIndex(place).equals(ruby), "and found by its place");
        h.assertTrue(Buildable.byIndex(place + all.size()).equals(ruby) && Buildable.byIndex(place - all.size()).equals(ruby),
                "a place from before a reload is counted round, so it is still something");

        h.assertValueEqual(ruby.displayName().getString(), "Test Ruby Farm", "the name the file gives");
        h.assertValueEqual(ruby.makes().getString(), "Redstone, for the tests", "and its line on what it makes");
        h.assertTrue(ruby.icon().is(ModItems.FARMS.get(FarmKind.CUSTOM)) && RUBY.equals(ruby.icon().get(ModComponents.FARM_DEFINITION)),
                "it is shown as a Custom Farm of its name");
        Buildable broken = Buildable.byId(BROKEN.toString());
        h.assertValueEqual(broken.displayName().getString(), "Broken Farm", "a farm with no name is called after its file");
        h.assertTrue(broken.makes().getContents() instanceof TranslatableContents key && key.getKey().equals("tooltip.nexium.farm.custom_farm.makes"),
                "and has the general line");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void everyKindOfPartIsShownAndCheckedLikeTheModsOwn(GameTestHelper h) {
        List<Requirement> lines = ruby().requirements();
        h.assertValueEqual(lines.size(), 6, "five parts and the filler");
        h.assertValueEqual(lines.get(0).needed(), 3, "3 of an item");
        h.assertTrue(lines.get(0).icon() == Items.REDSTONE_BLOCK && !lines.get(0).mob(), "shown as itself");
        h.assertTrue(lines.get(0).name().getString().contains("Redstone") || lines.get(0).name().getContents() instanceof TranslatableContents,
                "and named after it");
        h.assertTrue(lines.get(0).matches().test(new ItemStack(Items.REDSTONE_BLOCK)) && !lines.get(0).matches().test(new ItemStack(Items.REDSTONE)),
                "only that item counts");

        h.assertValueEqual(lines.get(1).name().getString(), "Any logs", "a tag is named by the file");
        h.assertTrue(lines.get(1).icon() == Items.OAK_LOG, "and shown as the icon it gives");
        h.assertTrue(lines.get(1).matches().test(new ItemStack(Items.BIRCH_LOG)) && lines.get(1).matches().test(new ItemStack(Items.CRIMSON_STEM))
                && !lines.get(1).matches().test(new ItemStack(Items.OAK_PLANKS)), "any item of the tag counts");

        h.assertTrue(lines.get(2).mob() && lines.get(2).icon() == Items.COW_SPAWN_EGG, "a mob is shown as its spawn egg");
        h.assertValueEqual(lines.get(2).name().getString(), EntityTypes.COW.getDescription().getString(), "and named after the mob");
        h.assertTrue(lines.get(2).matches().test(new ItemStack(Items.COW_SPAWN_EGG)) && lines.get(2).matches().test(captured(EntityTypes.COW)),
                "a spawn egg or a Captured Mob of it counts");
        h.assertFalse(lines.get(2).matches().test(new ItemStack(Items.PIG_SPAWN_EGG)) || lines.get(2).matches().test(captured(EntityTypes.PIG))
                || lines.get(2).matches().test(new ItemStack(Items.BEEF)), "no other mob, and no meat");

        h.assertTrue(lines.get(3).mob() && lines.get(3).icon() == Items.SKELETON_SPAWN_EGG, "a tag of mobs is a mob line");
        h.assertTrue(lines.get(3).matches().test(captured(EntityTypes.SKELETON)) && lines.get(3).matches().test(new ItemStack(Items.STRAY_SPAWN_EGG))
                && lines.get(3).matches().test(captured(EntityTypes.WITHER_SKELETON)), "any mob of the tag counts");
        h.assertFalse(lines.get(3).matches().test(captured(EntityTypes.ZOMBIE)), "and no other");

        h.assertTrue(lines.get(4).mob() && lines.get(4).icon() == Items.ZOMBIE_SPAWN_EGG, "a category of mobs is a mob line");
        h.assertTrue(lines.get(4).matches().test(captured(EntityTypes.CREEPER)) && lines.get(4).matches().test(new ItemStack(Items.ZOMBIE_SPAWN_EGG)),
                "any monster counts");
        h.assertFalse(lines.get(4).matches().test(captured(EntityTypes.COW)) || lines.get(4).matches().test(captured(EntityTypes.VILLAGER)),
                "and no animal or villager");

        h.assertValueEqual(lines.get(5).needed(), 128, "the filler");
        h.assertTrue(lines.get(5).icon() == Items.DEEPSLATE && !lines.get(5).mob(), "is last, and no mob");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theAssemblerBuildsADataPackFarm(GameTestHelper h) {
        FarmAssemblerBlockEntity a = assembler(h);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        FarmAssemblerMenu menu = new FarmAssemblerMenu(1, player.getInventory(), a);
        Buildable ruby = ruby();
        h.assertTrue(menu.clickMenuButton(player, Buildable.indexOf(ruby)), "its place in the list picks it");
        h.assertTrue(a.target().equals(ruby) && menu.target().equals(ruby), "the Assembler and its menu have it");
        h.assertFalse(a.isComplete(), "nothing is in yet");
        h.assertValueEqual(a.accept(new ItemStack(Items.REDSTONE_BLOCK, 10)), 3, "it takes the 3 redstone blocks it needs");
        h.assertValueEqual(a.accept(new ItemStack(Items.IRON_INGOT, 10)), 0, "and nothing else");
        h.assertValueEqual(a.accept(new ItemStack(Items.COW_SPAWN_EGG, 5)), 2, "two cow spawn eggs");
        h.assertValueEqual(a.accept(captured(EntityTypes.COW)), 0, "and no more cows");
        h.assertFalse(menu.complete(), "it is still missing things");
        fill(a);
        h.assertTrue(a.isComplete() && menu.complete(), "complete");
        h.assertFalse(menu.clickMenuButton(player, FarmAssemblerMenu.BUTTON_ADD + 99), "a button that is nothing does nothing");
        h.assertTrue(menu.clickMenuButton(player, FarmAssemblerMenu.BUTTON_BUILD), "building works");
        ItemStack made = a.output().getItem(0);
        h.assertTrue(made.is(ModItems.FARMS.get(FarmKind.CUSTOM)), "a Custom Farm comes out");
        h.assertTrue(RUBY.equals(made.get(ModComponents.FARM_DEFINITION)), "of this farm");
        h.assertValueEqual(a.counts()[0], 0, "and everything it was given is used up");
        h.assertTrue(a.materials().isEmpty(), "none left over");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theAssemblerKeepsAPickedDataPackFarmWhenSavedAndWhenItsPackIsGone(GameTestHelper h) {
        FarmAssemblerBlockEntity a = assembler(h);
        a.select(ruby(), null);
        a.accept(new ItemStack(Items.REDSTONE_BLOCK, 3));
        var registries = h.getLevel().registryAccess();
        BlockEntity loaded = BlockEntity.loadStatic(a.getBlockPos(), a.getBlockState(), a.saveWithFullMetadata(registries), registries);
        h.assertTrue(loaded instanceof FarmAssemblerBlockEntity, "it loads");
        FarmAssemblerBlockEntity copy = (FarmAssemblerBlockEntity) loaded;
        h.assertTrue(copy.target().equals(ruby()), "still on the data pack farm");
        h.assertValueEqual(copy.counts()[0], 3, "with what it held");

        FarmAssemblerBlockEntity[] savedWithoutPack = new FarmAssemblerBlockEntity[1];
        with(Map.of(), () -> {
            h.assertTrue(a.target() == AssemblyTarget.IRON_FARM, "with its pack gone it shows the Iron Farm");
            h.assertTrue(Buildable.byIndex(Buildable.indexOf(a.target())) == AssemblyTarget.IRON_FARM, "and so does its menu");
            h.assertFalse(a.isComplete(), "and is not complete");
            // A save made now still says which farm it was on, so that putting the pack back puts the choice back
            BlockEntity again = BlockEntity.loadStatic(a.getBlockPos(), a.getBlockState(), a.saveWithFullMetadata(registries), registries);
            h.assertTrue(again instanceof FarmAssemblerBlockEntity, "it loads without the pack");
            savedWithoutPack[0] = (FarmAssemblerBlockEntity) again;
        });
        h.assertTrue(a.target().equals(ruby()), "with the pack back it is on the farm again");
        h.assertValueEqual(a.counts()[0], 3, "with what it held");
        h.assertTrue(savedWithoutPack[0].target().equals(ruby()), "and so is a copy that was saved while the pack was gone");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 40)
    public void whatAnAssemblerHeldForAGoneFarmIsNotLostWhenItBuildsSomethingElse(GameTestHelper h) {
        FarmAssemblerBlockEntity a = assembler(h);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        a.select(ruby(), null);
        a.accept(new ItemStack(Items.REDSTONE_BLOCK, 3));
        with(Map.of(), () -> {
            fill(a);
            h.assertTrue(a.isComplete(), "it shows the Iron Farm and can be given an Iron Farm's materials");
            h.assertTrue(a.build(h.getLevel()), "and builds it");
            h.assertTrue(a.output().getItem(0).is(ModItems.IRON_FARM), "an Iron Farm");
            h.assertValueEqual(a.materials().stream().filter(m -> m.is(Items.REDSTONE_BLOCK)).mapToInt(ItemStack::getCount).sum(), 3,
                    "the redstone blocks it held for the other farm are still there");
        });
        a.select(AssemblyTarget.IRON_FARM, player);
        int back = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(Items.REDSTONE_BLOCK)) back += player.getInventory().getItem(i).getCount();
        h.assertValueEqual(back, 3, "and they come back to the player when it is switched");
        h.succeed();
    }

    // ---------------------------------------------------------------- the placed farm

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 40)
    public void aPlacedDataPackFarmRunsOnWhatItsFileSays(GameTestHelper h) {
        FarmBlockEntity farm = placed(h, FARM, RUBY);
        h.assertTrue(RUBY.equals(farm.farmId()) && farm.definition() != null, "it is the farm of its item");
        h.assertFalse(farm.isMissing(), "its pack is there");
        h.assertValueEqual(farm.cycleTicks(), 40, "a cycle is the 40 ticks of the file");
        h.assertValueEqual(farm.baseEnergyPerTick(), 7, "it uses its 7 NE/t");
        int perTick = net.nexium.energy.MachineEnergy.scale(7);
        h.assertValueEqual(farm.energyPerTick(), perTick, "times what machines cost");
        h.assertValueEqual(farm.energy().capacity(), perTick * FarmBlockEntity.ENERGY_TICKS, "and its buffer holds 200 ticks of that");
        h.assertValueEqual(farm.getDisplayName().getString(), "Test Ruby Farm", "it is named by the file");

        tick(h, farm, 39);
        h.assertValueEqual(count(farm, Items.REDSTONE), 0, "nothing before the cycle ends");
        tick(h, farm, 1);
        h.assertValueEqual(count(farm, Items.REDSTONE), 3, "its loot table is rolled at the end of it: 3 redstone");
        tick(h, farm, 80);
        h.assertValueEqual(count(farm, Items.REDSTONE), 9, "and every 40 ticks");

        farm.energy().set(perTick * 100L);
        FarmBlockEntity.serverTick(h.getLevel(), farm.getBlockPos(), farm.getBlockState(), farm);
        h.assertValueEqual(farm.energy().stored(), perTick * 99L, "a tick of work uses its power, and no more");
        farm.setOverclock(2);
        farm.energy().set(perTick * 1000L);
        long before = farm.energy().stored();
        FarmBlockEntity.serverTick(h.getLevel(), farm.getBlockPos(), farm.getBlockState(), farm);
        h.assertValueEqual(before - farm.energy().stored(), net.nexium.essentials.farm.Overclock.drawPerTick(perTick, 2), "overclocked x4 it works four ticks of it for six times the power");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 40)
    public void theScreenOfADataPackFarmReadsItsFile(GameTestHelper h) {
        FarmBlockEntity farm = placed(h, FARM, RUBY);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        FarmMenu menu = new FarmMenu(1, player.getInventory(), farm);
        h.assertTrue(RUBY.equals(menu.farmId()), "its menu knows which farm it is");
        h.assertValueEqual(menu.shownEnergyPerTick(), net.nexium.energy.MachineEnergy.shown(7), "and what it uses, as the screen shows it");
        h.assertValueEqual(menu.makes().getString(), "Redstone, for the tests", "and what it makes");
        h.assertFalse(menu.missing(), "its pack is there");
        FarmBlockEntity other = placed(h, FARM.east(), BROKEN);
        h.assertTrue(BROKEN.equals(new FarmMenu(2, player.getInventory(), other).farmId()), "each farm has its own place in the list");
        h.assertValueEqual(new FarmMenu(2, player.getInventory(), other).shownEnergyPerTick(), net.nexium.energy.MachineEnergy.shown(FarmDefinition.DEFAULT_ENERGY_PER_TICK),
                "a file with no power use uses the default");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 20)
    public void aDataPackFarmIsSavedAndKeptInItsItem(GameTestHelper h) {
        FarmBlockEntity farm = placed(h, FARM, RUBY);
        tick(h, farm, 40);
        farm.setOverclock(3);
        FarmBlockEntity loaded = reloaded(h, farm);
        h.assertTrue(RUBY.equals(loaded.farmId()), "the farm is saved with it");
        h.assertValueEqual(loaded.cycleTicks(), 40, "and it keeps its cycle");
        h.assertValueEqual(loaded.overclock(), 3, "and its overclock");
        h.assertValueEqual(loaded.energy().capacity(), farm.energy().capacity(), "with the buffer that needs");
        h.assertValueEqual(count(loaded, Items.REDSTONE), 3, "and what it made");
        h.assertTrue(RUBY.equals(farm.collectComponents().get(ModComponents.FARM_DEFINITION)), "the item remembers it");

        // Breaking it in survival goes through the block's loot table
        ItemStack dropped = ItemStack.EMPTY;
        for (ItemStack drop : Block.getDrops(farm.getBlockState(), h.getLevel(), farm.getBlockPos(), farm)) {
            if (drop.is(ModItems.FARMS.get(FarmKind.CUSTOM))) dropped = drop;
        }
        h.assertFalse(dropped.isEmpty(), "it drops itself");
        h.assertTrue(RUBY.equals(dropped.get(ModComponents.FARM_DEFINITION)), "still the same farm");
        h.assertValueEqual(dropped.get(ModComponents.OVERCLOCK), 3, "with its overclock");
        h.setBlock(FARM.east(), ModBlocks.FARMS.get(FarmKind.CUSTOM));
        FarmBlockEntity again = h.getBlockEntity(FARM.east(), FarmBlockEntity.class);
        again.applyComponentsFromItemStack(dropped);
        h.assertTrue(RUBY.equals(again.farmId()) && again.overclock() == 3, "and both come back when it is placed");
        h.assertValueEqual(again.energy().capacity(), farm.energy().capacity(), "with the buffer they need");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 40)
    public void aFarmWhoseDataPackIsGoneWaitsAndKeepsEverything(GameTestHelper h) {
        FarmBlockEntity farm = placed(h, FARM, RUBY);
        tick(h, farm, 80);
        h.assertValueEqual(count(farm, Items.REDSTONE), 6, "it made some");
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        farm.energy().set(1_000_000L);
        with(Map.of(), () -> {
            long stored = farm.energy().stored();
            for (int i = 0; i < 200; i++) FarmBlockEntity.serverTick(h.getLevel(), farm.getBlockPos(), farm.getBlockState(), farm);
            h.assertTrue(farm.isMissing(), "it knows its pack is gone");
            h.assertValueEqual(count(farm, Items.REDSTONE), 6, "it makes nothing");
            h.assertValueEqual(farm.energy().stored(), stored, "and uses nothing");
            h.assertFalse(farm.isUnpowered(), "it is not short of power: it just waits");
            h.assertTrue(new FarmMenu(1, player.getInventory(), farm).missing(), "its screen says so");
            h.assertTrue(new FarmMenu(1, player.getInventory(), farm).farmId() == null, "and has no farm to read");
            h.assertTrue(RUBY.equals(farm.collectComponents().get(ModComponents.FARM_DEFINITION)), "its item still remembers the farm");
            h.assertTrue(RUBY.equals(reloaded(h, farm).farmId()), "and so does its save");
            h.assertValueEqual(farm.getDisplayName().getString(), farm.getBlockState().getBlock().getName().getString(), "it is just a Custom Farm");
        });
        tick(h, farm, 1);
        h.assertFalse(farm.isMissing(), "with the pack back it works");
        tick(h, farm, 120);
        h.assertTrue(count(farm, Items.REDSTONE) >= 12, "and carries on: " + count(farm, Items.REDSTONE));
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID, maxTicks = 40)
    public void aLootTableAFarmCannotRollMakesNothingAndNeverCrashesTheServer(GameTestHelper h) {
        FarmBlockEntity farm = placed(h, FARM, BROKEN);
        for (int i = 0; i < 5; i++) farm.cycle(h.getLevel(), farm.kind(), h.getLevel().getRandom());
        tick(h, farm, 1500);
        int items = 0;
        for (int i = 0; i < FarmBlockEntity.OUTPUT_SLOTS; i++) items += farm.getItem(i).getCount();
        h.assertValueEqual(items, 0, "a table that needs a mob and a damage source gives nothing");
        h.assertFalse(farm.isMissing(), "and the farm is still there");
        h.succeed();
    }

    // ---------------------------------------------------------------- a data pack changes what a farm costs

    @GameTest(environment = EssentialsEnvironment.ID)
    public void aFileNamedAfterANexiumFarmChangesWhatItCosts(GameTestHelper h) {
        List<String> witchBefore = FarmData.requirements(FarmKind.WITCH).stream().map(r -> r.name().getString() + r.needed()).toList();
        Map<Identifier, FarmDefinition> files = now();
        files.put(FarmData.fileOf(FarmKind.SHULKER), parse("{\"parts\":[{\"count\":2,\"item\":\"minecraft:emerald\"}],\"filler\":{\"count\":7,\"item\":\"minecraft:diamond\"}}"));
        // A file that can't work is left out, and the farm costs what the mod says
        files.put(FarmData.fileOf(FarmKind.WITCH), parse("{\"filler\":{\"count\":1,\"item\":\"minecraft:no_such_item\"}}"));
        // A Nexium farm's file only changes its cost: a loot table in it does not make a second farm
        files.put(FarmData.fileOf(FarmKind.BAMBOO), parse("{\"loot_table\":\"nexium_test:farms/ruby\",\"filler\":{\"count\":9,\"item\":\"minecraft:diamond\"}}"));
        with(files, () -> {
            List<Requirement> shulker = FarmData.requirements(FarmKind.SHULKER);
            h.assertValueEqual(shulker.size(), 2, "the Shulker Farm now has two lines");
            h.assertTrue(shulker.get(0).icon() == Items.EMERALD && shulker.get(0).needed() == 2, "its part");
            h.assertTrue(shulker.get(1).icon() == Items.DIAMOND && shulker.get(1).needed() == 7, "and its filler");
            h.assertValueEqual(AssemblyTarget.SHULKER.requirements().size(), 2, "and the Assembler's target reads it");
            h.assertTrue(AssemblyTarget.SHULKER.requirements().get(1).icon() == Items.DIAMOND, "as it is, every time");
            h.assertTrue(FarmData.requirements(FarmKind.WITCH).stream().map(r -> r.name().getString() + r.needed()).toList().equals(witchBefore),
                    "the Witch Farm, whose file has a typo, costs what it did");
            h.assertValueEqual(FarmData.requirements(FarmKind.BAMBOO).size(), 1, "the Bamboo Farm costs what its file says");
            h.assertTrue(FarmData.farm(FarmData.fileOf(FarmKind.BAMBOO)) == null && !FarmData.farmIds().contains(FarmData.fileOf(FarmKind.BAMBOO)),
                    "and is not also a data pack farm");
            h.assertTrue(FarmData.farm(RUBY) != null, "the data pack farms are still there");
        });
        h.assertTrue(FarmData.requirements(FarmKind.SHULKER).size() > 2, "afterwards it costs what it did");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void aFileThatAddsNothingOrCannotWorkIsLeftOut(GameTestHelper h) {
        Map<Identifier, FarmDefinition> files = now();
        Identifier noLoot = Identifier.parse("nexium_test:no_loot"), typo = Identifier.parse("nexium_test:typo"), noMob = Identifier.parse("nexium_test:no_mob");
        Identifier noIcon = Identifier.parse("nexium_test:no_icon"), fine = Identifier.parse("nexium_test:fine");
        files.put(noLoot, parse("{\"filler\":{\"count\":1,\"item\":\"minecraft:dirt\"}}"));
        files.put(typo, parse("{\"loot_table\":\"nexium_test:farms/ruby\",\"filler\":{\"count\":1,\"item\":\"minecraft:no_such_item\"}}"));
        files.put(noMob, parse("{\"loot_table\":\"nexium_test:farms/ruby\",\"parts\":[{\"count\":1,\"mob\":\"minecraft:no_such_mob\"}],\"filler\":{\"count\":1,\"item\":\"minecraft:dirt\"}}"));
        files.put(noIcon, parse("{\"loot_table\":\"nexium_test:farms/ruby\",\"filler\":{\"count\":1,\"item\":\"minecraft:dirt\",\"icon\":\"minecraft:no_such_icon\"}}"));
        files.put(fine, parse("{\"loot_table\":\"nexium_test:farms/ruby\",\"filler\":{\"count\":1,\"item\":\"minecraft:dirt\"}}"));
        with(files, () -> {
            h.assertTrue(FarmData.farm(noLoot) == null, "a file with no loot table adds no farm");
            h.assertTrue(FarmData.farm(typo) == null, "an item that is not there leaves the file out");
            h.assertTrue(FarmData.farm(noMob) == null, "so does a mob");
            h.assertTrue(FarmData.farm(noIcon) == null, "and an icon");
            h.assertTrue(FarmData.farm(fine) != null, "a file that works is there");
            h.assertTrue(FarmData.farm(RUBY) != null, "and so are the others");
            for (Identifier gone : List.of(noLoot, typo, noMob, noIcon)) {
                h.assertTrue(Buildable.byId(gone.toString()) == AssemblyTarget.IRON_FARM, gone + " is not offered by the Assembler");
            }
            h.assertTrue(Buildable.byId(fine.toString()) instanceof DataFarmTarget, "the one that works is");
        });
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theFileFormatRefusesWhatDoesNotMakeSense(GameTestHelper h) {
        String dirt = "{\"count\":1,\"item\":\"minecraft:dirt\"}";
        h.assertTrue(tryParse("{\"filler\":" + dirt + "}").result().isPresent(), "a farm needs only a filler");
        FarmDefinition plain = parse("{\"filler\":" + dirt + "}");
        h.assertTrue(plain.cycleTicks() == FarmDefinition.DEFAULT_CYCLE_TICKS && plain.energyPerTick() == FarmDefinition.DEFAULT_ENERGY_PER_TICK, "with a default cycle and power use");
        h.assertFalse(plain.addsFarm(), "and adds no farm without a loot table");
        h.assertTrue(tryParse("{}").error().isPresent(), "a file with no filler is refused");
        h.assertTrue(tryParse("{\"filler\":{\"count\":1}}").error().isPresent(), "a part with nothing to count is refused");
        h.assertTrue(tryParse("{\"filler\":{\"count\":1,\"item\":\"minecraft:dirt\",\"tag\":\"minecraft:logs\"}}").error().isPresent(), "and so is one with two");
        h.assertTrue(tryParse("{\"filler\":{\"count\":1,\"tag\":\"minecraft:logs\"}}").error().isPresent(), "a tag with no name and icon is refused");
        h.assertTrue(tryParse("{\"filler\":{\"count\":1,\"tag\":\"minecraft:logs\",\"name\":\"Logs\"}}").error().isPresent(), "or with no icon");
        h.assertTrue(tryParse("{\"filler\":{\"count\":1,\"mob_category\":\"monster\",\"icon\":\"minecraft:zombie_spawn_egg\"}}").error().isPresent(), "or no name");
        h.assertTrue(tryParse("{\"filler\":{\"count\":1,\"mob_category\":\"monster\",\"name\":\"Monsters\",\"icon\":\"minecraft:zombie_spawn_egg\"}}").result().isPresent(),
                "but a mob category with both is fine");
        h.assertTrue(tryParse("{\"filler\":{\"count\":1,\"mob_category\":\"no_such_category\",\"name\":\"x\",\"icon\":\"minecraft:dirt\"}}").error().isPresent(), "a category that is not one is refused");
        h.assertTrue(tryParse("{\"filler\":{\"count\":0,\"item\":\"minecraft:dirt\"}}").error().isPresent(), "none of something is refused");
        h.assertTrue(tryParse("{\"filler\":{\"count\":32768,\"item\":\"minecraft:dirt\"}}").error().isPresent(), "and too many");
        h.assertTrue(tryParse("{\"filler\":{\"count\":32767,\"item\":\"minecraft:dirt\"}}").result().isPresent(), "though 32767 is the most");
        h.assertTrue(tryParse("{\"cycle_ticks\":0,\"filler\":" + dirt + "}").error().isPresent(), "a cycle of no time is refused");
        h.assertTrue(tryParse("{\"energy_per_tick\":0,\"filler\":" + dirt + "}").error().isPresent(), "and a farm that uses nothing");
        h.assertTrue(tryParse("{\"cycle_ticks\":1000001,\"filler\":" + dirt + "}").error().isPresent(), "and one longer than the config allows");
        StringBuilder parts = new StringBuilder();
        for (int i = 0; i < 8; i++) parts.append(i > 0 ? "," : "").append(dirt);
        h.assertTrue(tryParse("{\"parts\":[" + parts + "],\"filler\":" + dirt + "}").error().isPresent(), "eight parts and a filler are too many for the screen");
        h.assertTrue(tryParse("{\"parts\":[" + parts.substring(0, parts.length() - dirt.length() - 1) + "],\"filler\":" + dirt + "}").result().isPresent(), "seven and a filler are fine");
        h.assertTrue(tryParse("{\"loot_table\":\"not a valid id!\",\"filler\":" + dirt + "}").error().isPresent(), "a loot table that is no name is refused");

        // Whether the items and mobs are there is asked of the game that has them, not of the file format
        FarmDefinition typo = parse("{\"filler\":{\"count\":1,\"item\":\"minecraft:no_such_item\"}}");
        h.assertTrue(typo.requirements().error().isPresent(), "an item the game does not have is found out when it is read");
        h.assertTrue(plain.requirements().result().isPresent(), "and one it has is not");
        h.succeed();
    }

    // ---------------------------------------------------------------- the client

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theFilesTravelToTheClientAndGiveItTheSameList(GameTestHelper h) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        FarmDataPayload.STREAM_CODEC.encode(buf, new FarmDataPayload(FarmData.files(), java.util.List.of()));
        FarmDataPayload read = FarmDataPayload.STREAM_CODEC.decode(buf);
        h.assertValueEqual(read.files().keySet(), FarmData.files().keySet(), "every file arrives");
        for (Map.Entry<Identifier, FarmDefinition> entry : FarmData.files().entrySet()) {
            String sent = FarmDefinition.CODEC.encodeStart(JsonOps.INSTANCE, entry.getValue()).getOrThrow(IllegalStateException::new).toString();
            String got = FarmDefinition.CODEC.encodeStart(JsonOps.INSTANCE, read.files().get(entry.getKey())).getOrThrow(IllegalStateException::new).toString();
            h.assertValueEqual(got, sent, entry.getKey() + " arrives as it was");
        }
        List<String> ids = Buildable.all().stream().map(Buildable::id).toList();
        List<Integer> lines = new ArrayList<>();
        for (Buildable b : Buildable.all()) lines.add(b.requirements().size());
        with(read.files(), () -> {
            h.assertTrue(Buildable.all().stream().map(Buildable::id).toList().equals(ids), "a client that is sent them lists the same things in the same order");
            List<Integer> sizes = new ArrayList<>();
            for (Buildable b : Buildable.all()) sizes.add(b.requirements().size());
            h.assertTrue(sizes.equals(lines), "and asks for the same things");
        });
        h.succeed();
    }

    // ---------------------------------------------------------------- the item and the creative tab

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theCustomFarmItemIsNamedAfterItsFarm(GameTestHelper h) {
        Item item = ModItems.FARMS.get(FarmKind.CUSTOM);
        h.assertTrue(new ItemStack(item).getHoverName().getContents() instanceof TranslatableContents key && key.getKey().equals("block.nexium.custom_farm"),
                "with no farm in it it is a Custom Farm");
        ItemStack ruby = new DataFarmTarget(RUBY).icon();
        h.assertValueEqual(ruby.getHoverName().getString(), "Test Ruby Farm", "with one it is named after it");
        boolean said = false;
        for (net.minecraft.network.chat.Component line : ruby.getTooltipLines(Item.TooltipContext.of(h.getLevel()), null, net.minecraft.world.item.TooltipFlag.NORMAL)) {
            said |= line.getString().contains("Redstone, for the tests");
        }
        h.assertTrue(said, "and its tooltip says what the file says it makes");
        h.assertFalse(ItemStack.isSameItemSameComponents(ruby, new DataFarmTarget(BROKEN).icon()), "two farms are two kinds of item, so they don't stack");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void everyTabOffersOneCustomFarmForEachDataPackFarmAndNoBareOne(GameTestHelper h) {
        CreativeModeTabs.tryRebuildTabContents(h.getLevel().enabledFeatures(), true, h.getLevel().registryAccess());
        Item custom = ModItems.FARMS.get(FarmKind.CUSTOM);
        for (Identifier id : FarmData.farmIds()) {
            int homes = 0;
            for (CreativeModeTab tab : List.of(ModTab.TAB, ModTab.TOOLS_TAB, ModTab.FARMS_TAB)) {
                for (ItemStack shown : tab.getDisplayItems()) if (shown.is(custom) && id.equals(shown.get(ModComponents.FARM_DEFINITION))) homes++;
            }
            h.assertValueEqual(homes, 1, id + " is offered once");
        }
        for (CreativeModeTab tab : List.of(ModTab.TAB, ModTab.TOOLS_TAB, ModTab.FARMS_TAB)) {
            for (ItemStack shown : tab.getDisplayItems()) {
                h.assertFalse(shown.is(custom) && shown.get(ModComponents.FARM_DEFINITION) == null, "a Custom Farm with no farm is never offered");
            }
        }
        h.succeed();
    }
}
