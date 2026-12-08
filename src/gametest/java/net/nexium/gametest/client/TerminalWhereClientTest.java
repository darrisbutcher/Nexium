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

/** The hover tooltip lists the blocks that hold an item, and the Inv / Net button sends crafted items to the network. */
public class TerminalWhereClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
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
                level.setBlockAndUpdate(base.east().north(), Blocks.BARREL.defaultBlockState());
                for (int i = 0; i < 10; i++) ((ChestBlockEntity) level.getBlockEntity(base.east(2))).setItem(i, new ItemStack(Items.OAK_PLANKS, 64));
                ((net.minecraft.world.level.block.entity.BarrelBlockEntity) level.getBlockEntity(base.east().north())).setItem(0, new ItemStack(Items.OAK_PLANKS, 12));
                player.getInventory().clearContent();
            });
            ctx.waitTicks(5);
            ctx.runOnClient(mc -> {
                BlockPos pos = mc.player.blockPosition().offset(0, 0, 3);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            });
            ctx.waitFor(mc -> mc.gui.screen() instanceof AbstractContainerScreen<?> s && s.getMenu() instanceof TerminalMenu);
            ctx.waitTicks(40);
            // Hover the planks (the only item, first cell)
            double[] p = ctx.computeOnClient(mc -> {
                var ac = (AbstractContainerScreen<?>) mc.gui.screen();
                double scale = mc.getWindow().getGuiScale();
                return new double[]{(field(ac, "leftPos") + TerminalMenu.GRID_X + 8) * scale, (field(ac, "topPos") + TerminalMenu.GRID_Y + 8) * scale};
            });
            ctx.getInput().setCursorPos(p[0], p[1]);
            ctx.waitTicks(2);
            ctx.getInput().moveCursor(1, 1);
            ctx.waitTicks(15);
            var reply = ctx.computeOnClient(mc -> {
                var where = ((TerminalMenu) mc.player.containerMenu).whereIs(new ItemStack(Items.OAK_PLANKS));
                return where == null ? "none" : where.lines().size() + " lines, " + where.lines().get(0).name().getString() + " " + where.lines().get(0).count();
            });
            System.out.println("WHERE " + reply);
            if (!reply.startsWith("2 lines, Chest 640")) throw new AssertionError("expected the chest then the barrel, got " + reply);
            ctx.takeScreenshot("terminal_where_tooltip");
            // The button: starts on Inv, one click makes it Net
            if (ctx.computeOnClient(mc -> ((TerminalMenu) mc.player.containerMenu).craftsToNetwork())) throw new AssertionError("the default should be the inventory");
            ctx.runOnClient(mc -> mc.gameMode.handleInventoryButtonClick(mc.player.containerMenu.containerId, TerminalMenu.TOGGLE_CRAFT_DESTINATION));
            ctx.waitTicks(10);
            if (!ctx.computeOnClient(mc -> ((TerminalMenu) mc.player.containerMenu).craftsToNetwork())) throw new AssertionError("the button should now send crafts to the network");
            // Rest the mouse on the button for its tooltip
            double[] b = ctx.computeOnClient(mc -> {
                var ac = (AbstractContainerScreen<?>) mc.gui.screen();
                double scale = mc.getWindow().getGuiScale();
                return new double[]{(field(ac, "leftPos") + 17) * scale, (field(ac, "topPos") + TerminalMenu.craftingTop(((TerminalMenu) ac.getMenu()).rows()) + 47) * scale};
            });
            ctx.getInput().setCursorPos(b[0], b[1]);
            ctx.waitTicks(2);
            ctx.getInput().moveCursor(1, 1);
            ctx.waitTicks(40);
            ctx.takeScreenshot("terminal_craft_to_network");
        }
    }

    private static int field(Object o, String name) {
        try {
            var f = AbstractContainerScreen.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.getInt(o);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
