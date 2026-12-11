package net.nexium.gametest.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nexium.client.screen.BackpackScreen;
import net.nexium.client.screen.FilterScreen;
import net.nexium.essentials.backpack.BackpackContents;
import net.nexium.essentials.backpack.BackpackModuleType;
import net.nexium.essentials.backpack.BackpackModules;
import net.nexium.essentials.client.NexiumEssentialsClient;
import net.nexium.essentials.registry.ModItems;
import net.nexium.essentials.slots.ExtraSlots;
import net.nexium.filter.FilterData;
import net.nexium.registry.ModComponents;

import java.util.ArrayList;
import java.util.List;

/**
 * The Backpack's Magnet, Sort and Void modules in a real game: their rows in the screen, the funnel button that only the Magnet and the Void
 * have, a real click on it opening the filter editor (an Advanced Filter screen) and closing it giving the Backpack's screen back, and
 * the Magnet taking a dropped item into the Backpack while its screen is open. Takes screenshots of the rows, the button's hint and the editor.
 */
public class BackpackModulesClientPart {
    private static FilterData listed(Item... items) {
        List<ItemStack> entries = new ArrayList<>();
        for (int i = 0; i < FilterData.SIZE; i++) entries.add(i < items.length ? new ItemStack(items[i]) : ItemStack.EMPTY);
        return FilterData.empty(false).withEntries(entries).withWhitelist(true);
    }

    private static ItemStack module(BackpackModuleType type, boolean off) {
        ItemStack module = new ItemStack(ModItems.BACKPACK_MODULES.get(type));
        if (off) module.set(ModComponents.MODULE_OFF, net.minecraft.util.Unit.INSTANCE);
        return module;
    }

    /** Runs in the world the group's test made (see the All* test); the window is resized and the world is made there. */
    void part(ClientGameTestContext ctx, TestSingleplayerContext world) {
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("time set noon");
        world.getServer().runCommand("gamerule doDaylightCycle false");
        ctx.waitTicks(20);
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.getInventory().clearContent();
            ExtraSlots.of(player).clearContent();
            ItemStack worn = new ItemStack(ModItems.BACKPACK);
            List<ItemStack> modules = new ArrayList<>();
            ItemStack magnet = module(BackpackModuleType.MAGNET, false);
            magnet.set(ModComponents.FILTER, listed(Items.DIAMOND, Items.ENDER_PEARL, Items.IRON_INGOT));
            modules.add(magnet);
            ItemStack voids = module(BackpackModuleType.VOID, false);
            voids.set(ModComponents.FILTER, listed(Items.COBBLESTONE, Items.GRAVEL, Items.DIRT, Items.ROTTEN_FLESH));
            modules.add(voids);
            modules.add(module(BackpackModuleType.SORT, true)); // off here, so the slots stay where the screenshots show them
            // Off, so they do nothing to the contents while the screenshots are taken
            for (BackpackModuleType type : List.of(BackpackModuleType.COMPACTING, BackpackModuleType.RESTOCKING, BackpackModuleType.FEEDING)) {
                modules.add(module(type, true));
            }
            BackpackModules.setSlots(worn, modules);
            List<ItemStack> contents = new ArrayList<>();
            for (int i = 0; i < BackpackContents.SIZE; i++) contents.add(ItemStack.EMPTY);
            contents.set(0, new ItemStack(Items.IRON_PICKAXE));
            contents.set(1, new ItemStack(Items.DIAMOND, 12));
            contents.set(2, new ItemStack(Items.ENDER_PEARL, 16));
            contents.set(9, new ItemStack(Items.COBBLESTONE, 64));
            contents.set(10, new ItemStack(Items.BREAD, 20));
            BackpackContents.write(worn, contents);
            ExtraSlots.of(player).setItem(ExtraSlots.BACKPACK, worn);
        });
        ctx.waitTicks(20);

        ctx.getInput().pressKey(NexiumEssentialsClient.OPEN_BACKPACK);
        ctx.waitTicks(15);
        check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackpackScreen), "B opens the Backpack's screen");
        check(ctx.computeOnClient(mc -> {
            BackpackScreen screen = (BackpackScreen) mc.gui.screen();
            return screen.filterCentre(0) != null && screen.filterCentre(1) != null;
        }), "the Magnet and the Void rows each have a funnel button for their filter");
        check(ctx.computeOnClient(mc -> {
            BackpackScreen screen = (BackpackScreen) mc.gui.screen();
            for (int i = 2; i < BackpackModules.SLOTS; i++) if (screen.filterCentre(i) != null) return false;
            return true;
        }), "and the Sort, Compacting, Restocking and Feeding rows have none");
        RealMouse.moveTo(ctx, 4, 4);
        System.out.println("[nexus] backpack Magnet, Void and Sort rows: " + shot(ctx, "nexus_backpack_new_modules"));

        // The funnel button's hint says what the filter does now
        RealMouse.moveTo(ctx, ctx.computeOnClient(mc -> ((BackpackScreen) mc.gui.screen()).filterCentre(0)));
        ctx.waitTicks(25);
        System.out.println("[nexus] the Magnet's funnel button hint: " + shot(ctx, "nexus_backpack_filter_hint"));

        // The Magnet works while the screen is open: a dropped diamond goes into the Backpack's slots (12 and 5 make 17)
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            ItemEntity diamonds = new ItemEntity(player.level(), player.getX() + 3, player.getY(), player.getZ(), new ItemStack(Items.DIAMOND, 5));
            diamonds.setNoPickUpDelay();
            player.level().addFreshEntity(diamonds);
        });
        ctx.waitTicks(30);
        check(world.getServer().computeOnServer(server ->
                BackpackContents.count(ExtraSlots.of(server.getPlayerList().getPlayers().get(0)).backpack(), Items.DIAMOND) == 17), "the Magnet took the dropped diamonds into the Backpack");
        check(ctx.computeOnClient(mc -> {
            int diamonds = 0;
            var menu = ((BackpackScreen) mc.gui.screen()).getMenu();
            for (int i = 0; i < BackpackContents.SIZE; i++) {
                var stack = menu.getSlot(BackpackModules.SLOTS + i).getItem();
                if (stack.is(Items.DIAMOND)) diamonds += stack.getCount();
            }
            return diamonds == 17;
        }), "and the open screen shows them");

        // A real click on the funnel opens the filter editor, with the module's own list in it
        RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((BackpackScreen) mc.gui.screen()).filterCentre(0)));
        ctx.waitFor(mc -> mc.gui.screen() instanceof FilterScreen);
        ctx.waitTicks(10);
        check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof FilterScreen s && s.menuAdvanced()), "it opens an Advanced Filter editor");
        check(ctx.computeOnClient(mc -> mc.player.containerMenu instanceof net.nexium.filter.FilterMenu menu
                && menu.getSlot(0).getItem().is(Items.DIAMOND) && menu.getSlot(1).getItem().is(Items.ENDER_PEARL) && menu.getSlot(2).getItem().is(Items.IRON_INGOT)
                && menu.whitelist()), "with the Magnet's diamond, ender pearl and iron ingot on its whitelist");
        RealMouse.moveTo(ctx, 4, 4);
        System.out.println("[nexus] the Magnet's filter editor: " + shot(ctx, "nexus_backpack_filter_editor"));

        // Escape closes the editor and the Backpack's screen comes back, the filter still on the module
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitFor(mc -> mc.gui.screen() instanceof BackpackScreen);
        ctx.waitTicks(5);
        check(world.getServer().computeOnServer(server -> {
            ItemStack backpack = ExtraSlots.of(server.getPlayerList().getPlayers().get(0)).backpack();
            FilterData data = BackpackModules.find(backpack, BackpackModuleType.MAGNET).get(ModComponents.FILTER);
            return data != null && data.whitelist() && data.entries().get(0).is(Items.DIAMOND);
        }), "closing the editor brings the Backpack's screen back, the Magnet's filter still set");

        // The Void's funnel opens its own editor
        RealMouse.leftClick(ctx, ctx.computeOnClient(mc -> ((BackpackScreen) mc.gui.screen()).filterCentre(1)));
        ctx.waitFor(mc -> mc.gui.screen() instanceof FilterScreen);
        ctx.waitTicks(10);
        check(ctx.computeOnClient(mc -> mc.player.containerMenu instanceof net.nexium.filter.FilterMenu menu
                && menu.getSlot(0).getItem().is(Items.COBBLESTONE) && menu.getSlot(3).getItem().is(Items.ROTTEN_FLESH)), "the Void's funnel opens the Void's list");
        RealMouse.moveTo(ctx, 4, 4);
        System.out.println("[nexus] the Void's filter editor: " + shot(ctx, "nexus_backpack_filter_editor_void"));
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitFor(mc -> mc.gui.screen() instanceof BackpackScreen);
        ctx.waitTicks(5);
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitTicks(10);
        check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "Escape closes the Backpack's screen");
    }

    /** A screenshot with the recipe toasts cleared away, so they are not in the way. */
    private static java.nio.file.Path shot(ClientGameTestContext ctx, String name) {
        ctx.runOnClient(mc -> mc.gui.toastManager().clear());
        ctx.waitTicks(2);
        return ctx.takeScreenshot(name);
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Expected: " + what);
    }
}
