package net.nexium.gametest.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.resources.Identifier;

/**
 * The Nexium tab on the real advancements screen: after a moment in a world every node is done (the tick
 * trigger), and the screen opens on the Nexium tab. Takes a screenshot of it.
 */
public class AdvancementTabClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            ctx.waitTicks(40);
            Identifier rootId = Identifier.fromNamespaceAndPath("nexium", "guide/root");
            // [how many nodes the client knows, how many of them are done]: adding a node must not need this test to change
            long[] nodes = ctx.computeOnClient(mc -> {
                var advancements = mc.player.connection.getAdvancements();
                var all = advancements.progress().entrySet().stream()
                        .filter(e -> e.getKey().id().getNamespace().equals("nexium") && e.getKey().id().getPath().startsWith("guide/"))
                        .toList();
                return new long[] {all.size(), all.stream().filter(e -> e.getValue().isDone()).count()};
            });
            check(nodes[0] >= 33, "the whole Nexium map (at least 33 nodes) reached the client, got " + nodes[0]);
            check(nodes[1] == nodes[0], "every Nexium node is done from the start, got " + nodes[1] + " of " + nodes[0]);

            ctx.setScreen(() -> {
                var advancements = ctx.computeOnClient(mc -> mc.player.connection.getAdvancements());
                AdvancementHolder root = advancements.get(rootId);
                advancements.setSelectedTab(root, false);
                return new AdvancementsScreen(advancements);
            });
            ctx.waitTicks(10);
            System.out.println("[nexus] advancement tab: " + ctx.takeScreenshot("nexus_advancement_tab"));
            ctx.setScreen(() -> null);
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Expected: " + what);
    }
}
