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
import net.nexium.client.screen.CraftingTerminalScreen;
import net.nexium.registry.ModBlocks;
import net.nexium.registry.ModItems;
import net.nexium.terminal.TerminalMenu;

import java.util.List;

/**
 * The terminal's search: several words work together, {@code @mod} looks at the mod, {@code #tag} at the item's tags and
 * {@code $text} at its tooltip; a leading {@code -} leaves matches out and quotes keep a phrase together.
 */
public class TerminalSearchClientTest implements FabricClientGameTest {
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
                ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(base.east(2));
                chest.setItem(0, new ItemStack(Items.OAK_PLANKS, 64));
                chest.setItem(1, new ItemStack(Items.SPRUCE_PLANKS, 64));
                chest.setItem(2, new ItemStack(Items.OAK_LOG, 64));
                chest.setItem(3, new ItemStack(Items.IRON_INGOT, 40));
                chest.setItem(4, new ItemStack(ModItems.NEXIUM_INGOT, 9));
                chest.setItem(5, new ItemStack(Items.DIAMOND, 7));
                // Its name says nothing about "c418": only the tooltip does
                chest.setItem(6, new ItemStack(Items.MUSIC_DISC_13));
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

            check(ctx, "", List.of("Diamond", "Iron Ingot", "Music Disc", "Nexium Ingot", "Oak Log", "Oak Planks", "Spruce Planks"));
            check(ctx, "planks", List.of("Oak Planks", "Spruce Planks"));
            check(ctx, "ingot iron", List.of("Iron Ingot"));
            check(ctx, "\"iron ingot\"", List.of("Iron Ingot"));
            check(ctx, "\"ingot iron\"", List.of());
            check(ctx, "@nexium", List.of("Nexium Ingot"));
            check(ctx, "-@minecraft", List.of("Nexium Ingot"));
            check(ctx, "@minecraft ingot", List.of("Iron Ingot"));
            check(ctx, "#planks", List.of("Oak Planks", "Spruce Planks"));
            check(ctx, "#minecraft:logs", List.of("Oak Log"));
            check(ctx, "#planks -spruce", List.of("Oak Planks"));
            check(ctx, "$c418", List.of("Music Disc"));
            check(ctx, "-$c418 @minecraft", List.of("Diamond", "Iron Ingot", "Oak Log", "Oak Planks", "Spruce Planks"));
            // A prefix with nothing after it yet changes nothing
            check(ctx, "@", List.of("Diamond", "Iron Ingot", "Music Disc", "Nexium Ingot", "Oak Log", "Oak Planks", "Spruce Planks"));

            // A look at it for the screenshots: a tag search, then the help the search box shows on hover
            ctx.runOnClient(mc -> ((CraftingTerminalScreen) mc.gui.screen()).setSearchText("#planks"));
            ctx.waitTicks(5);
            double[] box = ctx.computeOnClient(mc -> {
                int[] b = ((CraftingTerminalScreen) mc.gui.screen()).searchBounds();
                double scale = mc.getWindow().getGuiScale();
                return new double[]{(b[0] + b[2] / 2.0) * scale, (b[1] + b[3] / 2.0) * scale};
            });
            ctx.getInput().setCursorPos(box[0], box[1]);
            ctx.waitTicks(2);
            ctx.getInput().moveCursor(1, 1);
            ctx.waitTicks(40);
            ctx.takeScreenshot("terminal_search_help");
        }
    }

    private static void check(ClientGameTestContext ctx, String query, List<String> expected) {
        ctx.runOnClient(mc -> ((CraftingTerminalScreen) mc.gui.screen()).setSearchText(query));
        ctx.waitTicks(4);
        List<String> names = ctx.computeOnClient(mc -> ((CraftingTerminalScreen) mc.gui.screen()).gridNames());
        List<String> sorted = names.stream().sorted().toList();
        if (!sorted.equals(expected)) {
            throw new AssertionError("searching \"" + query + "\" should show " + expected + " but shows " + sorted);
        }
    }
}
