package net.nexium.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.PlayerInventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.nexium.fluid.FluidTankBlockEntity;
import net.nexium.fluid.FluidTankItem;
import net.nexium.registry.ModBlocks;
import net.nexium.registry.ModItems;

/** The Fluid Tanks: sizes, one fluid, kept when broken, the item as a container, and scooping and pouring like a bucket. */
public class FluidTankGameTest {
    private static final BlockPos POS = new BlockPos(2, 2, 2);
    private static final FluidVariant WATER = FluidVariant.of(Fluids.WATER), LAVA = FluidVariant.of(Fluids.LAVA);

    private static long insert(FluidTankBlockEntity be, FluidVariant v, long amount) {
        try (Transaction tx = Transaction.openOuter()) {
            long n = be.tank().insert(v, amount, tx);
            tx.commit();
            return n;
        }
    }

    @GameTest
    public void tanksHoldTheirBucketsOfOneFluid(GameTestHelper h) {
        var blocks = new net.minecraft.world.level.block.Block[]{ModBlocks.IRON_FLUID_TANK, ModBlocks.GOLD_FLUID_TANK, ModBlocks.DIAMOND_FLUID_TANK, ModBlocks.NEXIUM_FLUID_TANK};
        long[] buckets = {16, 64, 256, 1024};
        for (int t = 0; t < blocks.length; t++) {
            h.setBlock(POS, Blocks.AIR);
            h.setBlock(POS, blocks[t]);
            FluidTankBlockEntity be = h.getBlockEntity(POS, FluidTankBlockEntity.class);
            h.assertValueEqual(be.capacity(), buckets[t] * FluidConstants.BUCKET, "capacity of tier " + (t + 1));
            h.assertValueEqual(insert(be, WATER, 2000 * FluidConstants.BUCKET), buckets[t] * FluidConstants.BUCKET, "fills to the top");
            h.assertValueEqual(insert(be, LAVA, FluidConstants.BUCKET), 0L, "and takes no second fluid");
        }
        h.succeed();
    }

    @GameTest
    public void aBrokenTankKeepsItsFluidInTheItem(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.GOLD_FLUID_TANK);
        FluidTankBlockEntity be = h.getBlockEntity(POS, FluidTankBlockEntity.class);
        insert(be, LAVA, 5 * FluidConstants.BUCKET);
        BlockPos abs = h.absolutePos(POS);
        h.getLevel().destroyBlock(abs, true);
        ItemStack found = ItemStack.EMPTY;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2))) {
            if (e.getItem().is(ModItems.GOLD_FLUID_TANK)) found = e.getItem();
        }
        h.assertFalse(found.isEmpty(), "the tank drops as an item");
        FluidTankBlockEntity.Contents c = FluidTankItem.contents(found);
        h.assertTrue(c.variant().equals(LAVA) && c.amount() == 5 * FluidConstants.BUCKET, "carrying its five buckets of lava: " + c);
        h.succeed();
    }

    @GameTest
    public void aPlacedTankItemRestoresItsFluid(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.IRON_FLUID_TANK);
        FluidTankBlockEntity be = h.getBlockEntity(POS, FluidTankBlockEntity.class);
        ItemStack stack = new ItemStack(ModItems.IRON_FLUID_TANK);
        FluidTankItem.setContents(stack, new FluidTankBlockEntity.Contents(WATER, 3 * FluidConstants.BUCKET));
        be.applyComponentsFromItemStack(stack);
        h.assertValueEqual(be.amount(), 3 * FluidConstants.BUCKET, "the fluid comes back when placed");
        h.assertTrue(be.fluid().equals(WATER), "and it is water");
        h.succeed();
    }

    @GameTest
    public void theItemIsAFluidContainerLikeABucket(GameTestHelper h) {
        var player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, new ItemStack(ModItems.IRON_FLUID_TANK));
        var slot = PlayerInventoryStorage.of(player).getSlot(0);
        var storage = ContainerItemContext.ofPlayerSlot(player, slot).find(FluidStorage.ITEM);
        h.assertTrue(storage != null, "the tank item exposes fluid storage");
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(storage.insert(WATER, 20 * FluidConstants.BUCKET, tx), 16 * FluidConstants.BUCKET, "takes up to its 16 buckets");
            tx.commit();
        }
        FluidTankBlockEntity.Contents c = FluidTankItem.contents(player.getInventory().getItem(0));
        h.assertTrue(c.variant().equals(WATER) && c.amount() == 16 * FluidConstants.BUCKET, "and keeps them in the stack: " + c);
        h.succeed();
    }

    @GameTest
    public void aHeldTankScoopsASourceAndPoursABucket(GameTestHelper h) {
        var player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(ModItems.IRON_FLUID_TANK);
        BlockPos water = h.absolutePos(new BlockPos(1, 2, 1));
        h.getLevel().setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(water), Direction.UP, water, false);
        h.assertTrue(FluidTankItem.scoop(h.getLevel(), player, stack, hit), "scoops the water source");
        h.assertTrue(h.getLevel().getBlockState(water).isAir() || !h.getLevel().getBlockState(water).getFluidState().isSource(), "the source is gone");
        h.assertValueEqual(FluidTankItem.contents(stack).amount(), FluidConstants.BUCKET, "a bucket is in the tank");
        // It will not mix fluids
        BlockPos lava = h.absolutePos(new BlockPos(3, 2, 1));
        h.getLevel().setBlockAndUpdate(lava, Blocks.LAVA.defaultBlockState());
        h.assertFalse(FluidTankItem.scoop(h.getLevel(), player, stack, new BlockHitResult(Vec3.atCenterOf(lava), Direction.UP, lava, false)), "lava is refused while it holds water");
        // Pour onto a stone block
        BlockPos stone = h.absolutePos(new BlockPos(2, 2, 3));
        h.getLevel().setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
        h.assertTrue(FluidTankItem.pour(h.getLevel(), player, stack, new BlockHitResult(Vec3.atCenterOf(stone), Direction.UP, stone, false)), "pours a bucket");
        h.assertTrue(h.getLevel().getBlockState(stone.above()).getFluidState().isSource(), "a water source appears above the stone");
        h.assertTrue(FluidTankItem.contents(stack).isEmpty(), "and the tank is empty again");
        h.succeed();
    }

    @GameTest
    public void theItemShowsAFillBar(GameTestHelper h) {
        ItemStack stack = new ItemStack(ModItems.GOLD_FLUID_TANK);
        h.assertFalse(stack.isBarVisible(), "no bar while empty");
        FluidTankItem.setContents(stack, new FluidTankBlockEntity.Contents(LAVA, 32 * FluidConstants.BUCKET));
        h.assertTrue(stack.isBarVisible(), "a bar once it holds fluid");
        h.assertValueEqual(stack.getBarWidth(), 7, "half of 64 buckets is about half of 13 pixels");
        FluidTankItem.setContents(stack, new FluidTankBlockEntity.Contents(WATER, 64 * FluidConstants.BUCKET));
        h.assertValueEqual(stack.getBarWidth(), 13, "a full tank fills the bar");
        FluidTankItem.setContents(stack, new FluidTankBlockEntity.Contents(WATER, 1));
        h.assertValueEqual(stack.getBarWidth(), 1, "and a drop still shows one pixel");
        h.succeed();
    }

    private static ItemStack tank(FluidVariant v, long amount) {
        ItemStack stack = new ItemStack(ModItems.IRON_FLUID_TANK);
        FluidTankItem.setContents(stack, new FluidTankBlockEntity.Contents(v, amount));
        return stack;
    }

    private static net.minecraft.world.item.crafting.CraftingInput springGrid(ItemStack lava) {
        ItemStack o = new ItemStack(net.minecraft.world.item.Items.OBSIDIAN), e = new ItemStack(net.minecraft.world.item.Items.ENDER_EYE);
        return net.minecraft.world.item.crafting.CraftingInput.of(3, 3, java.util.List.of(
                o.copy(), lava.copy(), o.copy(), lava.copy(), e, lava.copy(), o.copy(), lava.copy(), o.copy()));
    }

    @GameTest
    public void aTankWithABucketStandsInForThatBucketInRecipes(GameTestHelper h) {
        var water = net.minecraft.world.item.crafting.Ingredient.of(net.minecraft.world.item.Items.WATER_BUCKET);
        h.assertTrue(water.test(tank(WATER, FluidConstants.BUCKET)), "a tank with a bucket of water is a water bucket");
        h.assertFalse(water.test(tank(WATER, FluidConstants.BUCKET - 1)), "but not with less than a bucket");
        h.assertFalse(water.test(tank(LAVA, 5 * FluidConstants.BUCKET)), "nor with lava");
        h.assertFalse(water.test(new ItemStack(ModItems.IRON_FLUID_TANK)), "nor empty");
        var level = h.getLevel();
        var found = level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, springGrid(tank(LAVA, 3 * FluidConstants.BUCKET)), level);
        h.assertTrue(found.isPresent(), "the Lava Spring can be crafted with tanks of lava");
        h.assertTrue(level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, springGrid(tank(WATER, 3 * FluidConstants.BUCKET)), level).isEmpty(),
                "but not with tanks of water");
        h.succeed();
    }

    @GameTest
    public void aTankUsedAsABucketComesBackOneBucketLighter(GameTestHelper h) {
        var grid = springGrid(tank(LAVA, 3 * FluidConstants.BUCKET));
        var remaining = net.minecraft.core.NonNullList.withSize(9, ItemStack.EMPTY);
        net.nexium.fluid.TankBuckets.drain(grid, h.getLevel(), remaining);
        for (int slot : new int[]{1, 3, 5, 7}) {
            ItemStack left = remaining.get(slot);
            h.assertTrue(left.is(ModItems.IRON_FLUID_TANK), "the tank in slot " + slot + " stays");
            h.assertValueEqual(FluidTankItem.contents(left).amount(), 2 * FluidConstants.BUCKET, "with one bucket less");
        }
        h.assertTrue(remaining.get(0).isEmpty() && remaining.get(4).isEmpty(), "and nothing else is returned");
        // a tank that is itself what a recipe asks for is used up as before (the Gold Tank takes an Iron Tank)
        var up = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, java.util.List.of(
                new ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET), new ItemStack(net.minecraft.world.item.Items.GLASS), new ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET),
                new ItemStack(net.minecraft.world.item.Items.GLASS), tank(WATER, 3 * FluidConstants.BUCKET), new ItemStack(net.minecraft.world.item.Items.GLASS),
                new ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET), new ItemStack(net.minecraft.world.item.Items.GLASS), new ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET)));
        var none = net.minecraft.core.NonNullList.withSize(9, ItemStack.EMPTY);
        net.nexium.fluid.TankBuckets.drain(up, h.getLevel(), none);
        h.assertTrue(none.get(4).isEmpty(), "upgrading a tank does not hand a tank back");
        h.succeed();
    }

    @GameTest
    public void theRecipeBookCountsATankAsItsBucket(GameTestHelper h) {
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, net.nexium.Nexium.id("lava_spring"));
        var recipe = h.getLevel().recipeAccess().byKey(key).orElseThrow().value();
        for (var fluid : new FluidVariant[]{LAVA, WATER}) {
            var contents = new net.minecraft.world.entity.player.StackedItemContents();
            contents.accountStack(new ItemStack(Items.OBSIDIAN, 4));
            contents.accountStack(new ItemStack(Items.ENDER_EYE));
            for (int n = 0; n < 4; n++) contents.accountStack(tank(fluid, 2 * FluidConstants.BUCKET));
            h.assertValueEqual(contents.canCraft(recipe, null), fluid.equals(LAVA), "four " + (fluid.equals(LAVA) ? "lava" : "water") + " tanks as the four lava buckets");
        }
        var player = h.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        player.getInventory().setItem(3, tank(WATER, FluidConstants.BUCKET));
        player.getInventory().setItem(5, tank(LAVA, FluidConstants.BUCKET));
        h.assertValueEqual(player.getInventory().findSlotMatchingCraftingIngredient(Items.LAVA_BUCKET.builtInRegistryHolder(), ItemStack.EMPTY), 5,
                "the recipe book takes the lava tank for a lava bucket");
        h.assertValueEqual(player.getInventory().findSlotMatchingCraftingIngredient(Items.WATER_BUCKET.builtInRegistryHolder(), ItemStack.EMPTY), 3,
                "and the water tank for a water bucket");
        h.assertValueEqual(player.getInventory().findSlotMatchingCraftingIngredient(Items.MILK_BUCKET.builtInRegistryHolder(), ItemStack.EMPTY), -1,
                "but nothing for a milk bucket");
        h.succeed();
    }

    @GameTest
    public void aTankNextToAConnectorIsStorageInTheNetwork(GameTestHelper h) {
        BlockPos terminal = new BlockPos(1, 1, 1), connector = new BlockPos(2, 1, 1), tank = new BlockPos(3, 1, 1);
        h.setBlock(terminal, ModBlocks.CRAFTING_TERMINAL);
        h.setBlock(connector, ModBlocks.STORAGE_CONNECTOR);
        h.setBlock(tank, ModBlocks.IRON_FLUID_TANK);
        insert(h.getBlockEntity(tank, FluidTankBlockEntity.class), WATER, 3 * FluidConstants.BUCKET);
        net.nexium.network.StorageNetwork.clearCache();
        var store = net.nexium.network.StorageNetwork.find(h.getLevel(), h.absolutePos(terminal));
        h.assertValueEqual(store.listFluids().getOrDefault(WATER, 0L), 3 * FluidConstants.BUCKET, "the tank's water is in the network");
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(store.extractFluid(WATER, FluidConstants.BUCKET, tx), FluidConstants.BUCKET, "and a bucket of it can be taken out");
        }
        try (Transaction tx = Transaction.openOuter()) {
            h.assertValueEqual(store.insertFluid(WATER, FluidConstants.BUCKET, tx), FluidConstants.BUCKET, "or put in");
        }
        h.succeed();
    }
}
