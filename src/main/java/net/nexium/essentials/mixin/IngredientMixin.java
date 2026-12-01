package net.nexium.essentials.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.nexium.fluid.TankBuckets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A Fluid Tank holding a bucket of a fluid counts as that fluid's bucket in any recipe that asks for it. */
@Mixin(Ingredient.class)
abstract class IngredientMixin {
    @Inject(method = "test(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"), cancellable = true)
    private void nexium$tankAsBucket(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && TankBuckets.accepts((Ingredient) (Object) this, stack)) cir.setReturnValue(true);
    }
}
