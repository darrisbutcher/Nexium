package net.nexium.essentials.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.nexium.client.jetpack.JetpackBrake;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After the local player's move each tick: a Jetpack flight stops when no key is held ({@link JetpackBrake}). */
@Mixin(Player.class)
abstract class PlayerJetpackBrakeMixin {
    @Inject(method = "travel", at = @At("TAIL"))
    private void nexium$jetpackBrake(Vec3 input, CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer player && player == Minecraft.getInstance().player) JetpackBrake.apply(player, input);
    }
}
