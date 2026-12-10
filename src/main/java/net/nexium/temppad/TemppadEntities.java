package net.nexium.temppad;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.nexium.Nexium;

/** The Temppad's doorway entity type. */
public final class TemppadEntities {
    public static final ResourceKey<EntityType<?>> DOORWAY_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Nexium.id("temppad_doorway"));

    /** A doorway is 1 block wide and 2 tall. Seen from 10 chunks away; it never moves, so it is not updated. */
    public static final EntityType<TemppadDoorway> DOORWAY = Registry.register(BuiltInRegistries.ENTITY_TYPE, DOORWAY_KEY,
            EntityType.Builder.<TemppadDoorway>of(TemppadDoorway::new, MobCategory.MISC)
                    .sized(1.0F, 2.0F).clientTrackingRange(10).updateInterval(Integer.MAX_VALUE).noSave().noSummon().fireImmune()
                    .build(DOORWAY_KEY));

    public static void init() {}

    private TemppadEntities() {}
}
