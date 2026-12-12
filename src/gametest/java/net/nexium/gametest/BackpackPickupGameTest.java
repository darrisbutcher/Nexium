package net.nexium.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.nexium.essentials.backpack.BackpackContents;
import net.nexium.essentials.backpack.BackpackMenu;
import net.nexium.essentials.backpack.BackpackModuleItem;
import net.nexium.essentials.backpack.BackpackModuleType;
import net.nexium.essentials.backpack.BackpackModules;
import net.nexium.essentials.backpack.BackpackPickup;
import net.nexium.essentials.backpack.Backpacks;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.essentials.registry.ModItems;
import net.nexium.essentials.slots.ExtraSlots;
import net.nexium.filter.FilterData;
import net.nexium.filter.FilterMenu;
import net.nexium.registry.ModComponents;

/**
 * The Backpack's Magnet, Sort and Void modules: the Magnet pulls dropped items into the Backpack within its range and puts what you
 * walk over there first, both as far as its filter lets them through and the Backpack has room; the Void destroys what is on its
 * list (never enchanted, renamed or filled items, never with nothing listed); the Sort module sorts the slots when the screen closes;
 * and the Magnet and Void filters are edited from the Backpack's screen or with the module in hand.
 */
public class BackpackPickupGameTest {
    private static final BlockPos CENTER = new BlockPos(4, 2, 4);

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        ExtraSlots.of(player).clearContent();
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(CENTER)));
        return player;
    }

    private static ItemStack module(BackpackModuleType type) {
        return new ItemStack(ModItems.BACKPACK_MODULES.get(type));
    }

    /** A module that only lets these items through (a whitelist), or everything but them (a blacklist). */
    private static ItemStack filtered(BackpackModuleType type, boolean whitelist, Item... items) {
        ItemStack module = module(type);
        List<ItemStack> entries = new ArrayList<>();
        for (int i = 0; i < FilterData.SIZE; i++) entries.add(i < items.length ? new ItemStack(items[i]) : ItemStack.EMPTY);
        module.set(ModComponents.FILTER, FilterData.empty(false).withEntries(entries).withWhitelist(whitelist));
        return module;
    }

    private static ItemStack backpackOf(ItemStack... modules) {
        ItemStack backpack = new ItemStack(ModItems.BACKPACK);
        List<ItemStack> list = new ArrayList<>(List.of(modules));
        while (list.size() < BackpackModules.SLOTS) list.add(ItemStack.EMPTY);
        BackpackModules.setSlots(backpack, list);
        return backpack;
    }

    private static ServerPlayer wearing(GameTestHelper h, ItemStack backpack) {
        ServerPlayer player = player(h);
        ExtraSlots.of(player).setItem(ExtraSlots.BACKPACK, backpack);
        return player;
    }

    /** A dropped item two blocks from the player, ready to be picked up. */
    private static ItemEntity drop(GameTestHelper h, ServerPlayer player, ItemStack stack, double away) {
        ItemEntity item = new ItemEntity(h.getLevel(), player.getX() + away, player.getY(), player.getZ(), stack);
        item.setNoPickUpDelay();
        h.getLevel().addFreshEntity(item);
        return item;
    }

    private static int inInventory(ServerPlayer player, Item item) {
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(item)) n += player.getInventory().getItem(i).getCount();
        return n;
    }

    private static int inBackpack(ServerPlayer player, Item item) {
        return BackpackContents.count(ExtraSlots.of(player).backpack(), item);
    }

    // ---------------------------------------------------------------- the Magnet

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theMagnetPullsDroppedItemsWithinItsRangeIntoTheBackpack(GameTestHelper h) {
        ServerPlayer player = wearing(h, backpackOf(module(BackpackModuleType.MAGNET)));
        int range = BackpackPickup.range();
        h.assertValueEqual(range, 6, "the range is 6 blocks by default");
        ItemEntity cobble = drop(h, player, new ItemStack(Items.COBBLESTONE, 10), 3);
        ItemEntity diamonds = drop(h, player, new ItemStack(Items.DIAMOND, 2), 5);
        ItemEntity far = drop(h, player, new ItemStack(Items.GOLD_INGOT, 4), range + 3);

        BackpackPickup.pull(player);
        h.assertValueEqual(inBackpack(player, Items.COBBLESTONE), 10, "the cobblestone went into the Backpack");
        h.assertValueEqual(inBackpack(player, Items.DIAMOND), 2, "and the diamonds");
        h.assertTrue(cobble.isRemoved() && diamonds.isRemoved(), "the dropped items are gone");
        h.assertTrue(!far.isRemoved() && inBackpack(player, Items.GOLD_INGOT) == 0, "the gold out of range is left where it is");
        h.assertTrue(player.getInventory().isEmpty(), "and nothing went into the inventory");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theMagnetKeepsToItsFilter(GameTestHelper h) {
        ServerPlayer player = wearing(h, backpackOf(filtered(BackpackModuleType.MAGNET, true, Items.DIAMOND)));
        ItemEntity cobble = drop(h, player, new ItemStack(Items.COBBLESTONE, 10), 2);
        ItemEntity diamonds = drop(h, player, new ItemStack(Items.DIAMOND, 2), 2);
        BackpackPickup.pull(player);
        h.assertValueEqual(inBackpack(player, Items.DIAMOND), 2, "a whitelist takes what is listed");
        h.assertTrue(diamonds.isRemoved() && !cobble.isRemoved() && inBackpack(player, Items.COBBLESTONE) == 0, "and leaves the rest");
        // The players stand on the same spot: clear what the first left on the ground, or the second would take it too
        cobble.discard();

        ServerPlayer other = wearing(h, backpackOf(filtered(BackpackModuleType.MAGNET, false, Items.DIAMOND)));
        ItemEntity cobble2 = drop(h, other, new ItemStack(Items.COBBLESTONE, 10), 2);
        ItemEntity diamonds2 = drop(h, other, new ItemStack(Items.DIAMOND, 2), 2);
        BackpackPickup.pull(other);
        h.assertTrue(cobble2.isRemoved() && inBackpack(other, Items.COBBLESTONE) == 10, "a blacklist takes everything but what is listed");
        h.assertTrue(!diamonds2.isRemoved() && inBackpack(other, Items.DIAMOND) == 0, "the listed diamonds stay on the ground");

        ServerPlayer empty = wearing(h, backpackOf(filtered(BackpackModuleType.MAGNET, true)));
        ItemEntity gold = drop(h, empty, new ItemStack(Items.GOLD_INGOT), 2);
        BackpackPickup.pull(empty);
        h.assertTrue(!gold.isRemoved(), "a whitelist with nothing on it takes nothing");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theMagnetTakesNothingBeforeItIsFilterSetOrWhileItIsOffOrMissing(GameTestHelper h) {
        ItemStack off = module(BackpackModuleType.MAGNET);
        off.set(ModComponents.MODULE_OFF, net.minecraft.util.Unit.INSTANCE);
        ServerPlayer switchedOff = wearing(h, backpackOf(off));
        ItemEntity a = drop(h, switchedOff, new ItemStack(Items.COBBLESTONE, 4), 2);
        BackpackPickup.pull(switchedOff);
        h.assertTrue(!a.isRemoved() && inBackpack(switchedOff, Items.COBBLESTONE) == 0, "a switched-off Magnet pulls nothing");

        ServerPlayer without = wearing(h, backpackOf(module(BackpackModuleType.FEEDING)));
        ItemEntity b = drop(h, without, new ItemStack(Items.COBBLESTONE, 4), 2);
        BackpackPickup.pull(without);
        h.assertTrue(!b.isRemoved(), "a Backpack with no Magnet pulls nothing");

        ServerPlayer bare = player(h);
        ItemEntity c = drop(h, bare, new ItemStack(Items.COBBLESTONE, 4), 2);
        BackpackPickup.pull(bare);
        h.assertTrue(!c.isRemoved(), "and no Backpack at all pulls nothing");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void whatYouWalkOverGoesIntoTheBackpackBeforeTheInventory(GameTestHelper h) {
        ServerPlayer player = wearing(h, backpackOf(module(BackpackModuleType.MAGNET)));
        ItemEntity item = drop(h, player, new ItemStack(Items.COBBLESTONE, 12), 0);
        item.playerTouch(player);
        h.assertValueEqual(inBackpack(player, Items.COBBLESTONE), 12, "walking over it puts it in the Backpack");
        h.assertValueEqual(inInventory(player, Items.COBBLESTONE), 0, "not the inventory");
        h.assertTrue(item.isRemoved(), "and the item is gone");

        ServerPlayer plain = wearing(h, backpackOf(module(BackpackModuleType.FEEDING)));
        ItemEntity item2 = drop(h, plain, new ItemStack(Items.COBBLESTONE, 12), 0);
        item2.playerTouch(plain);
        h.assertValueEqual(inInventory(plain, Items.COBBLESTONE), 12, "without a Magnet it is a normal pickup");
        h.assertValueEqual(inBackpack(plain, Items.COBBLESTONE), 0, "into the inventory");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theMagnetNeverPutsABackpackInTheBackpack(GameTestHelper h) {
        ServerPlayer player = wearing(h, backpackOf(module(BackpackModuleType.MAGNET)));
        ItemEntity near = drop(h, player, new ItemStack(ModItems.BACKPACK), 3);
        BackpackPickup.pull(player);
        h.assertFalse(near.isRemoved(), "the Magnet leaves a Backpack lying on the ground");
        h.assertValueEqual(inBackpack(player, ModItems.BACKPACK), 0, "it is not in the worn Backpack");

        ItemEntity under = drop(h, player, new ItemStack(ModItems.BACKPACK), 0);
        under.playerTouch(player);
        h.assertValueEqual(inBackpack(player, ModItems.BACKPACK), 0, "walking over one does not put it in the Backpack either");
        h.assertValueEqual(inInventory(player, ModItems.BACKPACK), 1, "it is a normal pickup, into the inventory");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void aFullBackpackLeavesTheRestToTheInventory(GameTestHelper h) {
        ItemStack backpack = backpackOf(module(BackpackModuleType.MAGNET));
        List<ItemStack> slots = new ArrayList<>();
        slots.add(new ItemStack(Items.COBBLESTONE, BackpackContents.STACK_MAX - 24));
        for (int i = 1; i < BackpackContents.SIZE; i++) slots.add(new ItemStack(Items.DIAMOND_SWORD));
        BackpackContents.write(backpack, slots);
        ServerPlayer player = wearing(h, backpack);

        ItemEntity item = drop(h, player, new ItemStack(Items.COBBLESTONE, 100), 0);
        item.playerTouch(player);
        h.assertValueEqual(inBackpack(player, Items.COBBLESTONE), BackpackContents.STACK_MAX, "the Backpack took what fits: its one stack is full");
        h.assertValueEqual(inInventory(player, Items.COBBLESTONE), 76, "and the other 76 went to the inventory, the normal way");
        h.assertTrue(item.isRemoved(), "the item is gone");

        ItemEntity more = drop(h, player, new ItemStack(Items.COBBLESTONE, 5), 2);
        BackpackPickup.pull(player);
        h.assertTrue(!more.isRemoved() && more.getItem().getCount() == 5, "the Magnet pulls nothing in when there is no room: it never fills the inventory");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theMagnetKeepsToThePickupRulesOfTheGame(GameTestHelper h) {
        ServerPlayer player = wearing(h, backpackOf(module(BackpackModuleType.MAGNET)));
        ItemEntity delayed = new ItemEntity(h.getLevel(), player.getX() + 1, player.getY(), player.getZ(), new ItemStack(Items.COBBLESTONE, 4));
        delayed.setPickUpDelay(40);
        h.getLevel().addFreshEntity(delayed);
        ItemEntity thrown = drop(h, player, new ItemStack(Items.DIRT, 4), 1);
        thrown.setThrower(player);
        ItemEntity forSomeoneElse = drop(h, player, new ItemStack(Items.GRAVEL, 4), 1);
        forSomeoneElse.setTarget(UUID.randomUUID());
        ItemEntity forMe = drop(h, player, new ItemStack(Items.SAND, 4), 1);
        forMe.setTarget(player.getUUID());

        BackpackPickup.pull(player);
        h.assertTrue(!delayed.isRemoved(), "an item still in its pickup delay is left");
        h.assertTrue(!thrown.isRemoved(), "what you threw yourself is left, so you can throw something away");
        h.assertTrue(!forSomeoneElse.isRemoved(), "an item kept for another player is left");
        h.assertTrue(forMe.isRemoved() && inBackpack(player, Items.SAND) == 4, "one kept for you is taken");

        // Walking over them: the Magnet does not take them either (the game's own pickup then applies its rules)
        delayed.playerTouch(player);
        thrown.playerTouch(player);
        h.assertValueEqual(inBackpack(player, Items.COBBLESTONE) + inBackpack(player, Items.DIRT), 0, "nor does it take them when you walk over them");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theMagnetAndTheVoidWorkWhileTheScreenIsOpen(GameTestHelper h) {
        ServerPlayer player = wearing(h, backpackOf(module(BackpackModuleType.MAGNET), filtered(BackpackModuleType.VOID, true, Items.GRAVEL)));
        Backpacks.open(player, Backpacks.EQUIPPED);
        BackpackMenu menu = (BackpackMenu) player.containerMenu;
        ItemEntity cobble = drop(h, player, new ItemStack(Items.COBBLESTONE, 6), 2);
        ItemEntity gravel = drop(h, player, new ItemStack(Items.GRAVEL, 6), 0);
        BackpackPickup.pull(player);
        gravel.playerTouch(player);
        int shown = 0;
        for (ItemStack stack : menu.storedStacks()) if (stack.is(Items.COBBLESTONE)) shown += stack.getCount();
        h.assertValueEqual(shown, 6, "the open screen shows the cobblestone that was pulled in");
        h.assertTrue(cobble.isRemoved() && gravel.isRemoved(), "the cobblestone was taken and the gravel destroyed");
        h.assertValueEqual(inBackpack(player, Items.GRAVEL) + inInventory(player, Items.GRAVEL), 0, "the gravel is nowhere");
        player.closeContainer();
        h.assertValueEqual(inBackpack(player, Items.COBBLESTONE), 6, "and the Backpack kept it after the screen closed");
        h.succeed();
    }

    // ---------------------------------------------------------------- the Void

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theVoidDestroysWhatIsOnItsList(GameTestHelper h) {
        ServerPlayer player = wearing(h, backpackOf(filtered(BackpackModuleType.VOID, true, Items.COBBLESTONE, Items.GRAVEL)));
        ItemEntity cobble = drop(h, player, new ItemStack(Items.COBBLESTONE, 30), 0);
        ItemEntity gravel = drop(h, player, new ItemStack(Items.GRAVEL, 30), 0);
        ItemEntity diamond = drop(h, player, new ItemStack(Items.DIAMOND, 3), 0);
        cobble.playerTouch(player);
        gravel.playerTouch(player);
        diamond.playerTouch(player);
        h.assertTrue(cobble.isRemoved() && gravel.isRemoved(), "the listed items are destroyed when you walk over them");
        h.assertValueEqual(inInventory(player, Items.COBBLESTONE) + inInventory(player, Items.GRAVEL) + inBackpack(player, Items.COBBLESTONE), 0, "none of it reached you");
        h.assertValueEqual(inInventory(player, Items.DIAMOND), 3, "what is not listed is picked up as usual");

        // A magnet from elsewhere pulls with the game's own pickup: the Void takes it the same way
        ItemEntity pulled = drop(h, player, new ItemStack(Items.COBBLESTONE, 8), 4);
        pulled.playerTouch(player);
        h.assertTrue(pulled.isRemoved() && inInventory(player, Items.COBBLESTONE) == 0, "an item pulled in by another magnet is destroyed too");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theVoidDestroysNothingUntilSomethingIsListed(GameTestHelper h) {
        ServerPlayer fresh = wearing(h, backpackOf(module(BackpackModuleType.VOID)));
        ItemEntity a = drop(h, fresh, new ItemStack(Items.COBBLESTONE, 5), 0);
        a.playerTouch(fresh);
        h.assertValueEqual(inInventory(fresh, Items.COBBLESTONE), 5, "a new Void module destroys nothing");

        // A slip of the whitelist button on an empty list must not wipe out everything
        ServerPlayer blacklist = wearing(h, backpackOf(filtered(BackpackModuleType.VOID, false)));
        ItemEntity b = drop(h, blacklist, new ItemStack(Items.COBBLESTONE, 5), 0);
        b.playerTouch(blacklist);
        h.assertValueEqual(inInventory(blacklist, Items.COBBLESTONE), 5, "an empty blacklist destroys nothing either");

        ServerPlayer except = wearing(h, backpackOf(filtered(BackpackModuleType.VOID, false, Items.DIAMOND)));
        ItemEntity c = drop(h, except, new ItemStack(Items.COBBLESTONE, 5), 0);
        ItemEntity d = drop(h, except, new ItemStack(Items.DIAMOND, 2), 0);
        c.playerTouch(except);
        d.playerTouch(except);
        h.assertTrue(c.isRemoved() && inInventory(except, Items.COBBLESTONE) == 0, "a blacklist with something on it destroys all but that");
        h.assertValueEqual(inInventory(except, Items.DIAMOND), 2, "so the diamonds are kept");

        ItemStack off = filtered(BackpackModuleType.VOID, true, Items.COBBLESTONE);
        off.set(ModComponents.MODULE_OFF, net.minecraft.util.Unit.INSTANCE);
        ServerPlayer switchedOff = wearing(h, backpackOf(off));
        ItemEntity e = drop(h, switchedOff, new ItemStack(Items.COBBLESTONE, 5), 0);
        e.playerTouch(switchedOff);
        h.assertValueEqual(inInventory(switchedOff, Items.COBBLESTONE), 5, "a switched-off Void destroys nothing");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theVoidNeverDestroysEnchantedRenamedOrFilledItems(GameTestHelper h) {
        ServerPlayer player = wearing(h, backpackOf(filtered(BackpackModuleType.VOID, true, Items.DIAMOND_SWORD, Items.SHULKER_BOX, Items.BUNDLE)));
        ItemEntity plain = drop(h, player, new ItemStack(Items.DIAMOND_SWORD), 0);
        plain.playerTouch(player);
        h.assertTrue(plain.isRemoved() && inInventory(player, Items.DIAMOND_SWORD) == 0, "a plain sword on the list is destroyed");

        ItemStack enchanted = new ItemStack(Items.DIAMOND_SWORD);
        enchanted.enchant(h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 1);
        ItemStack renamed = new ItemStack(Items.DIAMOND_SWORD);
        renamed.set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"));
        ItemStack filledBox = new ItemStack(Items.SHULKER_BOX);
        filledBox.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
        ItemStack emptyBox = new ItemStack(Items.SHULKER_BOX);
        for (ItemStack kept : List.of(enchanted, renamed, filledBox)) {
            ItemEntity e = drop(h, player, kept.copy(), 0);
            e.playerTouch(player);
            h.assertTrue(e.isRemoved() && inInventory(player, kept.getItem()) >= 1, "an enchanted, renamed or filled item on the list is picked up, not destroyed");
            player.getInventory().clearContent();
        }
        ItemEntity empty = drop(h, player, emptyBox, 0);
        empty.playerTouch(player);
        h.assertTrue(empty.isRemoved() && inInventory(player, Items.SHULKER_BOX) == 0, "an empty shulker box on the list is destroyed");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theVoidWinsOverTheMagnetAndLeavesWhatYouThrew(GameTestHelper h) {
        ServerPlayer player = wearing(h, backpackOf(module(BackpackModuleType.MAGNET), filtered(BackpackModuleType.VOID, true, Items.COBBLESTONE)));
        ItemEntity cobble = drop(h, player, new ItemStack(Items.COBBLESTONE, 9), 2);
        ItemEntity dirt = drop(h, player, new ItemStack(Items.DIRT, 9), 2);
        BackpackPickup.pull(player);
        h.assertTrue(dirt.isRemoved() && inBackpack(player, Items.DIRT) == 9, "the Magnet takes what is not on the Void's list");
        h.assertTrue(!cobble.isRemoved() && inBackpack(player, Items.COBBLESTONE) == 0, "but never brings in what the Void is for");
        cobble.playerTouch(player);
        h.assertTrue(cobble.isRemoved() && inBackpack(player, Items.COBBLESTONE) + inInventory(player, Items.COBBLESTONE) == 0, "when you touch it, the Void destroys it");

        ItemEntity thrown = drop(h, player, new ItemStack(Items.COBBLESTONE, 9), 0);
        thrown.setThrower(player);
        thrown.playerTouch(player);
        h.assertValueEqual(inInventory(player, Items.COBBLESTONE), 9, "what you threw yourself is not destroyed: picking it up again is the game's normal pickup");
        h.succeed();
    }

    // ---------------------------------------------------------------- Sort

    private static List<ItemStack> scattered() {
        List<ItemStack> slots = new ArrayList<>();
        slots.add(new ItemStack(Items.DIRT, 5));
        slots.add(new ItemStack(Items.APPLE, 3));
        slots.add(ItemStack.EMPTY);
        slots.add(new ItemStack(Items.COBBLESTONE, 7));
        slots.add(new ItemStack(Items.DIRT, 2));
        while (slots.size() < BackpackContents.SIZE) slots.add(ItemStack.EMPTY);
        return slots;
    }

    private static String order(ItemStack backpack) {
        StringBuilder out = new StringBuilder();
        for (ItemStack stack : BackpackContents.read(backpack)) {
            if (stack.isEmpty()) continue;
            if (out.length() > 0) out.append(' ');
            out.append(stack.getItem().toString().replace("minecraft:", "")).append('x').append(stack.getCount());
        }
        return out.toString();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theSortModuleSortsTheBackpackWhenItsScreenCloses(GameTestHelper h) {
        ItemStack backpack = backpackOf(module(BackpackModuleType.SORT));
        BackpackContents.write(backpack, scattered());
        ServerPlayer player = wearing(h, backpack);
        Backpacks.open(player, Backpacks.EQUIPPED);
        h.assertValueEqual(order(backpack), "dirtx5 applex3 cobblestonex7 dirtx2", "opening the screen sorts nothing");
        player.closeContainer();
        h.assertValueEqual(order(ExtraSlots.of(player).backpack()), "applex3 cobblestonex7 dirtx7", "closing it sorts A to Z and merges the dirt");
        h.assertTrue(BackpackContents.read(ExtraSlots.of(player).backpack()).get(3).isEmpty(), "with the empty slots at the end");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void withoutAnActiveSortModuleNothingIsSorted(GameTestHelper h) {
        ItemStack off = module(BackpackModuleType.SORT);
        off.set(ModComponents.MODULE_OFF, net.minecraft.util.Unit.INSTANCE);
        ItemStack switchedOff = backpackOf(off);
        BackpackContents.write(switchedOff, scattered());
        ServerPlayer a = wearing(h, switchedOff);
        Backpacks.open(a, Backpacks.EQUIPPED);
        a.closeContainer();
        h.assertValueEqual(order(ExtraSlots.of(a).backpack()), "dirtx5 applex3 cobblestonex7 dirtx2", "a switched-off Sort module leaves the slots as they are");

        ItemStack none = backpackOf(module(BackpackModuleType.FEEDING));
        BackpackContents.write(none, scattered());
        ServerPlayer b = wearing(h, none);
        Backpacks.open(b, Backpacks.EQUIPPED);
        b.closeContainer();
        h.assertValueEqual(order(ExtraSlots.of(b).backpack()), "dirtx5 applex3 cobblestonex7 dirtx2", "and so does a Backpack without one");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void goingToAFilterEditorIsNotClosingTheScreenForTheSortModule(GameTestHelper h) {
        ItemStack backpack = backpackOf(module(BackpackModuleType.SORT), module(BackpackModuleType.MAGNET));
        BackpackContents.write(backpack, scattered());
        ServerPlayer player = wearing(h, backpack);
        Backpacks.open(player, Backpacks.EQUIPPED);
        ((BackpackMenu) player.containerMenu).clickMenuButton(player, BackpackMenu.BTN_FILTER_MODULE + 1);
        h.assertTrue(player.containerMenu instanceof FilterMenu, "the Magnet's filter editor is open");
        h.assertValueEqual(order(ExtraSlots.of(player).backpack()), "dirtx5 applex3 cobblestonex7 dirtx2", "the slots are not sorted on the way to the editor");
        player.closeContainer();
        h.runAfterDelay(3, () -> {
            h.assertTrue(player.containerMenu instanceof BackpackMenu, "closing the editor brings the Backpack's screen back");
            h.assertValueEqual(order(ExtraSlots.of(player).backpack()), "dirtx5 applex3 cobblestonex7 dirtx2", "with the slots as they were");
            player.closeContainer();
            h.assertValueEqual(order(ExtraSlots.of(player).backpack()), "applex3 cobblestonex7 dirtx7", "and closing that screen for good sorts them");
            h.succeed();
        });
    }

    // ---------------------------------------------------------------- the filter editor

    @GameTest(environment = EssentialsEnvironment.ID)
    public void aModulesFilterIsEditedFromTheBackpacksScreenAndKeptOnTheModule(GameTestHelper h) {
        ServerPlayer player = wearing(h, backpackOf(module(BackpackModuleType.FEEDING), module(BackpackModuleType.MAGNET)));
        Backpacks.open(player, Backpacks.EQUIPPED);
        BackpackMenu menu = (BackpackMenu) player.containerMenu;

        menu.clickMenuButton(player, BackpackMenu.BTN_FILTER_MODULE);
        h.assertTrue(player.containerMenu instanceof BackpackMenu, "the Feeding module has no filter: its Filter button opens nothing");
        menu.clickMenuButton(player, BackpackMenu.BTN_FILTER_MODULE + 1);
        h.assertTrue(player.containerMenu instanceof FilterMenu, "the Magnet's Filter button opens the filter editor");
        FilterMenu editor = (FilterMenu) player.containerMenu;
        h.assertTrue(editor.advanced() && !editor.whitelist(), "with the Advanced Filter's buttons, a new Magnet's filter being a blacklist (it takes everything)");

        editor.setCarried(new ItemStack(Items.DIAMOND));
        editor.clicked(0, 0, ContainerInput.PICKUP, player);
        editor.clickMenuButton(player, FilterMenu.BTN_WHITELIST);
        ItemStack saved = BackpackModules.find(ExtraSlots.of(player).backpack(), BackpackModuleType.MAGNET);
        FilterData data = saved.get(ModComponents.FILTER);
        h.assertTrue(data != null && data.whitelist() && data.entries().get(0).is(Items.DIAMOND), "the edit was written to the module in the Backpack: a whitelist with a diamond");
        h.assertTrue(BackpackModuleItem.lets(saved, new ItemStack(Items.DIAMOND)) && !BackpackModuleItem.lets(saved, new ItemStack(Items.DIRT)), "and the Magnet now takes only diamonds");

        player.closeContainer();
        h.runAfterDelay(3, () -> {
            h.assertTrue(player.containerMenu instanceof BackpackMenu, "closing the editor goes back to the Backpack's screen");
            ItemStack still = BackpackModules.find(ExtraSlots.of(player).backpack(), BackpackModuleType.MAGNET);
            h.assertTrue(still.has(ModComponents.FILTER), "and the filter is still on the module");
            h.succeed();
        });
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void aModuleInHandOpensItsFilterAndTheFilterTravelsWithIt(GameTestHelper h) {
        ServerPlayer player = player(h);
        player.setItemInHand(InteractionHand.MAIN_HAND, module(BackpackModuleType.VOID));
        InteractionResult result = ModItems.BACKPACK_MODULES.get(BackpackModuleType.VOID).use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        h.assertTrue(result == InteractionResult.SUCCESS && player.containerMenu instanceof FilterMenu, "right-clicking a Void module opens the filter editor");
        FilterMenu editor = (FilterMenu) player.containerMenu;
        h.assertTrue(editor.whitelist(), "a new Void module is a whitelist: it destroys what is listed");
        editor.setCarried(new ItemStack(Items.GRAVEL));
        editor.clicked(0, 0, ContainerInput.PICKUP, player);
        ItemStack held = player.getMainHandItem();
        h.assertTrue(BackpackModuleItem.lets(held, new ItemStack(Items.GRAVEL)) && !BackpackModuleItem.lets(held, new ItemStack(Items.DIRT)), "the module in hand now destroys gravel");
        player.closeContainer();

        // Fitted in a Backpack, it keeps its filter
        ItemStack backpack = backpackOf(held.copy());
        h.assertTrue(BackpackModuleItem.lets(BackpackModules.find(backpack, BackpackModuleType.VOID), new ItemStack(Items.GRAVEL)), "the filter stays on the module in a Backpack");

        player.setItemInHand(InteractionHand.MAIN_HAND, module(BackpackModuleType.FEEDING));
        ModItems.BACKPACK_MODULES.get(BackpackModuleType.FEEDING).use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        h.assertTrue(!(player.containerMenu instanceof FilterMenu), "a module with no filter opens no editor");
        h.succeed();
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theFilterModulesTooltipsSayWhatTheyDo(GameTestHelper h) {
        ServerPlayer player = player(h);
        java.util.function.BiFunction<ItemStack, String, Boolean> says = (stack, key) -> {
            for (Component line : stack.getTooltipLines(Item.TooltipContext.of(h.getLevel()), player, net.minecraft.world.item.TooltipFlag.NORMAL)) {
                if (line.getContents() instanceof TranslatableContents t && t.getKey().equals(key)) return true;
            }
            return false;
        };
        h.assertTrue(says.apply(module(BackpackModuleType.MAGNET), "tooltip.nexium.module_filter.magnet.open"), "a new Magnet module says it takes everything");
        h.assertTrue(says.apply(filtered(BackpackModuleType.MAGNET, true, Items.DIAMOND), "tooltip.nexium.module_filter.magnet.only"), "a whitelist says it takes only what is listed");
        h.assertTrue(says.apply(module(BackpackModuleType.VOID), "tooltip.nexium.module_filter.void.none"), "a new Void module says it destroys nothing");
        h.assertTrue(says.apply(filtered(BackpackModuleType.VOID, false, Items.DIAMOND), "tooltip.nexium.module_filter.void.except"), "a Void blacklist says it destroys everything except");
        h.assertTrue(!says.apply(module(BackpackModuleType.SORT), "tooltip.nexium.module_filter.edit"), "the Sort module has no filter to edit");
        h.succeed();
    }

    // ---------------------------------------------------------------- the modules themselves

    private static ItemStack craft(GameTestHelper h, String pattern, java.util.Map<Character, Item> key) {
        List<ItemStack> grid = new ArrayList<>();
        for (char c : pattern.toCharArray()) grid.add(c == '.' ? ItemStack.EMPTY : new ItemStack(key.get(c)));
        CraftingInput input = CraftingInput.of(3, 3, grid);
        java.util.Optional<RecipeHolder<CraftingRecipe>> recipe = h.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel());
        return recipe.map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theNewModulesCraftFromTheirRecipesAndFitTheSlots(GameTestHelper h) {
        h.assertTrue(craft(h, "IRIRMRIRI", java.util.Map.of('I', Items.COPPER_NUGGET, 'R', Items.REDSTONE, 'M', ModItems.MAGNET))
                .is(ModItems.BACKPACK_MODULES.get(BackpackModuleType.MAGNET)), "copper nuggets, redstone and a Magnet make the Magnet module");
        h.assertTrue(craft(h, "ICIBHBICI", java.util.Map.of('I', Items.COPPER_NUGGET, 'C', Items.COMPARATOR, 'B', Items.BOOK, 'H', Items.HOPPER))
                .is(ModItems.BACKPACK_MODULES.get(BackpackModuleType.SORT)), "copper nuggets, comparators, books and a hopper make the Sort module");
        h.assertTrue(craft(h, "IOIOTOIOI", java.util.Map.of('I', Items.COPPER_NUGGET, 'O', Items.OBSIDIAN, 'T', ModItems.TRASH_CAN))
                .is(ModItems.BACKPACK_MODULES.get(BackpackModuleType.VOID)), "copper nuggets, obsidian and a Trash Can make the Void module");

        ServerPlayer player = wearing(h, backpackOf());
        BackpackMenu menu = new BackpackMenu(1, player.getInventory(), Backpacks.EQUIPPED);
        for (BackpackModuleType type : List.of(BackpackModuleType.MAGNET, BackpackModuleType.SORT, BackpackModuleType.VOID)) {
            h.assertTrue(menu.getSlot(0).mayPlace(module(type)), type + " fits a module slot");
            h.assertTrue(!type.retired() && !type.alwaysOn(), type + " is current and has a switch");
        }
        h.assertTrue(BackpackModuleType.MAGNET.filtered() && BackpackModuleType.VOID.filtered() && !BackpackModuleType.SORT.filtered(), "the Magnet and the Void have filters, the Sort module has not");
        h.assertValueEqual(BackpackModules.SLOTS, 6, "the Backpack still has six module slots, though there are nine modules now");
        h.succeed();
    }
}
