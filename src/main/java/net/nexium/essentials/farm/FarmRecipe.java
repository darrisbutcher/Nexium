package net.nexium.essentials.farm;

import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nexium.essentials.hostile.HostileMobSwitch;
import net.nexium.essentials.ironfarm.IronFarmRecipe;
import net.nexium.essentials.registry.ModTags;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * What each {@link FarmKind} costs at the Farm Assembler: exact amounts of a few materials (mobs count as a spawn egg
 * or a Captured Mob) and an amount of one filler block. The filler is what the double chest the farm used to be built
 * from held besides the parts: full stacks in its 54 slots, less one slot per Captured Mob or bed and one stack's worth
 * of slots for each other part.
 */
public final class FarmRecipe {
    /** One material: its lang key suffix, how many, what counts, and the item the Assembler shows for it. */
    public record Part(String key, int needed, Predicate<ItemStack> matches, Item icon, boolean mob) {
        public Component displayName() {
            return Component.translatable("message.nexium.farm_part." + key);
        }
    }

    private final FarmKind kind;
    private final List<Part> parts;
    private final Part filler;

    private FarmRecipe(FarmKind kind, Part filler, Part... parts) {
        this.kind = kind;
        this.filler = filler;
        this.parts = List.of(parts);
    }

    private static Part item(String key, int needed, Item item) {
        return new Part(key, needed, s -> s.is(item), item, false);
    }

    private static Part mob(String key, int needed, EntityType<?> type, Item egg) {
        return new Part(key, needed, s -> IronFarmRecipe.mobOf(s) == type, egg, true);
    }

    private static Part filler(String key, int stacks, Predicate<ItemStack> matches, Item icon) {
        return new Part(key, stacks * 64, matches, icon, false);
    }

    private static final net.minecraft.tags.TagKey<Item> SMALL_FLOWERS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.Identifier.withDefaultNamespace("small_flowers"));

    /** Every glass block, plain, tinted or stained. */
    private static final net.minecraft.tags.TagKey<Item> GLASS_BLOCKS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "glass_blocks"));

    private static final Map<FarmKind, FarmRecipe> RECIPES = new EnumMap<>(FarmKind.class);

    /** A filler asked by item count rather than whole stacks. */
    private static Part fillerOf(String key, int amount, Predicate<ItemStack> matches, Item icon) {
        return new Part(key, amount, matches, icon, false);
    }

    static {
        RECIPES.put(FarmKind.VILLAGER_BREEDER, new FarmRecipe(FarmKind.VILLAGER_BREEDER,
                filler("planks", 4, s -> s.is(ItemTags.PLANKS), Items.OAK_PLANKS),
                new Part("villagers", 2, s -> IronFarmRecipe.partOf(s) == IronFarmRecipe.Part.VILLAGERS, Items.VILLAGER_SPAWN_EGG, true),
                new Part("beds", 4, s -> s.is(ModTags.IRON_FARM_BEDS), Items.BED.red(), false),
                item("composters", 2, Items.COMPOSTER),
                item("hay_bales", 8, Items.HAY_BLOCK)));
        RECIPES.put(FarmKind.PIGLIN_BARTER, new FarmRecipe(FarmKind.PIGLIN_BARTER,
                filler("netherrack", 4, s -> s.is(Items.NETHERRACK), Items.NETHERRACK),
                mob("piglins", 2, EntityTypes.PIGLIN, Items.PIGLIN_SPAWN_EGG),
                item("gold_ingots", 9, Items.GOLD_INGOT),
                new Part("planks", 16, s -> s.is(ItemTags.PLANKS), Items.OAK_PLANKS, false)));
        RECIPES.put(FarmKind.ZOMBIFIED_PIGLIN, new FarmRecipe(FarmKind.ZOMBIFIED_PIGLIN,
                filler("netherrack", 4, s -> s.is(Items.NETHERRACK), Items.NETHERRACK),
                mob("zombified_piglins", 4, EntityTypes.ZOMBIFIED_PIGLIN, Items.ZOMBIFIED_PIGLIN_SPAWN_EGG),
                item("magma_blocks", 8, Items.MAGMA_BLOCK),
                item("gold_ingots", 9, Items.GOLD_INGOT)));
        RECIPES.put(FarmKind.WITHER_SKELETON, new FarmRecipe(FarmKind.WITHER_SKELETON,
                filler("netherrack", 4, s -> s.is(Items.NETHERRACK), Items.NETHERRACK),
                mob("wither_skeletons", 4, EntityTypes.WITHER_SKELETON, Items.WITHER_SKELETON_SPAWN_EGG),
                item("soul_sand", 8, Items.SOUL_SAND),
                item("coal_blocks", 4, Items.COAL_BLOCK),
                item("magma_blocks", 4, Items.MAGMA_BLOCK)));
        RECIPES.put(FarmKind.SHULKER, new FarmRecipe(FarmKind.SHULKER,
                filler("end_stone_bricks", 4, s -> s.is(Items.END_STONE_BRICKS), Items.END_STONE_BRICKS),
                mob("shulkers", 4, EntityTypes.SHULKER, Items.SHULKER_SPAWN_EGG),
                item("ender_pearls", 8, Items.ENDER_PEARL)));
        RECIPES.put(FarmKind.WITCH, new FarmRecipe(FarmKind.WITCH,
                filler("mossy_cobblestone", 4, s -> s.is(Items.MOSSY_COBBLESTONE), Items.MOSSY_COBBLESTONE),
                mob("witches", 2, EntityTypes.WITCH, Items.WITCH_SPAWN_EGG)));
        RECIPES.put(FarmKind.SUGAR_CANE, new FarmRecipe(FarmKind.SUGAR_CANE,
                filler("sand", 4, s -> s.is(Items.SAND), Items.SAND),
                item("sugar_cane", 32, Items.SUGAR_CANE),
                item("water_buckets", 4, Items.WATER_BUCKET)));
        RECIPES.put(FarmKind.BAMBOO, new FarmRecipe(FarmKind.BAMBOO,
                filler("dirt", 4, s -> s.is(Items.DIRT), Items.DIRT),
                item("bamboo", 32, Items.BAMBOO),
                item("water_buckets", 4, Items.WATER_BUCKET)));
        RECIPES.put(FarmKind.NETHER_WART, new FarmRecipe(FarmKind.NETHER_WART,
                filler("netherrack", 4, s -> s.is(Items.NETHERRACK), Items.NETHERRACK),
                item("nether_wart", 32, Items.NETHER_WART),
                item("soul_sand", 16, Items.SOUL_SAND),
                item("lava_buckets", 4, Items.LAVA_BUCKET),
                item("magma_blocks", 8, Items.MAGMA_BLOCK)));
        RECIPES.put(FarmKind.MONSTER, new FarmRecipe(FarmKind.MONSTER,
                filler("cobblestone", 4, s -> s.is(Items.COBBLESTONE), Items.COBBLESTONE),
                new Part("hostile_mobs", 2, HostileMobSwitch::isHostileMob, Items.ZOMBIE_SPAWN_EGG, true)));
        RECIPES.put(FarmKind.NETHER_MOB, new FarmRecipe(FarmKind.NETHER_MOB,
                filler("netherrack", 4, s -> s.is(Items.NETHERRACK), Items.NETHERRACK),
                mob("blazes", 2, EntityTypes.BLAZE, Items.BLAZE_SPAWN_EGG),
                mob("magma_cubes", 1, EntityTypes.MAGMA_CUBE, Items.MAGMA_CUBE_SPAWN_EGG),
                item("lava_buckets", 4, Items.LAVA_BUCKET),
                item("magma_blocks", 8, Items.MAGMA_BLOCK)));
        RECIPES.put(FarmKind.OCEAN, new FarmRecipe(FarmKind.OCEAN,
                filler("sand", 4, s -> s.is(Items.SAND), Items.SAND),
                mob("guardians", 1, EntityTypes.GUARDIAN, Items.GUARDIAN_SPAWN_EGG),
                mob("drowned", 1, EntityTypes.DROWNED, Items.DROWNED_SPAWN_EGG),
                mob("cods", 1, EntityTypes.COD, Items.COD_SPAWN_EGG),
                item("water_buckets", 4, Items.WATER_BUCKET)));
        RECIPES.put(FarmKind.SLIME, new FarmRecipe(FarmKind.SLIME,
                filler("mud", 4, s -> s.is(Items.MUD), Items.MUD),
                mob("slimes", 2, EntityTypes.SLIME, Items.SLIME_SPAWN_EGG)));
        RECIPES.put(FarmKind.LIVESTOCK, new FarmRecipe(FarmKind.LIVESTOCK,
                filler("dirt", 4, s -> s.is(Items.DIRT), Items.DIRT),
                mob("cows", 1, EntityTypes.COW, Items.COW_SPAWN_EGG),
                mob("pigs", 1, EntityTypes.PIG, Items.PIG_SPAWN_EGG),
                mob("sheep", 1, EntityTypes.SHEEP, Items.SHEEP_SPAWN_EGG),
                mob("chickens", 1, EntityTypes.CHICKEN, Items.CHICKEN_SPAWN_EGG),
                item("hay_bales", 16, Items.HAY_BLOCK)));
        RECIPES.put(FarmKind.CROP, new FarmRecipe(FarmKind.CROP,
                fillerOf("dirt", 288, s -> s.is(Items.DIRT), Items.DIRT),
                item("wheat", 16, Items.WHEAT),
                item("carrots", 16, Items.CARROT),
                item("potatoes", 16, Items.POTATO),
                item("beetroots", 16, Items.BEETROOT),
                item("water_buckets", 2, Items.WATER_BUCKET)));
        RECIPES.put(FarmKind.GOURD, new FarmRecipe(FarmKind.GOURD,
                fillerOf("sand", 288, s -> s.is(Items.SAND), Items.SAND),
                item("melons", 8, Items.MELON),
                item("pumpkins", 8, Items.PUMPKIN),
                item("cactus", 8, Items.CACTUS),
                item("kelp", 8, Items.KELP),
                item("water_buckets", 2, Items.WATER_BUCKET)));
        RECIPES.put(FarmKind.GENERATOR, new FarmRecipe(FarmKind.GENERATOR,
                filler("cobblestone", 9, s -> s.is(Items.COBBLESTONE), Items.COBBLESTONE),
                item("lava_buckets", 4, Items.LAVA_BUCKET),
                item("water_buckets", 4, Items.WATER_BUCKET),
                item("hoppers", 8, Items.HOPPER)));
        RECIPES.put(FarmKind.BEE, new FarmRecipe(FarmKind.BEE,
                fillerOf("planks", 288, s -> s.is(ItemTags.PLANKS), Items.OAK_PLANKS),
                mob("bees", 2, EntityTypes.BEE, Items.BEE_SPAWN_EGG),
                item("beehives", 2, Items.BEEHIVE),
                item("campfires", 2, Items.CAMPFIRE),
                new Part("flowers", 8, s -> s.is(SMALL_FLOWERS), Items.POPPY, false),
                item("glass_bottles", 4, Items.GLASS_BOTTLE)));
        RECIPES.put(FarmKind.MOSS, new FarmRecipe(FarmKind.MOSS,
                fillerOf("clay", 288, s -> s.is(Items.CLAY), Items.CLAY),
                item("moss_blocks", 16, Items.MOSS_BLOCK),
                item("azaleas", 4, Items.AZALEA),
                item("water_buckets", 2, Items.WATER_BUCKET),
                item("bone_blocks", 4, Items.BONE_BLOCK)));
        RECIPES.put(FarmKind.TREE, new FarmRecipe(FarmKind.TREE,
                filler("logs", 9, s -> s.is(ItemTags.LOGS), Items.OAK_LOG)));
        RECIPES.put(FarmKind.GEM, new FarmRecipe(FarmKind.GEM,
                filler("deepslate", 9, s -> s.is(Items.DEEPSLATE), Items.DEEPSLATE),
                item("diamond_blocks", 9, Items.DIAMOND_BLOCK),
                item("emerald_blocks", 9, Items.EMERALD_BLOCK),
                item("nexium_ingots", 8, net.nexium.registry.ModItems.NEXIUM_INGOT)));
        RECIPES.put(FarmKind.FROGLIGHT, new FarmRecipe(FarmKind.FROGLIGHT,
                filler("glass", 9, s -> s.is(GLASS_BLOCKS), Items.GLASS),
                mob("frogs", 9, EntityTypes.FROG, Items.FROG_SPAWN_EGG),
                mob("slimes", 9, EntityTypes.SLIME, Items.SLIME_SPAWN_EGG)));
    }

    public static FarmRecipe of(FarmKind kind) {
        return RECIPES.get(kind);
    }

    public FarmKind kind() { return kind; }

    /** The materials, without the filler. */
    public List<Part> parts() { return parts; }

    /** The filler block and how much of it. */
    public Part filler() { return filler; }
}
