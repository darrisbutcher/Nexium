package net.nexium.essentials.mixin;

import net.minecraft.core.HolderSet;
import net.minecraft.core.TypedInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nexium.registry.ModItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla asks "is this the shears?" with the item itself (sheep, mooshrooms, snow golems, pumpkins, beehives, tripwire,
 * leashes, dispensers...) and loot tables ask it with a set of items ({@code match_tool}: leaves, cobweb, vines and the grasses
 * only drop when sheared). A Nexium Shears is its own item, so both questions answer yes for it when they are about the shears.
 * Everything else about the stack is asked about as usual.
 */
@Mixin(TypedInstance.class)
public interface TypedInstanceShearsMixin {
    @Inject(method = "is(Ljava/lang/Object;)Z", at = @At("HEAD"), cancellable = true)
    private void nexium$shearsAreShears(Object type, CallbackInfoReturnable<Boolean> cir) {
        if (type == Items.SHEARS && (Object) this instanceof ItemStack stack && stack.getItem() == ModItems.NEXIUM_SHEARS) cir.setReturnValue(true);
    }

    @Inject(method = "is(Lnet/minecraft/core/HolderSet;)Z", at = @At("HEAD"), cancellable = true)
    private void nexium$shearsAreInTheSet(HolderSet<?> set, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ItemStack stack && stack.getItem() == ModItems.NEXIUM_SHEARS
                && set.contains((net.minecraft.core.Holder) BuiltInRegistries.ITEM.wrapAsHolder(Items.SHEARS))) {
            cir.setReturnValue(true);
        }
    }
}
