package net.nexium.essentials.backpack;

import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** What a dropped item can be picked up by: implemented by every item entity (see the mixin), so the Backpack's Magnet can keep to the same rule as the game. */
public interface ItemEntityAccess {
    /** The only player allowed to pick this item up, or null if anyone may. */
    @Nullable UUID nexium$target();
}
