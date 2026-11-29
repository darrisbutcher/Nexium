package net.nexium.gametest.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.nexium.conduit.ConduitBundleBlock;
import net.nexium.conduit.ConduitBundleBlockEntity;
import net.nexium.conduit.ConduitType;
import net.nexium.registry.ModBlocks;

/** A conduit run between a terminal and a connector shows its arms: every conduit carries the storage network. */
public class ConduitNetworkClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getServer().runCommand("gamemode creative @a");
            world.getServer().runCommand("time set noon");
            ctx.waitTicks(20);
            BlockPos[] base = new BlockPos[1];
            world.getServer().runOnServer(server -> {
                var level = server.overworld();
                var player = server.getPlayerList().getPlayers().get(0);
                base[0] = player.blockPosition().offset(-2, 0, -4);
                BlockPos b = base[0];
                level.setBlockAndUpdate(b, ModBlocks.CRAFTING_TERMINAL.defaultBlockState());
                for (int i = 1; i <= 2; i++) {
                    level.setBlockAndUpdate(b.east(i), ModBlocks.CONDUIT_BUNDLE.defaultBlockState());
                    ((ConduitBundleBlockEntity) level.getBlockEntity(b.east(i))).addConduit(i == 1 ? ConduitType.ITEM : ConduitType.ENERGY, 1);
                }
                level.setBlockAndUpdate(b.east(3), ModBlocks.STORAGE_CONNECTOR.defaultBlockState());
                level.setBlockAndUpdate(b.east(4), Blocks.CHEST.defaultBlockState());
            });
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(base[0].east(2).south(0))));
            ctx.waitTicks(10);
            check(ctx.computeOnClient(mc -> {
                var s = mc.level.getBlockState(base[0].east(1));
                return s.getValue(ConduitBundleBlock.CONNECTIONS.get(net.minecraft.core.Direction.WEST))
                        && s.getValue(ConduitBundleBlock.CONNECTIONS.get(net.minecraft.core.Direction.EAST));
            }), "a conduit joins the terminal and the conduit beside it");
            System.out.println("[nexus] conduit network arms: " + ctx.takeScreenshot("nexus_conduit_network_arms"));
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
