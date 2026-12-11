package net.nexium.essentials.farm;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * What each farm can make, as its Outputs menu lists it: one entry for each kind of item (or a group of them: every wool, every fish, the
 * gear a mob wore). A farm's picks are a bit mask over its entries.
 * <ul>
 *   <li>The Generator and the Tree Farm make exactly what is picked (the Generator starts on cobblestone, the Tree Farm on oak), every
 *       cycle, and each pick costs its own power ({@link Entry#weight()} times the base cost).</li>
 *   <li>The other farms with more than one product (the Piglin Barter Farm is not one) make what they always made and keep only what is
 *       picked, everything by default. Their power use does not change.</li>
 * </ul>
 */
public final class FarmOutputs {
    /** The most entries a farm may list: the picks travel in one menu data slot, which is 16 bits. */
    public static final int MAX_ENTRIES = 15;

    /**
     * One thing a farm can make.
     *
     * @param id      what it is called in the lang file when it is a group, and what a test calls it
     * @param icon    the item that stands for it in the menu
     * @param count   how many a cycle makes (0 when the loot decides)
     * @param weight  how many picks of power it costs on a farm that makes what is picked (obsidian: 2)
     * @param gear    the worn gear of the mobs: matched by where it came from, not by what it is
     * @param matches whether a drop belongs to this entry
     * @param named   whether the lang file names it (a group); otherwise it is called what its item is called
     */
    public record Entry(String id, Item icon, int count, int weight, boolean gear, Predicate<ItemStack> matches, boolean named) {
        /** What the menu calls it. */
        public Component name() {
            return named ? Component.translatable("farm.output." + id) : icon.getDefaultInstance().getHoverName();
        }
    }

    private static final Map<FarmKind, List<Entry>> ENTRIES = new EnumMap<>(FarmKind.class);

    /** The entries of this kind, in the order the menu shows them (empty for a farm that makes one thing, and for the Piglin Barter Farm). */
    public static synchronized List<Entry> of(FarmKind kind) {
        return ENTRIES.computeIfAbsent(kind, FarmOutputs::build);
    }

    /** The picks a new farm of this kind starts with: cobblestone for the Generator, oak for the Tree Farm, and everything for the rest. */
    public static int defaultPicked(FarmKind kind) {
        return kind.byPick() ? 1 : all(kind);
    }

    /** Every entry picked, as a mask. */
    public static int all(FarmKind kind) {
        return (1 << of(kind).size()) - 1;
    }

    /** How many picks of power these picks cost: each entry's weight added up (a farm that keeps what it makes always costs 1). */
    public static int weight(FarmKind kind, int picked) {
        if (!kind.byPick()) return 1;
        int sum = 0;
        List<Entry> entries = of(kind);
        for (int i = 0; i < entries.size(); i++) if ((picked >> i & 1) != 0) sum += entries.get(i).weight();
        return sum;
    }

    /** Which entry this drop belongs to, or -1 when none of them (a drop the lists don't know, from a data pack's loot table, say). */
    public static int entryOf(FarmKind kind, ItemStack stack) {
        List<Entry> entries = of(kind);
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (!e.gear() && e.matches().test(stack)) return i;
        }
        return -1;
    }

    /** The place of the worn gear entry, or -1 when the kind has none. */
    public static int gearIndex(FarmKind kind) {
        List<Entry> entries = of(kind);
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).gear()) return i;
        return -1;
    }

    // ---------------------------------------------------------------- the lists

    private static List<Entry> build(FarmKind kind) {
        List<Entry> list = switch (kind) {
            case GENERATOR -> List.of(made(Items.COBBLESTONE, 8), made(Items.STONE, 8), made(Items.GRAVEL, 8), made(Items.SAND, 8),
                    made(Items.CLAY, 4), made(Items.BASALT, 2), new Entry("obsidian", Items.OBSIDIAN, 1, 2, false, s -> s.is(Items.OBSIDIAN), false),
                    made(Items.DIRT, 8));
            case TREE -> List.of(made(Items.OAK_LOG, FarmKind.LOGS_PER_CYCLE), made(Items.SPRUCE_LOG, FarmKind.LOGS_PER_CYCLE),
                    made(Items.BIRCH_LOG, FarmKind.LOGS_PER_CYCLE), made(Items.JUNGLE_LOG, FarmKind.LOGS_PER_CYCLE),
                    made(Items.ACACIA_LOG, FarmKind.LOGS_PER_CYCLE), made(Items.DARK_OAK_LOG, FarmKind.LOGS_PER_CYCLE),
                    made(Items.MANGROVE_LOG, FarmKind.LOGS_PER_CYCLE), made(Items.CHERRY_LOG, FarmKind.LOGS_PER_CYCLE),
                    made(Items.PALE_OAK_LOG, FarmKind.LOGS_PER_CYCLE), made(Items.POPLAR_LOG, FarmKind.LOGS_PER_CYCLE),
                    made(Items.CRIMSON_STEM, FarmKind.LOGS_PER_CYCLE), made(Items.WARPED_STEM, FarmKind.LOGS_PER_CYCLE),
                    new Entry("chorus", Items.CHORUS_FRUIT, FarmKind.CHORUS_FRUIT, 1, false,
                            s -> s.is(Items.CHORUS_FRUIT) || s.is(Items.CHORUS_FLOWER), false));
            case ZOMBIFIED_PIGLIN -> List.of(item(Items.GOLD_NUGGET), item(Items.GOLD_INGOT));
            case WITHER_SKELETON -> List.of(item(Items.COAL), item(Items.BONE), item(Items.WITHER_SKELETON_SKULL));
            case WITCH -> List.of(item(Items.GLOWSTONE_DUST), item(Items.SUGAR), item(Items.SPIDER_EYE), item(Items.GLASS_BOTTLE),
                    item(Items.GUNPOWDER), item(Items.STICK), item(Items.REDSTONE));
            case MONSTER -> List.of(item(Items.ROTTEN_FLESH), item(Items.BONE), item(Items.ARROW), item(Items.STRING), item(Items.SPIDER_EYE),
                    item(Items.GUNPOWDER), item(Items.IRON_INGOT), item(Items.CARROT), item(Items.POTATO), item(Items.EMERALD),
                    item(Items.TOTEM_OF_UNDYING), gear());
            case NETHER_MOB -> List.of(item(Items.BLAZE_ROD), item(Items.GHAST_TEAR), item(Items.GUNPOWDER), item(Items.MAGMA_CREAM));
            case OCEAN -> List.of(item(Items.PRISMARINE_SHARD), item(Items.PRISMARINE_CRYSTALS),
                    group("fish", Items.COD, s -> s.is(ItemTags.FISHES)), item(Items.ROTTEN_FLESH), item(Items.COPPER_INGOT),
                    item(Items.BONE_MEAL), gear());
            case LIVESTOCK -> List.of(item(Items.LEATHER), item(Items.BEEF), item(Items.MUTTON), group("wool", Items.WOOL.white(), s -> s.is(ItemTags.WOOL)),
                    item(Items.FEATHER), item(Items.CHICKEN), item(Items.EGG), item(Items.PORKCHOP), item(Items.RABBIT_HIDE), item(Items.RABBIT),
                    item(Items.RABBIT_FOOT));
            case CROP -> List.of(item(Items.WHEAT), item(Items.WHEAT_SEEDS), item(Items.CARROT), item(Items.POTATO), item(Items.BEETROOT),
                    item(Items.BEETROOT_SEEDS));
            case GOURD -> List.of(item(Items.MELON_SLICE), item(Items.PUMPKIN), item(Items.CACTUS), item(Items.KELP));
            case BEE -> List.of(item(Items.HONEYCOMB), item(Items.HONEY_BOTTLE));
            case MOSS -> List.of(item(Items.MOSS_BLOCK), item(Items.MOSS_CARPET), item(Items.PALE_MOSS_BLOCK), item(Items.PALE_MOSS_CARPET),
                    item(Items.PALE_HANGING_MOSS), item(Items.RESIN_CLUMP),
                    new Entry("azalea", Items.AZALEA, 0, 1, false, s -> s.is(Items.AZALEA) || s.is(Items.FLOWERING_AZALEA), false));
            case FROGLIGHT -> List.of(item(Items.OCHRE_FROGLIGHT), item(Items.VERDANT_FROGLIGHT), item(Items.PEARLESCENT_FROGLIGHT));
            case GEM -> List.of(made(Items.DIAMOND, FarmKind.DIAMONDS_PER_CYCLE), made(Items.EMERALD, FarmKind.EMERALDS_PER_CYCLE));
            default -> List.of();
        };
        if (list.size() > MAX_ENTRIES) throw new IllegalStateException(kind + " lists " + list.size() + " outputs, at most " + MAX_ENTRIES);
        return list;
    }

    /** An entry for one item, called what the item is called; {@code count} is how many a cycle makes. */
    private static Entry made(Item item, int count) {
        return new Entry(BuiltInRegistries.ITEM.getKey(item).getPath(), item, count, 1, false, s -> s.is(item), false);
    }

    /** An entry for one item the loot decides about. */
    private static Entry item(Item item) {
        return made(item, 0);
    }

    /** An entry for a group of items, named in the lang file as {@code farm.output.<id>}. */
    private static Entry group(String id, Item icon, Predicate<ItemStack> matches) {
        return new Entry(id, icon, 0, 1, false, matches, true);
    }

    /** What the mobs wore and held, which they drop worn out and fully enchanted. */
    private static Entry gear() {
        return new Entry("gear", Items.IRON_CHESTPLATE, 0, 1, true, s -> false, true);
    }

    /** The entry of this kind with this id, or null (for the tests). */
    public static @Nullable Entry byId(FarmKind kind, String id) {
        for (Entry e : of(kind)) if (e.id().equals(id)) return e;
        return null;
    }

    private FarmOutputs() {}
}
