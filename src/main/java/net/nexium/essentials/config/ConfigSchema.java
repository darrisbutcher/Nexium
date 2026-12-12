package net.nexium.essentials.config;

import java.lang.reflect.Field;
import java.util.List;

/**
 * Every setting in {@link NexusConfig}: its group on the settings screen, whether it is a switch or a number (with its
 * limits), and whether only the player's own game uses it. {@code NexusConfig.clamp} and the settings screen both read
 * this, so a limit is written once.
 */
public final class ConfigSchema {
    /**
     * One setting. For a switch, min and max are unused. A list (a negative min) is edited in its own screen: a block list holds block ids and
     * tags, the Farm Assembler's list the ids of what it no longer makes.
     */
    public record Entry(String group, String field, boolean isSwitch, int min, int max, boolean clientSide) {
        public boolean isList() {
            return min < 0;
        }

        public boolean isBlockList() {
            return min == BLOCKS;
        }

        public boolean isAssemblerList() {
            return min == ASSEMBLER;
        }

        /** The list's entries (live, so a change to it is a change to the config). */
        @SuppressWarnings("unchecked")
        public List<String> getList(NexusConfig config) {
            try {
                List<String> list = (List<String>) reflect().get(config);
                if (list == null) {
                    list = new java.util.ArrayList<>();
                    reflect().set(config, list);
                }
                return list;
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        /**
         * Puts a new list in place of the old one. The settings screens change a list this way rather than in place, so a hosted world's
         * server, which reads some lists while the game runs, never meets one half changed.
         */
        public void setList(NexusConfig config, List<String> list) {
            try {
                reflect().set(config, new java.util.ArrayList<>(list));
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        private Field reflect() {
            try {
                return NexusConfig.class.getField(field);
            } catch (NoSuchFieldException e) {
                throw new IllegalStateException(e);
            }
        }

        public boolean getBoolean(NexusConfig config) {
            try {
                return reflect().getBoolean(config);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        public int getInt(NexusConfig config) {
            try {
                return reflect().getInt(config);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        public void setBoolean(NexusConfig config, boolean value) {
            try {
                reflect().setBoolean(config, value);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        public void setInt(NexusConfig config, int value) {
            try {
                reflect().setInt(config, Math.max(min, Math.min(max, value)));
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        /** Puts this setting back to the default. */
        public void reset(NexusConfig config) {
            NexusConfig defaults = new NexusConfig();
            if (isList()) {
                setList(config, getList(defaults));
            } else if (isSwitch) setBoolean(config, getBoolean(defaults));
            else setInt(config, getInt(defaults));
        }

        public boolean isDefault(NexusConfig config) {
            NexusConfig defaults = new NexusConfig();
            if (isList()) return getList(config).equals(getList(defaults));
            return isSwitch ? getBoolean(config) == getBoolean(defaults) : getInt(config) == getInt(defaults);
        }

        public String nameKey() {
            return "config.nexium." + field;
        }

        public String tipKey() {
            return "config.nexium." + field + ".tip";
        }
    }

    /** The groups, in the order the screen lists them. */
    public static final List<String> GROUPS = List.of("mobs", "items", "tools", "farms", "freezer");

    public static final List<Entry> ENTRIES = List.of(
        bool("mobs", "creepersBreakBlocks"),
        bool("mobs", "ghastFireballsBreakBlocks"),
        bool("mobs", "explosionsSpareDecorations"),
        bool("mobs", "endermenPickUpBlocks"),
        bool("mobs", "mobPickUp"),
        bool("mobs", "onlyOwnersPickUpPets"),
        number("mobs", "bossPickUpLevels", 0, 1000),
        number("items", "magnetMaxRange", 4, 64),
        bool("items", "magnetPullsXp"),
        bool("items", "elytraProtectionEnchantments"),
        bool("items", "netheriteArmorCalmsPiglins"),
        number("items", "bedrockBreakerSeconds", 1, 86400),
        bool("items", "ancientDebrisDropsScrap"),
        bool("items", "rightClickHarvest"),
        number("items", "harvestVeinMax", 1, 1024),
        blocks("items", "connectorBlacklist"),
        bool("items", "anvilNoCostLimit"),
        bool("tools", "aiotVeinMining"),
        bool("tools", "aiotDropsAtFirstBlock"),
        number("tools", "aiotVeinMaxBlocks", 1, 512),
        blocks("tools", "veinBlacklist"),
        bool("tools", "aiotAreaMining"),
        number("tools", "aiotTunnelMaxLength", 1, 64),
        number("tools", "temppadMaxSpots", 1, 256),
        number("tools", "temppadGateSeconds", 1, 60),
        number("tools", "temppadEnergyPerTick", 0, 100000),
        number("tools", "ironJetpackHopTicks", 1, 1200),
        number("tools", "nexiumJetpackSpeed", 100, 500),
        bool("tools", "aiotNexusLink"),
        bool("tools", "aiotMiningPreview", true),
        bool("tools", "builderPreview", true),
        bool("tools", "diagonalPreview", true),
        bool("tools", "aiotHud", true),
        number("tools", "aiotHudSeconds", 0, 600, true),
        bool("tools", "terminalSearchSync", true),
        bool("tools", "freeCameraNoFog", true),
        bool("tools", "freeCameraNightVision", true),
        bool("tools", "freeCameraNoCaveCulling", true),
        number("items", "restockTopUpAt", 1, 63),
        number("items", "backpackMagnetRange", 1, 32),
        bool("items", "padlockOpsBypass"),
        number("farms", "machineEnergyMultiplier", 1, 100),
        bool("farms", "teamRebornEnergy"),
        number("farms", "librarianVillagers", 1, 54),
        assembler("farms", "assemblerDisabled"),
        number("farms", "ironFarmGolemTicks", 1, 24000),
        number("farms", "villagerBreederTicks", 1, 1000000),
        number("farms", "piglinBarterTicks", 1, 1000000),
        number("farms", "zombifiedPiglinTicks", 1, 1000000),
        number("farms", "witherSkeletonTicks", 1, 1000000),
        number("farms", "shulkerFarmTicks", 1, 1000000),
        number("farms", "witchFarmTicks", 1, 1000000),
        number("farms", "sugarCaneFarmTicks", 1, 1000000),
        number("farms", "bambooFarmTicks", 1, 1000000),
        number("farms", "netherWartFarmTicks", 1, 1000000),
        number("farms", "monsterFarmTicks", 1, 1000000),
        number("farms", "netherMobFarmTicks", 1, 1000000),
        number("farms", "oceanFarmTicks", 1, 1000000),
        number("farms", "slimeFarmTicks", 1, 1000000),
        number("farms", "livestockFarmTicks", 1, 1000000),
        number("farms", "cropFarmTicks", 1, 1000000),
        number("farms", "gourdFarmTicks", 1, 1000000),
        number("farms", "generatorFarmTicks", 1, 1000000),
        number("farms", "beeFarmTicks", 1, 1000000),
        number("farms", "mossFarmTicks", 1, 1000000),
        number("farms", "froglightFarmTicks", 1, 1000000),
        number("farms", "treeFarmTicks", 1, 1000000),
        number("farms", "gemFarmTicks", 1, 1000000),
        number("freezer", "freezerIceTicks", 1, 1000000),
        number("freezer", "freezerPackedIceTicks", 1, 1000000),
        number("freezer", "freezerBlueIceTicks", 1, 1000000)
    );

    private ConfigSchema() {}

    public static List<Entry> in(String group) {
        return ENTRIES.stream().filter(e -> e.group().equals(group)).toList();
    }

    private static Entry bool(String group, String field) {
        return new Entry(group, field, true, 0, 0, false);
    }

    private static Entry bool(String group, String field, boolean clientSide) {
        return new Entry(group, field, true, 0, 0, clientSide);
    }

    private static Entry number(String group, String field, int min, int max) {
        return new Entry(group, field, false, min, max, false);
    }

    private static final int BLOCKS = -1, ASSEMBLER = -2;

    /** A list of block ids and tags, edited in its own screen. */
    private static Entry blocks(String group, String field) {
        return new Entry(group, field, false, BLOCKS, BLOCKS, false);
    }

    /** The Farm Assembler's list of what it no longer makes, edited in its own screen. */
    private static Entry assembler(String group, String field) {
        return new Entry(group, field, false, ASSEMBLER, ASSEMBLER, false);
    }

    private static Entry number(String group, String field, int min, int max, boolean clientSide) {
        return new Entry(group, field, false, min, max, clientSide);
    }
}
