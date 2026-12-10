package net.nexium.autocraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.nexium.Nexium;
import net.nexium.autocraft.Planner.Step;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The autocrafting jobs that were running, saved with the overworld so a restart (or a crash) carries them on. The jobs themselves
 * live in {@link AutocraftingService}; this only writes them when the world is saved and hands them back when it is loaded.
 */
public final class AutocraftJobsData extends SavedData {
    /** One pattern run of a job as saved: how far it got. */
    record SavedStep(Step step, long started, long done, long baseline) {
        static final Codec<SavedStep> CODEC = RecordCodecBuilder.create(i -> i.group(
                Step.CODEC.fieldOf("step").forGetter(SavedStep::step),
                Codec.LONG.optionalFieldOf("started", 0L).forGetter(SavedStep::started),
                Codec.LONG.optionalFieldOf("done", 0L).forGetter(SavedStep::done),
                Codec.LONG.optionalFieldOf("baseline", -1L).forGetter(SavedStep::baseline)
        ).apply(i, SavedStep::new));
    }

    /** A job as saved. */
    record SavedJob(UUID id, ResourceKey<Level> dimension, BlockPos anchor, ItemStack target, UUID owner, List<SavedStep> steps,
                    int index, int idle, String status) {
        static final Codec<SavedJob> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(SavedJob::id),
                Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(SavedJob::dimension),
                BlockPos.CODEC.fieldOf("anchor").forGetter(SavedJob::anchor),
                ItemStack.OPTIONAL_CODEC.fieldOf("target").forGetter(SavedJob::target),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(SavedJob::owner),
                SavedStep.CODEC.listOf().fieldOf("steps").forGetter(SavedJob::steps),
                Codec.INT.optionalFieldOf("index", 0).forGetter(SavedJob::index),
                Codec.INT.optionalFieldOf("idle", 0).forGetter(SavedJob::idle),
                Codec.STRING.optionalFieldOf("status", "crafting").forGetter(SavedJob::status)
        ).apply(i, SavedJob::new));
    }

    private static final Codec<AutocraftJobsData> CODEC = RecordCodecBuilder.create(i -> i.group(
            SavedJob.CODEC.listOf().optionalFieldOf("jobs", List.of()).forGetter(d -> AutocraftingService.snapshot())
    ).apply(i, AutocraftJobsData::new));

    public static final SavedDataType<AutocraftJobsData> TYPE = new SavedDataType<>(Nexium.id("autocraft_jobs"), AutocraftJobsData::new, CODEC, null);

    /** The loaded data of the running server, so a job that changes can mark it for saving. */
    private static @Nullable AutocraftJobsData current;

    public AutocraftJobsData() {}

    /** Loading from disk: the saved jobs go back into the service. */
    private AutocraftJobsData(List<SavedJob> saved) {
        AutocraftingService.restore(saved);
    }

    /** Loads the saved jobs when a server starts. */
    static void load(MinecraftServer server) {
        AutocraftingService.forget();
        current = server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** Lets go of the data when the server has stopped (everything was saved on the way). */
    static void unload() {
        current = null;
    }

    /** A job started, moved on or ended: the data is written at the next save. */
    static void changed() {
        if (current != null) current.setDirty();
    }
}
