package net.nexium.client.render;

import net.minecraft.client.renderer.special.SpecialModelRenderers;
import net.nexium.Nexium;

/** Registers the special-model renderer types the Nexium gear's item definitions use ({@code nexium:shield}, {@code nexium:trident}). */
public final class GearRenderers {
    private GearRenderers() {
    }

    public static void register() {
        SpecialModelRenderers.ID_MAPPER.put(Nexium.id("shield"), NexiumShieldRenderer.Unbaked.MAP_CODEC);
        SpecialModelRenderers.ID_MAPPER.put(Nexium.id("trident"), NexiumTridentRenderer.Unbaked.MAP_CODEC);
    }
}
