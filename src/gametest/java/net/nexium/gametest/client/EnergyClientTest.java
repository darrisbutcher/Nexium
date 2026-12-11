package net.nexium.gametest.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.nexium.client.screen.CombustionGeneratorScreen;
import net.nexium.conduit.ConduitBundleBlockEntity;
import net.nexium.conduit.ConduitType;
import net.nexium.energy.CombustionGeneratorBlockEntity;
import net.nexium.essentials.client.FarmScreen;
import net.nexium.essentials.farm.FarmBlockEntity;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.registry.ModBlocks;

/**
 * Nexus Energy in a real game: a Combustion Generator burning coal, two Energy Conduits and a Sugar Cane Farm that runs
 * on it; the generator's screen; and an unpowered farm's screen saying what it needs.
 */
public class EnergyClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getServer().runCommand("gamemode survival @a");
            world.getServer().runCommand("time set noon");
            ctx.waitTicks(20);
            BlockPos[] at = new BlockPos[1];
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.getInventory().clearContent();
                BlockPos base = player.blockPosition().offset(-1, 0, 3);
                at[0] = base;
                var level = player.level();
                level.setBlockAndUpdate(base, ModBlocks.COMBUSTION_GENERATOR.defaultBlockState());
                ((CombustionGeneratorBlockEntity) level.getBlockEntity(base)).setItem(0, new ItemStack(Items.COAL, 16));
                for (int i = 1; i <= 2; i++) {
                    BlockPos c = base.east(i);
                    level.setBlockAndUpdate(c, ModBlocks.CONDUIT_BUNDLE.defaultBlockState());
                    ((ConduitBundleBlockEntity) level.getBlockEntity(c)).addConduit(ConduitType.ENERGY, i);
                }
                level.setBlockAndUpdate(base.east(3), net.nexium.essentials.registry.ModBlocks.FARMS.get(FarmKind.SUGAR_CANE).defaultBlockState());
                // A farm with no power, off to the side
                level.setBlockAndUpdate(base.offset(1, 0, 3), net.nexium.essentials.registry.ModBlocks.FARMS.get(FarmKind.MONSTER).defaultBlockState());
                for (int i = 0; i <= 3; i++) {
                    BlockPos p = base.east(i);
                    level.setBlock(p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), Block.UPDATE_ALL);
                }
                for (int i = 1; i <= 2; i++) ((ConduitBundleBlockEntity) level.getBlockEntity(base.east(i))).changed();
                player.snapTo(base.getX() + 2.0, base.getY(), base.getZ() - 2.5, 0.0F, 20.0F);
            });
            // Stage 2 blocks in a row beside the line: Solar Panel, Thermal Generator, the three Batteries
            world.getServer().runOnServer(server -> {
                var level = server.getPlayerList().getPlayers().get(0).level();
                BlockPos row = at[0].offset(-1, 0, 5);
                level.setBlockAndUpdate(row, ModBlocks.SOLAR_PANEL.defaultBlockState());
                level.setBlockAndUpdate(row.east(2), ModBlocks.THERMAL_GENERATOR.defaultBlockState());
                var thermal = (net.nexium.energy.ThermalGeneratorBlockEntity) level.getBlockEntity(row.east(2));
                thermal.tank().variant = net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant.of(net.minecraft.world.level.material.Fluids.LAVA);
                thermal.tank().amount = 3 * net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants.BUCKET;
                net.nexium.energy.BatteryBlock[] batteries = {ModBlocks.IRON_BATTERY, ModBlocks.GOLD_BATTERY, ModBlocks.DIAMOND_BATTERY, ModBlocks.NEXIUM_BATTERY};
                double[] fill = {0.3, 0.6, 0.95, 0.5};
                for (int i = 0; i < 4; i++) {
                    BlockPos p = row.east(4 + i * 2);
                    level.setBlockAndUpdate(p, batteries[i].defaultBlockState());
                    var battery = (net.nexium.energy.BatteryBlockEntity) level.getBlockEntity(p);
                    battery.energy().set((long) (battery.energy().capacity() * fill[i]));
                }
            });
            ctx.waitTicks(60);
            ctx.runOnClient(mc -> {
                mc.player.setYRot(0.0F);
                mc.player.setXRot(20.0F);
            });
            long farmProgress = world.getServer().computeOnServer(server ->
                    (long) ((FarmBlockEntity) server.overworld().getBlockEntity(at[0].east(3))).progress());
            check(farmProgress > 0, "the farm runs on the generator through the conduits, progress " + farmProgress);
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("jade")) {
                // With Jade installed (-PwithJade): its tooltip shows the energy of what the crosshair is on
                ctx.waitTicks(60);
                System.out.println("[nexus] jade on a conduit: " + ctx.takeScreenshot("nexus_jade_conduit"));
                world.getServer().runOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    player.teleportTo(player.level(), at[0].getX() + 3.5, at[0].getY(), at[0].getZ() - 2.5, java.util.Set.of(), 0.0F, 20.0F, false);
                });
                ctx.waitTicks(60);
                System.out.println("[nexus] jade on a farm: " + ctx.takeScreenshot("nexus_jade_farm"));
                world.getServer().runOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    player.teleportTo(player.level(), at[0].getX() + 2.0, at[0].getY(), at[0].getZ() - 2.5, java.util.Set.of(), 0.0F, 20.0F, false);
                });
                ctx.waitTicks(10);
            }
            ctx.getInput().pressKey(options -> options.keyToggleGui);
            ctx.waitTicks(10);
            System.out.println("[nexus] energy line: " + ctx.takeScreenshot("nexus_energy_line"));
            ctx.getInput().pressKey(options -> options.keyToggleGui);

            // The stage 2 row, from the front
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                BlockPos row = at[0].offset(-1, 0, 5);
                player.teleportTo(player.level(), row.getX() + 5.0, row.getY(), row.getZ() - 4.0, java.util.Set.of(), 0.0F, 15.0F, false);
            });
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> {
                mc.player.setYRot(0.0F);
                mc.player.setXRot(15.0F);
            });
            ctx.getInput().pressKey(options -> options.keyToggleGui);
            ctx.waitTicks(10);
            System.out.println("[nexus] power row: " + ctx.takeScreenshot("nexus_power_row"));
            ctx.getInput().pressKey(options -> options.keyToggleGui);

            for (int which = 0; which < 2; which++) {
                final int w = which;
                world.getServer().runOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    BlockPos row = at[0].offset(-1, 0, 5);
                    player.teleportTo(player.level(), row.getX() + 3.0, row.getY(), row.getZ() - 1.5, java.util.Set.of(), 0.0F, 15.0F, false);
                });
                ctx.waitTicks(20); // a teleport closes any screen that opens in the same moment
                world.getServer().runOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    BlockPos row = at[0].offset(-1, 0, 5);
                    var be = player.level().getBlockEntity(w == 0 ? row.east(2) : row.east(8));
                    player.openMenu((net.minecraft.world.MenuProvider) be);
                });
                ctx.waitTicks(10);
                String shown = ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen()));
                System.out.println("[nexus] screen for " + (w == 0 ? "thermal" : "battery") + ": " + shown);
                check(shown.contains(w == 0 ? "ThermalGeneratorScreen" : "BatteryScreen"), "the " + (w == 0 ? "Thermal Generator" : "Battery") + " screen opens, got " + shown);
                if (w == 1) {
                    // The numbers are bigger than a 16-bit screen value holds: they must arrive whole
                    int[] numbers = ctx.computeOnClient(mc -> {
                        var menu = ((net.nexium.client.screen.BatteryScreen) mc.gui.screen()).getMenu();
                        return new int[]{menu.stored(), menu.capacity()};
                    });
                    check(numbers[0] == 9_500_000 && numbers[1] == 10_000_000, "the Battery screen shows 9,500,000 of 10,000,000, got " + numbers[0] + " of " + numbers[1]);
                }
                ctx.runOnClient(mc -> mc.gui.toastManager().clear());
                ctx.getInput().setCursorPos(0, 0);
                ctx.waitTicks(3);
                System.out.println("[nexus] " + (w == 0 ? "thermal screen: " : "battery screen: ") + ctx.takeScreenshot(w == 0 ? "nexus_thermal_screen" : "nexus_battery_screen"));
                ctx.runOnClient(mc -> mc.player.closeContainer());
                ctx.waitTicks(5);
            }

            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.openMenu((CombustionGeneratorBlockEntity) player.level().getBlockEntity(at[0]));
            });
            ctx.waitTicks(10);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof CombustionGeneratorScreen), "the generator's screen opens");
            ctx.runOnClient(mc -> mc.gui.toastManager().clear());
            ctx.getInput().setCursorPos(0, 0);
            ctx.waitTicks(3);
            System.out.println("[nexus] generator screen: " + ctx.takeScreenshot("nexus_generator_screen"));
            ctx.runOnClient(mc -> mc.player.closeContainer());
            ctx.waitTicks(5);

            // The Nexium tier of the Solar Panel and the Combustion Generator, beside the first ones
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                var level = player.level();
                BlockPos row = at[0].offset(-1, 0, 12);
                level.setBlockAndUpdate(row, ModBlocks.SOLAR_PANEL.defaultBlockState());
                level.setBlockAndUpdate(row.east(2), ModBlocks.NEXIUM_SOLAR_PANEL.defaultBlockState());
                level.setBlockAndUpdate(row.east(4), ModBlocks.COMBUSTION_GENERATOR.defaultBlockState());
                level.setBlockAndUpdate(row.east(6), ModBlocks.NEXIUM_COMBUSTION_GENERATOR.defaultBlockState());
                var nexium = (CombustionGeneratorBlockEntity) level.getBlockEntity(row.east(6));
                nexium.setItem(0, new ItemStack(Items.COAL, 16));
                nexium.energy().set(80_000);
                player.teleportTo(level, row.getX() + 3.0, row.getY(), row.getZ() - 4.0, java.util.Set.of(), 0.0F, 15.0F, false);
            });
            ctx.waitTicks(30); // a teleport closes any screen that opens in the same moment
            ctx.runOnClient(mc -> {
                mc.player.setYRot(0.0F);
                mc.player.setXRot(15.0F);
            });
            ctx.getInput().pressKey(options -> options.keyToggleGui);
            ctx.waitTicks(10);
            System.out.println("[nexus] nexium power row: " + ctx.takeScreenshot("nexus_nexium_power_row"));
            ctx.getInput().pressKey(options -> options.keyToggleGui);
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.openMenu((CombustionGeneratorBlockEntity) player.level().getBlockEntity(at[0].offset(-1, 0, 12).east(6)));
            });
            ctx.waitTicks(10);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof CombustionGeneratorScreen), "the Nexium generator's screen opens");
            int[] nexiumMenu = ctx.computeOnClient(mc -> {
                var menu = ((CombustionGeneratorScreen) mc.gui.screen()).getMenu();
                return new int[]{menu.tier(), menu.energy()};
            });
            check(nexiumMenu[0] == 2 && nexiumMenu[1] >= 80_000 && nexiumMenu[1] < 160_000,
                    "the screen knows it is Tier 2 and holds 80,000 to 160,000 NE, got tier " + nexiumMenu[0] + " and " + nexiumMenu[1]);
            ctx.runOnClient(mc -> mc.gui.toastManager().clear());
            ctx.getInput().setCursorPos(0, 0);
            ctx.waitTicks(3);
            System.out.println("[nexus] nexium generator screen: " + ctx.takeScreenshot("nexus_nexium_generator_screen"));
            ctx.runOnClient(mc -> mc.player.closeContainer());
            ctx.waitTicks(5);

            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                var level = player.level();
                BlockPos spot = at[0].offset(-1, 0, 8);
                level.setBlockAndUpdate(spot, ModBlocks.REDSTONE_REACTOR.defaultBlockState());
                var reactor = (net.nexium.energy.RedstoneReactorBlockEntity) level.getBlockEntity(spot);
                for (int i = 0; i < 6; i++) reactor.setItem(i, new net.minecraft.world.item.ItemStack(net.nexium.registry.ModItems.REDSTONE_FUEL_ROD));
                reactor.setItem(9, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BLUE_ICE, 32));
                reactor.setItem(10, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PACKED_ICE, 16));
                reactor.setHeat(0.7);
                reactor.tank().variant = net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant.of(net.minecraft.world.level.material.Fluids.WATER);
                reactor.tank().amount = 6 * net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants.BUCKET;
                reactor.energy().set(61_000);
                player.openMenu(reactor);
            });
            ctx.waitTicks(10);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof net.nexium.client.screen.RedstoneReactorScreen), "the reactor's screen opens");
            check(ctx.computeOnClient(mc -> ((net.nexium.energy.RedstoneReactorMenu) mc.player.containerMenu).water() > 5000), "the screen knows the tank holds about 6,000 mB (a little goes cooling the 70% core)");
            ctx.runOnClient(mc -> mc.gui.toastManager().clear());
            ctx.getInput().setCursorPos(0, 0);
            ctx.waitTicks(3);
            System.out.println("[nexus] reactor screen: " + ctx.takeScreenshot("nexus_reactor_screen"));
            // The Insert button takes the rods one step deeper
            ctx.runOnClient(mc -> mc.gameMode.handleInventoryButtonClick(mc.player.containerMenu.containerId, net.nexium.energy.RedstoneReactorMenu.BTN_INSERT));
            ctx.waitTicks(5);
            int depth = world.getServer().computeOnServer(server -> ((net.nexium.energy.RedstoneReactorBlockEntity)
                    server.overworld().getBlockEntity(at[0].offset(-1, 0, 8))).depth());
            check(depth == 3, "Insert moves the rods to Inserted 1, got " + depth);
            ctx.waitTicks(3);
            System.out.println("[nexus] reactor screen deeper: " + ctx.takeScreenshot("nexus_reactor_screen_inserted"));
            ctx.runOnClient(mc -> mc.player.closeContainer());
            ctx.waitTicks(5);

            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.openMenu((FarmBlockEntity) player.level().getBlockEntity(at[0].offset(1, 0, 3)));
            });
            ctx.waitTicks(10);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof FarmScreen), "the unpowered farm's screen opens");
            ctx.getInput().setCursorPos(0, 0);
            ctx.waitTicks(3);
            System.out.println("[nexus] unpowered farm: " + ctx.takeScreenshot("nexus_unpowered_farm"));
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Expected: " + what);
    }
}
