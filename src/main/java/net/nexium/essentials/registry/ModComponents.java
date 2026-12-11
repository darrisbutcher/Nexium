package net.nexium.essentials.registry;

import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Unit;
import net.minecraft.world.item.component.ItemContainerContents;
import net.nexium.essentials.NexiumEssentials;
import net.nexium.essentials.backpack.BackpackContents;
import net.nexium.essentials.capture.CapturedMob;
import net.nexium.essentials.ironfarm.IronFarmTimers;

import java.util.function.UnaryOperator;

public final class ModComponents {
    /** Magnet range in blocks. */
    public static final DataComponentType<Integer> MAGNET_RANGE = register("magnet_range",
            b -> b.persistent(ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Whether a magnet is switched on (the hotkey flips it). */
    public static final DataComponentType<Boolean> MAGNET_ACTIVE = register("magnet_active",
            b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** The mob stored in a Captured Mob item. */
    public static final DataComponentType<CapturedMob> CAPTURED_MOB = register("captured_mob",
            b -> b.persistent(CapturedMob.CODEC).networkSynchronized(CapturedMob.STREAM_CODEC));

    /** An Iron Farm's boost and cooldown timers, kept in the dropped item. */
    public static final DataComponentType<IronFarmTimers> IRON_FARM_TIMERS = register("iron_farm_timers",
            b -> b.persistent(IronFarmTimers.CODEC).networkSynchronized(IronFarmTimers.STREAM_CODEC));

    /** How far a farm got towards its next cycle, kept in the dropped item. */
    public static final DataComponentType<Integer> FARM_PROGRESS = register("farm_progress",
            b -> b.persistent(ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** The one mode a Generator or Tree Farm was on before it had an Outputs menu. Read from old items and no longer written. */
    public static final DataComponentType<Integer> FARM_MODE = register("farm_mode",
            b -> b.persistent(ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Which outputs of a farm are picked (a bit mask over its Outputs menu), kept in the dropped item when they are not the kind's default. */
    public static final DataComponentType<Integer> FARM_OUTPUTS = register("farm_outputs",
            b -> b.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Which farm a Custom Farm is (the name of a {@code nexium_farms} file a data pack added), kept in the item. */
    public static final DataComponentType<net.minecraft.resources.Identifier> FARM_DEFINITION = register("farm_definition",
            b -> b.persistent(net.minecraft.resources.Identifier.CODEC).networkSynchronized(net.minecraft.resources.Identifier.STREAM_CODEC));

    /** On a machine (farm, Iron Farm, Experience Farm, Freezer, Nexus Furnace): switched off from its screen, kept in the dropped item. */
    public static final DataComponentType<net.minecraft.util.Unit> MACHINE_OFF = register("machine_off",
            b -> b.persistent(net.minecraft.util.Unit.CODEC).networkSynchronized(net.minecraft.util.Unit.STREAM_CODEC));

    /** A farm's overclock level (1 to 5: 2x, 4x, 8x, 16x, 32x), kept in the dropped item. Off is not stored. */
    public static final DataComponentType<Integer> OVERCLOCK = register("overclock",
            b -> b.persistent(ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** What a Backpack holds (see BackpackContents): every occupied slot as an item, a count and a slot number. */
    public static final DataComponentType<BackpackContents.Saved> BACKPACK_ITEMS = register("backpack_items",
            b -> b.persistent(BackpackContents.Saved.CODEC).networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(BackpackContents.Saved.CODEC)));

    /** The modules installed in a Backpack, one per slot (see BackpackModules). */
    public static final DataComponentType<ItemContainerContents> BACKPACK_MODULES = register("backpack_modules",
            b -> b.persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC));

    /** On a Feeding module: the hunger level (of 20) it eats at or below. Not stored when it is 19, the default: as soon as any hunger is missing. */
    public static final DataComponentType<Integer> FEEDING_LEVEL = register("feeding_level",
            b -> b.persistent(Codec.intRange(1, 19)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** On a Feeding module: it may eat food that restores more than is missing. Absent (the default) it never wastes any. */
    public static final DataComponentType<Unit> FEEDING_WASTE = register("feeding_waste",
            b -> b.persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC));

    private static <T> DataComponentType<T> register(String name, UnaryOperator<DataComponentType.Builder<T>> op) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, NexiumEssentials.id(name),
                op.apply(DataComponentType.builder()).build());
    }

    public static void init() {}

    private ModComponents() {}
}
