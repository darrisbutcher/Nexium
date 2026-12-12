package net.nexium.client.jetpack;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;
import net.nexium.essentials.slots.ExtraSlots;
import net.nexium.jetpack.JetpackItem;

/**
 * Flying on a Jetpack, letting go of the movement keys stops you where you are, instead of the long glide of the game's flight: with no
 * movement key held, what is left of the sideways speed halves every tick (on top of the game's own slowing), so it is gone in a few
 * ticks; with neither jump nor sneak held, the same goes for the up and down speed. Only on the Jetpack: creative and spectator flight
 * keep the game's feel. The client moves its own player, so this runs there, after each tick's move.
 */
public final class JetpackBrake {
    /** What is kept of the speed each tick with no key held. */
    public static final double KEEP = 0.5;
    /** Below this (blocks a tick) the speed is put to nothing. */
    private static final double STOP = 0.003;

    /** After the local player's move this tick, with the movement it was given ({@code input}: sideways, up, forward). */
    public static void apply(LocalPlayer player, Vec3 input) {
        var abilities = player.getAbilities();
        if (!abilities.flying || abilities.instabuild || player.isSpectator() || !wearsJetpack(player)) return;
        Vec3 motion = player.getDeltaMovement();
        double x = motion.x, y = motion.y, z = motion.z;
        if (input.x == 0 && input.z == 0) {
            x = brake(x);
            z = brake(z);
        }
        Input keys = player.input.keyPresses;
        if (!keys.jump() && !keys.shift()) y = brake(y);
        if (x != motion.x || y != motion.y || z != motion.z) player.setDeltaMovement(x, y, z);
    }

    private static double brake(double speed) {
        double kept = speed * KEEP;
        return Math.abs(kept) < STOP ? 0 : kept;
    }

    private static boolean wearsJetpack(LocalPlayer player) {
        return ExtraSlots.of(player).wings().getItem() instanceof JetpackItem
                || player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof JetpackItem;
    }

    private JetpackBrake() {}
}
