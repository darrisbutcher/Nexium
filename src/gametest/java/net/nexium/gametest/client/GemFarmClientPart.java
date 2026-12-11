package net.nexium.gametest.client;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.nexium.essentials.assembler.AssemblyTarget;
import net.nexium.essentials.assembler.FarmAssemblerBlockEntity;
import net.nexium.essentials.assembler.FarmAssemblerMenu;
import net.nexium.essentials.client.FarmAssemblerScreen;
import net.nexium.essentials.client.FarmScreen;
import net.nexium.essentials.farm.FarmBlockEntity;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.essentials.farm.FarmMenu;
import net.nexium.essentials.registry.ModBlocks;
import net.nexium.util.Menus;

/**
 * The Gem Farm in a real game: its block in the world, the Farm Assembler listing it with what it costs, and its screen without power
 * (it says what it needs: 1,500 NE/t) and with it (a bar towards the next diamond and emerald).
 */
public class GemFarmClientPart {
    /** Runs in the world the group's test made (see the All* test); the window is resized and the world is made there. */
    void part(ClientGameTestContext ctx, TestSingleplayerContext world) {
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("time set noon");
        world.getServer().runCommand("gamerule doDaylightCycle false");
        ctx.waitTicks(20);
        BlockPos[] at = new BlockPos[1];
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.getInventory().clearContent();
            // A clean floor high above the other parts' blocks, so the picture shows this farm and nothing else
            BlockPos base = player.blockPosition().offset(0, 40, 0);
            var level = player.level();
            for (int x = -4; x <= 4; x++) {
                for (int z = -3; z <= 5; z++) {
                    level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
                    for (int y = 0; y <= 3; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
            at[0] = base.offset(0, 0, 2);
            level.setBlockAndUpdate(at[0], ModBlocks.FARMS.get(FarmKind.GEM).defaultBlockState());
        });
        ctx.waitTicks(10);
        // A proper teleport (the client is told, and does not drag the player back to where it thought they were)
        BlockPos stand = at[0].offset(0, 0, -2);
        world.getServer().runCommand("tp @a " + (stand.getX() + 0.5) + " " + stand.getY() + " " + (stand.getZ() - 0.5) + " 0 28");
        ctx.waitTicks(20);
        ctx.getInput().pressKey(options -> options.keyToggleGui);
        ctx.waitTicks(20);
        System.out.println("[nexus] gem farm in the world: " + ctx.takeScreenshot("nexus_gem_farm_block"));
        ctx.getInput().pressKey(options -> options.keyToggleGui);

        // The Farm Assembler lists it, with what it costs: part of it is in
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            BlockPos pos = at[0].offset(2, 0, 0);
            player.level().setBlockAndUpdate(pos, ModBlocks.FARM_ASSEMBLER.defaultBlockState());
            FarmAssemblerBlockEntity assembler = (FarmAssemblerBlockEntity) player.level().getBlockEntity(pos);
            assembler.select(AssemblyTarget.GEM, null);
            assembler.accept(new ItemStack(Items.DIAMOND_BLOCK, 9));
            assembler.accept(new ItemStack(Items.EMERALD_BLOCK, 4));
            assembler.accept(new ItemStack(net.nexium.registry.ModItems.NEXIUM_INGOT, 8));
            for (int i = 0; i < 3; i++) assembler.accept(new ItemStack(Items.DEEPSLATE, 64));
            Menus.open(player, Component.translatable("block.nexium.farm_assembler"), pos, (id, inventory, p) -> new FarmAssemblerMenu(id, inventory, assembler));
        });
        ctx.waitTicks(10);
        check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof FarmAssemblerScreen), "the Assembler opens");
        ctx.runOnClient(mc -> mc.gui.toastManager().clear());
        ctx.getInput().setCursorPos(0, 0);
        ctx.waitTicks(3);
        System.out.println("[nexus] assembler on the gem farm: " + ctx.takeScreenshot("nexus_gem_farm_assembler"));
        ctx.runOnClient(mc -> mc.player.closeContainer());
        ctx.waitTicks(5);

        // Its screen with no power: it says what it needs
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.openMenu((FarmBlockEntity) player.level().getBlockEntity(at[0]));
        });
        ctx.waitTicks(10);
        check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof FarmScreen), "the Gem Farm's screen opens");
        ctx.runOnClient(mc -> mc.gui.toastManager().clear());
        check(ctx.computeOnClient(mc -> ((FarmScreen) mc.gui.screen()).getMenu().shownEnergyPerTick()) == 300 * net.nexium.energy.MachineEnergy.shownMultiplier(),
                "the screen knows what it costs a tick");
        check(ctx.computeOnClient(mc -> ((FarmScreen) mc.gui.screen()).getMenu() instanceof FarmMenu m && m.pickedCount() == 2), "with both gems picked");
        ctx.getInput().setCursorPos(0, 0);
        ctx.waitTicks(3);
        System.out.println("[nexus] gem farm without power: " + ctx.takeScreenshot("nexus_gem_farm_no_power"));

        // With power it works: a bar towards the next cycle and the time to it
        world.getServer().runOnServer(server -> {
            FarmBlockEntity farm = (FarmBlockEntity) server.getPlayerList().getPlayers().get(0).level().getBlockEntity(at[0]);
            farm.energy().set(farm.energy().capacity());
        });
        ctx.waitTicks(60);
        System.out.println("[nexus] gem farm with power: " + ctx.takeScreenshot("nexus_gem_farm_working"));
        ctx.runOnClient(mc -> mc.player.closeContainer());
        ctx.waitTicks(5);
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Expected: " + what);
    }
}
