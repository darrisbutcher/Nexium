package net.nexium.autocraft;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.nexium.Nexium;

/** Client -> server: make one input of the open Pattern Encoder stand for every item of a tag ({@code tag} empty: just its own item again). */
public record EncoderTagPayload(int slot, String tag) implements CustomPacketPayload {
    public static final Type<EncoderTagPayload> TYPE = new Type<>(Nexium.id("encoder_tag"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EncoderTagPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EncoderTagPayload::slot, ByteBufCodecs.stringUtf8(128), EncoderTagPayload::tag, EncoderTagPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
