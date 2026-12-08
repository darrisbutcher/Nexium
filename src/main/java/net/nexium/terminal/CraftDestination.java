package net.nexium.terminal;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;
import net.nexium.Nexium;

/** Where a player's crafting in the Crafting Terminal and the Storage Tablet puts the result: their inventory (the default) or the network. */
public final class CraftDestination {
    private static final AttachmentType<Boolean> TO_NETWORK = AttachmentRegistry.create(Nexium.id("craft_to_network"),
            b -> b.persistent(Codec.BOOL).copyOnDeath());

    private CraftDestination() {}

    /** Registers the setting; called once on startup. */
    public static void init() {}

    public static boolean toNetwork(Player player) {
        return player.getAttachedOrElse(TO_NETWORK, false);
    }

    public static void set(Player player, boolean toNetwork) {
        player.setAttached(TO_NETWORK, toNetwork);
    }
}
