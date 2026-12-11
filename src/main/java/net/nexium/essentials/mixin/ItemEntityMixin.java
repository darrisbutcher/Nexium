package net.nexium.essentials.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.nexium.essentials.backpack.BackpackPickup;
import net.nexium.essentials.backpack.ItemEntityAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * A player picking up a dropped item (by walking over it, or pulled in by a Magnet): the worn Backpack's Void module destroys it
 * if it is on its list, and its Magnet module puts it in the Backpack instead of the inventory.
 */
@Mixin(ItemEntity.class)
abstract class ItemEntityMixin implements ItemEntityAccess {
    @Shadow
    private UUID target;

    @Override
    public UUID nexium$target() {
        return target;
    }

    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void nexium$backpackModules(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer && BackpackPickup.intercept((ItemEntity) (Object) this, serverPlayer)) ci.cancel();
    }
}
