package net.nexium.gametest.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.nexium.registry.ModBlocks;
import net.nexium.terminal.TerminalMenu;

/** With JEI installed (run with -PwithJei): R over an item in the Crafting Terminal's grid opens JEI's recipes for it, U its uses. */
public class JeiTerminalLookupClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("jei")) {
            System.out.println("[nexium] JEI is not installed: skipping");
            return;
        }
        ctx.getInput().resizeWindow(1920, 1080);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getServer().runCommand("gamemode creative @a");
            ctx.waitTicks(20);
            world.getServer().runOnServer(server -> {
                var level = server.overworld();
                var player = server.getPlayerList().getPlayers().get(0);
                BlockPos base = player.blockPosition().offset(0, 0, 3);
                level.setBlockAndUpdate(base, ModBlocks.CRAFTING_TERMINAL.defaultBlockState());
                level.setBlockAndUpdate(base.east(), ModBlocks.STORAGE_CONNECTOR.defaultBlockState());
                level.setBlockAndUpdate(base.east(2), Blocks.CHEST.defaultBlockState());
                ((ChestBlockEntity) level.getBlockEntity(base.east(2))).setItem(0, new ItemStack(Items.DIAMOND, 7));
            });
            ctx.waitTicks(5);
            ctx.runOnClient(mc -> {
                BlockPos pos = mc.player.blockPosition().offset(0, 0, 3);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            });
            ctx.waitFor(mc -> mc.gui.screen() instanceof AbstractContainerScreen<?> s && s.getMenu() instanceof TerminalMenu);
            ctx.waitTicks(40);
            for (int key : new int[]{com.mojang.blaze3d.platform.InputConstants.KEY_R, com.mojang.blaze3d.platform.InputConstants.KEY_U}) {
                double[] p = ctx.computeOnClient(mc -> {
                    var s = (net.nexium.client.screen.CraftingTerminalScreen) mc.gui.screen();
                    double scale = mc.getWindow().getGuiScale();
                    return new double[]{(field(s, "leftPos") + TerminalMenu.GRID_X + 8) * scale, (field(s, "topPos") + TerminalMenu.GRID_Y + 8) * scale};
                });
                ctx.getInput().setCursorPos(p[0], p[1]);
                ctx.waitTicks(5);
                ctx.getInput().pressKey(key);
                ctx.waitTicks(10);
                String screen = ctx.computeOnClient(mc -> mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getName());
                System.out.println("[nexium] after " + (key == com.mojang.blaze3d.platform.InputConstants.KEY_R ? "R" : "U") + " over the terminal's diamond: " + screen);
                if (!screen.contains("RecipesGui")) throw new AssertionError("Expected: JEI's recipe screen opens over the terminal's diamond, got " + screen);
                ctx.takeScreenshot("terminal_jei_" + (key == com.mojang.blaze3d.platform.InputConstants.KEY_R ? "recipes" : "uses"));
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
                ctx.waitTicks(10);
            }
        }
    }

    private static int field(Object screen, String name) {
        try {
            var f = AbstractContainerScreen.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.getInt(screen);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
