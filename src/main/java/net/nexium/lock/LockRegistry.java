package net.nexium.lock;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.nexium.Nexium;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Every padlock in the world, saved with it: where it is, who put it on and what block it is on. Kept here, not on the blocks, because a
 * Terminal (and anything else without a block entity) has nowhere to keep one, and so that one place knows them all.
 */
public final class LockRegistry extends SavedData {
    /**
     * One padlock. {@code block} is the block it was put on: if another block stands there later (the first was blown up, say), the
     * padlock is gone with it and is dropped from here the next time anyone looks.
     */
    public record Lock(GlobalPos pos, UUID owner, String ownerName, Identifier block) {
        static final Codec<Lock> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("pos").forGetter(Lock::pos),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Lock::owner),
                Codec.STRING.fieldOf("owner_name").forGetter(Lock::ownerName),
                Identifier.CODEC.fieldOf("block").forGetter(Lock::block)
        ).apply(i, Lock::new));
    }

    private static final Codec<LockRegistry> CODEC = RecordCodecBuilder.create(i -> i.group(
            Lock.CODEC.listOf().fieldOf("locks").forGetter(r -> List.copyOf(r.locks.values()))
    ).apply(i, LockRegistry::new));

    public static final SavedDataType<LockRegistry> TYPE = new SavedDataType<>(Nexium.id("padlocks"), LockRegistry::new, CODEC, null);

    private final Map<GlobalPos, Lock> locks = new HashMap<>();

    public LockRegistry() {}

    private LockRegistry(List<Lock> saved) {
        for (Lock lock : saved) locks.put(lock.pos(), lock);
    }

    public boolean isEmpty() {
        return locks.isEmpty();
    }

    public @Nullable Lock get(GlobalPos pos) {
        return locks.get(pos);
    }

    public void put(Lock lock) {
        locks.put(lock.pos(), lock);
        setDirty();
    }

    public boolean remove(GlobalPos pos) {
        if (locks.remove(pos) == null) return false;
        setDirty();
        return true;
    }

    /** A copy of every padlock, so the caller may change the registry while it goes through them. */
    public List<Lock> all() {
        return new ArrayList<>(locks.values());
    }
}
