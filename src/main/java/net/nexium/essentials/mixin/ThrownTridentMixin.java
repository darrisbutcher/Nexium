package net.nexium.essentials.mixin;

import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.nexium.gear.NexiumGear;
import net.nexium.registry.ModItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** A thrown trident hits for a flat 8 in vanilla, whatever it is made of; a thrown Nexium trident hits one harder. */
@Mixin(ThrownTrident.class)
public abstract class ThrownTridentMixin {
    @ModifyConstant(method = "onHitEntity", constant = @Constant(floatValue = 8.0F))
    private float nexium$nexiumTridentHitsHarder(float damage) {
        return ((ThrownTrident) (Object) this).getWeaponItem().is(ModItems.NEXIUM_TRIDENT) ? damage + NexiumGear.THROWN_TRIDENT_BONUS : damage;
    }
}
