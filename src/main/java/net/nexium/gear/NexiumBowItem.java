package net.nexium.gear;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * A bow whose arrows leave {@link NexiumGear#ARROW_SPEED} times as fast and that reaches full draw in 15 ticks instead of 20.
 * Everything else (Infinity, Power, Flame, which arrows it takes) is the vanilla bow's.
 */
public class NexiumBowItem extends BowItem {
    public NexiumBowItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
        // The bow works out the draw from how long the string was held, so a faster draw is a longer time told to it
        int duration = getUseDuration(stack, entity);
        int held = duration - remainingTime;
        return super.releaseUsing(stack, level, entity, duration - Math.round(held * NexiumGear.BOW_DRAW_SPEED));
    }

    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float power, float uncertainty, float angle, @Nullable LivingEntity target) {
        super.shootProjectile(shooter, projectile, index, power * NexiumGear.ARROW_SPEED, uncertainty, angle, target);
    }
}
