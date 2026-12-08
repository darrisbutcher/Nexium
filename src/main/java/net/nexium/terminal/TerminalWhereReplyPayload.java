package net.nexium.terminal;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.nexium.Nexium;

import java.util.List;

/** Server -> client: the blocks (and how much each) that hold an item, biggest first; {@code more} blocks are left out. */
public record TerminalWhereReplyPayload(ItemStack item, List<Line> lines, int more) implements CustomPacketPayload {
    public static final Type<TerminalWhereReplyPayload> TYPE = new Type<>(Nexium.id("terminal_where_reply"));

    /** One block: its name, where it is, and how many of the item it holds. */
    public record Line(Component name, long x, long y, long z, long count) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Line> STREAM_CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, Line::name,
                ByteBufCodecs.VAR_LONG, Line::x,
                ByteBufCodecs.VAR_LONG, Line::y,
                ByteBufCodecs.VAR_LONG, Line::z,
                ByteBufCodecs.VAR_LONG, Line::count,
                Line::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalWhereReplyPayload> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, TerminalWhereReplyPayload::item,
            Line.STREAM_CODEC.apply(ByteBufCodecs.list(16)), TerminalWhereReplyPayload::lines,
            ByteBufCodecs.VAR_INT, TerminalWhereReplyPayload::more,
            TerminalWhereReplyPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
