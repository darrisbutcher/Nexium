package net.nexium.essentials.farm;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.nexium.Nexium;

import java.util.HashMap;
import java.util.Map;

/**
 * Server to client: every {@code nexium_farms} file in force (see {@link FarmData}), sent when a player joins and whenever the data is
 * reloaded, so the Farm Assembler's screen shows what the server charges and which farms it has.
 */
public record FarmDataPayload(Map<Identifier, FarmDefinition> files) implements CustomPacketPayload {
    public static final Type<FarmDataPayload> TYPE = new Type<>(Nexium.id("farm_data"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FarmDataPayload> STREAM_CODEC = ByteBufCodecs
            .<RegistryFriendlyByteBuf, Identifier, FarmDefinition, Map<Identifier, FarmDefinition>>map(HashMap::new, Identifier.STREAM_CODEC,
                    ByteBufCodecs.fromCodecWithRegistries(FarmDefinition.CODEC))
            .map(FarmDataPayload::new, FarmDataPayload::files);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
