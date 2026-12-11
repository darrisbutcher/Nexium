package net.nexium.essentials.farm;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nexium.essentials.config.NexusConfig;

import java.util.Locale;

/**
 * The one-block farms besides the Iron Farm. Each is made at the Farm Assembler from its recipe
 * ({@link FarmData}), is placed anywhere, and every {@link #cycleTicks()} makes what its kind makes into 27
 * output slots that hoppers can only take from below. A farm with an {@link Input} also has an input slot.
 */
public enum FarmKind {
    /** One baby villager (a Captured Mob) per cycle. */
    VILLAGER_BREEDER("villager_breeder", Input.NONE, 1),
    /** The vanilla piglin barter loot, once a cycle. */
    PIGLIN_BARTER("piglin_barter", Input.NONE, 2),
    /** Gold nuggets and the rare gold ingot, as if killed with Looting V. */
    ZOMBIFIED_PIGLIN("zombified_piglin_farm", Input.NONE, 2),
    /** Coal, bones and the rare skull. */
    WITHER_SKELETON("wither_skeleton_farm", Input.NONE, 3),
    /** Shulker shells. */
    SHULKER("shulker_farm", Input.NONE, 1),
    /** What a witch drops when a player kills her: glowstone dust, sugar, spider eyes, glass bottles, gunpowder, sticks, redstone. */
    WITCH("witch_farm", Input.NONE, 7),
    /** Sugar cane. */
    SUGAR_CANE("sugar_cane_farm", Input.NONE, 1),
    /** Bamboo. */
    BAMBOO("bamboo_farm", Input.NONE, 1),
    /** Nether wart. */
    NETHER_WART("nether_wart_farm", Input.NONE, 1),
    /** The loot of a zombie, skeleton, spider and creeper, and of the raiders (pillager, vindicator, evoker), all mixed. */
    MONSTER("monster_farm", Input.NONE, 12),
    /** The loot of a blaze, a ghast and a magma cube. */
    NETHER_MOB("nether_mob_farm", Input.NONE, 8),
    /** The loot of a guardian, a drowned and a cod. */
    OCEAN("ocean_farm", Input.NONE, 8),
    /** Slime balls. */
    SLIME("slime_farm", Input.NONE, 1),
    /** The drops of a cow, a sheep, a chicken (and its egg), a pig and a rabbit. */
    LIVESTOCK("livestock_farm", Input.NONE, 11),
    /** Wheat, carrots, potatoes and beetroot with their seeds. */
    CROP("crop_farm", Input.NONE, 6),
    /** Melon slices, pumpkins, cactus and kelp, all every cycle. */
    GOURD("gourd_farm", Input.NONE, 4),
    /** Cobblestone, stone, gravel, sand, clay, basalt, obsidian and dirt: what its Outputs menu picks, each every cycle. */
    GENERATOR("generator_farm", Input.NONE, 1),
    /** Honeycomb and bottles of honey into the output. */
    BEE("bee_farm", Input.NONE, 2),
    /** Moss and pale moss (blocks, carpet), pale hanging moss, resin clumps and a little azalea. */
    MOSS("moss_farm", Input.NONE, 7),
    /** Five each of ochre, verdant and pearlescent froglights. */
    FROGLIGHT("froglight_farm", Input.NONE, 3),
    /** The logs of the trees its Outputs menu picks, and chorus fruit with the odd chorus flower. */
    TREE("tree_farm", Input.NONE, 2),
    /** A diamond and an emerald, slowly, for as much power as a Redstone Reactor makes. */
    GEM("gem_farm", Input.NONE, 2),
    /**
     * Any farm a data pack adds ({@link FarmDefinition}): one block for all of them, telling them apart by the farm it carries. It makes
     * what that farm's loot table rolls, at that farm's speed and power use.
     */
    CUSTOM("custom_farm", Input.NONE, 1);

    /** What the input slot takes: nothing, villagers' food, gold, livestock feed, or bone meal (needed, or only a speed-up). */
    public enum Input { NONE, FOOD, GOLD, FEED, BONE_MEAL, BONE_MEAL_BOOST }

    /** Bone meal lasts this many cycles. */
    public static final int CYCLES_PER_BONE_MEAL = 3;

    /** Bread, or this many carrots, potatoes or beetroot, feed one baby villager. */
    public static final int BREAD_PER_VILLAGER = 3, ROOTS_PER_VILLAGER = 12;

    private final String id;
    private final Input input;
    private final int slotsNeeded;

    FarmKind(String id, Input input, int slotsNeeded) {
        this.id = id;
        this.input = input;
        this.slotsNeeded = slotsNeeded;
    }

    /** The registry name of the block and item. */
    public String id() { return id; }

    public Input input() { return input; }

    public boolean hasInput() { return input != Input.NONE; }

    /**
     * The base Nexus Energy a tick the farm uses while it works: 20 for the farms that keep mobs, 10 for those that grow or make blocks,
     * and {@value #GEM_ENERGY} for the Gem Farm (1,500 a tick as shown with the default multiplier: what a Redstone Reactor with all nine rods makes).
     */
    public int baseEnergyPerTick() {
        return switch (this) {
            case SUGAR_CANE, BAMBOO, NETHER_WART, CROP, GOURD, GENERATOR, MOSS, TREE -> 10;
            case GEM -> GEM_ENERGY;
            default -> 20;
        };
    }

    /**
     * The base cost for these picks: the Generator and the Tree Farm pay the base cost for every pick (obsidian counts as two), the other
     * farms the base cost whatever they keep. With nothing picked they would not run, but the cost is still that of one pick.
     */
    public int baseEnergyPerTick(int picked) {
        return byPick() ? baseEnergyPerTick() * Math.max(1, FarmOutputs.weight(this, picked)) : baseEnergyPerTick();
    }

    /** Nexus Energy the farm uses each tick it works: the base cost times the machine energy multiplier (x5 by default). */
    public int energyPerTick() {
        return net.nexium.energy.MachineEnergy.scale(baseEnergyPerTick());
    }

    /** The same for these picks (see {@link #baseEnergyPerTick(int)}). */
    public int energyPerTick(int picked) {
        return net.nexium.energy.MachineEnergy.scale(baseEnergyPerTick(picked));
    }

    /** The same as a screen shows it: with the multiplier the server told this client. */
    public int shownEnergyPerTick() {
        return net.nexium.energy.MachineEnergy.shown(baseEnergyPerTick());
    }

    /** The same for these picks, as a screen shows it. */
    public int shownEnergyPerTick(int picked) {
        return net.nexium.energy.MachineEnergy.shown(baseEnergyPerTick(picked));
    }

    /** Empty output slots a cycle needs, so its drops always fit. */
    public int slotsNeeded() { return slotsNeeded; }

    public String lang(String suffix) {
        return "farm." + id + "." + suffix;
    }

    /** Ticks per cycle, from the config. */
    public int cycleTicks() {
        NexusConfig c = NexusConfig.get();
        return switch (this) {
            case VILLAGER_BREEDER -> c.villagerBreederTicks;
            case PIGLIN_BARTER -> c.piglinBarterTicks;
            case ZOMBIFIED_PIGLIN -> c.zombifiedPiglinTicks;
            case WITHER_SKELETON -> c.witherSkeletonTicks;
            case SHULKER -> c.shulkerFarmTicks;
            case WITCH -> c.witchFarmTicks;
            case SUGAR_CANE -> c.sugarCaneFarmTicks;
            case BAMBOO -> c.bambooFarmTicks;
            case NETHER_WART -> c.netherWartFarmTicks;
            case MONSTER -> c.monsterFarmTicks;
            case NETHER_MOB -> c.netherMobFarmTicks;
            case OCEAN -> c.oceanFarmTicks;
            case SLIME -> c.slimeFarmTicks;
            case LIVESTOCK -> c.livestockFarmTicks;
            case CROP -> c.cropFarmTicks;
            case GOURD -> c.gourdFarmTicks;
            case GENERATOR -> c.generatorFarmTicks;
            case BEE -> c.beeFarmTicks;
            case MOSS -> c.mossFarmTicks;
            case FROGLIGHT -> c.froglightFarmTicks;
            case TREE -> c.treeFarmTicks;
            case GEM -> c.gemFarmTicks;
            case CUSTOM -> FarmDefinition.DEFAULT_CYCLE_TICKS;
        };
    }

    /** Whether this stack goes in the input slot. */
    public boolean acceptsInput(ItemStack stack) {
        return switch (input) {
            case NONE -> false;
            case GOLD -> stack.is(Items.GOLD_INGOT);
            case FOOD -> foodCost(stack) > 0;
            case FEED -> feed(stack) != null;
            case BONE_MEAL, BONE_MEAL_BOOST -> stack.is(Items.BONE_MEAL);
        };
    }

    /** What the input slot shows faded when it is empty. */
    public Item inputIcon() {
        return switch (input) {
            case GOLD -> Items.GOLD_INGOT;
            case FEED -> Items.WHEAT;
            case BONE_MEAL, BONE_MEAL_BOOST -> Items.BONE_MEAL;
            default -> Items.BREAD;
        };
    }

    /** Whether a cycle can't run without its input (all but the Crop Farm's bone meal, which only speeds it up). */
    public boolean inputRequired() {
        return input != Input.NONE && input != Input.BONE_MEAL_BOOST;
    }

    /** How many of this food one baby villager takes, or 0 if it isn't food for villagers. */
    public static int foodCost(ItemStack stack) {
        if (stack.is(Items.BREAD)) return BREAD_PER_VILLAGER;
        if (stack.is(Items.CARROT) || stack.is(Items.POTATO) || stack.is(Items.BEETROOT)) return ROOTS_PER_VILLAGER;
        return 0;
    }

    /** The animals a feed item brings to the Livestock Farm, or null if it isn't livestock feed. */
    public static @org.jspecify.annotations.Nullable Feed feed(ItemStack stack) {
        if (stack.is(Items.WHEAT)) return Feed.WHEAT;
        if (stack.is(Items.WHEAT_SEEDS) || stack.is(Items.BEETROOT_SEEDS) || stack.is(Items.MELON_SEEDS) || stack.is(Items.PUMPKIN_SEEDS)) return Feed.SEEDS;
        if (stack.is(Items.CARROT)) return Feed.CARROT;
        if (stack.is(Items.POTATO) || stack.is(Items.BEETROOT)) return Feed.ROOT;
        return null;
    }

    /** What each feed brings: wheat, cows and sheep; seeds, chickens; carrots, pigs and rabbits; potatoes and beetroot, pigs. */
    public enum Feed { WHEAT, SEEDS, CARROT, ROOT }

    /** What one unit of input is worth to this kind: the amount of the item that one cycle uses. */
    public int inputPerCycle(ItemStack stack) {
        return switch (input) {
            case NONE -> 0;
            case GOLD, FEED -> 1;
            case FOOD -> foodCost(stack);
            case BONE_MEAL, BONE_MEAL_BOOST -> 1;
        };
    }

    /** What the farm can make, as its Outputs menu lists it (empty for a farm that makes one thing, and for the Piglin Barter Farm). */
    public java.util.List<FarmOutputs.Entry> outputs() {
        return FarmOutputs.of(this);
    }

    /** Whether the farm has an Outputs menu. */
    public boolean hasOutputs() {
        return !outputs().isEmpty();
    }

    /** The Generator and the Tree Farm make exactly what is picked, each pick at its own power cost; the others keep what is picked of what they make. */
    public boolean byPick() {
        return this == GENERATOR || this == TREE;
    }

    /** The picks a new farm starts with, as a mask: the first entry (cobblestone, oak) for the farms that make what is picked, every entry for the rest. */
    public int defaultPicked() {
        return FarmOutputs.defaultPicked(this);
    }

    /** Every entry picked, as a mask. */
    public int allPicked() {
        return FarmOutputs.all(this);
    }

    /** The Gem Farm's base energy a tick (see {@link #baseEnergyPerTick()}), and the diamonds and emeralds it makes each cycle. */
    public static final int GEM_ENERGY = 300, DIAMONDS_PER_CYCLE = 1, EMERALDS_PER_CYCLE = 1;

    /** Froglights of each colour (ochre, verdant, pearlescent) the Froglight Farm makes each cycle. */
    public static final int FROGLIGHTS_PER_COLOUR = 5;

    /** Logs a Tree Farm makes each cycle for each tree picked; chorus makes {@value #CHORUS_FRUIT} chorus fruit and, 5% of the time, a chorus flower. */
    public static final int LOGS_PER_CYCLE = 8, CHORUS_FRUIT = 4;
    public static final float CHORUS_FLOWER_CHANCE = 0.05F;

    public static FarmKind byId(String id) {
        for (FarmKind kind : values()) if (kind.id.equals(id.toLowerCase(Locale.ROOT))) return kind;
        throw new IllegalArgumentException(id);
    }
}
