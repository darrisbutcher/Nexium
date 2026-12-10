package net.nexium.gametest.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.nexium.client.screen.BackpackScreen;
import net.nexium.client.screen.TemppadScreen;
import net.nexium.energy.ItemEnergy;
import net.nexium.essentials.backpack.BackpackContents;
import net.nexium.essentials.backpack.BackpackMenu;
import net.nexium.essentials.backpack.BackpackModuleType;
import net.nexium.essentials.backpack.BackpackModules;
import net.nexium.essentials.client.NexiumEssentialsClient;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.essentials.registry.ModItems;
import net.nexium.essentials.slots.ExtraSlots;
import net.nexium.registry.ModComponents;
import net.nexium.temppad.Spot;
import net.nexium.temppad.TemppadGates;

import java.util.ArrayList;
import java.util.List;

/**
 * The Backpack with six module slots and the Stacking module (stacks of 2,048), then the Temppad in a real game: right-click opens its
 * screen with the saved places, Save here adds the spot the player stands on, a place opens the doorways, and walking into the one
 * in front comes out of the one at the place. Takes screenshots of each.
 */
public class TemppadClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getServer().runCommand("gamemode survival @a");
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("gamerule doDaylightCycle false");
            ctx.waitTicks(20);

            // The Backpack: six module slots, the Stacking module in the last, a stack of 2,048
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.getInventory().clearContent();
                ExtraSlots.of(player).clearContent();
                ItemStack worn = new ItemStack(ModItems.BACKPACK);
                List<ItemStack> modules = new ArrayList<>();
                for (BackpackModuleType type : List.of(BackpackModuleType.AUTO_TORCH, BackpackModuleType.RESTOCKING, BackpackModuleType.FEEDING, BackpackModuleType.COMPACTING)) {
                    ItemStack off = new ItemStack(ModItems.BACKPACK_MODULES.get(type));
                    off.set(ModComponents.MODULE_OFF, net.minecraft.util.Unit.INSTANCE);
                    modules.add(off);
                }
                modules.add(ItemStack.EMPTY);
                modules.add(new ItemStack(ModItems.BACKPACK_MODULES.get(BackpackModuleType.STACKING)));
                BackpackModules.setSlots(worn, modules);
                List<ItemStack> contents = new ArrayList<>();
                for (int i = 0; i < BackpackContents.SIZE; i++) contents.add(ItemStack.EMPTY);
                contents.set(0, new ItemStack(Items.COBBLESTONE, 2048));
                contents.set(1, new ItemStack(Items.TORCH, 1500));
                contents.set(2, new ItemStack(Items.DIAMOND_PICKAXE));
                contents.set(9, new ItemStack(Items.OAK_LOG, 64));
                BackpackContents.write(worn, contents);
                ExtraSlots.of(player).setItem(ExtraSlots.BACKPACK, worn);
            });
            ctx.waitTicks(20);
            ctx.getInput().pressKey(NexiumEssentialsClient.OPEN_BACKPACK);
            ctx.waitTicks(15);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackpackScreen), "B opens the backpack");
            String shown = ctx.computeOnClient(mc -> {
                BackpackMenu menu = ((BackpackScreen) mc.gui.screen()).getMenu();
                return BackpackModules.SLOTS + " " + menu.stackLimit() + " " + menu.getSlot(BackpackModules.SLOTS).getItem().getCount()
                        + " " + menu.getSlot(BackpackModules.SLOTS + 1).getItem().getCount();
            });
            check(shown.equals("6 2048 2048 1500"), "six module slots, the Stacking module makes the limit 2,048 and the client sees the full stacks: " + shown);
            System.out.println("[nexus] backpack with the Stacking module: " + ctx.takeScreenshot("nexus_backpack_stacking_module"));
            // The Stacking module has no switch: its slot's button cannot turn it off
            ctx.runOnClient(mc -> mc.gameMode.handleInventoryButtonClick(mc.player.containerMenu.containerId, BackpackMenu.BTN_TOGGLE_MODULE + 5));
            ctx.waitTicks(10);
            check(ctx.computeOnClient(mc -> !((BackpackScreen) mc.gui.screen()).getMenu().getSlot(5).getItem().has(ModComponents.MODULE_OFF)), "it cannot be switched off");
            ctx.setScreen(() -> null);
            ctx.waitTicks(5);

            // The Temppad: three saved places, a gold cell with 1,000,000 NE, the doorways open for 20 seconds (2,000 NE a tick) here
            ctx.runOnClient(mc -> {
                NexusConfig.get().temppadGateSeconds = 20;
                NexusConfig.get().temppadEnergyPerTick = 2000;
            });
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.getInventory().clearContent();
                ExtraSlots.of(player).clearContent();
                BlockPos base = player.blockPosition();
                // A stone floor to stand on, 40 blocks east and south, and the player facing east
                for (int x = -6; x <= 40; x++) for (int z = -6; z <= 40; z++) {
                    player.level().setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                    for (int y = 0; y <= 4; y++) player.level().setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
                player.teleportTo(player.level(), base.getX() + 0.5, base.getY(), base.getZ() + 0.5, java.util.Set.of(), -90.0F, 0.0F, false);
                ItemStack pad = new ItemStack(net.nexium.registry.ModItems.TEMPPAD);
                ItemStack cell = new ItemStack(net.nexium.registry.ModItems.GOLD_CELL);
                cell.set(ModComponents.BATTERY_CHARGE, 1_000_000L);
                ItemEnergy.setCell(pad, cell);
                var level = player.level().dimension();
                pad.set(ModComponents.TEMPPAD_SPOTS, List.of(
                        new Spot("Mine", level, base.getX() + 9.5, base.getY(), base.getZ() + 0.5, -90.0F),
                        new Spot("Home", level, base.getX() + 30.5, base.getY(), base.getZ() - 3.5, 90.0F),
                        new Spot("Village", net.minecraft.world.level.Level.NETHER, 104.5, 70.0, -230.5, 180.0F)));
                player.setItemInHand(InteractionHand.MAIN_HAND, pad);
            });
            ctx.waitTicks(20);
            ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            ctx.waitFor(mc -> mc.gui.screen() instanceof TemppadScreen);
            ctx.waitTicks(10);
            System.out.println("[nexus] the Temppad's screen: " + ctx.takeScreenshot("nexus_temppad_screen"));
            // Save here adds the place the player stands on
            ctx.runOnClient(mc -> ((TemppadScreen) mc.gui.screen()).save());
            ctx.waitTicks(10);
            check(world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getMainHandItem().getOrDefault(ModComponents.TEMPPAD_SPOTS, List.<Spot>of()).size()) == 4,
                    "Save here added a fourth place");
            System.out.println("[nexus] after saving a place: " + ctx.takeScreenshot("nexus_temppad_saved"));
            // Press the first place: the screen closes and the doorways open
            ctx.runOnClient(mc -> ((TemppadScreen) mc.gui.screen()).pressRow(0));
            ctx.waitTicks(10);
            check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "choosing a place closes the screen");
            check(world.getServer().computeOnServer(server -> TemppadGates.hasOpen(server.getPlayerList().getPlayers().get(0))), "the doorways are open");
            long left = world.getServer().computeOnServer(server -> ItemEnergy.stored(server.getPlayerList().getPlayers().get(0).getMainHandItem()));
            check(left < 1_000_000L && left > 900_000L, "they are taking NE every tick: " + left);
            ctx.waitTicks(10);
            System.out.println("[nexus] the doorway in front: " + ctx.takeScreenshot("nexus_temppad_doorway"));
            // Walk into it: the player comes out at the saved place
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.setPos(player.getX() + 1.5, player.getY(), player.getZ());
            });
            ctx.waitTicks(10);
            String landed = world.getServer().computeOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                return String.format("%.1f %.1f", player.getX(), player.getZ()) + " " + player.getYRot();
            });
            Spot first = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getMainHandItem().getOrDefault(ModComponents.TEMPPAD_SPOTS, List.<Spot>of()).get(0));
            String expected = String.format("%.1f %.1f", first.x(), first.z()) + " " + first.yaw();
            check(landed.equals(expected), "walking in came out at the saved place " + expected + " but got " + landed);
            // Turn round to face the doorway at the saved place (it is behind, to the west) and look at it
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.teleportTo(player.level(), player.getX(), player.getY(), player.getZ(), java.util.Set.of(), 90.0F, 0.0F, false);
            });
            ctx.waitTicks(10);
            System.out.println("[nexus] the doorway at the saved place: " + ctx.takeScreenshot("nexus_temppad_far_doorway"));
            // The same two at night, where they glow most
            world.getServer().runCommand("time set midnight");
            ctx.waitTicks(10);
            System.out.println("[nexus] the doorway at the saved place at night: " + ctx.takeScreenshot("nexus_temppad_far_doorway_night"));
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                BlockPos base = BlockPos.containing(player.getX() - 9.5, player.getY(), player.getZ() - 0.5);
                player.teleportTo(player.level(), base.getX() + 0.5, base.getY(), base.getZ() + 0.5, java.util.Set.of(), -90.0F, 0.0F, false);
            });
            ctx.waitTicks(10);
            System.out.println("[nexus] both doorways at night: " + ctx.takeScreenshot("nexus_temppad_doorways_night"));
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Expected: " + what);
    }
}
