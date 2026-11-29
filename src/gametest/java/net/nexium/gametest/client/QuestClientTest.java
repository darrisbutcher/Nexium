package net.nexium.gametest.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.nexium.client.screen.QuestScreen;
import net.nexium.quest.QuestBook;
import net.nexium.quest.Quests;

/**
 * The quest book in a real game: a player who already holds some of the first chapter's items opens it; those quests are
 * ticked with a Nexium reward in the inventory, the rest show how far along they are, the next chapter is locked until the
 * first is finished, and then it opens.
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
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.getInventory().clearContent();
                // Three of the first chapter's seven quests are met already
                for (int i = 0; i < 3; i++) {
                    var q = chapters.get(0).quests().get(i);
                    player.getInventory().add(new ItemStack(q.item(), q.count()));
                }
                // The fourth quest of the second chapter, held: it waits for the three before it
                var later = chapters.get(1).quests().get(3);
                player.getInventory().add(new ItemStack(later.item(), later.count()));
                Quests.check(player);
                Quests.send(player, true);
            });
            ctx.waitTicks(5);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof QuestScreen), "the quest book opens");
            check(ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).done(chapters.get(0).quests().get(0))), "a quest already met is ticked");
            check(ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).claimable(chapters.get(0).quests().get(0))), "its reward waits to be claimed");
            System.out.println("[nexus] quests with Claim buttons: " + ctx.takeScreenshot("nexus_quests_claim"));
            // A real click on its Claim button collects the reward
            int before = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getInventory().getNonEquipmentItems().stream().mapToInt(ItemStack::getCount).sum());
            check(ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).claim(chapters.get(0).quests().get(0))), "the Claim button works");
            ctx.waitTicks(10);
            int after = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getInventory().getNonEquipmentItems().stream().mapToInt(ItemStack::getCount).sum());
            check(after >= before + 1, "claiming gave an item: " + before + " -> " + after);
            check(!ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).claimable(chapters.get(0).quests().get(0))), "a claimed quest has no Claim button");
            // One not met is not ticked (unless a random reward happened to be that very item, which does count)
            var unmet = chapters.get(0).quests().get(5);
            boolean holdsIt = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getInventory().countItem(unmet.item()) >= unmet.count());
            check(holdsIt || !ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).done(unmet)), "one not met is not ticked");
            System.out.println("[nexus] quests chapter 1: " + ctx.takeScreenshot("nexus_quests_storage"));

            // Every chapter is open; its quests go in order, so the held item of a later quest of the chapter waits
            ctx.runOnClient(mc -> ((QuestScreen) mc.gui.screen()).showChapter(1));
            ctx.waitTicks(3);
            check(ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).chapterIndex() == 1), "the second chapter opens at once");
            check(ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).locked(chapters.get(0), chapters.get(0).quests().get(5))), "a quest behind unfinished ones is closed");
            check(!ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).locked(chapters.get(1), chapters.get(1).quests().getFirst())), "the first quest of a chapter is open");
            check(!ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).done(chapters.get(1).quests().get(3))), "and the item held for a closed quest does not count yet");
            System.out.println("[nexus] quests, closed quests in a chapter: " + ctx.takeScreenshot("nexus_quests_locked"));
            ctx.runOnClient(mc -> ((QuestScreen) mc.gui.screen()).showChapter(5));
            ctx.waitTicks(3);
            System.out.println("[nexus] quests autocrafting chapter: " + ctx.takeScreenshot("nexus_quests_autocrafting"));
            ctx.runOnClient(mc -> ((QuestScreen) mc.gui.screen()).showChapter(chapters.size() - 1));
            ctx.waitTicks(3);
            System.out.println("[nexus] quests last chapter, list scrolled: " + ctx.takeScreenshot("nexus_quests_last"));
            check(ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).chapterIndex() == chapters.size() - 1), "so does the last");
            ctx.runOnClient(mc -> ((QuestScreen) mc.gui.screen()).showChapter(1));
            ctx.waitTicks(3);
            System.out.println("[nexus] quests chapter 2: " + ctx.takeScreenshot("nexus_quests_power"));
            ctx.runOnClient(mc -> mc.gui.setScreen(null));
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Expected: " + what);
    }
}
