package net.nexium.temppad;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * One doorway of a Temppad pair: nothing but the glowing portal everyone nearby sees. It cannot be hit, pushed or walked into (players
 * pass through it, and {@link TemppadGates} does the teleporting), and it is never saved: a restart closes every doorway. The pair's
 * owner closes it, and it fades out for a few ticks first.
 */
public class TemppadDoorway extends Entity {
    /** Ticks the portal takes to open and to close. */
    public static final int FADE_TICKS = 12;
    /** The doorway you open (green) and the return doorway at the saved place (blue). */
    public static final int OUTGOING = 0, RETURN = 1;

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(TemppadDoorway.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> CLOSING = SynchedEntityData.defineId(TemppadDoorway.class, EntityDataSerializers.BOOLEAN);

    /** The tick this doorway began closing on (-1 while it is open); on the client it is set when the entity data arrives. */
    private int closingSince = -1;

    public TemppadDoorway(EntityType<? extends TemppadDoorway> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) OUTGOING);
        builder.define(CLOSING, false);
    }

    public int kind() {
        return entityData.get(KIND);
    }

    public void setKind(int kind) {
        entityData.set(KIND, (byte) kind);
    }

    public boolean isClosing() {
        return entityData.get(CLOSING);
    }

    /** The tick the doorway began closing on, or -1 while it is open. */
    public int closingSince() {
        return closingSince;
    }

    /** Starts the fade-out; the doorway removes itself when it is done. */
    public void close() {
        if (isClosing() || isRemoved()) return;
        closingSince = tickCount;
        entityData.set(CLOSING, true);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (CLOSING.equals(accessor) && isClosing() && closingSince < 0) closingSince = tickCount;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && closingSince >= 0 && tickCount - closingSince >= FADE_TICKS) discard();
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
