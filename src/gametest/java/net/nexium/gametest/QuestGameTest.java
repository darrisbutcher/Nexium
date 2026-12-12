package net.nexium.gametest;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.nexium.drawer.DrawerBlock;
import net.nexium.drawer.DrawerWood;
import net.nexium.quest.QuestBook;
import net.nexium.quest.QuestBook.Chapter;
import net.nexium.quest.QuestBook.Quest;
import net.nexium.quest.QuestStatePayload;
import net.nexium.quest.Quests;
import net.nexium.quest.RecipeUnlock;
import net.nexium.registry.ModBlocks;
import net.nexium.registry.ModItems;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The quest system: its data is complete, quests open as the quests they need are done, progress counts what the player already has, and rewards are Nexium items. */
public class QuestGameTest {
    private static JsonObject lang() {
        return new Gson().fromJson(new InputStreamReader(QuestGameTest.class.getResourceAsStream("/assets/nexium/lang/en_us.json"), StandardCharsets.UTF_8), JsonObject.class);
    }

    @GameTest
    public void theQuestBookIsCompleteAndHasText(GameTestHelper h) {
        List<Chapter> chapters = QuestBook.chapters();
        h.assertTrue(chapters.size() == 13, "thirteen chapters, found " + chapters.size());
        JsonObject lang = lang();
        Set<String> keys = new HashSet<>();
        for (Chapter c : chapters) {
            h.assertTrue(c.icon() != Items.AIR, "chapter " + c.id() + " has a real icon");
            h.assertTrue(lang.has(c.nameKey()) && lang.has(c.descKey()), "chapter " + c.id() + " has its text");
            h.assertTrue(!c.quests().isEmpty(), "chapter " + c.id() + " has quests");
            for (Quest q : c.quests()) {
                h.assertTrue(q.item() != Items.AIR, "quest " + q.key() + " names a real item");
                h.assertTrue(q.count() >= 1 && q.count() <= 64, "quest " + q.key() + " has a sensible count");
                h.assertTrue(keys.add(q.key()), "quest " + q.key() + " is listed once");
                h.assertTrue(lang.has(q.nameKey()) && lang.has(q.descKey()), "quest " + q.key() + " has its text");
            }
        }
        h.assertTrue(QuestBook.totalQuests() >= 30, "there are plenty of quests: " + QuestBook.totalQuests());
        h.succeed();
    }

    @GameTest
    public void theQuestsMakeASoundWeb(GameTestHelper h) {
        List<Chapter> chapters = QuestBook.chapters();
        h.assertTrue(QuestBook.problems(chapters).isEmpty(), "every need is a real quest and none loops: " + QuestBook.problems(chapters));
        int open = 0, crossLinks = 0, branching = 0;
        for (Chapter c : chapters) {
            java.util.Map<String, Integer> opens = new java.util.HashMap<>();
            for (Quest q : c.quests()) {
                if (q.needs().isEmpty()) open++;
                for (String need : q.needs()) {
                    h.assertTrue(!need.equals(q.key()), q.key() + " does not need itself");
                    if (!need.startsWith(c.id() + ".")) crossLinks++;
                    opens.merge(need, 1, Integer::sum);
                }
            }
            for (int n : opens.values()) if (n > 1) branching++;
            // Every quest of a chapter has its own spot on the map, and every link runs to the right
            var spots = QuestBook.layout(c);
            h.assertValueEqual(spots.size(), c.quests().size(), "every quest of " + c.id() + " is on its map");
            Set<String> taken = new HashSet<>();
            for (var e : spots.entrySet()) {
                h.assertTrue(taken.add(e.getValue().column() + "/" + e.getValue().row()), e.getKey().key() + " has a spot of its own");
                for (String need : e.getKey().needs()) {
                    Quest n = QuestBook.find(need);
                    if (n.chapter().equals(c.id())) h.assertTrue(spots.get(n).column() < e.getValue().column(), need + " is left of " + e.getKey().key());
                }
            }
        }
        h.assertTrue(open >= 10, "plenty of quests are open from the start: " + open);
        h.assertTrue(crossLinks >= 10, "chapters lead into each other: " + crossLinks + " links between chapters");
        h.assertTrue(branching >= 15, "finishing a quest often opens several: " + branching);
        h.succeed();
    }

    @GameTest(maxTicks = 80)
    public void aQuestOpensOnceWhatItNeedsIsDone(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        h.assertTrue(Quests.done(player).isEmpty(), "nothing is done at the start");
        Quest connector = QuestBook.find("storage.connector"), terminal = QuestBook.find("storage.terminal"), bus = QuestBook.find("storage.bus"),
                drive = QuestBook.find("storage.drive"), disk = QuestBook.find("digital.disk");
        h.assertTrue(Quests.isOpen(connector, Quests.done(player)), "a quest that needs nothing is open from the start");
        // The Crafting Terminal, held with the Storage Connector not made: it waits
        player.getInventory().add(new ItemStack(terminal.item(), terminal.count()));
        h.assertTrue(Quests.check(player).isEmpty(), "a quest does not count while what it needs is not done");
        h.assertTrue(!Quests.isOpen(terminal, Quests.done(player)), "it is closed");
        // The Connector: it finishes, and opens both the Terminal (held all along, so it finishes in the same pass) and the Conduit
        player.getInventory().add(new ItemStack(connector.item(), connector.count()));
        List<Quest> done = Quests.check(player);
        h.assertTrue(done.contains(connector) && done.contains(terminal), "the Connector and the held Terminal finish together: " + done);
        h.assertTrue(Quests.isOpen(bus, Quests.done(player)) && Quests.isOpen(drive, Quests.done(player)), "one quest opened several");
        // A quest of another chapter waits on this one: the 16k disk, held, finishes once the Disk Drive does
        player.getInventory().add(new ItemStack(disk.item(), disk.count()));
        h.assertTrue(Quests.check(player).isEmpty(), "the 16k Disk waits for the Disk Drive of the Storage chapter");
        player.getInventory().add(new ItemStack(drive.item(), drive.count()));
        done = Quests.check(player);
        h.assertTrue(done.contains(drive) && done.contains(disk), "and finishes with it: " + done);
        // A quest that waits on a later chapter finishes in the same check as that chapter's quest
        Quest cell = QuestBook.find("batteries.nexium_battery");
        h.assertTrue(cell.needs().contains("nexium.ingots"), "the Nexium Battery waits on the Nexium chapter");
        // The whole book at once: every quest finishes in one check, whatever chapter its needs are in
        player.getInventory().clearContent();
        for (Chapter c : QuestBook.chapters()) for (Quest q : c.quests()) player.awardStat(q.goal() == QuestBook.Goal.GET
                ? net.minecraft.stats.Stats.ITEM_CRAFTED.get(q.item()) : net.minecraft.stats.Stats.ITEM_USED.get(q.item()), q.count());
        Quests.check(player);
        for (Chapter c : QuestBook.chapters()) for (Quest q : c.quests()) h.assertTrue(Quests.done(player).contains(q.key()), "quest " + q.key() + " is done");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void rewardsAreRandomItemsFromTheMod(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        Chapter c = QuestBook.chapters().getFirst();
        Quest q = c.quests().getFirst();
        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(q.item(), q.count()));
        Quests.check(player);
        // Finishing a quest gives nothing yet: the reward waits to be claimed
        h.assertTrue(Quests.unclaimed(player).contains(q.key()), "a finished quest's reward waits to be claimed");
        h.assertValueEqual(player.getInventory().countItem(q.item()), q.count(), "nothing is given until it is claimed");
        h.assertTrue(Quests.claim(player, q.key()), "claiming gives the reward");
        h.assertTrue(!Quests.claim(player, q.key()), "a reward can be claimed only once");
        h.assertTrue(!Quests.unclaimed(player).contains(q.key()), "and is no longer waiting");
        Set<Item> allowed = new java.util.HashSet<>(Quests.rewardPool());
        // A roll can be the very item the quest asks for (it then joins that stack), so count everything held beyond what the test put in
        int held = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.isEmpty()) continue;
            if (stack.getItem() != q.item()) h.assertTrue(allowed.contains(stack.getItem()), "only items from the mod are given, found " + stack);
            held += stack.getCount();
        }
        int rewards = held - q.count();
        h.assertTrue(rewards >= Quests.REWARD_ITEMS, "the reward was given: " + rewards);
        h.succeed();
    }

    @GameTest(maxTicks = 100)
    public void noRewardItemComesTwiceUntilTheyRunOutAndFarmsNeverRepeat(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(11);
        Set<Item> seen = new java.util.HashSet<>();
        Set<Item> farms = new java.util.HashSet<>();
        long ordinary = Quests.rewardPool().stream().filter(i -> !Quests.isFarm(i)).count();
        int rolls = (int) ordinary / Quests.REWARD_ITEMS - 1;
        for (int r = 0; r < rolls; r++) {
            for (ItemStack s : Quests.rollFor(player, random)) h.assertTrue(seen.add(s.getItem()), s + " was given twice before the items ran out");
        }
        // Many more rewards than there are items: ordinary items start over, but a farm never comes twice
        for (int r = 0; r < 400; r++) {
            for (ItemStack s : Quests.rollFor(player, random)) if (Quests.isFarm(s.getItem())) h.assertTrue(farms.add(s.getItem()), s + " (a farm) was given twice");
        }
        h.assertTrue(farms.stream().allMatch(Quests::isFarm) && !farms.isEmpty(), "farms were given");
        h.succeed();
    }

    @GameTest(maxTicks = 100)
    public void theTopItemsOnlyComeFromTheLastTwoChapters(GameTestHelper h) {
        List<Chapter> chapters = QuestBook.chapters();
        for (int i = 0; i < chapters.size(); i++) {
            h.assertValueEqual(Quests.givesTopItems(i), i >= chapters.size() - 2, "chapter " + i + " of " + chapters.size());
        }
        Set<Item> top = Quests.topItems();
        h.assertTrue(top.size() >= 20, "there are top items: " + top.size());
        h.assertTrue(top.contains(ModItems.NEXIUM_INGOT) && top.contains(ModItems.NEXIUM_BLOCK), "Nexium is among them");
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(13);
        // The first chapter never gives one, over many more rewards than there are items (the ordinary ones start over)
        ServerPlayer early = h.makeMockServerPlayerInLevel();
        for (int r = 0; r < 1500; r++) {
            for (ItemStack s : Quests.rollFor(early, random, chapters.getFirst())) h.assertTrue(!top.contains(s.getItem()), s + " is a top item from the first chapter");
        }
        // The last chapter does
        ServerPlayer late = h.makeMockServerPlayerInLevel();
        boolean gotOne = false;
        for (int r = 0; r < 1500 && !gotOne; r++) {
            for (ItemStack s : Quests.rollFor(late, random, chapters.getLast())) gotOne |= top.contains(s.getItem());
        }
        h.assertTrue(gotOne, "the last chapter gives top items");
        h.succeed();
    }

    @GameTest
    public void toolAndArmorRewardsHaveEveryEnchantment(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(5);
        var enchantments = registries.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        for (Item item : List.of(Items.DIAMOND_PICKAXE, Items.DIAMOND_SWORD, Items.DIAMOND_CHESTPLATE, Items.BOW, net.nexium.registry.ModItems.NEXIUM_BOOTS)) {
            ItemStack stack = new ItemStack(item);
            Quests.enchantFully(stack, registries, random);
            var held = stack.getEnchantments();
            h.assertTrue(!held.isEmpty(), item + " is enchanted");
            enchantments.listElements().forEach(e -> {
                if (e.is(net.minecraft.tags.EnchantmentTags.CURSE) || !e.value().canEnchant(new ItemStack(item))) return;
                boolean blocked = false;
                for (var other : held.keySet()) if (!net.minecraft.world.item.enchantment.Enchantment.areCompatible(e, other)) blocked = true;
                h.assertTrue(held.getLevel(e) == e.value().getMaxLevel() || blocked, item + " has " + e.getRegisteredName() + " at its top level or a rival of it");
            });
        }
        ItemStack aiot = new ItemStack(net.nexium.registry.ModItems.AIOTS.get(net.nexium.aiot.AiotTier.DIAMOND));
        Quests.enchantFully(aiot, registries, random);
        h.assertTrue(!aiot.getEnchantments().isEmpty() && aiot.has(net.nexium.registry.ModComponents.INACTIVE_ENCHANTMENTS), "an AIOT keeps Fortune and Silk Touch, one of them inactive");
        ItemStack stick = new ItemStack(Items.STICK);
        Quests.enchantFully(stick, registries, random);
        h.assertTrue(stick.getEnchantments().isEmpty(), "things that are not tools are left alone");
        h.succeed();
    }

    @GameTest
    public void someItemsAreNeverRewards(GameTestHelper h) {
        var paths = Quests.rewardPool().stream().map(i -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getPath()).toList();
        for (String path : paths) {
            for (String part : List.of("disk", "_part", "barrel", "upgrade", "builder", "filter", "connector", "scanner", "emitter", "fuel_rod", "diamond_nugget", "drawer_key")) {
                h.assertTrue(!path.contains(part), path + " is not a reward item");
            }
        }
        h.succeed();
    }

    @GameTest
    public void aRewardIsThreeDifferentItemsOneOfEach(GameTestHelper h) {
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(7);
        for (int run = 0; run < 2000; run++) {
            List<ItemStack> given = Quests.rollDistinct(random, 3);
            h.assertValueEqual(given.size(), 3, "three items");
            for (int i = 0; i < given.size(); i++) {
                h.assertValueEqual(given.get(i).getCount(), 1, "one of each, never combined");
                for (int j = i + 1; j < given.size(); j++) h.assertTrue(given.get(i).getItem() != given.get(j).getItem(), "no item twice in one reward");
            }
        }
        h.succeed();
    }

    @GameTest
    public void heavierItemsAreRolledMoreOften(GameTestHelper h) {
        var weights = Quests.rewardWeights();
        h.assertValueEqual(weights.size(), Quests.rewardPool().size(), "every reward item has a weight");
        for (var e : weights.entrySet()) h.assertTrue(e.getValue() >= 1, "a positive weight: " + e.getKey());
        long basic = weights.values().stream().filter(w -> w == 10).count(), top = weights.values().stream().filter(w -> w == 1).count();
        h.assertTrue(basic >= 20 && top >= 20, "basic and top things are both listed: " + basic + " and " + top);
        // Over many rewards, the share of a weight-10 item is about ten times a weight-1 item's
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(11);
        int basicRolls = 0, topRolls = 0;
        for (int run = 0; run < 20_000; run++) {
            for (ItemStack stack : Quests.rollDistinct(random, 3)) {
                int w = weights.get(stack.getItem());
                if (w == 10) basicRolls++;
                else if (w == 1) topRolls++;
            }
        }
        double perBasic = (double) basicRolls / basic, perTop = (double) topRolls / top;
        h.assertTrue(perBasic > perTop * 6 && perBasic < perTop * 14, "a basic item comes up about ten times as often as a top one: " + perBasic + " vs " + perTop);
        // Every item of the data file is a reward item and none is missing
        int listed = 0;
        try (var in = Quests.class.getResourceAsStream("/data/nexium/quest_reward_weights.json")) {
            var root = new com.google.gson.Gson().fromJson(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8), com.google.gson.JsonObject.class);
            listed = root.getAsJsonObject("weights").size();
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        h.assertValueEqual(listed, Quests.rewardPool().size(), "every reward item is listed in the data file");
        h.succeed();
    }

    @GameTest
    public void theRewardPoolIsTheModsItemsWithoutTheOddOnes(GameTestHelper h) {
        List<Item> pool = Quests.rewardPool();
        h.assertTrue(pool.size() > 100, "a big pool: " + pool.size());
        for (Item item : pool) {
            var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            h.assertTrue(id.getNamespace().equals("nexium"), "only the mod's own items: " + id);
            h.assertTrue(!java.util.Set.of("guide", "captured_mob", "spent_fuel_rod").contains(id.getPath()), "not " + id);
            h.assertTrue(!id.getPath().contains("compressed"), "no Compressed blocks: " + id);
            h.assertTrue(!id.getPath().contains("drawer"), "no drawers: " + id);
        }
        h.assertTrue(pool.contains(ModItems.NEXIUM_INGOT) && pool.contains(ModItems.NEXIUM_BLOCK), "Nexium items are among them");
        h.succeed();
    }

    @GameTest(maxTicks = 20)
    public void theStateTravelsToTheScreen(GameTestHelper h) {
        QuestStatePayload payload = new QuestStatePayload(true, List.of(new QuestStatePayload.Entry("storage.connector", 1, true, true),
                new QuestStatePayload.Entry("power.conduit", 3, false, false)));
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        QuestStatePayload.STREAM_CODEC.encode(buf, payload);
        QuestStatePayload back = QuestStatePayload.STREAM_CODEC.decode(buf);
        h.assertTrue(back.open(), "the open flag");
        h.assertValueEqual(back.entries(), payload.entries(), "the entries");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void aDrawerOfAnyWoodFinishesTheDrawerQuest(GameTestHelper h) {
        Quest drawer = QuestBook.find("storage.drawer");
        h.assertTrue(drawer != null && drawer.tag() != null, "the drawer quest takes a whole tag of items");
        for (DrawerBlock d : ModBlocks.ALL_DRAWERS) {
            h.assertTrue(drawer.items().contains(d.asItem()), "every drawer counts, not " + d + " left out");
        }
        // Crafted: a poplar drawer, not the oak one the quest names
        ServerPlayer crafted = h.makeMockServerPlayerInLevel();
        crafted.awardStat(Stats.ITEM_CRAFTED.get(ModBlocks.DRAWERS.get(DrawerWood.POPLAR)[0].asItem()));
        h.assertTrue(Quests.check(crafted).stream().anyMatch(q -> q.key().equals("storage.drawer")), "crafting a poplar drawer finishes the quest");
        // Held: a spruce 2x2 drawer
        ServerPlayer held = h.makeMockServerPlayerInLevel();
        held.getInventory().add(new ItemStack(ModBlocks.DRAWERS.get(DrawerWood.SPRUCE)[2]));
        h.assertTrue(Quests.check(held).stream().anyMatch(q -> q.key().equals("storage.drawer")), "so does holding a spruce 2x2 drawer");
        // Anything else does not
        ServerPlayer other = h.makeMockServerPlayerInLevel();
        other.awardStat(Stats.ITEM_CRAFTED.get(Items.STICK));
        other.getInventory().add(new ItemStack(Items.OAK_PLANKS, 8));
        h.assertTrue(Quests.check(other).isEmpty(), "a stick and planks are not a drawer");
        // A quest with no tag still wants exactly its item
        Quest connector = QuestBook.find("storage.connector");
        h.assertTrue(connector.tag() == null && connector.items().size() == 1, "a quest without a tag names one item");
        h.succeed();
    }

    @GameTest(maxTicks = 40)
    public void everyNexiumRecipeIsInTheRecipeBookFromTheStart(GameTestHelper h) {
        // The mock player joins the server like a real one, which unlocks them
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        List<RecipeHolder<?>> mine = h.getLevel().getServer().getRecipeManager().getLearnableRecipes().stream()
                .filter(r -> r.id().identifier().getNamespace().equals("nexium")).toList();
        h.assertTrue(mine.size() > 300, "the mod has plenty of recipes: " + mine.size());
        for (RecipeHolder<?> recipe : mine) {
            h.assertTrue(player.getRecipeBook().contains(recipe.id()), "unlocked when the player joined: " + recipe.id().identifier());
        }
        h.assertTrue(!player.getRecipeBook().contains(ResourceKey.create(Registries.RECIPE, Identifier.withDefaultNamespace("crafting_table"))),
                "the game's own recipes unlock the way they always do");
        // Unlocking again (after a reload, say) gives back what is missing and nothing else
        List<RecipeHolder<?>> some = mine.subList(0, 3);
        player.resetRecipes(some);
        h.assertTrue(!player.getRecipeBook().contains(some.getFirst().id()), "a recipe taken away is gone");
        h.assertTrue(RecipeUnlock.unlock(player) > 0, "unlocking gives it back");
        for (RecipeHolder<?> recipe : some) h.assertTrue(player.getRecipeBook().contains(recipe.id()), "back: " + recipe.id().identifier());
        h.assertTrue(RecipeUnlock.unlock(player) == 0, "nothing is unlocked twice");
        h.succeed();
    }
}
