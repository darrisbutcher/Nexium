package net.nexium.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.nexium.Nexium;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The mod's three creative tabs: Storage (drawers, barrels, the network, disks, upgrades, the Conduit and its Advanced Upgrade; the
 * guide comes first), Tools (AIOTs, modules, Construction Builders, Nexium gear and armor, the magnet, the elixir, the
 * Elevator and the Dimensional Anchor) and Farms and Power (every farm, the Farm Assembler, the Freezer, generators,
 * Batteries, the Reactor and its rods). An item that isn't named below goes in Storage.
 */
public final class ModTab {
    public enum Group { STORAGE, TOOLS, FARMS_AND_POWER }

    private static final Set<String> TOOLS = Set.of("magnet", "bedrock_breaker_elixir", "enchanted_grindstone", "elevator", "dimensional_anchor",
            "nexus_link_module", "nexium_nugget", "nexium_ingot", "nexium_block", "reinforced_glass", "nexium_sword", "nexium_pickaxe", "nexium_axe",
            "nexium_shovel", "nexium_hoe", "nexium_spear", "nexium_helmet", "nexium_chestplate", "nexium_leggings", "nexium_boots", "nexium_dog_armor",
            "nexium_shield", "nexium_bow", "nexium_crossbow", "nexium_trident", "nexium_mace", "nexium_shears", "nexium_horse_armor", "nexium_nautilus_armor");

    private static final Set<String> POWER = Set.of("freezer", "solar_panel", "nexium_solar_panel", "thermal_generator", "advanced_thermal_generator", "nexium_thermal_generator", "combustion_generator", "nexium_combustion_generator",
            "iron_battery", "gold_battery", "diamond_battery", "nexium_battery", "iron_cell", "gold_cell", "diamond_cell", "nexium_cell", "charging_station", "blank_pattern", "pattern", "pattern_encoder", "autocrafter", "autocraft_monitor", "iron_jetpack", "jetpack", "nexium_jetpack", "redstone_reactor", "redstone_fuel_rod", "spent_fuel_rod",
            "farm_assembler", "hostile_mob_switch", "nexus_furnace", "power_meter");

    /** Which tab an item belongs to. */
    public static Group groupOf(Item item) {
        String path = BuiltInRegistries.ITEM.getKey(item).getPath();
        if (net.nexium.essentials.registry.ModItems.FARMS.containsValue(item)
                || item == net.nexium.essentials.registry.ModItems.IRON_FARM || item == net.nexium.essentials.registry.ModItems.XP_FARM
                || POWER.contains(path)) return Group.FARMS_AND_POWER;
        if (TOOLS.contains(path) || path.endsWith("_aiot") || path.endsWith("_builder")) return Group.TOOLS;
        return Group.STORAGE;
    }

    /** Items that are no longer made and are only still there to be converted (the Import/Export Bus became a conduit side). */
    private static boolean retired(Item item) {
        return "import_export_bus".equals(BuiltInRegistries.ITEM.getKey(item).getPath());
    }

    /** Every item the tabs show, in the order they were registered (the Nexium items first, then the Essentials items). */
    private static List<Item> items(Group group) {
        List<Item> out = new ArrayList<>();
        for (Item item : ModItems.TAB_ORDER) if (groupOf(item) == group && !retired(item)) out.add(item);
        for (Item item : net.nexium.essentials.registry.ModItems.TAB_ORDER) if (groupOf(item) == group) out.add(item);
        return out;
    }

    private static CreativeModeTab tab(String id, String title, int column, java.util.function.Supplier<ItemStack> icon, Group group) {
        return Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Nexium.id(id),
                CreativeModeTab.builder(CreativeModeTab.Row.TOP, column)
                        .title(Component.translatable(title))
                        .icon(icon)
                        .displayItems((params, output) -> {
                            for (Item item : items(group)) {
                                if (item == net.nexium.essentials.registry.ModItems.FARMS.get(net.nexium.essentials.farm.FarmKind.CUSTOM)) {
                                    // The Custom Farm alone is no farm at all: the tab has one for each farm data packs added
                                    for (net.minecraft.resources.Identifier farm : net.nexium.essentials.farm.FarmData.farmIds()) {
                                        output.accept(new net.nexium.essentials.assembler.DataFarmTarget(farm).icon());
                                    }
                                } else {
                                    output.accept(item);
                                }
                            }
                            if (group == Group.TOOLS) output.accept(net.nexium.dog.ModDogs.zoeEgg());
                        })
                        .build());
    }

    /** Storage: the original tab, so its id stays {@code nexium:main}. */
    public static final CreativeModeTab TAB = tab("main", "itemGroup.nexium", 0,
            () -> new ItemStack(ModBlocks.DRAWER_CONTROLLER), Group.STORAGE);
    public static final CreativeModeTab TOOLS_TAB = tab("tools", "itemGroup.nexium.tools", 1,
            () -> new ItemStack(ModItems.AIOTS.get(net.nexium.aiot.AiotTier.NEXIUM)), Group.TOOLS);
    public static final CreativeModeTab FARMS_TAB = tab("farms_power", "itemGroup.nexium.farms_power", 2,
            () -> new ItemStack(ModBlocks.REDSTONE_REACTOR), Group.FARMS_AND_POWER);

    public static void init() {}

    private ModTab() {}
}
