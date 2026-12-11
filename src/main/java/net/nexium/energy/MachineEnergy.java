package net.nexium.energy;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.nexium.essentials.config.NexusConfig;

/**
 * What the machines cost to run: every machine's own cost (a farm's 10 or 20 NE a tick, the Iron Farm's 40, the Freezer's 20, the
 * Nexus Furnace's 30 a slot, the Autocrafter's crafts) is a base amount that the {@code machineEnergyMultiplier} setting scales, x5 by
 * default. Generators, the Jetpack and the Temppad are not machines in this sense and are not scaled.
 */
public final class MachineEnergy {
    /** The multiplier a server told this client; 0 when none did (single player, where the game's own setting is the server's). Only for what screens show. */
    private static volatile int told;

    /** The multiplier in force where the work happens: this game's (or the server's) own setting. */
    public static int multiplier() {
        return Math.max(1, NexusConfig.get().machineEnergyMultiplier);
    }

    public static int scale(int base) {
        return base * multiplier();
    }

    public static long scale(long base) {
        return base * multiplier();
    }

    /** The multiplier a screen or tooltip should use: the server's when this client was told one, else this game's own. */
    public static int shownMultiplier() {
        int v = told;
        return v > 0 ? v : multiplier();
    }

    /** An amount of NE as a screen writes it, in groups of three: 1,500 (the Gem Farm needs that much a tick, an overclocked one many times more). */
    public static String grouped(long amount) {
        return String.format(java.util.Locale.ROOT, "%,d", amount);
    }

    public static int shown(int base) {
        return base * shownMultiplier();
    }

    public static long shown(long base) {
        return base * shownMultiplier();
    }

    /** Client side: the multiplier the server uses, or 0 to go back to this game's own. */
    public static void setTold(int multiplier) {
        told = Math.max(0, multiplier);
    }

    /** Clientbound: the server's {@code machineEnergyMultiplier}, so the numbers on a screen are the server's. */
    public record Payload(int multiplier) implements net.minecraft.network.protocol.common.custom.CustomPacketPayload {
        public static final Type<Payload> TYPE = new Type<>(net.nexium.Nexium.id("machine_energy"));
        public static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, Payload> STREAM_CODEC =
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT.map(Payload::new, Payload::multiplier).cast();

        @Override
        public Type<? extends net.minecraft.network.protocol.common.custom.CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(Payload.TYPE, Payload.STREAM_CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                ServerPlayNetworking.send(handler.getPlayer(), new Payload(multiplier())));
    }

    private MachineEnergy() {}
}
