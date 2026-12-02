package net.nexium.fluid;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * Lets a Fluid Tank holding at least a bucket of a fluid stand in for that fluid's bucket in crafting recipes (a water bucket, a lava
 * bucket, ...). The recipe then drains one bucket from the tank and gives the tank back, like a bucket coming back empty.
 */
public final class TankBuckets {
    private TankBuckets() {}

    /** The bucket that {@code stack} stands in for: a tank item holding a full bucket or more of a fluid that has one, else air. */
    public static Item bucketOf(ItemStack stack) {
        if (!(stack.getItem() instanceof FluidTankItem)) return Items.AIR;
        FluidTankBlockEntity.Contents c = FluidTankItem.contents(stack);
        if (c.isEmpty() || c.amount() < FluidConstants.BUCKET) return Items.AIR;
        return c.variant().getFluid().getBucket();
    }

    /** Whether {@code stack} is {@code wanted} itself, or a Fluid Tank holding a bucket of it. */
    public static boolean matches(ItemStack stack, Item wanted) {
        return stack.is(wanted) || bucketOf(stack) == wanted;
    }

    /** Whether the tank in {@code stack} counts as a bucket that {@code ingredient} asks for (and is not itself what it asks for). */
    public static boolean accepts(Ingredient ingredient, ItemStack stack) {
        Item bucket = bucketOf(stack);
        return bucket != Items.AIR && !ingredient.acceptsItem(stack.getItem().builtInRegistryHolder()) && ingredient.acceptsItem(bucket.builtInRegistryHolder());
    }

    /** Called with what a craft leaves behind: a tank that was used as a bucket stays, one bucket lighter. */
    public static void drain(CraftingInput input, Level level, NonNullList<ItemStack> remaining) {
        if (!(level instanceof ServerLevel server)) return;
        boolean any = false;
        for (int i = 0; i < input.size(); i++) if (bucketOf(input.getItem(i)) != Items.AIR) { any = true; break; }
        if (!any) return;
        var holder = server.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level);
        if (holder.isEmpty()) return;
        CraftingRecipe recipe = holder.get().value();
        var ingredients = recipe.placementInfo().ingredients();
        for (int i = 0; i < input.size() && i < remaining.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (bucketOf(stack) == Items.AIR || !remaining.get(i).isEmpty()) continue;
            boolean asBucket = false;
            for (Ingredient ing : ingredients) if (accepts(ing, stack)) { asBucket = true; break; }
            if (!asBucket) continue;
            ItemStack left = stack.copyWithCount(1);
            FluidTankBlockEntity.Contents c = FluidTankItem.contents(stack);
            FluidTankItem.setContents(left, new FluidTankBlockEntity.Contents(c.variant(), c.amount() - FluidConstants.BUCKET));
            remaining.set(i, left);
        }
    }
}
