package net.nexium.temppad;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** A place saved in a Temppad: its name, the dimension, where the player stood and which way they faced. */
public record Spot(String name, ResourceKey<Level> dimension, double x, double y, double z, float yaw) {
    public static final int MAX_NAME = 24;

    public static final Codec<Spot> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("name").forGetter(Spot::name),
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Spot::dimension),
            Codec.DOUBLE.fieldOf("x").forGetter(Spot::x),
            Codec.DOUBLE.fieldOf("y").forGetter(Spot::y),
            Codec.DOUBLE.fieldOf("z").forGetter(Spot::z),
            Codec.FLOAT.fieldOf("yaw").forGetter(Spot::yaw)
    ).apply(i, Spot::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Spot> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MAX_NAME), Spot::name,
            ResourceKey.streamCodec(Registries.DIMENSION), Spot::dimension,
            ByteBufCodecs.DOUBLE, Spot::x,
            ByteBufCodecs.DOUBLE, Spot::y,
            ByteBufCodecs.DOUBLE, Spot::z,
            ByteBufCodecs.FLOAT, Spot::yaw,
            Spot::new);
}
