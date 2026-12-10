package net.nexium.temppad;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.nexium.Nexium;

import java.util.List;

/**
 * Server -> client: the Temppad's screen. {@code open} opens it; otherwise it updates the screen that is open (after a spot was saved or
 * deleted). {@code source} is the hand it is in (see {@code CellSource}).
 */
public record TemppadOpenPayload(boolean open, int source, List<Spot> spots, int max, long stored, long capacity, boolean hasCell,
                                 long perTick, int gateTicks) implements CustomPacketPayload {
    public static final Type<TemppadOpenPayload> TYPE = new Type<>(Nexium.id("temppad_open"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TemppadOpenPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, TemppadOpenPayload::open,
            ByteBufCodecs.VAR_INT, TemppadOpenPayload::source,
            Spot.STREAM_CODEC.apply(ByteBufCodecs.list()), TemppadOpenPayload::spots,
            ByteBufCodecs.VAR_INT, TemppadOpenPayload::max,
            ByteBufCodecs.VAR_LONG, TemppadOpenPayload::stored,
            ByteBufCodecs.VAR_LONG, TemppadOpenPayload::capacity,
            ByteBufCodecs.BOOL, TemppadOpenPayload::hasCell,
            ByteBufCodecs.VAR_LONG, TemppadOpenPayload::perTick,
            ByteBufCodecs.VAR_INT, TemppadOpenPayload::gateTicks,
            TemppadOpenPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
