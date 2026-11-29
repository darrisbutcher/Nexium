package net.nexium.quest;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.nexium.Nexium;

/** Client to server: send me the quest book's state; {@code open} also opens the book on my screen; a non-empty {@code claim} is the key of a finished quest whose reward I collect. */
public record QuestRequestPayload(boolean open, String claim) implements CustomPacketPayload {
    public QuestRequestPayload(boolean open) {
        this(open, "");
    }

    public static final Type<QuestRequestPayload> TYPE = new Type<>(Nexium.id("quest_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, QuestRequestPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, QuestRequestPayload::open, ByteBufCodecs.STRING_UTF8, QuestRequestPayload::claim, QuestRequestPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
