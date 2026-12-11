package net.nexium.essentials.farm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;
import net.nexium.essentials.assembler.AssemblyTarget;
import net.nexium.essentials.assembler.Requirement;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * What a {@code data/<namespace>/nexium_farms/<name>.json} file says: what a farm costs at the Farm Assembler (its {@code parts} and its
 * {@code filler}, the block the farm is built from), and, for a farm the data pack adds, what it makes.
 * <ul>
 *   <li>A file named after one of Nexium's own farms ({@code nexium:shulker_farm}) only changes what that farm costs.</li>
 *   <li>Any other file adds a farm: it needs a {@code loot_table}, which is rolled once every {@code cycle_ticks}, for
 *       {@code energy_per_tick} Nexus Energy a tick (before the machine energy multiplier). Its {@code name} and {@code description}
 *       are text components. It is one block, the Custom Farm, that carries which farm it is.</li>
 * </ul>
 */
public record FarmDefinition(Optional<Component> name, Optional<Component> description, Optional<ResourceKey<LootTable>> lootTable,
                             int cycleTicks, int energyPerTick, List<FarmPart> parts, FarmPart filler) {
    public static final int DEFAULT_CYCLE_TICKS = 600, DEFAULT_ENERGY_PER_TICK = 20;
    /** The same limit as the config's farm ticks. */
    public static final int MAX_CYCLE_TICKS = 1_000_000, MAX_ENERGY_PER_TICK = 1_000_000;

    public static final Codec<FarmDefinition> CODEC = RecordCodecBuilder.<FarmDefinition>create(i -> i.group(
            ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(FarmDefinition::name),
            ComponentSerialization.CODEC.optionalFieldOf("description").forGetter(FarmDefinition::description),
            LootTable.KEY_CODEC.optionalFieldOf("loot_table").forGetter(FarmDefinition::lootTable),
            Codec.intRange(1, MAX_CYCLE_TICKS).optionalFieldOf("cycle_ticks", DEFAULT_CYCLE_TICKS).forGetter(FarmDefinition::cycleTicks),
            Codec.intRange(1, MAX_ENERGY_PER_TICK).optionalFieldOf("energy_per_tick", DEFAULT_ENERGY_PER_TICK).forGetter(FarmDefinition::energyPerTick),
            FarmPart.CODEC.listOf().optionalFieldOf("parts", List.of()).forGetter(FarmDefinition::parts),
            FarmPart.CODEC.fieldOf("filler").forGetter(FarmDefinition::filler)
    ).apply(i, FarmDefinition::new)).validate(FarmDefinition::check);

    private static DataResult<FarmDefinition> check(FarmDefinition definition) {
        // The Assembler's screen has one row for each line, and the filler is one of them
        if (definition.parts.size() + 1 > AssemblyTarget.MAX_REQUIREMENTS) {
            return DataResult.error(() -> "a farm has at most " + (AssemblyTarget.MAX_REQUIREMENTS - 1) + " parts besides its filler");
        }
        return DataResult.success(definition);
    }

    /** Whether this file adds a farm (it says what the farm makes), rather than changing what one of Nexium's costs. */
    public boolean addsFarm() {
        return lootTable.isPresent();
    }

    /** What the Assembler asks for, in the order the screen lists it, the filler last; or why this game can't make it. */
    public DataResult<List<Requirement>> requirements() {
        List<Requirement> lines = new ArrayList<>();
        for (FarmPart part : parts) {
            DataResult<Requirement> line = part.requirement();
            if (line.error().isPresent()) return DataResult.error(() -> line.error().orElseThrow().message());
            lines.add(line.result().orElseThrow());
        }
        DataResult<Requirement> last = filler.requirement();
        if (last.error().isPresent()) return DataResult.error(() -> last.error().orElseThrow().message());
        lines.add(last.result().orElseThrow());
        return DataResult.success(List.copyOf(lines));
    }

    /** The farm's name: what the file says, or the file's name made readable ({@code ruby_farm} is Ruby Farm). */
    public Component displayName(Identifier id) {
        return name.orElseGet(() -> Component.literal(readable(id.getPath())));
    }

    /** One line on what it makes: what the file says, or a general line. */
    public Component makes() {
        return description.orElseGet(() -> Component.translatable("tooltip.nexium." + FarmKind.CUSTOM.lang("makes")));
    }

    private static String readable(String path) {
        String file = path.substring(path.lastIndexOf('/') + 1);
        StringBuilder out = new StringBuilder();
        for (String word : file.split("_")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return out.toString();
    }
}
