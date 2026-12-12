package net.nexium.essentials.farm;

import net.nexium.essentials.config.NexusConfig;

import java.util.Locale;

/**
 * The one-block farms besides the Iron Farm. Each is made at the Farm Assembler from its recipe
 * ({@link FarmData}), is placed anywhere, and every {@link #cycleTicks()} makes what its kind makes into 27
 * output slots that hoppers can only take from below.
 */
public enum FarmKind {
    /** One grown villager with no job (a Captured Mob) per cycle. */
    VILLAGER_BREEDER("villager_breeder"),
    /** The vanilla piglin barter loot, once a cycle. */
    PIGLIN_BARTER("piglin_barter"),
    /** Gold nuggets and the rare gold ingot, as if killed with Looting V. */
    ZOMBIFIED_PIGLIN("zombified_piglin_farm"),
    /** Coal, bones and the rare skull. */
    WITHER_SKELETON("wither_skeleton_farm"),
    /** Shulker shells. */
    SHULKER("shulker_farm"),
    /** What a witch drops when a player kills her: glowstone dust, sugar, spider eyes, glass bottles, gunpowder, sticks, redstone. */
    WITCH("witch_farm"),
    /** Sugar cane. */
    SUGAR_CANE("sugar_cane_farm"),
    /** Bamboo. */
    BAMBOO("bamboo_farm"),
    /** Nether wart. */
    NETHER_WART("nether_wart_farm"),
    /** The loot of a zombie, skeleton, spider and creeper, and of the raiders (pillager, vindicator, evoker), all mixed. */
    MONSTER("monster_farm"),
    /** The loot of a blaze, a ghast and a magma cube. */
    NETHER_MOB("nether_mob_farm"),
    /** The loot of a guardian, a drowned and a cod. */
    OCEAN("ocean_farm"),
    /** Slime balls. */
    SLIME("slime_farm"),
    /** The drops of a cow, a sheep, a chicken (and its egg), a pig and a rabbit. */
    LIVESTOCK("livestock_farm"),
    /** Wheat, carrots, potatoes and beetroot with their seeds. */
    CROP("crop_farm"),
    /** Melon slices, pumpkins, cactus and kelp, all every cycle. */
    GOURD("gourd_farm"),
    /** Cobblestone, stone, gravel, sand, clay, basalt, obsidian and dirt: what its Outputs menu picks, each every cycle. */
    GENERATOR("generator_farm"),
    /** Honeycomb and bottles of honey into the output. */
    BEE("bee_farm"),
    /** Moss and pale moss (blocks, carpet), pale hanging moss, resin clumps and a little azalea. */
    MOSS("moss_farm"),
    /** Five each of ochre, verdant and pearlescent froglights. */
    FROGLIGHT("froglight_farm"),
    /** The logs of the trees its Outputs menu picks, and chorus fruit with the odd chorus flower. */
    TREE("tree_farm"),
    /** A diamond and an emerald, slowly, for as much power as a Redstone Reactor makes. */
    GEM("gem_farm"),
    /**
     * Any farm a data pack adds ({@link FarmDefinition}): one block for all of them, telling them apart by the farm it carries. It makes
     * what that farm's loot table rolls, at that farm's speed and power use.
     */
    CUSTOM("custom_farm");

    private final String id;

    FarmKind(String id) {
        this.id = id;
    }

    /** The registry name of the block and item. */
    public String id() { return id; }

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
