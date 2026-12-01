package net.nexium.essentials.mixin;

import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.Level;
import net.nexium.fluid.TankBuckets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A Fluid Tank used as a bucket in a crafting recipe comes back one bucket lighter. */
@Mixin(ResultSlot.class)
abstract class ResultSlotMixin {
    @Inject(method = "getRemainingItems", at = @At("RETURN"))
    private void nexium$tankAsBucket(CraftingInput input, Level level, CallbackInfoReturnable<NonNullList<ItemStack>> cir) {
        TankBuckets.drain(input, level, cir.getReturnValue());
    }
}
