package net.nexium.gametest.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.nexium.essentials.client.FarmOutputsScreen;
import net.nexium.essentials.client.FarmScreen;
import net.nexium.essentials.farm.FarmBlockEntity;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.essentials.farm.FarmOutputs;
import net.nexium.essentials.registry.ModBlocks;

/**
 * The Outputs menu of a farm, clicked the way a player does it (the real mouse): the Generator's button opens it, a click on a slot
 * picks or drops that item (the farm on the server follows), All and None, Done and Escape go back to the farm, and the farm's screen
 * shows what is picked. A Monster Farm (every drop picked to begin with) and a Slime Farm (one product: no button) are looked at too.
 */
public class FarmOutputsClientPart {
    private BlockPos generator, monster, slime;

    /** Runs in the world the group's test made (see the All* test); the window is resized and the world is made there. */
    void part(ClientGameTestContext ctx, TestSingleplayerContext world) {
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("time set noon");
        world.getServer().runCommand("gamerule doDaylightCycle false");
        ctx.waitTicks(20);
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.getInventory().clearContent();
            BlockPos base = player.blockPosition();
            generator = base.offset(-2, 0, 3);
            monster = base.offset(2, 0, 3);
            slime = base.offset(0, 0, 5);
            var level = player.level();
            level.setBlockAndUpdate(generator, ModBlocks.FARMS.get(FarmKind.GENERATOR).defaultBlockState());
            level.setBlockAndUpdate(monster, ModBlocks.FARMS.get(FarmKind.MONSTER).defaultBlockState());
            level.setBlockAndUpdate(slime, ModBlocks.FARMS.get(FarmKind.SLIME).defaultBlockState());
            player.snapTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 22.0F);
        });
        ctx.waitTicks(5);
        generatorMenu(ctx, world);
        monsterMenu(ctx, world);

        // A farm with one product has nothing to pick: no Outputs button
        open(ctx, world, slime);
        check(onFarmScreen(ctx), "the Slime Farm's screen opens");
        check(ctx.computeOnClient(mc -> ((FarmScreen) mc.gui.screen()).outputsCentre()) == null, "a farm with one product has no Outputs button");
        check(outputsLabel(ctx).isEmpty(), "and nothing says Outputs");
        ctx.runOnClient(mc -> mc.player.closeContainer());
        ctx.waitTicks(5);
    }

    private void generatorMenu(ClientGameTestContext ctx, TestSingleplayerContext world) {
        FarmKind kind = FarmKind.GENERATOR;
        int size = kind.outputs().size();
        int all = (1 << size) - 1;
        int cobble = indexOf(kind, "cobblestone"), dirt = indexOf(kind, "dirt"), obsidian = indexOf(kind, "obsidian");

        open(ctx, world, generator);
        check(onFarmScreen(ctx), "the Generator's screen opens");
        check(outputsLabel(ctx).equals("Outputs 1/" + size), "it starts with one output picked, as the old mode did, not " + outputsLabel(ctx));
        int[] button = ctx.computeOnClient(mc -> ((FarmScreen) mc.gui.screen()).outputsCentre());
        check(button != null, "and has an Outputs button");
        RealMouse.moveTo(ctx, button);
        ctx.waitTicks(20);
        System.out.println("[nexus] generator, outputs button: " + ctx.takeScreenshot("nexus_outputs_generator_button"));

        RealMouse.leftClick(ctx, button);
        ctx.waitTicks(4);
        check(onOutputs(ctx), "a click on the Outputs button opens the Outputs menu");
        check(ctx.computeOnClient(mc -> mc.player.containerMenu instanceof net.nexium.essentials.farm.FarmMenu), "the farm's menu stays open behind it");
        check(pickedOnClient(ctx, cobble) && !pickedOnClient(ctx, dirt), "it shows the one picked output (cobblestone) and not the dirt");

        // Dirt joins the picks
        RealMouse.leftClick(ctx, slotCentre(ctx, dirt));
        ctx.waitTicks(4);
        check(serverPicked(world, generator) == (1 << cobble | 1 << dirt), "a click on dirt picks it on the farm, not " + serverPicked(world, generator));
        check(pickedOnClient(ctx, dirt), "and the screen shows it picked");

        // Obsidian counts as two picks
        RealMouse.leftClick(ctx, slotCentre(ctx, obsidian));
        ctx.waitTicks(4);
        check(serverPicked(world, generator) == (1 << cobble | 1 << dirt | 1 << obsidian), "obsidian too");
        RealMouse.moveTo(ctx, slotCentre(ctx, obsidian));
        ctx.waitTicks(20);
        System.out.println("[nexus] outputs menu, generator: " + ctx.takeScreenshot("nexus_outputs_generator_menu"));

        // A click on a picked output drops it
        RealMouse.leftClick(ctx, slotCentre(ctx, dirt));
        ctx.waitTicks(4);
        check(serverPicked(world, generator) == (1 << cobble | 1 << obsidian) && !pickedOnClient(ctx, dirt), "a second click drops dirt again");

        // All and None
        RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((FarmOutputsScreen) mc.gui.screen()).allCentre()));
        ctx.waitTicks(4);
        check(serverPicked(world, generator) == all, "All picks every output, not " + serverPicked(world, generator));
        RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((FarmOutputsScreen) mc.gui.screen()).noneCentre()));
        ctx.waitTicks(4);
        check(serverPicked(world, generator) == 0, "None picks nothing, not " + serverPicked(world, generator));
        RealMouse.moveTo(ctx, 4, 4);
        ctx.waitTicks(5);
        System.out.println("[nexus] outputs menu, nothing picked: " + ctx.takeScreenshot("nexus_outputs_generator_none"));

        // Done goes back to the farm, which now says nothing is picked and shows 0 of them
        RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((FarmOutputsScreen) mc.gui.screen()).doneCentre()));
        ctx.waitTicks(4);
        check(onFarmScreen(ctx), "Done goes back to the farm");
        check(ctx.computeOnClient(mc -> mc.player.containerMenu instanceof net.nexium.essentials.farm.FarmMenu), "the farm's menu was never closed");
        check(outputsLabel(ctx).equals("Outputs 0/" + size), "its button says nothing is picked, not " + outputsLabel(ctx));
        RealMouse.moveTo(ctx, 4, 4);
        ctx.waitTicks(10);
        System.out.println("[nexus] generator, nothing picked: " + ctx.takeScreenshot("nexus_outputs_generator_idle"));

        // Back in, pick one thing, and leave with Escape
        RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((FarmScreen) mc.gui.screen()).outputsCentre()));
        ctx.waitTicks(4);
        check(onOutputs(ctx), "the button opens it again");
        RealMouse.leftClick(ctx, slotCentre(ctx, indexOf(kind, "gravel")));
        ctx.waitTicks(4);
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitTicks(4);
        check(onFarmScreen(ctx), "Escape goes back to the farm, not out of the game");
        check(ctx.computeOnClient(mc -> mc.player.containerMenu instanceof net.nexium.essentials.farm.FarmMenu), "with its menu still open");
        check(outputsLabel(ctx).equals("Outputs 1/" + size) && serverPicked(world, generator) == 1 << indexOf(kind, "gravel"), "the pick is kept, not " + outputsLabel(ctx));
        RealMouse.moveTo(ctx, 4, 4);
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> mc.player.closeContainer());
        ctx.waitTicks(5);
    }

    private void monsterMenu(ClientGameTestContext ctx, TestSingleplayerContext world) {
        FarmKind kind = FarmKind.MONSTER;
        int size = kind.outputs().size();
        int all = (1 << size) - 1;
        int gear = FarmOutputs.gearIndex(kind);
        check(gear >= 0, "the Monster Farm has a worn gear entry");

        open(ctx, world, monster);
        check(onFarmScreen(ctx), "the Monster Farm's screen opens");
        check(outputsLabel(ctx).equals("Outputs " + size + "/" + size), "it keeps every drop to begin with, not " + outputsLabel(ctx));
        RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((FarmScreen) mc.gui.screen()).outputsCentre()));
        ctx.waitTicks(4);
        check(onOutputs(ctx), "its Outputs menu opens");
        RealMouse.moveTo(ctx, 4, 4);
        ctx.waitTicks(5);
        System.out.println("[nexus] outputs menu, monster farm: " + ctx.takeScreenshot("nexus_outputs_monster_menu"));

        // Dropping the worn gear
        RealMouse.leftClick(ctx, slotCentre(ctx, gear));
        ctx.waitTicks(4);
        check(serverPicked(world, monster) == (all & ~(1 << gear)), "a click on the worn gear drops it, not " + serverPicked(world, monster));
        RealMouse.moveTo(ctx, slotCentre(ctx, gear));
        ctx.waitTicks(20);
        System.out.println("[nexus] outputs menu, worn gear dropped: " + ctx.takeScreenshot("nexus_outputs_monster_gear"));
        RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((FarmOutputsScreen) mc.gui.screen()).doneCentre()));
        ctx.waitTicks(4);
        check(onFarmScreen(ctx) && outputsLabel(ctx).equals("Outputs " + (size - 1) + "/" + size), "back on the farm: one less picked, not " + outputsLabel(ctx));
        RealMouse.moveTo(ctx, 4, 4);
        ctx.waitTicks(5);
        System.out.println("[nexus] monster farm: " + ctx.takeScreenshot("nexus_outputs_monster_farm"));
        ctx.runOnClient(mc -> mc.player.closeContainer());
        ctx.waitTicks(5);
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------

    private static void open(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos pos) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.openMenu((FarmBlockEntity) player.level().getBlockEntity(pos));
        });
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> mc.gui.toastManager().clear());
    }

    private static boolean onFarmScreen(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> mc.gui.screen() instanceof FarmScreen);
    }

    private static boolean onOutputs(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> mc.gui.screen() instanceof FarmOutputsScreen);
    }

    private static int[] slotCentre(ClientGameTestContext ctx, int index) {
        return ctx.computeOnClient(mc -> ((FarmOutputsScreen) mc.gui.screen()).slotCentre(index));
    }

    private static boolean pickedOnClient(ClientGameTestContext ctx, int index) {
        return ctx.computeOnClient(mc -> ((FarmOutputsScreen) mc.gui.screen()).isPicked(index));
    }

    /** The picks of the farm itself, on the server. */
    private static int serverPicked(TestSingleplayerContext world, BlockPos pos) {
        return world.getServer().computeOnServer(server -> ((FarmBlockEntity) server.getPlayerList().getPlayers().get(0).level().getBlockEntity(pos)).picked());
    }

    /** What the farm screen's Outputs button says; empty when it has none. */
    private static String outputsLabel(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> mc.gui.screen().children().stream()
                .filter(c -> c instanceof Button b && b.getMessage().getString().startsWith("Outputs"))
                .map(c -> ((Button) c).getMessage().getString()).findFirst().orElse(""));
    }

    private static int indexOf(FarmKind kind, String id) {
        FarmOutputs.Entry entry = FarmOutputs.byId(kind, id);
        if (entry == null) throw new AssertionError("Expected: " + kind + " lists " + id);
        return kind.outputs().indexOf(entry);
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Expected: " + what);
    }
}
