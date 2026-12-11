package net.nexium.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.nexium.energy.CellMenu;
import net.nexium.energy.CellSource;
import net.nexium.energy.ItemEnergy;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.essentials.slots.ExtraSlots;
import net.nexium.jetpack.JetpackFlight;
import net.nexium.jetpack.JetpackItem;
import net.nexium.jetpack.JetpackTier;
import net.nexium.registry.ModComponents;
import net.nexium.registry.ModItems;

/**
 * The Jetpack: it is worn in the wings slot without gliding, flies on the charge of the cell inside it (8 NE a tick thrusting, 4 hovering) and
 * stops when that runs out, keeps a cell in step with its own screen, and takes armor enchantments. There are three: the Iron one makes short
 * hops (no hover, a limited thrust between landings), the Diamond one is the original and the Nexium one flies faster; each is made from the one
 * below at a smithing table, which keeps its cell and settings.
 */
public class JetpackGameTest {
    private static final Input JUMP = new Input(false, false, false, false, true, false, false);
    private static final Input NONE = new Input(false, false, false, false, false, false, false);

    private static ServerPlayer player(GameTestHelper h) {
        @SuppressWarnings("removal")
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        ExtraSlots.of(player).clearContent();
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(2, 6, 2))));
        player.setOnGround(false);
        return player;
    }

    private static ItemStack jetpackWith(long charge) {
        return jetpackWith(ModItems.JETPACK, charge);
    }

    private static ItemStack jetpackWith(Item item, long charge) {
        ItemStack jetpack = new ItemStack(item);
        ItemStack cell = new ItemStack(ModItems.IRON_CELL);
        if (charge > 0) cell.set(ModComponents.BATTERY_CHARGE, charge);
        ItemEnergy.setCell(jetpack, cell);
        return jetpack;
    }

    @GameTest
    public void theWingsSlotTakesAJetpackButItNeverGlides(GameTestHelper h) {
        ItemStack jetpack = new ItemStack(ModItems.JETPACK);
        h.assertTrue(ExtraSlots.isWings(jetpack), "the wings slot takes a Jetpack");
        h.assertTrue(!ExtraSlots.canGlideWith(jetpack), "but it does not glide like an elytra");
        h.assertTrue(new ExtraSlots().canPlaceItem(ExtraSlots.WINGS, jetpack), "and the slot accepts it");
        h.succeed();
    }

    @GameTest
    public void aJumpInTheAirStartsFlightAndEachTickCostsByWhatYouDo(GameTestHelper h) {
        ServerPlayer player = player(h);
        ExtraSlots.of(player).setItem(ExtraSlots.WINGS, jetpackWith(100));
        player.setLastClientInput(NONE);
        JetpackFlight.tick(player);
        h.assertTrue(player.getAbilities().mayfly, "a charged Jetpack allows flight");
        h.assertTrue(!player.getAbilities().flying, "but it does not start by itself");
        player.setLastClientInput(JUMP);
        JetpackFlight.tick(player);
        h.assertTrue(player.getAbilities().flying, "a jump in the air takes off");
        h.assertValueEqual(ItemEnergy.stored(ExtraSlots.of(player).wings()), 92L, "thrusting costs 8 NE a tick");
        player.setLastClientInput(NONE);
        JetpackFlight.tick(player);
        h.assertValueEqual(ItemEnergy.stored(ExtraSlots.of(player).wings()), 88L, "hovering costs 4");
        h.assertTrue(player.getAbilities().flying, "and it keeps flying");
        h.succeed();
    }

    @GameTest
    public void whenTheCellRunsOutFlightEndsAndYouFall(GameTestHelper h) {
        ServerPlayer player = player(h);
        ExtraSlots.of(player).setItem(ExtraSlots.WINGS, jetpackWith(9));
        player.setLastClientInput(JUMP);
        JetpackFlight.tick(player);
        h.assertTrue(player.getAbilities().flying, "it takes off with 9 NE");
        h.assertValueEqual(ItemEnergy.stored(ExtraSlots.of(player).wings()), 1L, "8 used");
        JetpackFlight.tick(player);
        h.assertTrue(!player.getAbilities().flying && !player.getAbilities().mayfly, "with 1 NE left, flight ends");
        player.setLastClientInput(JUMP);
        JetpackFlight.tick(player);
        h.assertTrue(!player.getAbilities().mayfly, "and cannot start again without charge");
        h.succeed();
    }

    @GameTest
    public void withHoverOffFlightLastsOnlyWhileJumpIsHeld(GameTestHelper h) {
        ServerPlayer player = player(h);
        ItemStack jetpack = jetpackWith(1_000);
        jetpack.set(ModComponents.JETPACK_HOVER_OFF, net.minecraft.util.Unit.INSTANCE);
        ExtraSlots.of(player).setItem(ExtraSlots.WINGS, jetpack);
        player.setLastClientInput(JUMP);
        JetpackFlight.tick(player);
        h.assertTrue(player.getAbilities().flying, "holding jump lifts off");
        h.assertValueEqual(ItemEnergy.stored(jetpack), 992L, "thrusting costs 8");
        player.setLastClientInput(NONE);
        JetpackFlight.tick(player);
        h.assertTrue(!player.getAbilities().flying, "letting go ends the flight: you drop");
        h.assertValueEqual(ItemEnergy.stored(jetpack), 992L, "and nothing is used while dropping");
        h.assertTrue(player.getAbilities().mayfly, "but the Jetpack is still ready");
        player.setLastClientInput(JUMP);
        JetpackFlight.tick(player);
        h.assertTrue(player.getAbilities().flying, "a jump in the air takes off again");
        h.succeed();
    }

    @GameTest
    public void withTheEngineOffThereIsNoFlightAndNoDrain(GameTestHelper h) {
        ServerPlayer player = player(h);
        ExtraSlots.of(player).setItem(ExtraSlots.WINGS, jetpackWith(1_000));
        ItemStack jetpack = ExtraSlots.of(player).wings();
        JetpackFlight.toggle(player, JetpackFlight.ENGINE);
        h.assertTrue(jetpack.has(ModComponents.JETPACK_ENGINE_OFF), "the engine key switches it off");
        player.setLastClientInput(JUMP);
        JetpackFlight.tick(player);
        h.assertTrue(!player.getAbilities().mayfly && !player.getAbilities().flying, "no flight with the engine off");
        h.assertValueEqual(ItemEnergy.stored(jetpack), 1_000L, "and no power used");
        JetpackFlight.toggle(player, JetpackFlight.ENGINE);
        h.assertTrue(!jetpack.has(ModComponents.JETPACK_ENGINE_OFF), "the key switches it back on");
        JetpackFlight.tick(player);
        h.assertTrue(player.getAbilities().flying, "and a jump in the air flies again");
        JetpackFlight.toggle(player, JetpackFlight.HOVER_SWITCH);
        h.assertTrue(jetpack.has(ModComponents.JETPACK_HOVER_OFF), "the hover key switches hover off");
        JetpackFlight.toggle(player, JetpackFlight.HOVER_SWITCH);
        h.assertTrue(!jetpack.has(ModComponents.JETPACK_HOVER_OFF), "and on again");
        h.succeed();
    }

    @GameTest
    public void takingTheJetpackOffTakesFlightAwayAndCreativeIsLeftAlone(GameTestHelper h) {
        ServerPlayer player = player(h);
        ExtraSlots.of(player).setItem(ExtraSlots.WINGS, jetpackWith(1000));
        JetpackFlight.tick(player);
        h.assertTrue(player.getAbilities().mayfly, "flight is allowed while it is worn");
        ExtraSlots.of(player).setItem(ExtraSlots.WINGS, ItemStack.EMPTY);
        JetpackFlight.tick(player);
        h.assertTrue(!player.getAbilities().mayfly, "and gone once it is taken off");
        ServerPlayer creative = player(h);
        creative.setGameMode(GameType.CREATIVE);
        ExtraSlots.of(creative).setItem(ExtraSlots.WINGS, jetpackWith(0));
        creative.getAbilities().mayfly = true;
        JetpackFlight.tick(creative);
        h.assertTrue(creative.getAbilities().mayfly, "creative flight is not touched");
        h.succeed();
    }

    @GameTest
    public void theCellScreenKeepsTheCellInTheItem(GameTestHelper h) {
        ServerPlayer player = player(h);
        ItemStack jetpack = new ItemStack(ModItems.JETPACK);
        player.setItemInHand(InteractionHand.MAIN_HAND, jetpack);
        CellMenu menu = new CellMenu(1, player.getInventory(), CellSource.MAIN_HAND);
        ItemStack cell = new ItemStack(ModItems.GOLD_CELL);
        cell.set(ModComponents.BATTERY_CHARGE, 5_000L);
        h.assertTrue(menu.getSlot(0).mayPlace(cell) && !menu.getSlot(0).mayPlace(new ItemStack(ModItems.JETPACK)), "the slot takes cells only");
        menu.getSlot(0).set(cell);
        h.assertValueEqual(ItemEnergy.stored(jetpack), 5_000L, "a cell put in the screen is in the Jetpack");
        ItemEnergy.extract(jetpack, 1_000, false);
        menu.broadcastChanges();
        h.assertValueEqual(ItemEnergy.stored(menu.getSlot(0).getItem()), 4_000L, "and the screen follows what the Jetpack uses");
        menu.getSlot(0).set(ItemStack.EMPTY);
        h.assertTrue(!ItemEnergy.chargeable(jetpack), "taking the cell out leaves the Jetpack with none");
        h.succeed();
    }

    @GameTest
    public void everyTierIsAJetpackThatTheWingsSlotTakes(GameTestHelper h) {
        h.assertValueEqual(JetpackItem.tierOf(new ItemStack(ModItems.IRON_JETPACK)), JetpackTier.IRON, "the Iron Jetpack");
        h.assertValueEqual(JetpackItem.tierOf(new ItemStack(ModItems.JETPACK)), JetpackTier.DIAMOND, "nexium:jetpack is the Diamond one: Jetpacks made before there were tiers keep their flight");
        h.assertValueEqual(JetpackItem.tierOf(new ItemStack(ModItems.NEXIUM_JETPACK)), JetpackTier.NEXIUM, "the Nexium Jetpack");
        h.assertTrue(JetpackItem.tierOf(new ItemStack(Items.ELYTRA)) == null, "an elytra is no Jetpack");
        for (Item item : new Item[] {ModItems.IRON_JETPACK, ModItems.JETPACK, ModItems.NEXIUM_JETPACK}) {
            ItemStack jetpack = new ItemStack(item);
            h.assertTrue(ExtraSlots.isWings(jetpack) && !ExtraSlots.canGlideWith(jetpack), item + " is worn as wings and never glides");
            h.assertTrue(new ExtraSlots().canPlaceItem(ExtraSlots.WINGS, jetpack), "the slot accepts " + item);
            h.assertValueEqual(jetpack.getMaxStackSize(), 1, item + " does not stack");
        }
        h.assertTrue(new ItemStack(ModItems.NEXIUM_JETPACK).has(net.minecraft.core.component.DataComponents.DAMAGE_RESISTANT), "everything Nexium survives fire and lava");
        h.succeed();
    }

    @GameTest
    public void theIronJetpackHopsAndNeverHovers(GameTestHelper h) {
        NexusConfig config = NexusConfig.get();
        int before = config.ironJetpackHopTicks;
        config.ironJetpackHopTicks = 4;
        try {
            ServerPlayer player = player(h);
            ExtraSlots.of(player).setItem(ExtraSlots.WINGS, jetpackWith(ModItems.IRON_JETPACK, 1_000));
            ItemStack jetpack = ExtraSlots.of(player).wings();
            player.setLastClientInput(JUMP);
            JetpackFlight.tick(player);
            h.assertTrue(player.getAbilities().flying, "a jump in the air takes off");
            h.assertValueEqual(JetpackFlight.hopTicksUsed(player), 1, "one tick of the hop is used");
            h.assertValueEqual(ItemEnergy.stored(jetpack), 992L, "thrusting costs 8 NE a tick, as for the others");
            player.setLastClientInput(NONE);
            JetpackFlight.tick(player);
            h.assertTrue(!player.getAbilities().flying, "with jump let go it drops: there is no hover, and nothing was switched off");
            h.assertTrue(!jetpack.has(ModComponents.JETPACK_HOVER_OFF), "(hover is not even a setting of an Iron Jetpack)");
            h.assertValueEqual(ItemEnergy.stored(jetpack), 992L, "nothing is used while dropping");
            h.assertTrue(player.getAbilities().mayfly, "but the Jetpack is still ready, so the fall is soft");
            player.setLastClientInput(JUMP);
            for (int i = 0; i < 3; i++) JetpackFlight.tick(player);
            h.assertValueEqual(JetpackFlight.hopTicksUsed(player), 4, "the hop's four ticks of thrust are used up, in pieces");
            h.assertTrue(!player.getAbilities().flying, "and the flight ends with the last of them, though jump is still held");
            h.assertTrue(player.getAbilities().mayfly, "the Jetpack stays ready (no fall damage)");
            h.assertValueEqual(ItemEnergy.stored(jetpack), 968L, "four ticks cost 32 NE");
            JetpackFlight.tick(player);
            h.assertTrue(!player.getAbilities().flying, "holding jump in the air does not start it again");
            h.assertValueEqual(ItemEnergy.stored(jetpack), 968L, "and costs nothing");
            // Taking it off and on again, or switching the engine, does not give the thrust back; touching down does
            JetpackFlight.toggle(player, JetpackFlight.ENGINE);
            JetpackFlight.toggle(player, JetpackFlight.ENGINE);
            JetpackFlight.tick(player);
            h.assertTrue(!player.getAbilities().flying && JetpackFlight.hopTicksUsed(player) == 4, "the engine key does not refill the hop");
            JetpackFlight.toggle(player, JetpackFlight.HOVER_SWITCH);
            h.assertTrue(!jetpack.has(ModComponents.JETPACK_HOVER_OFF), "the hover key does nothing on an Iron Jetpack");
            player.setOnGround(true);
            JetpackFlight.tick(player);
            h.assertValueEqual(JetpackFlight.hopTicksUsed(player), 0, "standing on the ground gives the thrust back");
            player.setOnGround(false);
            JetpackFlight.tick(player);
            h.assertTrue(player.getAbilities().flying, "and a jump in the air takes off again");
        } finally {
            config.ironJetpackHopTicks = before;
        }
        h.succeed();
    }

    @GameTest
    public void theDiamondAndNexiumJetpacksHaveNoHopLimit(GameTestHelper h) {
        NexusConfig config = NexusConfig.get();
        int before = config.ironJetpackHopTicks;
        config.ironJetpackHopTicks = 3;
        try {
            for (Item item : new Item[] {ModItems.JETPACK, ModItems.NEXIUM_JETPACK}) {
                ServerPlayer player = player(h);
                ExtraSlots.of(player).setItem(ExtraSlots.WINGS, jetpackWith(item, 10_000));
                player.setLastClientInput(JUMP);
                for (int i = 0; i < 20; i++) JetpackFlight.tick(player);
                h.assertTrue(player.getAbilities().flying, item + " is still flying after 20 ticks of thrust");
                h.assertValueEqual(JetpackFlight.hopTicksUsed(player), 0, item + " counts no hop");
                player.setLastClientInput(NONE);
                JetpackFlight.tick(player);
                h.assertTrue(player.getAbilities().flying, item + " hovers when jump is let go");
            }
        } finally {
            config.ironJetpackHopTicks = before;
        }
        h.succeed();
    }

    @GameTest
    public void theNexiumJetpackFliesFasterAndTheSpeedGoesBackWhenItIsOff(GameTestHelper h) {
        NexusConfig config = NexusConfig.get();
        int before = config.nexiumJetpackSpeed;
        try {
            config.nexiumJetpackSpeed = 200;
            ServerPlayer player = player(h);
            float normal = JetpackTier.BASE_SPEED;
            h.assertTrue(Math.abs(player.getAbilities().getFlyingSpeed() - normal) < 1e-6F, "a player starts at the game's flying speed");
            ExtraSlots.of(player).setItem(ExtraSlots.WINGS, jetpackWith(ModItems.JETPACK, 10_000));
            JetpackFlight.tick(player);
            h.assertTrue(Math.abs(player.getAbilities().getFlyingSpeed() - normal) < 1e-6F, "a Diamond Jetpack flies at the normal speed");
            ExtraSlots.of(player).setItem(ExtraSlots.WINGS, jetpackWith(ModItems.NEXIUM_JETPACK, 10_000));
            JetpackFlight.tick(player);
            h.assertTrue(Math.abs(player.getAbilities().getFlyingSpeed() - 2 * normal) < 1e-6F, "a Nexium Jetpack doubles it: " + player.getAbilities().getFlyingSpeed());
            config.nexiumJetpackSpeed = 300;
            JetpackFlight.tick(player);
            h.assertTrue(Math.abs(player.getAbilities().getFlyingSpeed() - 3 * normal) < 1e-6F, "the setting says how much: " + player.getAbilities().getFlyingSpeed());
            config.nexiumJetpackSpeed = 200;
            ExtraSlots.of(player).setItem(ExtraSlots.WINGS, jetpackWith(ModItems.IRON_JETPACK, 10_000));
            JetpackFlight.tick(player);
            h.assertTrue(Math.abs(player.getAbilities().getFlyingSpeed() - normal) < 1e-6F, "changing to another Jetpack puts the speed back");
            ExtraSlots.of(player).setItem(ExtraSlots.WINGS, jetpackWith(ModItems.NEXIUM_JETPACK, 10_000));
            JetpackFlight.tick(player);
            ExtraSlots.of(player).setItem(ExtraSlots.WINGS, ItemStack.EMPTY);
            JetpackFlight.tick(player);
            h.assertTrue(Math.abs(player.getAbilities().getFlyingSpeed() - normal) < 1e-6F && !player.getAbilities().mayfly, "taking it off puts the speed back and the flight away");
            ExtraSlots.of(player).setItem(ExtraSlots.WINGS, jetpackWith(ModItems.NEXIUM_JETPACK, 10_000));
            JetpackFlight.tick(player);
            h.assertTrue(Math.abs(player.getAbilities().getFlyingSpeed() - 2 * normal) < 1e-6F, "put on again, it is fast again");
            JetpackFlight.toggle(player, JetpackFlight.ENGINE);
            JetpackFlight.tick(player);
            h.assertTrue(Math.abs(player.getAbilities().getFlyingSpeed() - normal) < 1e-6F, "switching its engine off puts the speed back too");
            JetpackFlight.toggle(player, JetpackFlight.ENGINE);
            JetpackFlight.tick(player);
            h.assertTrue(Math.abs(player.getAbilities().getFlyingSpeed() - 2 * normal) < 1e-6F, "and on again");
            // Someone who goes to creative keeps no Jetpack speed
            player.setGameMode(GameType.CREATIVE);
            JetpackFlight.tick(player);
            h.assertTrue(Math.abs(player.getAbilities().getFlyingSpeed() - normal) < 1e-6F, "a player in creative flies at the usual speed");
            // A player with no Jetpack of ours keeps whatever speed something else gave them
            ServerPlayer other = player(h);
            other.getAbilities().setFlyingSpeed(0.08F);
            JetpackFlight.tick(other);
            h.assertTrue(Math.abs(other.getAbilities().getFlyingSpeed() - 0.08F) < 1e-6F, "a speed this module did not set is left alone");
            ExtraSlots.of(other).setItem(ExtraSlots.WINGS, jetpackWith(ModItems.JETPACK, 10_000));
            JetpackFlight.tick(other);
            h.assertTrue(Math.abs(other.getAbilities().getFlyingSpeed() - 0.08F) < 1e-6F, "also with a Jetpack that does not change the speed");
        } finally {
            config.nexiumJetpackSpeed = before;
        }
        h.succeed();
    }

    private static ItemStack craft(GameTestHelper h, java.util.List<ItemStack> items) {
        java.util.List<ItemStack> grid = new java.util.ArrayList<>(items);
        while (grid.size() < 9) grid.add(ItemStack.EMPTY);
        CraftingInput input = CraftingInput.of(3, 3, grid);
        return h.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    private static ItemStack smith(GameTestHelper h, ItemStack base, ItemStack addition) {
        SmithingRecipeInput input = new SmithingRecipeInput(ItemStack.EMPTY, base, addition); // no template: that slot stays empty
        return h.getLevel().recipeAccess().getRecipeFor(RecipeType.SMITHING, input, h.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    @GameTest
    public void theIronJetpackIsCraftedAndTheOthersAreUpgradesThatKeepTheCell(GameTestHelper h) {
        ItemStack crafted = craft(h, java.util.List.of(new ItemStack(Items.IRON_NUGGET), new ItemStack(Items.REDSTONE_BLOCK), new ItemStack(Items.IRON_NUGGET),
                new ItemStack(Items.IRON_NUGGET), new ItemStack(Items.BLAST_FURNACE), new ItemStack(Items.IRON_NUGGET),
                new ItemStack(Items.FIREWORK_ROCKET), new ItemStack(Items.HOPPER), new ItemStack(Items.FIREWORK_ROCKET)));
        h.assertTrue(crafted.is(ModItems.IRON_JETPACK), "the old recipe makes the Iron Jetpack, got " + crafted);

        ItemStack iron = jetpackWith(ModItems.IRON_JETPACK, 7_000);
        iron.set(ModComponents.JETPACK_ENGINE_OFF, net.minecraft.util.Unit.INSTANCE);
        var protection = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
        iron.enchant(protection, 3);
        ItemStack diamond = smith(h, iron, new ItemStack(Items.DIAMOND_BLOCK));
        h.assertTrue(diamond.is(ModItems.JETPACK), "an Iron Jetpack and a diamond block make the Diamond one, got " + diamond);
        h.assertValueEqual(ItemEnergy.stored(diamond), 7_000L, "the cell inside comes along, with its charge");
        h.assertTrue(ItemEnergy.chargeable(diamond) && diamond.has(ModComponents.JETPACK_ENGINE_OFF), "and so do the Jetpack's settings");
        h.assertValueEqual(diamond.getEnchantments().getLevel(protection), 3, "and the enchantments");

        diamond.set(ModComponents.JETPACK_HOVER_OFF, net.minecraft.util.Unit.INSTANCE);
        ItemStack nexium = smith(h, diamond, new ItemStack(ModItems.NEXIUM_BLOCK));
        h.assertTrue(nexium.is(ModItems.NEXIUM_JETPACK), "a Diamond Jetpack and a Nexium Block make the Nexium one, got " + nexium);
        h.assertValueEqual(ItemEnergy.stored(nexium), 7_000L, "the cell again");
        h.assertTrue(nexium.has(ModComponents.JETPACK_HOVER_OFF) && nexium.has(ModComponents.JETPACK_ENGINE_OFF), "and the settings");
        h.assertValueEqual(nexium.getEnchantments().getLevel(protection), 3, "and the enchantments");

        h.assertTrue(smith(h, new ItemStack(ModItems.IRON_JETPACK), new ItemStack(ModItems.NEXIUM_BLOCK)).isEmpty(), "the tiers go in order: no Nexium block on an Iron Jetpack");
        h.assertTrue(smith(h, new ItemStack(ModItems.JETPACK), new ItemStack(Items.DIAMOND_BLOCK)).isEmpty(), "and nothing more for a Diamond block on a Diamond Jetpack");
        h.assertTrue(smith(h, new ItemStack(ModItems.NEXIUM_JETPACK), new ItemStack(ModItems.NEXIUM_BLOCK)).isEmpty(), "or on a Nexium one");
        h.succeed();
    }

    /** Puts a book with this enchantment on a Jetpack at an anvil and says what came out (empty if it would not go on). */
    private static ItemStack anvil(GameTestHelper h, net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key, int level) {
        ServerPlayer player = player(h);
        var holder = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        net.minecraft.world.inventory.AnvilMenu anvil = new net.minecraft.world.inventory.AnvilMenu(1, player.getInventory(),
                net.minecraft.world.inventory.ContainerLevelAccess.create(h.getLevel(), h.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1))));
        anvil.getSlot(0).set(new ItemStack(ModItems.JETPACK));
        anvil.getSlot(1).set(net.minecraft.world.item.enchantment.EnchantmentHelper.createBook(
                new net.minecraft.world.item.enchantment.EnchantmentInstance(holder, level)));
        anvil.createResult();
        return anvil.getSlot(2).getItem();
    }

    private static boolean has(GameTestHelper h, ItemStack stack, net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key) {
        var holder = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        return net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(holder, stack) > 0;
    }

    @GameTest(environment = EssentialsEnvironment.ID)
    public void theJetpackTakesArmorEnchantmentsButNotDurabilityOnes(GameTestHelper h) {
        h.assertTrue(has(h, anvil(h, Enchantments.PROTECTION, 4), Enchantments.PROTECTION), "Protection goes on at an anvil");
        h.assertTrue(has(h, anvil(h, Enchantments.BLAST_PROTECTION, 4), Enchantments.BLAST_PROTECTION), "Blast Protection");
        h.assertTrue(has(h, anvil(h, Enchantments.THORNS, 3), Enchantments.THORNS), "Thorns");
        h.assertTrue(has(h, anvil(h, Enchantments.BINDING_CURSE, 1), Enchantments.BINDING_CURSE), "Curse of Binding");
        h.assertTrue(anvil(h, Enchantments.UNBREAKING, 3).isEmpty(), "not Unbreaking: it has no durability");
        h.assertTrue(anvil(h, Enchantments.SHARPNESS, 5).isEmpty(), "not a weapon enchantment");
        h.succeed();
    }
}
