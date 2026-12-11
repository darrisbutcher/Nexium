package net.nexium.gear;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.CrossbowItem;
import org.jspecify.annotations.Nullable;

/**
 * A crossbow whose arrows leave {@link NexiumGear#ARROW_SPEED} times as fast. Rockets fly as they do from a vanilla crossbow, and
 * loading, Quick Charge, Multishot and Piercing are the vanilla crossbow's.
 */
public class NexiumCrossbowItem extends CrossbowItem {
    public NexiumCrossbowItem(Properties properties) {
        super(properties);
    }

    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float power, float uncertainty, float angle, @Nullable LivingEntity target) {
        float speed = projectile instanceof AbstractArrow ? power * NexiumGear.ARROW_SPEED : power;
        super.shootProjectile(shooter, projectile, index, speed, uncertainty, angle, target);
    }
}
