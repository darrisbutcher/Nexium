package net.nexium.gear;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.MaceItem;

/** A mace whose smash attack adds {@link NexiumGear#SMASH_BONUS} times what a vanilla mace's does (it also hits one harder, see {@link NexiumGear#maceAttributes()}). */
public class NexiumMaceItem extends MaceItem {
    public NexiumMaceItem(Properties properties) {
        super(properties);
    }

    @Override
    public float getAttackDamageBonus(Entity target, float baseAttackDamage, DamageSource source) {
        return super.getAttackDamageBonus(target, baseAttackDamage, source) * NexiumGear.SMASH_BONUS;
    }
}
