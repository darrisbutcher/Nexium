package net.nexium.quest;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.nexium.Nexium;
import net.nexium.quest.QuestBook.Chapter;
import net.nexium.quest.QuestBook.Quest;
import net.nexium.registry.ModItems;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The quest system on the server: which quests a player has finished (saved on the player, kept through death), checking
 * the goals once a second, and the rewards: a few random items from the mod for each quest. Nothing is locked: every chapter and
 * every quest is open from the start, in any order. Quests count what the player has already done (the game's own statistics, or
 * what they hold), so nothing has to be repeated. Recipes are never locked by any of this (every Nexium recipe is unlocked on joining, see {@link RecipeUnlock}).
 */
public final class Quests {
    private static final AttachmentType<List<String>> DONE = AttachmentRegistry.create(Nexium.id("quests_done"),
            b -> b.persistent(Codec.STRING.listOf()).copyOnDeath());

    /** Quests whose goal is met but whose reward has not been collected yet (kept through death). */
    private static final AttachmentType<List<String>> UNCLAIMED = AttachmentRegistry.create(Nexium.id("quests_unclaimed"),
            b -> b.persistent(Codec.STRING.listOf()).copyOnDeath());

    /** Items that make no sense as a gift. */
    private static final java.util.Set<String> NOT_REWARDS = java.util.Set.of("guide", "captured_mob", "spent_fuel_rod", "pattern",
            "conduit_scanner", "level_emitter", "import_export_bus", "redstone_fuel_rod", "diamond_nugget", "drawer_key",
            // Every farm a data pack adds is this block: with no farm in it, it does nothing
            "custom_farm");
    /** Parts of a name that keep an item out of the rewards: the disks and their parts, barrels, every upgrade, builders, filters and connectors. */
    private static final java.util.List<String> NOT_REWARD_NAMES = java.util.List.of("disk", "_part", "barrel", "upgrade", "builder", "filter", "connector");

    /** Whether an item is a farm (a one-block farm or the barter and breeder farms): each is given as a reward only once, ever. */
    public static boolean isFarm(Item item) {
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
        return path.endsWith("_farm") || path.equals("piglin_barter") || path.equals("villager_breeder");
    }

    /** The reward items this player has received (kept through death). Farms stay in it for good; the rest are forgotten once the pool runs low. */
    private static final AttachmentType<List<String>> RECEIVED = AttachmentRegistry.create(Nexium.id("quest_rewards_received"),
            b -> b.persistent(Codec.STRING.listOf()).copyOnDeath());

    private static List<Item> pool;

    /** Every item the mod shows in its creative tabs (so not the retired ones), less the few that are not gifts, the Compressed blocks and the drawers. */
    public static synchronized List<Item> rewardPool() {
        if (pool == null) {
            List<Item> out = new ArrayList<>();
            for (Item item : ModItems.TAB_ORDER) add(out, item);
            for (Item item : net.nexium.essentials.registry.ModItems.TAB_ORDER) add(out, item);
            pool = List.copyOf(out);
        }
        return pool;
    }

    private static void add(List<Item> out, Item item) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
        String path = id.getPath();
        // Bulk blocks make poor gifts: no Compressed, Double and Triple Compressed blocks, and no drawers (the wooden ones, the Fluid
        // Drawer, the Compacting Drawer and the Drawer Controller)
        if (path.contains("compressed") || path.contains("drawer")) return;
        for (String part : NOT_REWARD_NAMES) if (path.contains(part)) return;
        if (!NOT_REWARDS.contains(path) && !out.contains(item)) out.add(item);
    }

    /**
     * Whether quests finish and pay out. Always on in the game; the client tests turn it off for every test but the quest ones, because a
     * random reward landing in a test's inventory (a Fluid Intake, a disk) changes what that test counts.
     */
    private static volatile boolean enabled = true;

    public static void setEnabled(boolean on) {
        enabled = on;
    }

    /** The fewest ticks between two refreshes one player may ask for, and when each last asked. */
    private static final int REFRESH_TICKS = 3;
    private static final java.util.Map<java.util.UUID, Integer> LAST_REFRESH = new java.util.HashMap<>();

    public static void init() {
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay().register(QuestStatePayload.TYPE, QuestStatePayload.STREAM_CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay().register(QuestRequestPayload.TYPE, QuestRequestPayload.STREAM_CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LAST_REFRESH.remove(handler.getPlayer().getUUID()));
        ServerPlayNetworking.registerGlobalReceiver(QuestRequestPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            // Every refresh rechecks every quest and sends the whole book, so a modified client asking each tick is answered at most every few ticks.
            // A claim always goes through (it is one quest, and cheap)
            if (payload.claim().isEmpty()) {
                int now = player.level().getServer().getTickCount();
                Integer last = LAST_REFRESH.put(player.getUUID(), now);
                if (last != null && now - last < REFRESH_TICKS) return;
            }
            check(player);
            if (!payload.claim().isEmpty()) claim(player, payload.claim());
            send(player, payload.open());
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 0) return;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!check(player).isEmpty()) send(player, false);
            }
        });
    }

    /** Quests that moved to another chapter keep what a player had done: the old key counts as the new one. */
    private static final java.util.Map<String, String> MOVED = java.util.Map.of("storage.disk", "digital.disk", "storage.bigdisk", "digital.bigdisk",
            "storage.filter", "digital.filter", "storage.tablet", "digital.tablet");

    private static Set<String> keys(List<String> saved) {
        Set<String> out = new LinkedHashSet<>();
        for (String key : saved) out.add(MOVED.getOrDefault(key, key));
        return out;
    }

    /** The keys of the quests this player has finished. */
    public static Set<String> done(ServerPlayer player) {
        return keys(player.getAttachedOrElse(DONE, List.of()));
    }

    /**
     * Whether a quest is open: every chapter is open from the start, but the quests of a chapter go in order, so a quest opens when
     * every quest before it in its chapter is done. (A quest finished before the quests were put in order stays finished.)
     */
    public static boolean isOpen(Chapter chapter, Quest quest, Set<String> done) {
        for (Quest q : chapter.quests()) {
            if (q == quest) return true;
            if (!done.contains(q.key())) return false;
        }
        return true;
    }

    /** The keys of the finished quests whose reward waits to be collected. */
    public static Set<String> unclaimed(ServerPlayer player) {
        return keys(player.getAttachedOrElse(UNCLAIMED, List.of()));
    }

    /** Collects the reward of a finished quest, once. Returns whether anything was given. */
    public static boolean claim(ServerPlayer player, String key) {
        Set<String> waiting = unclaimed(player);
        if (!waiting.remove(key)) return false;
        for (Chapter chapter : QuestBook.chapters()) {
            for (Quest q : chapter.quests()) {
                if (!q.key().equals(key)) continue;
                player.setAttached(UNCLAIMED, List.copyOf(waiting));
                reward(player, chapter, q);
                return true;
            }
        }
        return false;
    }

    /** How far a player is on a quest, from 0 to its count. */
    public static int progress(ServerPlayer player, Quest quest) {
        // A quest that takes a whole tag (any Drawer) counts every item in it, added together
        int fromStats = 0, held = 0;
        for (Item item : quest.items()) {
            fromStats += player.getStats().getValue(quest.goal() == QuestBook.Goal.GET ? Stats.ITEM_CRAFTED.get(item) : Stats.ITEM_USED.get(item));
            if (quest.goal() == QuestBook.Goal.GET) held += player.getInventory().countItem(item);
        }
        return Math.min(quest.count(), Math.max(fromStats, held));
    }

    /**
     * Finishes every quest whose goal is met, in any chapter, and returns the quests finished. The reward is not given: it waits
     * in the quest book until the player claims it (see {@link #claim}).
     */
    public static List<Quest> check(ServerPlayer player) {
        List<Quest> finished = new ArrayList<>();
        if (!enabled) return finished;
        Set<String> done = done(player);
        Set<String> waiting = unclaimed(player);
        {
            for (Chapter chapter : QuestBook.chapters()) {
                boolean open = true;
                boolean wasComplete = chapter.quests().stream().allMatch(q -> done.contains(q.key()));
                for (Quest q : chapter.quests()) {
                    // A quest opens when the ones before it in its chapter are done: until then it waits, whatever the player already has
                    if (done.contains(q.key())) continue;
                    if (!open || progress(player, q) < q.count()) {
                        open = false;
                        continue;
                    }
                    done.add(q.key());
                    waiting.add(q.key());
                    finished.add(q);
                    player.sendSystemMessage(Component.translatable("quest.nexium.completed", Component.translatable(q.nameKey())));
                }
                boolean complete = chapter.quests().stream().allMatch(q -> done.contains(q.key()));
                if (complete && !wasComplete) {
                    player.sendSystemMessage(Component.translatable("quest.nexium.chapter_completed", Component.translatable(chapter.nameKey())));
                }
            }
        }
        if (!finished.isEmpty()) {
            player.setAttached(DONE, List.copyOf(done));
            player.setAttached(UNCLAIMED, List.copyOf(waiting));
            player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.2F);
        }
        return finished;
    }

    /** Gives the random items for a finished quest and says so in chat. */
    private static void reward(ServerPlayer player, Chapter chapter, Quest quest) {
        RandomSource random = player.getRandom();
        List<ItemStack> given = rollFor(player, random, chapter);
        Component list = Component.empty();
        for (int i = 0; i < given.size(); i++) {
            ItemStack stack = given.get(i);
            enchantFully(stack, player.level().registryAccess(), random);
            if (i > 0) list = list.copy().append(", ");
            list = list.copy().append(stack.getCount() + " ").append(stack.getHoverName());
            ItemStack toGive = stack.copy();
            if (!player.getInventory().add(toGive)) player.spawnAtLocation(player.level(), toGive);
        }
        player.sendSystemMessage(Component.translatable("quest.nexium.reward", list));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.2F);
    }

    /** How many items a quest gives. */
    public static final int REWARD_ITEMS = 1;

    /** How many of the book's last chapters give the top items (the ones that weigh 1). The chapters before them never do. */
    public static final int TOP_CHAPTERS = 2;

    /** Whether the quests of the chapter at this place in the book (counting from 0) may give the top items. */
    public static boolean givesTopItems(int chapterIndex) {
        return chapterIndex >= QuestBook.chapters().size() - TOP_CHAPTERS;
    }

    /** The top items of the pool: the ones that weigh 1, the least. */
    public static Set<Item> topItems() {
        Set<Item> out = new java.util.HashSet<>();
        for (var e : rewardWeights().entrySet()) if (e.getValue() <= 1) out.add(e.getKey());
        return out;
    }

    /** The weight of an item that the data file does not list. */
    public static final int DEFAULT_WEIGHT = 5;
    private static java.util.Map<Item, Integer> weights;

    /**
     * How likely each reward item is, from {@code data/nexium/quest_reward_weights.json}: an item's chance is its weight over the total of the
     * pool's. Basic parts and early tools weigh 10, mid-game things 5 and the top ones (Nexium, netherite, the Redstone Reactor) 1. An item of
     * the pool that is not listed weighs {@value #DEFAULT_WEIGHT} (a game test keeps the file complete).
     */
    public static synchronized java.util.Map<Item, Integer> rewardWeights() {
        if (weights == null) {
            java.util.Map<Item, Integer> out = new java.util.LinkedHashMap<>();
            java.util.Map<String, Integer> listed = new java.util.HashMap<>();
            try (java.io.InputStream in = Quests.class.getResourceAsStream("/data/nexium/quest_reward_weights.json")) {
                if (in == null) throw new java.io.IOException("quest_reward_weights.json is missing");
                com.google.gson.JsonObject root = new com.google.gson.Gson().fromJson(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8), com.google.gson.JsonObject.class);
                for (var e : root.getAsJsonObject("weights").entrySet()) listed.put(e.getKey(), e.getValue().getAsInt());
            } catch (java.io.IOException | RuntimeException e) {
                Nexium.LOG.error("Could not read the quest reward weights", e);
            }
            for (Item item : rewardPool()) {
                String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
                out.put(item, Math.max(1, listed.getOrDefault(path, DEFAULT_WEIGHT)));
            }
            weights = java.util.Collections.unmodifiableMap(out);
        }
        return weights;
    }

    /** One item from the pool, picked by weight. */
    private static ItemStack roll(RandomSource random, Set<Item> excluded) {
        var all = rewardWeights();
        int total = 0;
        for (var e : all.entrySet()) if (!excluded.contains(e.getKey())) total += e.getValue();
        int pick = random.nextInt(total);
        for (var e : all.entrySet()) {
            if (excluded.contains(e.getKey())) continue;
            pick -= e.getValue();
            if (pick < 0) return new ItemStack(e.getKey());
        }
        throw new IllegalStateException("weights add up to " + total);
    }

    /** A quest's reward: {@code count} weighted random items, all different (a roll that repeats an item is rolled again). */
    public static List<ItemStack> rollDistinct(RandomSource random, int count) {
        return rollDistinct(random, count, Set.of());
    }

    /** Like {@link #rollDistinct(RandomSource, int)}, but never an item of {@code excluded}. */
    public static List<ItemStack> rollDistinct(RandomSource random, int count, Set<Item> excluded) {
        Set<Item> skip = new java.util.HashSet<>(excluded);
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            if (skip.size() >= rewardPool().size()) break;
            ItemStack stack = roll(random, skip);
            out.add(stack);
            skip.add(stack.getItem());
        }
        return out;
    }

    /**
     * What a player has not been given yet is rolled from: every item they have not received. Once fewer than a reward's worth of
     * ordinary items are left, the ordinary ones are forgotten and can come up again; farms are never forgotten.
     */
    public static Set<Item> receivedItems(ServerPlayer player) {
        Set<Item> out = new java.util.HashSet<>();
        for (String id : player.getAttachedOrElse(RECEIVED, List.<String>of())) {
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.Identifier.parse(id)).ifPresent(out::add);
        }
        return out;
    }

    /**
     * Puts every enchantment the item can take on it, each at its highest level (no curses). Enchantments that cannot go together
     * (Sharpness, Smite and Bane of Arthropods, Fortune and Silk Touch, the Protections...) are taken in a random order and the first of
     * each group wins, so a reward is a different but always complete item. An AIOT keeps both Fortune and Silk Touch, one of them inactive.
     * Items that cannot be enchanted are left alone.
     */
    public static void enchantFully(ItemStack stack, net.minecraft.core.HolderLookup.Provider registries, RandomSource random) {
        if (!stack.isDamageableItem() || !stack.has(net.minecraft.core.component.DataComponents.ENCHANTABLE)) return;
        var lookup = registries.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> all = new ArrayList<>();
        lookup.listElements().forEach(h -> {
            if (!h.is(net.minecraft.tags.EnchantmentTags.CURSE) && h.value().canEnchant(stack)) all.add(h);
        });
        java.util.Collections.shuffle(all, new java.util.Random(random.nextLong()));
        boolean aiot = stack.getItem() instanceof net.nexium.aiot.AiotItem;
        List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> chosen = new ArrayList<>();
        for (var h : all) {
            boolean fits = true;
            for (var c : chosen) {
                boolean miningPair = aiot && (h.is(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH) || h.is(net.minecraft.world.item.enchantment.Enchantments.FORTUNE))
                        && (c.is(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH) || c.is(net.minecraft.world.item.enchantment.Enchantments.FORTUNE));
                if (!miningPair && !net.minecraft.world.item.enchantment.Enchantment.areCompatible(h, c)) { fits = false; break; }
            }
            if (fits) chosen.add(h);
        }
        for (var h : chosen) stack.enchant(h, h.value().getMaxLevel());
        if (aiot) net.nexium.aiot.AiotEnchanting.normalize(stack, null);
    }

    /** Rolls the reward of a finished quest of this chapter: the top items only come from the last {@value #TOP_CHAPTERS} chapters. */
    public static List<ItemStack> rollFor(ServerPlayer player, RandomSource random, Chapter chapter) {
        return rollFor(player, random, givesTopItems(QuestBook.chapters().indexOf(chapter)));
    }

    /** Rolls a reward for a player from the whole pool, the top items too (see {@link #rollFor(ServerPlayer, RandomSource, boolean)}). */
    public static List<ItemStack> rollFor(ServerPlayer player, RandomSource random) {
        return rollFor(player, random, true);
    }

    /**
     * Rolls a reward for a player from the items they have not received, and remembers it. {@code topItems} says whether the quest's
     * chapter may give the top items (see {@link #givesTopItems}): when it may not, they are left out of the roll.
     */
    public static List<ItemStack> rollFor(ServerPlayer player, RandomSource random, boolean topItems) {
        Set<Item> received = receivedItems(player);
        Set<Item> barred = topItems ? Set.of() : topItems();
        long ordinaryLeft = rewardPool().stream().filter(i -> !isFarm(i) && !received.contains(i) && !barred.contains(i)).count();
        if (ordinaryLeft < REWARD_ITEMS) received.removeIf(i -> !isFarm(i));
        Set<Item> skip = new java.util.HashSet<>(received);
        skip.addAll(barred);
        List<ItemStack> given = rollDistinct(random, REWARD_ITEMS, skip);
        for (ItemStack s : given) received.add(s.getItem());
        player.setAttached(RECEIVED, received.stream().map(i -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).toString()).sorted().toList());
        return given;
    }

    private static boolean contains(List<ItemStack> stacks, ItemStack stack) {
        for (ItemStack have : stacks) if (ItemStack.isSameItemSameComponents(have, stack)) return true;
        return false;
    }

    /** Sends the player the state of the whole book. {@code open} makes the client open the screen. */
    public static void send(ServerPlayer player, boolean open) {
        Set<String> done = done(player);
        Set<String> waiting = unclaimed(player);
        List<QuestStatePayload.Entry> entries = new ArrayList<>();
        for (Chapter chapter : QuestBook.chapters()) {
            for (Quest q : chapter.quests()) {
                boolean isDone = done.contains(q.key());
                entries.add(new QuestStatePayload.Entry(q.key(), isDone ? q.count() : progress(player, q), isDone, waiting.contains(q.key())));
            }
        }
        ServerPlayNetworking.send(player, new QuestStatePayload(open, entries));
    }

    private Quests() {}
}
