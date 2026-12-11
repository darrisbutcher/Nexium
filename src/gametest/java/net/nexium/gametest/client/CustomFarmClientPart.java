package net.nexium.gametest.client;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.nexium.essentials.assembler.AssemblyTarget;
import net.nexium.essentials.assembler.Buildable;
import net.nexium.essentials.assembler.DataFarmTarget;
import net.nexium.essentials.assembler.FarmAssemblerBlockEntity;
import net.nexium.essentials.assembler.FarmAssemblerMenu;
import net.nexium.essentials.client.FarmAssemblerScreen;
import net.nexium.essentials.client.FarmScreen;
import net.nexium.essentials.farm.FarmBlockEntity;
import net.nexium.essentials.farm.FarmData;
import net.nexium.essentials.farm.FarmDefinition;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.essentials.farm.FarmMenu;
import net.nexium.essentials.registry.ModBlocks;
import net.nexium.util.Menus;

import java.util.Map;

/**
 * A farm a data pack added (the test mod's own {@code nexium_test:ruby_farm}) in a real game: the server's farm data reached the client, the
 * Farm Assembler lists it after Nexium's own and picks it with a real click, the Custom Farm it makes is in the world, its screen is named
 * after it and says what the pack says (and, with the pack taken away, that its data pack is gone).
 */
public class CustomFarmClientPart {
    private static final Identifier RUBY = Identifier.parse("nexium_test:ruby_farm");

    /** Runs in the world the group's test made (see the All* test); the window is resized and the world is made there. */
    void part(ClientGameTestContext ctx, TestSingleplayerContext world) {
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("time set noon");
        world.getServer().runCommand("gamerule doDaylightCycle false");
        ctx.waitTicks(20);
        check(FarmData.receivedCount() >= 1, "the game that joined was sent the farm data");
        check(FarmData.farm(RUBY) != null, "and has the data pack's farm");

        BlockPos[] at = new BlockPos[1];
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.getInventory().clearContent();
            // A clean floor high above the other parts' blocks, so the picture shows this farm and nothing else
            BlockPos base = player.blockPosition().offset(0, 60, 0);
            var level = player.level();
            for (int x = -4; x <= 4; x++) {
                for (int z = -3; z <= 5; z++) {
                    level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
                    for (int y = 0; y <= 3; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
            at[0] = base.offset(0, 0, 2);
            level.setBlockAndUpdate(at[0], ModBlocks.FARMS.get(FarmKind.CUSTOM).defaultBlockState());
            ((FarmBlockEntity) level.getBlockEntity(at[0])).applyComponentsFromItemStack(new DataFarmTarget(RUBY).icon());
        });
        ctx.waitTicks(10);
        // A proper teleport (the client is told, and does not drag the player back to where it thought they were)
        BlockPos stand = at[0].offset(0, 0, -2);
        world.getServer().runCommand("tp @a " + (stand.getX() + 0.5) + " " + stand.getY() + " " + (stand.getZ() - 0.5) + " 0 28");
        ctx.waitTicks(20);
        ctx.getInput().pressKey(options -> options.keyToggleGui);
        ctx.waitTicks(20);
        System.out.println("[nexus] custom farm in the world: " + ctx.takeScreenshot("nexus_custom_farm_block"));
        ctx.getInput().pressKey(options -> options.keyToggleGui);

        // The Farm Assembler lists the data pack's farm after Nexium's own, with what it costs: part of it is in
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            BlockPos pos = at[0].offset(2, 0, 0);
            player.level().setBlockAndUpdate(pos, ModBlocks.FARM_ASSEMBLER.defaultBlockState());
            FarmAssemblerBlockEntity assembler = (FarmAssemblerBlockEntity) player.level().getBlockEntity(pos);
            assembler.select(Buildable.byId(RUBY.toString()), null);
            assembler.accept(new ItemStack(Items.REDSTONE_BLOCK, 3));
            assembler.accept(new ItemStack(Items.OAK_LOG, 1));
            assembler.accept(new ItemStack(Items.COW_SPAWN_EGG, 2));
            assembler.accept(new ItemStack(Items.SKELETON_SPAWN_EGG, 1));
            assembler.accept(new ItemStack(Items.DEEPSLATE, 64));
            Menus.open(player, Component.translatable("block.nexium.farm_assembler"), pos, (id, inventory, p) -> new FarmAssemblerMenu(id, inventory, assembler));
        });
        ctx.waitTicks(10);
        check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof FarmAssemblerScreen), "the Assembler opens");
        check(ctx.computeOnClient(mc -> ((FarmAssemblerScreen) mc.gui.screen()).getMenu().target().id()).equals(RUBY.toString()), "on the data pack's farm");
        check(ctx.computeOnClient(mc -> ((FarmAssemblerScreen) mc.gui.screen()).getMenu().count(0)) == 3, "with the 3 redstone blocks it was given");
        check(ctx.computeOnClient(mc -> ((FarmAssemblerScreen) mc.gui.screen()).rowCentre(Buildable.byId(RUBY.toString()))) != null,
                "the list has scrolled so that its row shows");
        ctx.runOnClient(mc -> mc.gui.toastManager().clear());
        ctx.getInput().setCursorPos(0, 0);
        ctx.waitTicks(3);
        System.out.println("[nexus] assembler on a data pack farm: " + ctx.takeScreenshot("nexus_custom_farm_assembler"));

        // A real click on Nexium's first row picks it (what was in is handed back), and one on the data pack's row picks that again
        ctx.runOnClient(mc -> ((FarmAssemblerScreen) mc.gui.screen()).setListScroll(0));
        ctx.waitTicks(2);
        RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((FarmAssemblerScreen) mc.gui.screen()).rowCentre(AssemblyTarget.IRON_FARM)));
        ctx.waitTicks(10);
        check(ctx.computeOnClient(mc -> ((FarmAssemblerScreen) mc.gui.screen()).getMenu().target()) == AssemblyTarget.IRON_FARM, "a click on the Iron Farm's row picks it");
        check(ctx.computeOnClient(mc -> mc.player.getInventory().countItem(Items.REDSTONE_BLOCK)) == 3, "and the 3 redstone blocks came back to the player");
        ctx.runOnClient(mc -> ((FarmAssemblerScreen) mc.gui.screen()).setListScroll(1000));
        ctx.waitTicks(2);
        RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((FarmAssemblerScreen) mc.gui.screen()).rowCentre(Buildable.byId(RUBY.toString()))));
        ctx.waitTicks(10);
        check(ctx.computeOnClient(mc -> ((FarmAssemblerScreen) mc.gui.screen()).getMenu().target().id()).equals(RUBY.toString()),
                "a click on the data pack farm's row picks it, down at the end of the list");
        RealMouse.moveTo(ctx, 4, 4);
        System.out.println("[nexus] assembler, the data pack farm picked again with the mouse: " + ctx.takeScreenshot("nexus_custom_farm_assembler_picked"));
        ctx.runOnClient(mc -> mc.player.closeContainer());
        ctx.waitTicks(5);

        // Its screen is named after the farm, with no power: it says what it needs (7 NE/t, before the machine energy multiplier)
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.openMenu((FarmBlockEntity) player.level().getBlockEntity(at[0]));
        });
        ctx.waitTicks(10);
        check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof FarmScreen), "the farm's screen opens");
        ctx.runOnClient(mc -> mc.gui.toastManager().clear());
        check(ctx.computeOnClient(mc -> ((FarmScreen) mc.gui.screen()).getMenu() instanceof FarmMenu m && RUBY.equals(m.farmId())), "it knows which farm it is");
        check(ctx.computeOnClient(mc -> ((FarmScreen) mc.gui.screen()).getMenu() instanceof FarmMenu m
                && m.shownEnergyPerTick() == 7 * net.nexium.energy.MachineEnergy.shownMultiplier()), "and what the data pack says it uses a tick");
        check(ctx.computeOnClient(mc -> ((FarmScreen) mc.gui.screen()).getMenu() instanceof FarmMenu m
                && m.makes().getString().equals("Redstone, for the tests")), "and what it makes");
        check(ctx.computeOnClient(mc -> mc.gui.screen().getTitle().getString()).equals("Test Ruby Farm"), "it is titled with the farm's name");
        ctx.getInput().setCursorPos(0, 0);
        ctx.waitTicks(3);
        System.out.println("[nexus] custom farm without power: " + ctx.takeScreenshot("nexus_custom_farm_no_power"));

        // With power it works: a bar towards the next cycle (40 ticks, the pack's) and redstone in its outputs
        world.getServer().runOnServer(server -> {
            FarmBlockEntity farm = (FarmBlockEntity) server.getPlayerList().getPlayers().get(0).level().getBlockEntity(at[0]);
            farm.energy().set(farm.energy().capacity());
        });
        ctx.waitTicks(70);
        int redstone = world.getServer().computeOnServer(server -> {
            FarmBlockEntity farm = (FarmBlockEntity) server.getPlayerList().getPlayers().get(0).level().getBlockEntity(at[0]);
            int n = 0;
            for (int i = 0; i < FarmBlockEntity.OUTPUT_SLOTS; i++) if (farm.getItem(i).is(Items.REDSTONE)) n += farm.getItem(i).getCount();
            return n;
        });
        check(redstone >= 3 && redstone % 3 == 0, "it made redstone, 3 a cycle: " + redstone);
        System.out.println("[nexus] custom farm with power: " + ctx.takeScreenshot("nexus_custom_farm_working"));

        // Its data pack taken away (both sides are one game here, so this is what the player sees): it says so and waits
        Map<Identifier, FarmDefinition> before = Map.copyOf(FarmData.files());
        FarmData.received(Map.of());
        try {
            ctx.waitTicks(10);
            check(ctx.computeOnClient(mc -> ((FarmScreen) mc.gui.screen()).getMenu() instanceof FarmMenu m && m.missing()), "its screen knows the data pack is gone");
            System.out.println("[nexus] custom farm without its data pack: " + ctx.takeScreenshot("nexus_custom_farm_missing"));
        } finally {
            FarmData.received(before);
        }
        ctx.waitTicks(10);
        check(ctx.computeOnClient(mc -> ((FarmScreen) mc.gui.screen()).getMenu() instanceof FarmMenu m && !m.missing() && RUBY.equals(m.farmId())),
                "with the pack back it carries on");
        ctx.runOnClient(mc -> mc.player.closeContainer());
        ctx.waitTicks(5);
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Expected: " + what);
    }
}
