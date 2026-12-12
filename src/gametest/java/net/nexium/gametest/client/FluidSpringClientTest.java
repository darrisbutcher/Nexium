package net.nexium.gametest.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.nexium.fluid.FluidIntakeBlockEntity;
import net.nexium.registry.ModBlocks;

/**
 * The Infinite Lava and Water Sources in a real game: both stand in the world beside a Fluid Intake (the water one a prismarine cage
 * around water in the biome's colour), their items show in the inventory, the intake beside the water source fills with water, and
 * the Codex has its page. Takes screenshots of each.
 */
public class FluidSpringClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getServer().runCommand("gamemode survival @a");
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("gamerule doDaylightCycle false");
            ctx.waitTicks(20);
            BlockPos[] at = new BlockPos[1];
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.getInventory().clearContent();
                // A clean floor above the ground, so the picture shows the sources and nothing else
                BlockPos base = player.blockPosition().offset(0, 20, 0);
                var level = player.level();
                for (int x = -4; x <= 4; x++) {
                    for (int z = -3; z <= 5; z++) {
                        level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
                        for (int y = 0; y <= 3; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                }
                at[0] = base;
                level.setBlockAndUpdate(base.offset(-2, 0, 2), ModBlocks.LAVA_SPRING.defaultBlockState());
                level.setBlockAndUpdate(base.offset(-1, 0, 2), ModBlocks.FLUID_INTAKE.defaultBlockState());
                level.setBlockAndUpdate(base.offset(1, 0, 2), ModBlocks.FLUID_INTAKE.defaultBlockState());
                level.setBlockAndUpdate(base.offset(2, 0, 2), ModBlocks.WATER_SPRING.defaultBlockState());
                player.getInventory().setItem(0, new ItemStack(ModBlocks.LAVA_SPRING));
                player.getInventory().setItem(1, new ItemStack(ModBlocks.WATER_SPRING));
                player.getInventory().setSelectedSlot(8);
            });
            ctx.waitTicks(10);
            BlockPos stand = at[0].offset(0, 0, -1);
            world.getServer().runCommand("tp @a " + (stand.getX() + 0.5) + " " + stand.getY() + " " + (stand.getZ() - 0.5) + " 0 30");
            ctx.waitTicks(30);
            ctx.getInput().pressKey(options -> options.keyToggleGui);
            ctx.waitTicks(10);
            System.out.println("[nexus] the infinite lava and water sources beside fluid intakes: " + shot(ctx, "nexus_springs_world"));
            ctx.getInput().pressKey(options -> options.keyToggleGui);

            ctx.getInput().pressKey(options -> options.keyInventory);
            ctx.waitTicks(10);
            System.out.println("[nexus] the infinite sources in the inventory: " + shot(ctx, "nexus_springs_items"));
            ctx.setScreen(() -> null);
            ctx.waitTicks(5);

            // The intake beside the water source has taken its water
            long water = world.getServer().computeOnServer(server -> {
                var level = server.getPlayerList().getPlayers().get(0).level();
                FluidIntakeBlockEntity intake = (FluidIntakeBlockEntity) level.getBlockEntity(at[0].offset(1, 0, 2));
                return intake.bufferVariant().equals(FluidVariant.of(Fluids.WATER)) ? intake.bufferAmount() : -1L;
            });
            check(water > 0, "the Fluid Intake beside the water source holds water: " + water);

            // Its Codex page, with its recipe
            ctx.runOnClient(mc -> net.nexium.guide.GuideBookItem.openScreen.run());
            ctx.waitTicks(5);
            ctx.runOnClient(mc -> ((net.nexium.client.guide.CodexScreen) mc.gui.screen()).open("water_source"));
            ctx.waitTicks(5);
            check(ctx.computeOnClient(mc -> "water_source".equals(((net.nexium.client.guide.CodexScreen) mc.gui.screen()).topic())),
                    "the Codex has a page for the water source");
            RealMouse.moveTo(ctx, 4, 4);
            System.out.println("[nexus] the water source in the codex: " + shot(ctx, "nexus_springs_codex"));
            ctx.setScreen(() -> null);
            ctx.waitTicks(5);
        }
    }

    /** A screenshot with the toasts and chat cleared away, so they are not in the way. */
    private static java.nio.file.Path shot(ClientGameTestContext ctx, String name) {
        ctx.runOnClient(mc -> { mc.gui.toastManager().clear(); mc.gui.hud.getChat().clearMessages(true); });
        ctx.waitTicks(2);
        return ctx.takeScreenshot(name);
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Expected: " + what);
    }
}
