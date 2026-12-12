package net.nexium.gametest.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.nexium.client.screen.QuestScreen;
import net.nexium.quest.QuestBook;
import net.nexium.quest.QuestBook.Quest;
import net.nexium.quest.Quests;

import java.util.function.Function;

/**
 * The quest book in a real game: a player who already holds a few Storage items opens it. Those quests are done and turn gold; a
 * real click on one claims its reward. A quest whose needs are not done is locked, an item held for it does not count yet, a quest
 * that waits on another chapter shows what it needs when hovered, and the big Nexium map moves with a drag and the mouse wheel.
 */
public class QuestClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getServer().runCommand("gamemode survival @a");
            ctx.waitTicks(20);
            // Joining a world puts every Nexium recipe in the recipe book
            check(world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getRecipeBook()
                            .contains(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, net.nexium.Nexium.id("conduit_wrench")))),
                    "the Nexium recipes are unlocked when a world starts");
            var chapters = QuestBook.chapters();
            Quest connector = QuestBook.find("storage.connector"), drawer = QuestBook.find("storage.drawer"), controller = QuestBook.find("storage.controller"),
                    drive = QuestBook.find("storage.drive"), backpack = QuestBook.find("backpack.backpack"), feeding = QuestBook.find("backpack.feeding"),
                    ironCell = QuestBook.find("batteries.iron_cell");
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.getInventory().clearContent();
                // The Connector and a Drawer need nothing, and the Controller needs the Drawer: all three finish
                for (Quest q : new Quest[]{connector, drawer, controller}) player.getInventory().add(new ItemStack(q.item(), q.count()));
                // The Feeding module, held: it waits for the Backpack
                player.getInventory().add(new ItemStack(feeding.item(), feeding.count()));
                Quests.check(player);
                Quests.send(player, true);
            });
            ctx.waitTicks(5);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof QuestScreen), "the quest book opens");
            ctx.runOnClient(mc -> screen(mc).showChapter(0));
            ctx.waitTicks(3);
            check(on(ctx, s -> s.done(connector) && s.done(drawer) && s.done(controller)), "the quests already met are done, the Controller after its Drawer");
            check(on(ctx, s -> s.claimable(connector)), "their rewards wait to be claimed");
            check(on(ctx, s -> s.locked(drive) && !s.done(drive)), "the Disk Drive waits for the Crafting Terminal");
            System.out.println("[nexus] quests, storage map with rewards to claim: " + ctx.takeScreenshot("nexus_quests_claim"));

            // A real click on the Connector's gold icon collects its reward
            int before = held(world);
            hover(ctx, connector);
            ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitTicks(10);
            check(held(world) >= before + 1, "clicking a gold quest gave an item: " + before + " -> " + held(world));
            check(!on(ctx, s -> s.claimable(connector)), "a claimed quest is no longer gold");
            System.out.println("[nexus] quests, storage map: " + ctx.takeScreenshot("nexus_quests_storage"));

            // The Backpack chapter: the Backpack is open, the modules wait for it, and the held Feeding module does not count yet
            ctx.runOnClient(mc -> screen(mc).showChapter(1));
            ctx.waitTicks(3);
            check(on(ctx, s -> s.chapterIndex() == 1), "the second chapter opens at once");
            check(on(ctx, s -> !s.locked(backpack)), "a quest that needs nothing is open");
            check(on(ctx, s -> s.locked(feeding) && !s.done(feeding)), "and the item held for a closed quest does not count yet");
            System.out.println("[nexus] quests, backpack map: " + ctx.takeScreenshot("nexus_quests_backpack"));

            // Batteries: the Iron Cell waits on the Iron Battery of the Power chapter, and says so when hovered
            ctx.runOnClient(mc -> screen(mc).showChapter(chapters.indexOf(QuestBook.chapters().stream().filter(c -> c.id().equals("batteries")).findFirst().orElseThrow())));
            ctx.waitTicks(3);
            check(on(ctx, s -> s.locked(ironCell)), "a quest that waits on another chapter is locked");
            hover(ctx, ironCell);
            ctx.waitTicks(3);
            System.out.println("[nexus] quests, a quest that needs another chapter: " + ctx.takeScreenshot("nexus_quests_needs_other_chapter"));
            ctx.runOnClient(mc -> screen(mc).showChapter(3));
            ctx.waitTicks(3);
            System.out.println("[nexus] quests, power map: " + ctx.takeScreenshot("nexus_quests_power"));

            // The last chapter, Nexium, is taller than the panel: it opens on the Nexium Ingots quest (the open one), with its far corner out of sight
            Quest ingots = QuestBook.find("nexium.ingots"), far = QuestBook.find("nexium.nautilus_armor");
            ctx.runOnClient(mc -> screen(mc).showChapter(chapters.size() - 1));
            ctx.waitTicks(3);
            check(on(ctx, s -> s.chapterIndex() == chapters.size() - 1), "the last chapter opens too");
            check(on(ctx, s -> s.inView(ingots)), "the map opens on the quest that is open");
            check(!on(ctx, s -> s.inView(far)), "the Nautilus Armor quest starts out of sight");
            System.out.println("[nexus] quests, the big Nexium map: " + ctx.takeScreenshot("nexus_quests_nexium"));
            // A drag moves it up a little, and the wheel the rest of the way
            hover(ctx, ingots);
            int[] start = ctx.computeOnClient(mc -> screen(mc).nodeAt(far));
            ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            double scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
            for (int i = 0; i < 3; i++) {
                ctx.getInput().moveCursor(0, -8 * scale);
                ctx.waitTicks(1);
            }
            ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitTicks(3);
            int[] dragged = ctx.computeOnClient(mc -> screen(mc).nodeAt(far));
            check(dragged[1] < start[1], "a drag moved the map up: " + start[1] + " -> " + dragged[1]);
            ctx.getInput().scroll(-3);
            ctx.waitTicks(3);
            int[] scrolled = ctx.computeOnClient(mc -> screen(mc).nodeAt(far));
            check(scrolled[1] < dragged[1], "the wheel moved it further: " + dragged[1] + " -> " + scrolled[1]);
            check(on(ctx, s -> s.inView(far)), "the far corner is in sight now");
            System.out.println("[nexus] quests, the Nexium map moved: " + ctx.takeScreenshot("nexus_quests_nexium_moved"));
            // Every chapter's map, with the mouse out of the way
            ctx.getInput().setCursorPos(2, 2);
            for (int i = 0; i < chapters.size(); i++) {
                final int index = i;
                ctx.runOnClient(mc -> screen(mc).showChapter(index));
                ctx.waitTicks(2);
                System.out.println("[nexus] quests, map of " + chapters.get(i).id() + ": " + ctx.takeScreenshot("nexus_quests_map_" + chapters.get(i).id()));
            }
            ctx.runOnClient(mc -> mc.gui.setScreen(null));
        }
    }

    private static QuestScreen screen(net.minecraft.client.Minecraft mc) {
        return (QuestScreen) mc.gui.screen();
    }

    private static boolean on(ClientGameTestContext ctx, Function<QuestScreen, Boolean> what) {
        return ctx.computeOnClient(mc -> what.apply(screen(mc)));
    }

    /** Puts the mouse on the middle of a quest's icon in the shown chapter. */
    private static void hover(ClientGameTestContext ctx, Quest q) {
        double[] at = ctx.computeOnClient(mc -> {
            int[] node = screen(mc).nodeAt(q);
            double scale = mc.getWindow().getGuiScale();
            return new double[]{(node[0] + 11) * scale, (node[1] + 11) * scale};
        });
        ctx.getInput().setCursorPos(at[0], at[1]);
        ctx.waitTicks(2);
    }

    private static int held(TestSingleplayerContext world) {
        return world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getInventory().getNonEquipmentItems().stream().mapToInt(ItemStack::getCount).sum());
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Expected: " + what);
    }
}
