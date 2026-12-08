package net.nexium.terminal;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.nexium.Nexium;

/** Client -> server: where in the network is this item stored? Sent when the mouse rests on an item in the terminal. */
public record TerminalWherePayload(ItemStack item) implements CustomPacketPayload {
    public static final Type<TerminalWherePayload> TYPE = new Type<>(Nexium.id("terminal_where"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalWherePayload> STREAM_CODEC =
            ItemStack.OPTIONAL_STREAM_CODEC.map(TerminalWherePayload::new, TerminalWherePayload::item);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
