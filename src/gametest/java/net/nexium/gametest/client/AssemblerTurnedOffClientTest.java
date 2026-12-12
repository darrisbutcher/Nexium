package net.nexium.gametest.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.nexium.client.screen.AssemblerListScreen;
import net.nexium.client.screen.ConfigScreen;
import net.nexium.client.screen.QuestScreen;
import net.nexium.essentials.assembler.Buildable;
import net.nexium.essentials.assembler.FarmAssemblerBlockEntity;
import net.nexium.essentials.assembler.FarmAssemblerMenu;
import net.nexium.essentials.assembler.TurnedOff;
import net.nexium.essentials.client.FarmAssemblerScreen;
import net.nexium.essentials.client.FarmScreen;
import net.nexium.essentials.client.HostileMobSwitchScreen;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.essentials.farm.FarmBlockEntity;
import net.nexium.essentials.farm.FarmData;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.essentials.hostile.HostileMobSwitch;
import net.nexium.essentials.registry.ModBlocks;
import net.nexium.quest.QuestBook;
import net.nexium.quest.QuestBook.Quest;
import net.nexium.quest.Quests;
import net.nexium.util.Menus;

import java.util.ArrayList;
import java.util.List;

/**
 * Turning things the Farm Assembler makes off, in a real game: the farms settings page has the list, a real click opens it, and real
 * clicks turn the Gem Farm and the Hostile Mob Switch off. Within a second the Assembler no longer lists them, a placed Gem Farm says
 * it is turned off and does nothing, the Hostile Mob Switch lets mobs spawn and its button cannot be pressed, and their quests are
 * gone from the book. With everything off the Assembler says there is nothing to make; "Turn all on" brings it all back. Takes
 * screenshots of each. The setting is always emptied again at the end.
 */
public class AssemblerTurnedOffClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        NexusConfig.get().assemblerDisabled = new ArrayList<>();
        NexusConfig.save();
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getServer().runCommand("gamemode survival @a");
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("gamerule doDaylightCycle false");
            ctx.waitTicks(20);
            BlockPos[] at = new BlockPos[1];
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.getInventory().clearContent();
                BlockPos base = player.blockPosition();
                var level = player.level();
                for (int x = -3; x <= 3; x++) for (int z = 1; z <= 6; z++) for (int y = 0; y <= 3; y++) {
                    level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
                at[0] = base;
                level.setBlockAndUpdate(base.offset(-2, 0, 3), ModBlocks.FARM_ASSEMBLER.defaultBlockState());
                level.setBlockAndUpdate(base.offset(0, 0, 3), ModBlocks.FARMS.get(FarmKind.GEM).defaultBlockState());
                level.setBlockAndUpdate(base.offset(2, 0, 3), ModBlocks.HOSTILE_MOB_SWITCH.defaultBlockState());
                // The switch was keeping mobs away before it was turned off
                HostileMobSwitch.get(server).setBlocking(true);
            });
            ctx.waitTicks(10);

            // The farms settings page has the list; a real click on its button opens it
            ctx.runOnClient(mc -> mc.gui.setScreen(new ConfigScreen(null)));
            ctx.waitTicks(3);
            ctx.runOnClient(mc -> ((ConfigScreen) mc.gui.screen()).showGroup("farms"));
            ctx.waitTicks(3);
            int[] edit = ctx.computeOnClient(mc -> ((ConfigScreen) mc.gui.screen()).controlCentre("assemblerDisabled"));
            check(edit != null, "the farms page has the Farm Assembler list");
            RealMouse.moveTo(ctx, edit);
            ctx.waitTicks(3);
            System.out.println("[nexus] settings, the farm assembler list row: " + shot(ctx, "nexus_turnoff_settings_row"));
            RealMouse.leftClick(ctx, edit);
            ctx.waitTicks(3);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof AssemblerListScreen), "clicking it opens the list");
            List<String> ids = ctx.computeOnClient(mc -> ((AssemblerListScreen) mc.gui.screen()).ids());
            List<String> all = ctx.computeOnClient(mc -> FarmData.buildables().stream().map(Buildable::id).toList());
            check(ids.equals(all), "the list has everything the Assembler makes, in its order: " + ids);
            check(ids.contains("gem") && ids.contains("hostile_switch") && ids.contains("librarian") && ids.contains("diamond_aiot")
                    && ids.contains("nexium_test:ruby_farm"), "farms, the Librarian, the switch, the AIOTs and the data-pack farms are all on it");
            check(ctx.computeOnClient(mc -> !((AssemblerListScreen) mc.gui.screen()).isOff("gem")), "everything starts on");

            // Real clicks turn the Gem Farm and the Hostile Mob Switch off
            for (String id : List.of("gem", "hostile_switch")) {
                RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((AssemblerListScreen) mc.gui.screen()).buttonCentre(id)));
                ctx.waitTicks(2);
                check(ctx.computeOnClient(mc -> ((AssemblerListScreen) mc.gui.screen()).isOff(id)), "a click turns " + id + " off");
            }
            check(NexusConfig.get().assemblerDisabled.equals(List.of("gem", "hostile_switch")), "and the setting holds both: "
                    + NexusConfig.get().assemblerDisabled);
            RealMouse.moveTo(ctx, ctx.computeOnClient(mc -> ((AssemblerListScreen) mc.gui.screen()).buttonCentre("gem")));
            ctx.waitTicks(3);
            System.out.println("[nexus] the farm assembler list, two turned off: " + shot(ctx, "nexus_turnoff_list"));
            // Back to the settings page, which counts them
            ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
            ctx.waitTicks(3);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof ConfigScreen), "Escape goes back to the settings page");
            RealMouse.moveTo(ctx, 4, 4);
            System.out.println("[nexus] settings, two turned off: " + shot(ctx, "nexus_turnoff_settings_count"));
            ctx.runOnClient(mc -> mc.gui.setScreen(null));

            // The world picks the change up within a second
            ctx.waitTicks(30);
            check(world.getServer().computeOnServer(server -> TurnedOff.isOff("gem") && TurnedOff.hostileSwitchOff()), "the world has them turned off");
            check(ctx.computeOnClient(mc -> Buildable.all().stream().noneMatch(b -> b.id().equals("gem") || b.id().equals("hostile_switch"))),
                    "the Assembler's list no longer has them");

            // The Assembler, scrolled to where the Gem Farm was
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                BlockPos pos = at[0].offset(-2, 0, 3);
                FarmAssemblerBlockEntity assembler = (FarmAssemblerBlockEntity) player.level().getBlockEntity(pos);
                Menus.open(player, Component.translatable("block.nexium.farm_assembler"), pos, (id, inventory, p) -> new FarmAssemblerMenu(id, inventory, assembler));
            });
            ctx.waitTicks(10);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof FarmAssemblerScreen), "the Assembler opens");
            int before = all.indexOf("gem") - 1;
            ctx.runOnClient(mc -> ((FarmAssemblerScreen) mc.gui.screen()).setListScroll(Math.max(0, before - 2)));
            RealMouse.moveTo(ctx, 4, 4);
            ctx.waitTicks(3);
            System.out.println("[nexus] the farm assembler without the gem farm: " + shot(ctx, "nexus_turnoff_assembler"));
            ctx.runOnClient(mc -> mc.player.closeContainer());
            ctx.waitTicks(5);

            // A placed Gem Farm, powered, says it is turned off and makes nothing
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                FarmBlockEntity farm = (FarmBlockEntity) player.level().getBlockEntity(at[0].offset(0, 0, 3));
                farm.energy().set(farm.energy().capacity());
                player.openMenu(farm);
            });
            ctx.waitTicks(40);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof FarmScreen), "the Gem Farm's screen opens");
            check(ctx.computeOnClient(mc -> ((FarmScreen) mc.gui.screen()).getMenu().turnedOff()), "it says it is turned off");
            check(world.getServer().computeOnServer(server -> ((FarmBlockEntity) server.getPlayerList().getPlayers().get(0).level()
                    .getBlockEntity(at[0].offset(0, 0, 3))).progress()) == 0, "and does not work, power or not");
            RealMouse.moveTo(ctx, 4, 4);
            System.out.println("[nexus] a turned off gem farm: " + shot(ctx, "nexus_turnoff_gem_farm"));
            ctx.runOnClient(mc -> mc.player.closeContainer());
            ctx.waitTicks(5);

            // The Hostile Mob Switch lets mobs spawn, says why, and its button does nothing
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                BlockPos pos = at[0].offset(2, 0, 3);
                player.level().getBlockState(pos).useWithoutItem(player.level(), player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            });
            ctx.waitTicks(10);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof HostileMobSwitchScreen), "the switch's screen opens");
            check(world.getServer().computeOnServer(server -> !HostileMobSwitch.blocking(server.overworld())), "mobs spawn again while it is turned off");
            check(ctx.computeOnClient(mc -> !((HostileMobSwitchScreen) mc.gui.screen()).showsBlocking()), "the screen does not say it keeps them away");
            check(ctx.computeOnClient(mc -> !((HostileMobSwitchScreen) mc.gui.screen()).buttonActive()), "its button cannot be pressed");
            RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((HostileMobSwitchScreen) mc.gui.screen()).buttonCentre()));
            ctx.waitTicks(5);
            check(world.getServer().computeOnServer(server -> HostileMobSwitch.get(server).isBlocking()), "a click changes nothing: what it was set to is kept");
            RealMouse.moveTo(ctx, 4, 4);
            System.out.println("[nexus] a turned off hostile mob switch: " + shot(ctx, "nexus_turnoff_hostile_switch"));
            ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
            ctx.waitTicks(5);

            // Their quests leave the book
            Quest gem = QuestBook.find("morefarms.gem"), hostile = QuestBook.find("farms.hostile_switch"), cane = QuestBook.find("farms.sugar_cane");
            world.getServer().runOnServer(server -> Quests.send(server.getPlayerList().getPlayers().get(0), true));
            ctx.waitTicks(5);
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof QuestScreen), "the quest book opens");
            int farms = chapter("farms"), moreFarms = chapter("morefarms");
            ctx.runOnClient(mc -> ((QuestScreen) mc.gui.screen()).showChapter(farms));
            ctx.waitTicks(3);
            check(ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).nodeAt(hostile) == null), "the Farms chapter has no Hostile Mob Switch quest");
            check(ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).nodeAt(cane) != null), "but keeps the others");
            RealMouse.moveTo(ctx, 4, 4);
            System.out.println("[nexus] quests, farms without the switch: " + shot(ctx, "nexus_turnoff_quests_farms"));
            ctx.runOnClient(mc -> ((QuestScreen) mc.gui.screen()).showChapter(moreFarms));
            ctx.waitTicks(3);
            check(ctx.computeOnClient(mc -> ((QuestScreen) mc.gui.screen()).nodeAt(gem) == null), "the More Farms chapter has no Gem Farm quest");
            System.out.println("[nexus] quests, more farms without the gem farm: " + shot(ctx, "nexus_turnoff_quests_morefarms"));
            ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
            ctx.waitTicks(5);

            // With everything off the Assembler says there is nothing to make
            ctx.runOnClient(mc -> mc.gui.setScreen(new AssemblerListScreen(null, net.nexium.essentials.config.ConfigSchema.ENTRIES.stream()
                    .filter(e -> e.field().equals("assemblerDisabled")).findFirst().orElseThrow())));
            ctx.waitTicks(3);
            ctx.runOnClient(mc -> {
                AssemblerListScreen list = (AssemblerListScreen) mc.gui.screen();
                for (String id : list.ids()) if (!list.isOff(id)) list.toggle(id);
            });
            ctx.runOnClient(mc -> mc.gui.setScreen(null));
            ctx.waitTicks(30);
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                BlockPos pos = at[0].offset(-2, 0, 3);
                FarmAssemblerBlockEntity assembler = (FarmAssemblerBlockEntity) player.level().getBlockEntity(pos);
                Menus.open(player, Component.translatable("block.nexium.farm_assembler"), pos, (id, inventory, p) -> new FarmAssemblerMenu(id, inventory, assembler));
            });
            ctx.waitTicks(10);
            check(ctx.computeOnClient(mc -> Buildable.all().isEmpty()), "with everything off nothing is listed");
            check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof FarmAssemblerScreen), "the Assembler still opens");
            RealMouse.moveTo(ctx, 4, 4);
            System.out.println("[nexus] the farm assembler with everything off: " + shot(ctx, "nexus_turnoff_assembler_nothing"));
            ctx.runOnClient(mc -> mc.player.closeContainer());
            ctx.waitTicks(5);

            // "Turn all on", clicked for real, brings it all back
            ctx.runOnClient(mc -> mc.gui.setScreen(new AssemblerListScreen(null, net.nexium.essentials.config.ConfigSchema.ENTRIES.stream()
                    .filter(e -> e.field().equals("assemblerDisabled")).findFirst().orElseThrow())));
            ctx.waitTicks(3);
            RealMouse.moveTo(ctx, 4, 4);
            System.out.println("[nexus] the farm assembler list, everything off: " + shot(ctx, "nexus_turnoff_list_all_off"));
            RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((AssemblerListScreen) mc.gui.screen()).allOnCentre()));
            ctx.waitTicks(3);
            check(NexusConfig.get().assemblerDisabled.isEmpty(), "Turn all on empties the setting");
            ctx.runOnClient(mc -> mc.gui.setScreen(null));
            ctx.waitTicks(30);
            check(ctx.computeOnClient(mc -> Buildable.all().size()) == all.size(), "and the Assembler lists everything again");
            check(world.getServer().computeOnServer(server -> HostileMobSwitch.blocking(server.overworld())), "the switch keeps mobs away again, as it was set");
        } finally {
            NexusConfig.get().assemblerDisabled = new ArrayList<>();
            NexusConfig.save();
        }
    }

    /** Where a chapter is in the book as it is played now (without the chapters left empty). */
    private static int chapter(String id) {
        List<QuestBook.Chapter> book = QuestBook.inPlay();
        for (int i = 0; i < book.size(); i++) if (book.get(i).id().equals(id)) return i;
        throw new AssertionError("Expected: the " + id + " chapter in the book");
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
