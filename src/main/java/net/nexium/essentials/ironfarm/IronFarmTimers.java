package net.nexium.essentials.ironfarm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * An Iron Farm's work towards the next golem, in ticks (a golem needs {@code ironFarmGolemTicks}). Saved with the block and kept in the
 * dropped item, so breaking and placing the farm again keeps it.
 */
public record IronFarmTimers(int progress) {
    public static final IronFarmTimers NONE = new IronFarmTimers(0);

    public static final Codec<IronFarmTimers> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("progress", 0).forGetter(IronFarmTimers::progress)
    ).apply(i, IronFarmTimers::new));

    public static final StreamCodec<ByteBuf, IronFarmTimers> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(IronFarmTimers::new, IronFarmTimers::progress);

    public boolean isNone() {
        return equals(NONE);
    }
}
