package net.nexium.jetpack;

import net.nexium.essentials.config.NexusConfig;

/**
 * The three Jetpacks. The Diamond Jetpack is the original ({@code nexium:jetpack}, so Jetpacks made before there were tiers kept everything
 * they could do), the Iron one hops and the Nexium one flies faster. A better Jetpack is made from the one below it at a smithing table,
 * which keeps its cell, enchantments and settings.
 */
public enum JetpackTier {
    /** Short hops: no hover, and only so much thrust between one landing and the next (see {@link #hopTicks()}). */
    IRON("iron"),
    /** Full flight: jump rises, letting go hovers, sneak sinks. */
    DIAMOND("diamond"),
    /** Full flight at a higher speed (see {@link #speed()}). */
    NEXIUM("nexium");

    /** The game's own flying speed (a creative player's), which every other speed here is a multiple of. */
    public static final float BASE_SPEED = 0.05F;

    private final String id;

    JetpackTier(String id) {
        this.id = id;
    }

    /** The name used in lang keys and texture names: {@code iron}, {@code diamond}, {@code nexium}. */
    public String id() {
        return id;
    }

    /** Whether it can hover (stay in the air with jump let go); the Iron one cannot. */
    public boolean canHover() {
        return this != IRON;
    }

    /** Ticks of thrust between one landing and the next, or 0 for no limit. Only the Iron Jetpack has one. */
    public int hopTicks() {
        return this == IRON ? Math.max(1, NexusConfig.get().ironJetpackHopTicks) : 0;
    }

    /** The flying speed this Jetpack gives (the game's flying speed in an {@code Abilities}). */
    public float speed() {
        return this == NEXIUM ? BASE_SPEED * Math.max(100, NexusConfig.get().nexiumJetpackSpeed) / 100.0F : BASE_SPEED;
    }
}
