package net.nexium.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.AABB;
import net.nexium.conduit.ConduitBundleBlockEntity;
import net.nexium.conduit.ConduitItem;
import net.nexium.conduit.ConduitType;
import net.nexium.conduit.ConduitUpgradeItem;
import net.nexium.registry.ModBlocks;
import net.nexium.registry.ModItems;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The Conduit is one item that carries items, fluids and energy; the Advanced Conduit Upgrade makes it Tier 2; the six old conduit items
 * convert to them when carried; breaking a conduit gives one Conduit (and an upgrade for Tier 2).
 */
public class ConduitUnifiedGameTest {
    private static ItemStack craft(GameTestHelper h, String pattern, Map<Character, Item> key) {
        List<ItemStack> grid = new ArrayList<>();
        for (char c : pattern.toCharArray()) grid.add(c == ' ' ? ItemStack.EMPTY : new ItemStack(key.get(c)));
        CraftingInput input = CraftingInput.of(3, 3, grid);
        var recipe = h.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel());
        return recipe.isPresent() ? recipe.get().value().assemble(input) : ItemStack.EMPTY;
    }

    @GameTest
    public void theRecipesMakeEightConduitsAndFourUpgrades(GameTestHelper h) {
        var key = Map.<Character, Item>of('N', Items.IRON_NUGGET, 'C', Items.COPPER_INGOT, 'R', Items.REDSTONE, 'H', Items.HOPPER,
                'B', Items.BUCKET, 'G', Items.GLASS);
        ItemStack conduits = craft(h, "NCNRHBNGN", key);
        h.assertTrue(conduits.is(ModItems.CONDUIT) && conduits.getCount() == 8, "the Conduit makes 8: " + conduits);
        var up = Map.<Character, Item>of('R', Items.REDSTONE, 'I', Items.IRON_NUGGET, 'P', Items.ENDER_PEARL);
        ItemStack upgrades = craft(h, "RIRIPIRIR", up);
        h.assertTrue(upgrades.is(ModItems.ADVANCED_CONDUIT_UPGRADE) && upgrades.getCount() == 4, "the Advanced Conduit Upgrade makes 4: " + upgrades);
        var old = Map.<Character, Item>of('N', Items.IRON_NUGGET, 'G', Items.GLASS, 'H', Items.HOPPER);
        h.assertTrue(craft(h, "NNNGHGNNN", old).isEmpty(), "the old Item Conduit recipe is gone");
        var adv = Map.<Character, Item>of('C', ModItems.CONDUIT, 'U', ModItems.ADVANCED_CONDUIT_UPGRADE);
        ItemStack advanced = craft(h, "CCCCUCCCC", adv);
        h.assertTrue(advanced.is(ModItems.ADVANCED_CONDUIT) && advanced.getCount() == 8, "eight Conduits around an upgrade make 8 Advanced Conduits: " + advanced);
        h.succeed();
    }

    @GameTest
    public void aConduitCarriesAllThreeAndAnUpgradeMakesItTierTwo(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, ModBlocks.CONDUIT_BUNDLE);
        ConduitBundleBlockEntity be = h.getBlockEntity(pos, ConduitBundleBlockEntity.class);
        h.assertTrue(ConduitItem.complete(be), "a new conduit gains its types");
        for (ConduitType t : ConduitType.VALUES) h.assertValueEqual(be.tier(t), 1, t + " at Tier 1");
        h.assertFalse(ConduitItem.complete(be), "a complete one has nothing to add");
        h.assertTrue(ConduitUpgradeItem.upgrade(be), "an upgrade raises it");
        for (ConduitType t : ConduitType.VALUES) h.assertValueEqual(be.tier(t), 2, t + " at Tier 2");
        h.assertFalse(ConduitUpgradeItem.upgrade(be), "and a second one does nothing");
        h.succeed();
    }

    @GameTest
    public void theNexiumRecipesMakeTwoUpgradesAndEightConduits(GameTestHelper h) {
        var up = Map.<Character, Item>of('N', ModItems.NEXIUM_INGOT, 'U', ModItems.ADVANCED_CONDUIT_UPGRADE, 'E', Items.ENDER_EYE);
        ItemStack upgrades = craft(h, "NUNUEUNUN", up);
        h.assertTrue(upgrades.is(ModItems.NEXIUM_CONDUIT_UPGRADE) && upgrades.getCount() == 2,
                "Nexium ingots, Advanced upgrades and an Eye of Ender make 2 Nexium Conduit Upgrades: " + upgrades);
        var nex = Map.<Character, Item>of('A', ModItems.ADVANCED_CONDUIT, 'U', ModItems.NEXIUM_CONDUIT_UPGRADE);
        ItemStack conduits = craft(h, "AAAAUAAAA", nex);
        h.assertTrue(conduits.is(ModItems.NEXIUM_CONDUIT) && conduits.getCount() == 8,
                "eight Advanced Conduits around a Nexium upgrade make 8 Nexium Conduits: " + conduits);
        var plain = Map.<Character, Item>of('A', ModItems.CONDUIT, 'U', ModItems.NEXIUM_CONDUIT_UPGRADE);
        h.assertTrue(craft(h, "AAAAUAAAA", plain).isEmpty(), "plain Conduits will not do: Tier 2 comes first");
        h.succeed();
    }

    @GameTest
    public void aNexiumUpgradeTakesATierTwoConduitToTierThreeAndNothingElse(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, ModBlocks.CONDUIT_BUNDLE);
        ConduitBundleBlockEntity be = h.getBlockEntity(pos, ConduitBundleBlockEntity.class);
        ConduitItem.complete(be);
        h.assertFalse(ConduitUpgradeItem.upgrade(be, 3), "a Tier 1 conduit is not raised to Tier 3: the Advanced step comes first");
        for (ConduitType t : ConduitType.VALUES) h.assertValueEqual(be.tier(t), 1, t + " stays Tier 1");
        h.assertTrue(ConduitUpgradeItem.upgrade(be), "the Advanced upgrade raises it");
        h.assertTrue(ConduitUpgradeItem.upgrade(be, 3), "and then the Nexium one");
        for (ConduitType t : ConduitType.VALUES) h.assertValueEqual(be.tier(t), 3, t + " at Tier 3");
        h.assertFalse(ConduitUpgradeItem.upgrade(be, 3), "a second one does nothing");
        h.assertFalse(ConduitUpgradeItem.upgrade(be), "and neither does an Advanced one");
        for (ConduitType t : ConduitType.VALUES) h.assertValueEqual(be.tier(t), 3, t + " stays Tier 3");
        h.assertValueEqual(ModItems.ADVANCED_CONDUIT_UPGRADE.tier(), 2, "the Advanced upgrade makes Tier 2");
        h.assertValueEqual(ModItems.NEXIUM_CONDUIT_UPGRADE.tier(), 3, "the Nexium upgrade makes Tier 3");
        h.succeed();
    }

    @GameTest
    public void aNexiumConduitPlacesAsTierThree(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, ModBlocks.CONDUIT_BUNDLE);
        ConduitBundleBlockEntity be = h.getBlockEntity(pos, ConduitBundleBlockEntity.class);
        h.assertTrue(ModItems.NEXIUM_CONDUIT.fill(be), "it fills a new conduit");
        for (ConduitType t : ConduitType.VALUES) h.assertValueEqual(be.tier(t), 3, t + " is Tier 3 straight away");
        h.assertValueEqual(ModItems.NEXIUM_CONDUIT.tier(), 3, "it is the Tier 3 item");
        // On a conduit from before (only an item conduit, Tier 2) it adds what is missing, all at Tier 3
        BlockPos other = new BlockPos(3, 1, 1);
        h.setBlock(other, ModBlocks.CONDUIT_BUNDLE);
        ConduitBundleBlockEntity old = h.getBlockEntity(other, ConduitBundleBlockEntity.class);
        old.addConduit(ConduitType.ITEM, 2);
        h.assertTrue(ModItems.NEXIUM_CONDUIT.fill(old), "it fills an old one");
        for (ConduitType t : ConduitType.VALUES) h.assertValueEqual(old.tier(t), 3, t + " on the old one is Tier 3");
        h.succeed();
    }

    @GameTest
    public void breakingATierThreeConduitGivesOneNexiumConduit(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, ModBlocks.CONDUIT_BUNDLE);
        ConduitBundleBlockEntity be = h.getBlockEntity(pos, ConduitBundleBlockEntity.class);
        ModItems.NEXIUM_CONDUIT.fill(be);
        BlockPos abs = h.absolutePos(pos);
        h.getLevel().destroyBlock(abs, false);
        h.assertValueEqual(dropped(h, abs, ModItems.NEXIUM_CONDUIT), 1, "a Tier 3 conduit drops one Nexium Conduit");
        h.assertValueEqual(dropped(h, abs, ModItems.ADVANCED_CONDUIT), 0, "not an Advanced Conduit");
        h.assertValueEqual(dropped(h, abs, ModItems.CONDUIT), 0, "or a Conduit");
        h.assertValueEqual(dropped(h, abs, ModItems.NEXIUM_CONDUIT_UPGRADE), 0, "and no upgrade");
        h.assertValueEqual(dropped(h, abs, ModItems.ADVANCED_CONDUIT_UPGRADE), 0, "of either kind");
        h.succeed();
    }

    @GameTest
    public void aMixedConduitGivesBackTheUpgradesItWasRaisedWith(GameTestHelper h) {
        // Item Tier 3, fluid and energy Tier 2: an Advanced Conduit and the Nexium upgrade
        BlockPos pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, ModBlocks.CONDUIT_BUNDLE);
        ConduitBundleBlockEntity be = h.getBlockEntity(pos, ConduitBundleBlockEntity.class);
        ModItems.ADVANCED_CONDUIT.fill(be);
        be.addConduit(ConduitType.ITEM, 3);
        BlockPos abs = h.absolutePos(pos);
        h.getLevel().destroyBlock(abs, false);
        h.assertValueEqual(dropped(h, abs, ModItems.ADVANCED_CONDUIT), 1, "an Advanced Conduit for the Tier 2 body");
        h.assertValueEqual(dropped(h, abs, ModItems.NEXIUM_CONDUIT_UPGRADE), 1, "and the Nexium upgrade that raised the item conduit");
        h.assertValueEqual(dropped(h, abs, ModItems.NEXIUM_CONDUIT), 0, "but not a Nexium Conduit");
        h.assertValueEqual(dropped(h, abs, ModItems.ADVANCED_CONDUIT_UPGRADE), 0, "and no Advanced upgrade, the Advanced Conduit stands for it");
        h.killAllEntitiesOfClass(ItemEntity.class);
        // Item Tier 3, fluid and energy Tier 1: a Conduit and both upgrades
        BlockPos second = new BlockPos(4, 2, 2);
        h.setBlock(second, ModBlocks.CONDUIT_BUNDLE);
        ConduitBundleBlockEntity be2 = h.getBlockEntity(second, ConduitBundleBlockEntity.class);
        ConduitItem.complete(be2);
        be2.addConduit(ConduitType.ITEM, 3);
        BlockPos abs2 = h.absolutePos(second);
        h.getLevel().destroyBlock(abs2, false);
        h.assertValueEqual(dropped(h, abs2, ModItems.CONDUIT), 1, "a Conduit for the Tier 1 body");
        h.assertValueEqual(dropped(h, abs2, ModItems.ADVANCED_CONDUIT_UPGRADE), 1, "and the Advanced upgrade");
        h.assertValueEqual(dropped(h, abs2, ModItems.NEXIUM_CONDUIT_UPGRADE), 1, "and the Nexium upgrade");
        h.succeed();
    }

    @GameTest
    public void theThreeTiersMoveItemsFluidsAndEnergyAtTheirOwnRates(GameTestHelper h) {
        // Items: each tier and each speed upgrade is a level, to the fifth
        h.assertValueEqual(ConduitBundleBlockEntity.itemSpeed(1, 0), 0, "Tier 1 is level 0");
        h.assertValueEqual(ConduitBundleBlockEntity.itemSpeed(2, 0), 1, "Tier 2 is level 1");
        h.assertValueEqual(ConduitBundleBlockEntity.itemSpeed(3, 0), 2, "Tier 3 is level 2");
        h.assertValueEqual(ConduitBundleBlockEntity.itemSpeed(3, 1), 3, "and an upgrade adds one");
        h.assertValueEqual(ConduitBundleBlockEntity.itemSpeed(3, 9), 4, "up to the fifth level");
        h.assertValueEqual(ConduitBundleBlockEntity.itemBatch(ConduitBundleBlockEntity.itemSpeed(1, 0)) * 10 / ConduitBundleBlockEntity.itemInterval(ConduitBundleBlockEntity.itemSpeed(1, 0)), 4,
                "Tier 1 moves 4 items every half second");
        h.assertValueEqual(ConduitBundleBlockEntity.itemBatch(ConduitBundleBlockEntity.itemSpeed(2, 0)) * 10 / ConduitBundleBlockEntity.itemInterval(ConduitBundleBlockEntity.itemSpeed(2, 0)), 16,
                "Tier 2 moves 16 every half second");
        h.assertValueEqual(ConduitBundleBlockEntity.itemBatch(ConduitBundleBlockEntity.itemSpeed(3, 0)) * 10 / ConduitBundleBlockEntity.itemInterval(ConduitBundleBlockEntity.itemSpeed(3, 0)), 64,
                "Tier 3 moves 64 every half second");
        // Fluids
        h.assertValueEqual(ConduitBundleBlockEntity.fluidRate(1), 100L, "Tier 1 moves 100 mB a tick");
        h.assertValueEqual(ConduitBundleBlockEntity.fluidRate(2), 2_000L, "Tier 2 moves 2,000");
        h.assertValueEqual(ConduitBundleBlockEntity.fluidRate(3), 40_000L, "Tier 3 moves 40,000");
        h.succeed();
    }

    private static int dropped(GameTestHelper h, BlockPos abs, Item item) {
        int n = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2))) {
            if (e.getItem().is(item)) n += e.getItem().getCount();
        }
        return n;
    }

    @GameTest
    public void aConduitFromBeforeGetsOnlyWhatItLacks(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, ModBlocks.CONDUIT_BUNDLE);
        ConduitBundleBlockEntity be = h.getBlockEntity(pos, ConduitBundleBlockEntity.class);
        be.addConduit(ConduitType.ITEM, 2);
        ConduitItem.complete(be);
        h.assertValueEqual(be.tier(ConduitType.ITEM), 2, "the Tier 2 item conduit keeps its tier");
        h.assertValueEqual(be.tier(ConduitType.FLUID), 1, "fluid is added");
        h.assertValueEqual(be.tier(ConduitType.ENERGY), 1, "and energy");
        h.succeed();
    }

    @GameTest
    public void oldConduitItemsTurnIntoTheNewOnes(GameTestHelper h) {
        var player = h.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        ItemStack ender = new ItemStack(ModItems.ENDER_FLUID_CONDUIT, 3);
        player.getInventory().setItem(0, ender);
        ender.getItem().inventoryTick(ender, h.getLevel(), player, EquipmentSlot.MAINHAND);
        int conduits = 0, upgrades = 0, old = 0;
        for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
            if (s.is(ModItems.CONDUIT)) conduits += s.getCount();
            else if (s.is(ModItems.ADVANCED_CONDUIT_UPGRADE)) upgrades += s.getCount();
            else if (s.is(ModItems.ENDER_FLUID_CONDUIT)) old += s.getCount();
        }
        h.assertValueEqual(conduits, 0, "no plain Conduits for Tier 2 ones");
        h.assertValueEqual(upgrades, 0, "and no upgrades");
        h.assertValueEqual(advancedCount(player), 3, "but three Advanced Conduits");
        h.assertValueEqual(old, 0, "and none of the old item left");

        ItemStack plain = new ItemStack(ModItems.ITEM_CONDUIT, 2);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, plain);
        plain.getItem().inventoryTick(plain, h.getLevel(), player, EquipmentSlot.MAINHAND);
        int gotConduits = 0, gotUpgrades = 0;
        for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
            if (s.is(ModItems.CONDUIT)) gotConduits += s.getCount();
            if (s.is(ModItems.ADVANCED_CONDUIT_UPGRADE)) gotUpgrades += s.getCount();
        }
        h.assertValueEqual(gotConduits, 2, "a Tier 1 old conduit gives a Conduit");
        h.assertValueEqual(gotUpgrades, 0, "and no upgrade");
        h.succeed();
    }

    private static int advancedCount(net.minecraft.world.entity.player.Player player) {
        int n = 0;
        for (ItemStack s : player.getInventory().getNonEquipmentItems()) if (s.is(ModItems.ADVANCED_CONDUIT)) n += s.getCount();
        return n;
    }

    @GameTest
    public void anAdvancedConduitPlacesAsTierTwo(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, ModBlocks.CONDUIT_BUNDLE);
        ConduitBundleBlockEntity be = h.getBlockEntity(pos, ConduitBundleBlockEntity.class);
        h.assertTrue(ModItems.ADVANCED_CONDUIT.fill(be), "it fills a new conduit");
        for (ConduitType t : ConduitType.VALUES) h.assertValueEqual(be.tier(t), 2, t + " is Tier 2 straight away");
        h.succeed();
    }

    @GameTest
    public void breakingAConduitGivesOneItemAndAnAdvancedOneForTierTwo(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, ModBlocks.CONDUIT_BUNDLE);
        ConduitBundleBlockEntity be = h.getBlockEntity(pos, ConduitBundleBlockEntity.class);
        ConduitItem.complete(be);
        ConduitUpgradeItem.upgrade(be);
        BlockPos abs = h.absolutePos(pos);
        h.getLevel().destroyBlock(abs, false);
        int conduits = 0, upgrades = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2))) {
            if (e.getItem().is(ModItems.CONDUIT)) conduits += e.getItem().getCount();
            if (e.getItem().is(ModItems.ADVANCED_CONDUIT_UPGRADE)) upgrades += e.getItem().getCount();
        }
        int advanced = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2))) {
            if (e.getItem().is(ModItems.ADVANCED_CONDUIT)) advanced += e.getItem().getCount();
        }
        h.assertValueEqual(advanced, 1, "a Tier 2 conduit drops one Advanced Conduit");
        h.assertValueEqual(conduits, 0, "not a Conduit");
        h.assertValueEqual(upgrades, 0, "and no upgrade");
        h.succeed();
    }
}
