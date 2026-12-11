package net.nexium.temppad;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.nexium.Nexium;

/**
 * Client -> server: a button in the Temppad's screen. {@code index} is the spot (for delete and open); {@code name} is for save.
 * {@code BACK} opens the pair to where the owner stood before the last doorway they went through.
 */
public record TemppadActionPayload(int action, int source, int index, String name) implements CustomPacketPayload {
    public static final int SAVE = 0, DELETE = 1, OPEN = 2, CLOSE = 3, BACK = 4;

    public static final Type<TemppadActionPayload> TYPE = new Type<>(Nexium.id("temppad_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TemppadActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TemppadActionPayload::action,
            ByteBufCodecs.VAR_INT, TemppadActionPayload::source,
            ByteBufCodecs.VAR_INT, TemppadActionPayload::index,
            ByteBufCodecs.stringUtf8(Spot.MAX_NAME), TemppadActionPayload::name,
            TemppadActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
