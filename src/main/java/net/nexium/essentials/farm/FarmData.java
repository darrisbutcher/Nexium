package net.nexium.essentials.farm;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.nexium.Nexium;
import net.nexium.essentials.assembler.AssemblyTarget;
import net.nexium.essentials.assembler.Buildable;
import net.nexium.essentials.assembler.DataFarmTarget;
import net.nexium.essentials.assembler.Requirement;
import net.nexium.essentials.assembler.TurnedOff;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * What the {@code nexium_farms} data says, as the game has it right now: what every one of Nexium's farms costs at the Farm Assembler, and
 * the farms data packs add (see {@link FarmDefinition}). Nexium's own costs are files in the mod ({@code data/nexium/nexium_farms}); a
 * data pack changes one by having a file of the same name.
 * <p>
 * It is read again on every data pack reload, and sent to every player who joins or has the data reloaded, so a client shows (and checks)
 * what the server it is on charges. Until it has been read it is what the mod itself has. A file that does not work (a typo in an item, a
 * farm without a loot table) is left out with a line in the log, and a Nexium farm whose file does not work costs what the mod says.
 */
public final class FarmData {
    public static final String DIRECTORY = "nexium_farms";
    /** The Assembler's menu buttons count targets from 0 and its own buttons from 1000. */
    private static final int MAX_TARGETS = 999;

    /** Everything loaded, worked out once for each reload. */
    private record Snapshot(Map<Identifier, FarmDefinition> files, Map<FarmKind, List<Requirement>> recipes,
                            Map<Identifier, FarmDefinition> farms, List<Identifier> farmIds, Map<Identifier, List<Requirement>> farmRequirements,
                            List<Buildable> buildables, Map<String, Buildable> byId) {}

    private static volatile @Nullable Snapshot current;

    /** Nexium's own files, as the mod has them (read once). */
    private static final class Builtin {
        static final Map<Identifier, FarmDefinition> FILES = read();

        private static Map<Identifier, FarmDefinition> read() {
            Path dir = FabricLoader.getInstance().getModContainer(Nexium.MOD_ID).orElseThrow()
                    .findPath("data/" + Nexium.MOD_ID + "/" + DIRECTORY).orElseThrow(() -> new IllegalStateException("the mod has no " + DIRECTORY));
            Map<Identifier, FarmDefinition> files = new TreeMap<>(BY_NAME);
            try (Stream<Path> list = Files.list(dir)) {
                for (Path file : (Iterable<Path>) list.filter(p -> p.getFileName().toString().endsWith(".json"))::iterator) {
                    String name = file.getFileName().toString();
                    try (Reader reader = Files.newBufferedReader(file)) {
                        JsonElement json = JsonParser.parseReader(reader);
                        files.put(Nexium.id(name.substring(0, name.length() - ".json".length())),
                                FarmDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(message -> new IllegalStateException(name + ": " + message)));
                    }
                }
            } catch (IOException e) {
                throw new IllegalStateException("could not read the mod's " + DIRECTORY, e);
            }
            return files;
        }
    }

    private static final Comparator<Identifier> BY_NAME = Comparator.comparing(Identifier::toString);

    /** The file that says what this farm costs: {@code nexium:} and the farm's name. */
    public static Identifier fileOf(FarmKind kind) {
        return Nexium.id(kind.id());
    }

    private static @Nullable FarmKind builtInKind(Identifier id) {
        if (!id.getNamespace().equals(Nexium.MOD_ID)) return null;
        for (FarmKind kind : FarmKind.values()) if (kind != FarmKind.CUSTOM && kind.id().equals(id.getPath())) return kind;
        return null;
    }

    private static Snapshot snapshot() {
        Snapshot snapshot = current;
        if (snapshot == null) {
            snapshot = build(Map.of());
            current = snapshot;
        }
        return snapshot;
    }

    /** Works out what the game has from these files (read from the data packs, or sent by the server) on top of the mod's own. */
    private static Snapshot build(Map<Identifier, FarmDefinition> loaded) {
        Map<Identifier, FarmDefinition> files = new TreeMap<>(BY_NAME);
        files.putAll(Builtin.FILES);
        for (Map.Entry<Identifier, FarmDefinition> entry : loaded.entrySet()) {
            Identifier id = entry.getKey();
            FarmDefinition definition = entry.getValue();
            FarmKind builtIn = builtInKind(id);
            if (builtIn == null && !definition.addsFarm()) {
                Nexium.LOG.warn("{}: {} has no loot_table, so it adds no farm; to change what one of Nexium's farms costs, name the file after it (nexium:{})",
                        DIRECTORY, id, FarmKind.GEM.id());
                continue;
            }
            if (builtIn != null && definition.addsFarm()) {
                Nexium.LOG.warn("{}: {} only changes what a Nexium farm costs; its loot_table is not used", DIRECTORY, id);
            }
            DataResult<List<Requirement>> lines = definition.requirements();
            if (lines.error().isPresent()) {
                Nexium.LOG.warn("{}: {} is left out: {}", DIRECTORY, id, lines.error().orElseThrow().message());
                continue;
            }
            files.put(id, definition);
        }

        Map<FarmKind, List<Requirement>> recipes = new EnumMap<>(FarmKind.class);
        for (FarmKind kind : FarmKind.values()) {
            if (kind == FarmKind.CUSTOM) continue;
            FarmDefinition definition = files.get(fileOf(kind));
            recipes.put(kind, definition.requirements().getOrThrow(message -> new IllegalStateException(kind.id() + ": " + message)));
        }

        Map<Identifier, FarmDefinition> farms = new LinkedHashMap<>();
        Map<Identifier, List<Requirement>> farmRequirements = new LinkedHashMap<>();
        List<Buildable> buildables = new ArrayList<>(List.of(AssemblyTarget.values()));
        for (Map.Entry<Identifier, FarmDefinition> entry : files.entrySet()) {
            if (builtInKind(entry.getKey()) != null || !entry.getValue().addsFarm()) continue;
            if (buildables.size() >= MAX_TARGETS) {
                Nexium.LOG.warn("{}: {} is left out: the Farm Assembler lists at most {} things", DIRECTORY, entry.getKey(), MAX_TARGETS);
                continue;
            }
            farms.put(entry.getKey(), entry.getValue());
            farmRequirements.put(entry.getKey(), entry.getValue().requirements().getOrThrow(IllegalStateException::new));
            buildables.add(new DataFarmTarget(entry.getKey()));
        }
        Map<String, Buildable> byId = new LinkedHashMap<>();
        for (Buildable buildable : buildables) byId.put(buildable.id(), buildable);
        // The files are in order of name, and so are the farms taken from them
        return new Snapshot(Map.copyOf(files), recipes, Map.copyOf(farms), List.copyOf(farms.keySet()), Map.copyOf(farmRequirements), List.copyOf(buildables), byId);
    }

    // ---------------------------------------------------------------- what the rest of the mod asks

    /** What one of Nexium's farms costs, the filler last. */
    public static List<Requirement> requirements(FarmKind kind) {
        List<Requirement> lines = snapshot().recipes().get(kind);
        return lines != null ? lines : List.of();
    }

    /** What a data pack farm costs, the filler last (nothing for a farm that is not there). */
    public static List<Requirement> requirements(Identifier farm) {
        List<Requirement> lines = snapshot().farmRequirements().get(farm);
        return lines != null ? lines : List.of();
    }

    /** The farm a data pack added, or null if there is none of this name. */
    public static @Nullable FarmDefinition farm(Identifier id) {
        return snapshot().farms().get(id);
    }

    /** The names of the farms data packs added, sorted. */
    public static List<Identifier> farmIds() {
        return snapshot().farmIds();
    }

    /** Everything the Farm Assembler makes: Nexium's own, then the farms data packs added, the ones the settings turned off too. */
    public static List<Buildable> buildables() {
        return snapshot().buildables();
    }

    /** {@link #shown()} as last worked out, with what it was worked out from. */
    private record Shown(Snapshot snapshot, int version, List<Buildable> list) {}

    private static volatile @Nullable Shown shown;

    /** What the Farm Assembler lists: {@link #buildables()} less what the settings turned off (see {@link TurnedOff}). */
    public static List<Buildable> shown() {
        Snapshot snapshot = snapshot();
        int version = TurnedOff.version();
        Shown last = shown;
        if (last == null || last.snapshot() != snapshot || last.version() != version) {
            last = new Shown(snapshot, version, snapshot.buildables().stream().filter(b -> !TurnedOff.isOff(b)).toList());
            shown = last;
        }
        return last.list();
    }

    public static @Nullable Buildable buildable(String id) {
        return snapshot().byId().get(id);
    }

    /** Every file in force, for sending to a client. */
    public static Map<Identifier, FarmDefinition> files() {
        return snapshot().files();
    }

    // ---------------------------------------------------------------- loading

    /** A data pack reload has read these files. */
    static void reloaded(Map<Identifier, FarmDefinition> loaded) {
        Snapshot snapshot = build(loaded);
        current = snapshot;
        Nexium.LOG.info("Nexium farm data: {} files, {} added by data packs", loaded.size(), snapshot.farms().size());
    }

    /** How many times a server has sent the files (for the client tests, which show that a game joined got them). */
    private static final java.util.concurrent.atomic.AtomicInteger RECEIVED = new java.util.concurrent.atomic.AtomicInteger();

    public static int receivedCount() {
        return RECEIVED.get();
    }

    /** The server sent these files (every one in force there). */
    public static void received(Map<Identifier, FarmDefinition> files) {
        current = build(files);
        RECEIVED.incrementAndGet();
    }

    /** Back to what the mod itself has, until the next data is read or sent. */
    public static void reset() {
        current = null;
    }

    private static final class Listener extends SimpleJsonResourceReloadListener<FarmDefinition> {
        Listener() {
            super(FarmDefinition.CODEC, FileToIdConverter.json(DIRECTORY));
        }

        @Override
        protected void apply(Map<Identifier, FarmDefinition> files, ResourceManager manager, ProfilerFiller profiler) {
            reloaded(files);
        }
    }

    /** Sends a player every file in force and what the settings turned off at the Farm Assembler. */
    public static void sendTo(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, FarmDataPayload.TYPE)) {
            ServerPlayNetworking.send(player, new FarmDataPayload(files(), List.copyOf(TurnedOff.ids())));
        }
    }

    /** The server sent this: its files and what it turned off at the Farm Assembler. */
    public static void received(FarmDataPayload payload) {
        received(payload.files());
        TurnedOff.set(payload.off());
    }

    public static void init() {
        ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(Nexium.id("farms"), new Listener());
        ServerLifecycleEvents.SERVER_STARTING.register(TurnedOff::fromConfig);
        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> sendTo(player));
        // A change in the settings counts within a second, and every player is told
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 == 0) TurnedOff.fromConfig(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            reset();
            TurnedOff.set(List.of());
        });
    }

    private FarmData() {}
}
