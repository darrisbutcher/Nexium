package net.nexium.gametest;

import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nexium.essentials.assembler.AssemblyTarget;
import net.nexium.essentials.assembler.Buildable;
import net.nexium.essentials.assembler.DataFarmTarget;
import net.nexium.essentials.assembler.FarmAssemblerBlockEntity;
import net.nexium.essentials.assembler.FarmAssemblerMenu;
import net.nexium.essentials.assembler.TurnedOff;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.essentials.farm.FarmBlockEntity;
import net.nexium.essentials.farm.FarmData;
import net.nexium.essentials.farm.FarmDataPayload;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.essentials.farm.FarmMenu;
import net.nexium.essentials.hostile.HostileMobSwitch;
import net.nexium.essentials.ironfarm.IronFarmBlockEntity;
import net.nexium.essentials.ironfarm.IronFarmMenu;
import net.nexium.essentials.registry.ModBlocks;
import net.nexium.essentials.xpfarm.XpFarmBlockEntity;
import net.nexium.essentials.xpfarm.XpFarmMenu;
import net.nexium.quest.QuestBook;
import net.nexium.quest.QuestBook.Chapter;
import net.nexium.quest.QuestBook.Quest;
import net.nexium.quest.Quests;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The settings can turn off what the Farm Assembler makes ({@code assemblerDisabled}, see {@link TurnedOff}): it leaves the Assembler's
 * list, a placed farm of that kind does nothing and says so, a Hostile Mob Switch keeps nothing away, and the quests that ask for it leave
 * the book without the web getting stuck.
 * <p>
 * Each test turns things off inside one call and puts the settings back before it returns, so the other tests, which run on the same
 * server a tick at a time, never see it.
 */
public class AssemblerTurnedOffGameTest {
    private static final BlockPos POS = new BlockPos(2, 2, 2);

    /** Runs {@code body} with these ids turned off in the settings (as the server reads them), and puts the settings back. */
    private static void withOff(GameTestHelper h, List<String> ids, Runnable body) {
        NexusConfig config = NexusConfig.get();
        List<String> before = config.assemblerDisabled;
        config.assemblerDisabled = new ArrayList<>(ids);
        TurnedOff.fromConfig(h.getLevel().getServer());
        try {
            body.run();
        } finally {
            config.assemblerDisabled = before;
            TurnedOff.fromConfig(h.getLevel().getServer());
        }
    }

    private static List<String> everything() {
        return FarmData.buildables().stream().map(Buildable::id).toList();
    }

    @GameTest
    public void whatIsTurnedOffLeavesTheAssemblersList(GameTestHelper h) {
        int every = FarmData.buildables().size();
        h.assertValueEqual(Buildable.all().size(), every, "with nothing turned off the Assembler lists everything");
        withOff(h, List.of("gem", "hostile_switch", "diamond_aiot", " XP_FARM "), () -> {
            List<Buildable> all = Buildable.all();
            for (AssemblyTarget gone : List.of(AssemblyTarget.GEM, AssemblyTarget.HOSTILE_SWITCH, AssemblyTarget.DIAMOND_AIOT, AssemblyTarget.XP_FARM)) {
                h.assertFalse(all.contains(gone), gone.id() + " is not listed");
                h.assertTrue(FarmData.buildables().contains(gone), "but the full list (the settings screen's) still has " + gone.id());
            }
            h.assertValueEqual(all.size(), every - 4, "the rest are all there (an id is read trimmed and in lower case)");
            for (int i = 0; i < all.size(); i++) {
                h.assertValueEqual(Buildable.byIndex(i), all.get(i), "a place in the list (what the menu's buttons send) is the same on both sides");
                h.assertValueEqual(Buildable.indexOf(all.get(i)), i, "and back");
            }
            h.assertValueEqual(Buildable.byId("gem"), AssemblyTarget.IRON_FARM, "a saved pick of a turned-off entry shows the first one listed");
            h.assertValueEqual(Buildable.byId("crop"), AssemblyTarget.CROP, "while the others are as they were");
        });
        h.assertValueEqual(Buildable.all().size(), every, "turned back on, they are listed again");
        h.succeed();
    }

    @GameTest
    public void anAssemblerWorkingOnATurnedOffFarmKeepsWhatItHeldForThePlayer(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.FARM_ASSEMBLER);
        FarmAssemblerBlockEntity assembler = h.getBlockEntity(POS, FarmAssemblerBlockEntity.class);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        assembler.select(AssemblyTarget.GEM, player);
        h.assertValueEqual(assembler.accept(new ItemStack(Items.DIAMOND_BLOCK, 4)), 4, "the Gem Farm takes its diamond blocks");
        withOff(h, List.of("gem"), () -> {
            h.assertValueEqual(assembler.target(), AssemblyTarget.IRON_FARM, "turned off, the Assembler shows the first farm listed");
            h.assertValueEqual(assembler.accept(new ItemStack(Items.DIAMOND_BLOCK, 4)), 0, "and takes no more for the Gem Farm");
            h.assertTrue(assembler.materials().stream().anyMatch(s -> s.is(Items.DIAMOND_BLOCK)), "what it held is not lost");
            FarmAssemblerMenu menu = new FarmAssemblerMenu(1, player.getInventory(), assembler);
            h.assertTrue(menu.clickMenuButton(player, Buildable.indexOf(AssemblyTarget.CROP)), "picking another farm works");
            h.assertValueEqual(player.getInventory().countItem(Items.DIAMOND_BLOCK), 4, "and hands the diamond blocks back");
        });
        h.succeed();
    }

    @GameTest
    public void withEverythingTurnedOffNothingCanBeMade(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.FARM_ASSEMBLER);
        FarmAssemblerBlockEntity assembler = h.getBlockEntity(POS, FarmAssemblerBlockEntity.class);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        withOff(h, everything(), () -> {
            h.assertTrue(Buildable.all().isEmpty(), "the list is empty");
            h.assertValueEqual(Buildable.byIndex(3), AssemblyTarget.IRON_FARM, "a place still names something, which is turned off too");
            h.assertValueEqual(assembler.accept(new ItemStack(Items.SMOOTH_STONE, 4)), 0, "the Assembler takes nothing");
            h.assertFalse(assembler.isComplete(), "is never complete");
            h.assertFalse(assembler.build(h.getLevel()), "and builds nothing");
            h.assertFalse(new FarmAssemblerMenu(1, player.getInventory(), assembler).clickMenuButton(player, 0), "there is nothing to pick");
        });
        h.succeed();
    }

    @GameTest
    public void aPlacedFarmThatIsTurnedOffDoesNothingAndSaysSo(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.FARMS.get(FarmKind.SUGAR_CANE));
        FarmBlockEntity farm = h.getBlockEntity(POS, FarmBlockEntity.class);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        farm.energy().set(farm.energy().capacity());
        long full = farm.energy().stored();
        withOff(h, List.of("sugar_cane"), () -> {
            for (int i = 0; i < 20; i++) FarmBlockEntity.serverTick(h.getLevel(), farm.getBlockPos(), farm.getBlockState(), farm);
            h.assertValueEqual(farm.progress(), 0, "no progress while it is turned off");
            h.assertValueEqual(farm.energy().stored(), full, "and no power used");
            h.assertTrue(farm.isTurnedOff() && new FarmMenu(1, player.getInventory(), farm).turnedOff(), "its screen says it is turned off");
        });
        withOff(h, List.of("bamboo", "crop"), () -> h.assertFalse(farm.isTurnedOff(), "turning other farms off leaves it alone"));
        for (int i = 0; i < 20; i++) FarmBlockEntity.serverTick(h.getLevel(), farm.getBlockPos(), farm.getBlockState(), farm);
        h.assertTrue(farm.progress() > 0 && !new FarmMenu(1, player.getInventory(), farm).turnedOff(), "turned back on, it works again");

        // A data pack farm is turned off by its own name
        BlockPos at = POS.east(2);
        h.setBlock(at, ModBlocks.FARMS.get(FarmKind.CUSTOM));
        FarmBlockEntity custom = h.getBlockEntity(at, FarmBlockEntity.class);
        Identifier ruby = Identifier.parse("nexium_test:ruby_farm");
        custom.applyComponentsFromItemStack(new DataFarmTarget(ruby).icon());
        withOff(h, List.of(ruby.toString()), () -> {
            h.assertTrue(custom.isTurnedOff(), "a data pack farm turned off by its name");
            h.assertFalse(farm.isTurnedOff(), "and only that one");
        });
        h.succeed();
    }

    @GameTest
    public void theIronAndExperienceFarmsStopWhenTurnedOff(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        h.setBlock(POS, ModBlocks.IRON_FARM);
        IronFarmBlockEntity iron = h.getBlockEntity(POS, IronFarmBlockEntity.class);
        BlockPos at = POS.east(2);
        h.setBlock(at, ModBlocks.XP_FARM);
        XpFarmBlockEntity xp = h.getBlockEntity(at, XpFarmBlockEntity.class);
        iron.energy().set(iron.energy().capacity());
        xp.energy().set(xp.energy().capacity());
        long ironFull = iron.energy().stored();
        withOff(h, List.of("iron_farm", "xp_farm"), () -> {
            for (int i = 0; i < 10; i++) {
                IronFarmBlockEntity.serverTick(h.getLevel(), iron.getBlockPos(), iron.getBlockState(), iron);
                XpFarmBlockEntity.serverTick(h.getLevel(), xp.getBlockPos(), xp.getBlockState(), xp);
            }
            h.assertValueEqual(iron.energy().stored(), ironFull, "the Iron Farm uses no power while it is turned off");
            h.assertValueEqual(xp.experience(), 0L, "the Experience Farm banks nothing");
            h.assertTrue(new IronFarmMenu(1, player.getInventory(), iron).turnedOff(), "the Iron Farm's screen says why");
            h.assertTrue(new XpFarmMenu(1, player.getInventory(), xp).turnedOff(), "and so does the Experience Farm's");
        });
        IronFarmBlockEntity.serverTick(h.getLevel(), iron.getBlockPos(), iron.getBlockState(), iron);
        XpFarmBlockEntity.serverTick(h.getLevel(), xp.getBlockPos(), xp.getBlockState(), xp);
        h.assertTrue(iron.energy().stored() < ironFull && xp.experience() > 0, "turned back on, both work again");
        h.succeed();
    }

    @GameTest
    public void aTurnedOffHostileMobSwitchKeepsNothingAway(GameTestHelper h) {
        HostileMobSwitch setting = HostileMobSwitch.get(h.getLevel().getServer());
        boolean before = setting.isBlocking();
        setting.setBlocking(true);
        try {
            h.assertTrue(HostileMobSwitch.blocking(h.getLevel()) && !HostileMobSwitch.spawnEnemies(h.getLevel(), true), "a switch that is on keeps hostile mobs away");
            withOff(h, List.of("hostile_switch"), () -> {
                h.assertFalse(HostileMobSwitch.blocking(h.getLevel()), "turned off in the settings, it keeps nothing away");
                h.assertTrue(HostileMobSwitch.spawnEnemies(h.getLevel(), true), "hostile mobs spawn as usual");
                h.assertTrue(setting.isBlocking(), "and the switch keeps its own setting for when it is turned back on");
            });
            h.assertTrue(HostileMobSwitch.blocking(h.getLevel()), "turned back on, it works again");
        } finally {
            setting.setBlocking(before);
        }
        h.succeed();
    }

    @GameTest
    public void theQuestsOfWhatIsTurnedOffLeaveTheBookAndTheWebStillOpens(GameTestHelper h) {
        h.assertTrue(QuestBook.inPlay() == QuestBook.chapters(), "with nothing turned off the book is played as it is");
        withOff(h, List.of("crop", "gem", "hostile_switch", "diamond_aiot"), () -> {
            List<Chapter> book = QuestBook.inPlay();
            Set<String> keys = new java.util.HashSet<>();
            for (Chapter c : book) for (Quest q : c.quests()) keys.add(q.key());
            h.assertFalse(keys.contains("farms.crop") || keys.contains("morefarms.gem") || keys.contains("farms.hostile_switch"),
                    "the Crop Farm, Gem Farm and Hostile Mob Switch quests are left out");
            h.assertTrue(QuestBook.chapters().stream().flatMap(c -> c.quests().stream()).filter(q -> q.item() == net.nexium.registry.ModItems.AIOTS.get(net.nexium.aiot.AiotTier.DIAMOND))
                    .allMatch(q -> keys.contains(q.key())), "the Diamond AIOT has a recipe of its own, so its quest stays");
            h.assertTrue(QuestBook.problems(book).isEmpty(), "every need left names a quest in play: " + QuestBook.problems(book));
            // The quests that needed the Crop Farm need what it needed instead
            Quest crop = QuestBook.find("farms.crop");
            for (Chapter c : book) for (Quest q : c.quests()) {
                Quest original = QuestBook.find(q.key());
                if (original.needs().contains("farms.crop")) {
                    h.assertTrue(q.needs().containsAll(crop.needs()), q.key() + " needs what the Crop Farm needed: " + q.needs());
                }
            }
        });
        // Everything off at once: no chapter is left with nothing, and the whole web still finishes in one check
        withOff(h, everything(), () -> {
            List<Chapter> book = QuestBook.inPlay();
            h.assertTrue(book.stream().noneMatch(c -> c.quests().isEmpty()), "a chapter with nothing left is left out");
            h.assertTrue(QuestBook.problems(book).isEmpty(), "the web is sound: " + QuestBook.problems(book));
            ServerPlayer player = h.makeMockServerPlayerInLevel();
            player.getInventory().clearContent();
            for (Chapter c : book) for (Quest q : c.quests()) player.awardStat(q.goal() == QuestBook.Goal.GET
                    ? net.minecraft.stats.Stats.ITEM_CRAFTED.get(q.item()) : net.minecraft.stats.Stats.ITEM_USED.get(q.item()), q.count());
            // A left-out quest's item, held, finishes nothing
            player.getInventory().add(new ItemStack(net.nexium.essentials.registry.ModItems.FARMS.get(FarmKind.GEM)));
            Quests.check(player);
            Set<String> done = Quests.done(player);
            for (Chapter c : book) for (Quest q : c.quests()) h.assertTrue(done.contains(q.key()), "quest " + q.key() + " still finishes");
            h.assertFalse(done.contains("morefarms.gem"), "a left-out quest never finishes, so it gives no reward");
        });
        h.succeed();
    }

    @GameTest
    public void theServerSendsWhatIsTurnedOffWithTheFarmData(GameTestHelper h) {
        FarmDataPayload sent = new FarmDataPayload(Map.copyOf(FarmData.files()), List.of("gem", "nexium_test:ruby_farm"));
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        FarmDataPayload.STREAM_CODEC.encode(buf, sent);
        FarmDataPayload got = FarmDataPayload.STREAM_CODEC.decode(buf);
        h.assertValueEqual(got.off(), sent.off(), "the ids turned off arrive as sent");
        h.assertValueEqual(got.files().keySet(), sent.files().keySet(), "with the farm files");
        h.succeed();
    }
}
