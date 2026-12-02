package net.nexium.essentials.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.nexium.fluid.TankBuckets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The recipe book takes a Fluid Tank holding a bucket from the inventory when a recipe asks for that bucket and there is none. */
@Mixin(Inventory.class)
abstract class InventoryTankBucketMixin {
    @Inject(method = "findSlotMatchingCraftingIngredient", at = @At("RETURN"), cancellable = true)
    private void nexium$tankAsBucket(Holder<Item> wanted, ItemStack current, CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValueI() != -1) return;
        Inventory inventory = (Inventory) (Object) this;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (TankBuckets.bucketOf(stack) == wanted.value() && Inventory.isUsableForCrafting(stack)) {
                cir.setReturnValue(i);
                return;
            }
        }
    }
}
