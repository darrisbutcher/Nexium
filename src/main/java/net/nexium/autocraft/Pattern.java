package net.nexium.autocraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What an encoded pattern teaches an Autocrafter. A <b>crafting</b> pattern keeps the nine slots of a crafting grid ({@code inputs},
 * empty where the grid is) and the recipe's result; the Autocrafter crafts it itself. A <b>processing</b> pattern keeps what goes
 * into a machine next to the Autocrafter and what comes out of it, and the Autocrafter pushes the inputs in and waits for the outputs
 * to arrive on the network.
 */
public record Pattern(boolean processing, List<ItemStack> inputs, List<ItemStack> outputs, List<String> tags) {
    public static final Codec<Pattern> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.fieldOf("processing").forGetter(Pattern::processing),
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("inputs").forGetter(Pattern::inputs),
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("outputs").forGetter(Pattern::outputs),
            Codec.STRING.listOf().optionalFieldOf("tags", List.of()).forGetter(Pattern::tags)
    ).apply(i, Pattern::new));

    /** Most members of one tag tried, and most combinations of members tried, when a pattern's tags are resolved to items. */
    private static final int MAX_MEMBERS = 8, MAX_COMBINATIONS = 64;

    /**
     * @param tags per input, the id of an item tag it stands for ("" for the item itself): the Autocrafter then uses whichever member of
     *             the tag the network has most of. Shorter than {@code inputs} (an older pattern) means no tags.
     */
    public Pattern {
        List<String> fixed = new ArrayList<>(inputs.size());
        for (int n = 0; n < inputs.size(); n++) fixed.add(n < tags.size() ? tags.get(n) : "");
        tags = List.copyOf(fixed);
    }

    public Pattern(boolean processing, List<ItemStack> inputs, List<ItemStack> outputs) {
        this(processing, inputs, outputs, List.of());
    }

    /** A number for a tag id that fits in the 16 bits a menu syncs (1 to 16384, never 0), so the screen can tell which tag an input stands for. */
    public static int tagKey(String tagId) {
        return tagId.isEmpty() ? 0 : (tagId.hashCode() & 0x3FFF) + 1;
    }

    /**
     * Two patterns are the same when they say the same thing. A record would compare its stacks by identity, so a pattern that went over
     * the wire and came back (a Crafting Terminal taking one out of the network) would never equal the one that was stored.
     */
    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof Pattern p) || processing != p.processing || !tags.equals(p.tags)) return false;
        return sameStacks(inputs, p.inputs) && sameStacks(outputs, p.outputs);
    }

    @Override
    public int hashCode() {
        int h = Boolean.hashCode(processing) * 31 + tags.hashCode();
        for (ItemStack stack : inputs) h = h * 31 + ItemStack.hashItemAndComponents(stack) * 31 + stack.getCount();
        h = h * 31 + 17;
        for (ItemStack stack : outputs) h = h * 31 + ItemStack.hashItemAndComponents(stack) * 31 + stack.getCount();
        return h;
    }

    private static boolean sameStacks(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (!ItemStack.matches(a.get(i), b.get(i))) return false;
        return true;
    }

    public boolean hasTags() {
        for (String tag : tags) if (!tag.isEmpty()) return true;
        return false;
    }

    /** The members of an item tag (empty if it does not exist). */
    public static List<Item> members(String tagId) {
        Identifier id = Identifier.tryParse(tagId);
        if (id == null) return List.of();
        return BuiltInRegistries.ITEM.get(TagKey.create(Registries.ITEM, id))
                .map(set -> set.stream().map(Holder::value).toList()).orElse(List.of());
    }

    /**
     * This pattern with its tags turned into items, best first: for each tag the members the network has most of come first (one member
     * per tag in a craft, so every slot of a tag takes the same wood). A pattern without tags is its own only candidate.
     */
    public List<Pattern> candidates(Map<ItemVariant, Long> stock) {
        if (!hasTags()) return List.of(this);
        List<String> distinct = new ArrayList<>();
        for (String tag : tags) if (!tag.isEmpty() && !distinct.contains(tag)) distinct.add(tag);
        List<List<Item>> options = new ArrayList<>();
        for (String tag : distinct) {
            List<Item> members = new ArrayList<>(members(tag));
            members.removeIf(item -> item == Items.AIR);
            if (members.isEmpty()) return List.of(); // a tag with nothing in it: the pattern cannot be made
            members.sort(Comparator.comparingLong((Item item) -> -stock.getOrDefault(ItemVariant.of(item), 0L)));
            options.add(members.size() > MAX_MEMBERS ? members.subList(0, MAX_MEMBERS) : members);
        }
        List<Pattern> out = new ArrayList<>();
        int[] at = new int[distinct.size()];
        while (out.size() < MAX_COMBINATIONS) {
            List<ItemStack> resolved = new ArrayList<>(inputs.size());
            for (int n = 0; n < inputs.size(); n++) {
                int k = tags.get(n).isEmpty() ? -1 : distinct.indexOf(tags.get(n));
                resolved.add(k < 0 ? inputs.get(n).copy() : new ItemStack(options.get(k).get(at[k]), Math.max(1, inputs.get(n).getCount())));
            }
            out.add(new Pattern(processing, resolved, outputs, List.of()));
            int d = at.length - 1;
            while (d >= 0 && ++at[d] >= options.get(d).size()) at[d--] = 0;
            if (d < 0) break;
        }
        return out;
    }

    /** The candidate (see {@link #candidates}) the network can supply {@code crafts} runs of right now, else the best one. */
    public Pattern pick(Map<ItemVariant, Long> stock, long crafts) {
        List<Pattern> all = candidates(stock);
        if (all.isEmpty()) return this;
        for (Pattern candidate : all) {
            boolean enough = true;
            for (var need : candidate.needs().entrySet()) {
                if (stock.getOrDefault(need.getKey(), 0L) < need.getValue() * crafts) { enough = false; break; }
            }
            if (enough) return candidate;
        }
        return all.getFirst();
    }

    /** What one craft uses, each kind added up (an empty slot uses nothing). */
    public Map<ItemVariant, Long> needs() {
        return merge(inputs);
    }

    /** What one craft makes, each kind added up. */
    public Map<ItemVariant, Long> yields() {
        return merge(outputs);
    }

    public long yieldOf(ItemVariant variant) {
        return yields().getOrDefault(variant, 0L);
    }

    /** The first output: what the pattern is for (a crafting pattern has just one). */
    public ItemStack primary() {
        for (ItemStack stack : outputs) if (!stack.isEmpty()) return stack;
        return ItemStack.EMPTY;
    }

    public boolean valid() {
        return !primary().isEmpty() && inputs.stream().anyMatch(s -> !s.isEmpty()) && (processing || inputs.size() == 9);
    }

    private static Map<ItemVariant, Long> merge(List<ItemStack> stacks) {
        Map<ItemVariant, Long> out = new LinkedHashMap<>();
        for (ItemStack stack : stacks) if (!stack.isEmpty()) out.merge(ItemVariant.of(stack), (long) stack.getCount(), Long::sum);
        return out;
    }

    /** A copy of each stack, so a pattern never shares stacks with the slots it was encoded from. */
    public static List<ItemStack> copies(List<ItemStack> stacks) {
        List<ItemStack> out = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) out.add(stack.copy());
        return out;
    }
}
