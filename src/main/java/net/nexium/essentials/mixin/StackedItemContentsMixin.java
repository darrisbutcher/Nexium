package net.nexium.essentials.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nexium.fluid.TankBuckets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A Fluid Tank holding a bucket of a fluid counts as that bucket where the recipe book and recipe viewers work out what can be crafted. */
@Mixin(StackedItemContents.class)
abstract class StackedItemContentsMixin {
    @Shadow
    private StackedContents<Holder<Item>> raw;

    @Inject(method = "accountStack(Lnet/minecraft/world/item/ItemStack;I)V", at = @At("RETURN"))
    private void nexium$tankAsBucket(ItemStack stack, int max, CallbackInfo ci) {
        Item bucket = TankBuckets.bucketOf(stack);
        if (bucket != Items.AIR) raw.account(bucket.builtInRegistryHolder(), Math.min(max, stack.getCount()));
    }
}
