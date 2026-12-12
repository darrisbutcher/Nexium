package net.nexium.essentials.farm;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.nexium.Nexium;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Server to client: every {@code nexium_farms} file in force (see {@link FarmData}), and the ids of what the settings turned off at the
 * Farm Assembler (see {@link net.nexium.essentials.assembler.TurnedOff}). Sent when a player joins, whenever the data is reloaded and
 * whenever the settings change what is turned off, so the Farm Assembler's screen shows what the server charges and which farms it has.
 */
public record FarmDataPayload(Map<Identifier, FarmDefinition> files, List<String> off) implements CustomPacketPayload {
    public static final Type<FarmDataPayload> TYPE = new Type<>(Nexium.id("farm_data"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FarmDataPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.<RegistryFriendlyByteBuf, Identifier, FarmDefinition, Map<Identifier, FarmDefinition>>map(HashMap::new, Identifier.STREAM_CODEC,
                    ByteBufCodecs.fromCodecWithRegistries(FarmDefinition.CODEC)), FarmDataPayload::files,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), FarmDataPayload::off,
            FarmDataPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
