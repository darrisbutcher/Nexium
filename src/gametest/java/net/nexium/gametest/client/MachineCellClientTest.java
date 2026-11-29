package net.nexium.gametest.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.nexium.autocraft.AutocrafterBlockEntity;
import net.nexium.energy.ChargingStationBlockEntity;
import net.nexium.energy.ItemEnergy;
import net.nexium.energy.NexusFurnaceBlockEntity;
import net.nexium.essentials.farm.FarmBlockEntity;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.essentials.ironfarm.IronFarmBlockEntity;
import net.nexium.essentials.xpfarm.XpFarmBlockEntity;
import net.nexium.freezer.FreezerBlockEntity;
import net.nexium.registry.ModItems;

/** Every farm and machine has a slot for a battery cell: the screens show it, and a charged cell powers a machine with no conduit. Takes screenshots. */
public class MachineCellClientTest implements FabricClientGameTest {
    private static final String[] NAMES = {"farm", "iron_farm", "xp_farm", "freezer", "furnace", "station", "autocrafter"};

    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getServer().runCommand("gamemode survival @a");
            ctx.waitTicks(20);
            BlockPos[] at = new BlockPos[NAMES.length];
            world.getServer().runOnServer(server -> {
                var level = server.overworld();
                BlockPos base = server.getPlayerList().getPlayers().get(0).blockPosition();
                for (int i = 0; i < at.length; i++) at[i] = base.offset(i - 3, 0, 3);
                level.setBlockAndUpdate(at[0], net.nexium.essentials.registry.ModBlocks.FARMS.get(FarmKind.SUGAR_CANE).defaultBlockState());
                level.setBlockAndUpdate(at[1], net.nexium.essentials.registry.ModBlocks.IRON_FARM.defaultBlockState());
                level.setBlockAndUpdate(at[2], net.nexium.essentials.registry.ModBlocks.XP_FARM.defaultBlockState());
                level.setBlockAndUpdate(at[3], net.nexium.registry.ModBlocks.FREEZER.defaultBlockState());
                level.setBlockAndUpdate(at[4], net.nexium.registry.ModBlocks.NEXUS_FURNACE.defaultBlockState());
                level.setBlockAndUpdate(at[5], net.nexium.registry.ModBlocks.CHARGING_STATION.defaultBlockState());
                level.setBlockAndUpdate(at[6], net.nexium.registry.ModBlocks.AUTOCRAFTER.defaultBlockState());
            });
            for (int i = 0; i < NAMES.length; i++) {
                final int which = i;
                world.getServer().runOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    var be = server.overworld().getBlockEntity(at[which]);
                    if (be instanceof FarmBlockEntity f) player.openMenu(f);
                    else if (be instanceof IronFarmBlockEntity f) player.openMenu(f);
                    else if (be instanceof XpFarmBlockEntity f) player.openMenu(f);
                    else if (be instanceof FreezerBlockEntity f) player.openMenu(f);
                    else if (be instanceof NexusFurnaceBlockEntity f) player.openMenu(f);
                    else if (be instanceof ChargingStationBlockEntity f) player.openMenu(f);
                    else if (be instanceof AutocrafterBlockEntity f) player.openMenu(f);
                });
                ctx.waitTicks(15);
                ctx.runOnClient(mc -> mc.gui.toastManager().clear());
                ctx.getInput().setCursorPos(0, 0);
                ctx.waitTicks(3);
                System.out.println("[nexus] " + NAMES[i] + " with the cell slot: " + ctx.takeScreenshot("nexus_cell_" + NAMES[i]));
                ctx.getInput().pressKey(options -> options.keyInventory);
                ctx.waitTicks(10);
            }

            // A charged cell in a farm with nothing else feeding it: the farm draws from it
            world.getServer().runOnServer(server -> {
                var farm = (FarmBlockEntity) server.overworld().getBlockEntity(at[0]);
                ItemStack cell = new ItemStack(ModItems.IRON_CELL);
                ItemEnergy.insert(cell, 100_000, false);
                farm.cell().container().setItem(0, cell);
                farm.energy().set(0);
            });
            ctx.waitTicks(40);
            long[] result = world.getServer().computeOnServer(server -> {
                var farm = (FarmBlockEntity) server.overworld().getBlockEntity(at[0]);
                return new long[]{ItemEnergy.stored(farm.cell().stack()), farm.energy().stored(), farm.progress()};
            });
            check(result[0] < 100_000, "the farm drew energy from the cell: " + result[0]);
            check(result[1] > 0 || result[2] > 0, "and it ran on it");
            System.out.println("[nexus] cell left " + result[0] + ", buffer " + result[1] + ", progress " + result[2]);
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).openMenu((FarmBlockEntity) server.overworld().getBlockEntity(at[0])));
            ctx.waitTicks(15);
            ctx.runOnClient(mc -> mc.gui.toastManager().clear());
            ctx.getInput().setCursorPos(0, 0);
            ctx.waitTicks(3);
            System.out.println("[nexus] farm running on a cell: " + ctx.takeScreenshot("nexus_cell_farm_running"));
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Expected: " + what);
    }
}
