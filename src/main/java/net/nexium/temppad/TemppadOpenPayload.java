package net.nexium.temppad;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.nexium.Nexium;

import java.util.List;
import java.util.Optional;

/**
 * Server -> client: the Temppad's screen. {@code open} opens it; otherwise it updates the screen that is open (after a spot was saved or
 * deleted). {@code source} is the hand it is in (see {@code CellSource}). {@code back} is where the owner stood before the last doorway
 * they went through, if the Temppad remembers one.
 */
public record TemppadOpenPayload(boolean open, int source, List<Place> places, Optional<Place> back, int max, long stored, long capacity,
                                 boolean hasCell, long perTick, int gateTicks) implements CustomPacketPayload {
    /** A saved place and what the server found out about it just now: whether a doorway and a player fit there (see {@link Temppads#CLEAR}). */
    public record Place(Spot spot, int reach) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Place> STREAM_CODEC = StreamCodec.composite(
                Spot.STREAM_CODEC, Place::spot,
                ByteBufCodecs.VAR_INT, Place::reach,
                Place::new);
    }

    public static final Type<TemppadOpenPayload> TYPE = new Type<>(Nexium.id("temppad_open"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TemppadOpenPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, TemppadOpenPayload::open,
            ByteBufCodecs.VAR_INT, TemppadOpenPayload::source,
            Place.STREAM_CODEC.apply(ByteBufCodecs.list()), TemppadOpenPayload::places,
            ByteBufCodecs.optional(Place.STREAM_CODEC), TemppadOpenPayload::back,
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
