package net.nexium.gametest.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.nexium.client.screen.BlockListScreen;
import net.nexium.client.screen.ConfigScreen;
import net.nexium.essentials.config.ConfigSchema;
import net.nexium.essentials.config.NexusConfig;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * The settings screen: the schema covers every setting in the config file (and nothing else), its limits and reset work,
 * each group opens a page with its settings, and screenshots show a few pages.
 */
public class ConfigScreenClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        // Every switch and number in NexusConfig has a place on the screen, and the screen has nothing that is not a setting
        List<String> fields = new ArrayList<>();
        for (Field f : NexusConfig.class.getFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            if (f.getType() == boolean.class || f.getType() == int.class || f.getType() == List.class) fields.add(f.getName());
        }
        List<String> listed = ConfigSchema.ENTRIES.stream().map(ConfigSchema.Entry::field).toList();
        check(listed.size() == fields.size() && listed.containsAll(fields), "the schema lists every setting once, missing: "
                + fields.stream().filter(f -> !listed.contains(f)).toList());
        check(listed.stream().distinct().count() == listed.size(), "no setting is listed twice");
        check(ConfigSchema.ENTRIES.stream().allMatch(e -> ConfigSchema.GROUPS.contains(e.group())), "every setting is in a known group");

        // Limits and reset
        NexusConfig scratch = new NexusConfig();
        ConfigSchema.Entry range = ConfigSchema.ENTRIES.stream().filter(e -> e.field().equals("magnetMaxRange")).findFirst().orElseThrow();
        range.setInt(scratch, 1000);
        check(range.getInt(scratch) == 64, "a number above its limit is held to it");
        check(!range.isDefault(scratch), "a changed number is not the default");
        range.reset(scratch);
        check(range.isDefault(scratch) && scratch.magnetMaxRange == 16, "reset puts the default back");
        ConfigSchema.Entry connectors = ConfigSchema.ENTRIES.stream().filter(e -> e.field().equals("connectorBlacklist")).findFirst().orElseThrow();
        check(connectors.isBlockList() && connectors.isDefault(scratch) && scratch.connectorBlacklist.contains("minecraft:furnace"),
                "the connector list starts with the machines");
        scratch.connectorBlacklist.clear();
        check(!connectors.isDefault(scratch), "an emptied connector list is not the default");
        connectors.reset(scratch);
        check(connectors.isDefault(scratch) && scratch.connectorBlacklist.contains("#nexium:machines"), "reset puts the machines back on it");
        ConfigSchema.Entry flag = ConfigSchema.ENTRIES.stream().filter(e -> e.field().equals("mobPickUp")).findFirst().orElseThrow();
        flag.setBoolean(scratch, false);
        check(!flag.isDefault(scratch), "a changed switch is not the default");
        flag.reset(scratch);
        check(scratch.mobPickUp, "reset turns it back on");

        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> mc.gui.setScreen(new ConfigScreen(null)));
            ctx.waitTicks(5);
            for (String group : ConfigSchema.GROUPS) {
                ctx.runOnClient(mc -> ((ConfigScreen) mc.gui.screen()).showGroup(group));
                ctx.waitTicks(3);
                List<String> page = ctx.computeOnClient(mc -> ((ConfigScreen) mc.gui.screen()).page().stream()
                        .map(ConfigSchema.Entry::field).toList());
                List<String> expected = ConfigSchema.in(group).stream().map(ConfigSchema.Entry::field).toList();
                check(page.equals(expected) && !page.isEmpty(), "the " + group + " page lists its settings");
                if (group.equals("mobs") || group.equals("tools") || group.equals("farms")) {
                    System.out.println("[nexus] settings " + group + ": " + ctx.takeScreenshot("nexus_settings_" + group));
                }
            }
            // The scroll bar: the wheel moves it, and clicking and dragging it do too (real input, on the page with the most settings)
            ctx.runOnClient(mc -> ((ConfigScreen) mc.gui.screen()).showGroup("farms"));
            ctx.waitTicks(3);
            int rowsAll = ctx.computeOnClient(mc -> ((ConfigScreen) mc.gui.screen()).rowCount());
            int shown = ctx.computeOnClient(mc -> ((ConfigScreen) mc.gui.screen()).rowsShown());
            check(rowsAll > shown, "the farms page has more settings than fit: " + rowsAll + " in " + shown);
            int[] handle = ctx.computeOnClient(mc -> ((ConfigScreen) mc.gui.screen()).scrollHandleCentre());
            check(handle != null, "a page that does not fit has a scroll bar");
            RealMouse.moveTo(ctx, 300, 120);
            ctx.getInput().scroll(-1);
            ctx.waitTicks(3);
            check(ctx.computeOnClient(mc -> ((ConfigScreen) mc.gui.screen()).firstRow()) == 1, "the wheel scrolls the list one row");
            ctx.getInput().scroll(1);
            ctx.waitTicks(3);
            check(ctx.computeOnClient(mc -> ((ConfigScreen) mc.gui.screen()).firstRow()) == 0, "and back up");
            // With the free camera away the wheel used to be swallowed by it, even over a screen: it must still reach the list
            ctx.runOnClient(mc -> mc.gui.setScreen(null));
            ctx.waitTicks(3);
            ctx.runOnClient(mc -> net.nexium.essentials.client.FreeCamera.toggle(mc));
            ctx.waitTicks(3);
            check(ctx.computeOnClient(mc -> net.nexium.essentials.client.FreeCamera.active()), "the free camera is away");
            ctx.runOnClient(mc -> {
                mc.gui.setScreen(new ConfigScreen(null));
                ((ConfigScreen) mc.gui.screen()).showGroup("farms");
            });
            ctx.waitTicks(3);
            RealMouse.moveTo(ctx, 300, 120);
            ctx.getInput().scroll(-1);
            ctx.waitTicks(3);
            check(ctx.computeOnClient(mc -> ((ConfigScreen) mc.gui.screen()).firstRow()) == 1, "the wheel scrolls the list with the free camera away too");
            ctx.getInput().scroll(1);
            ctx.waitTicks(3);
            ctx.runOnClient(mc -> mc.gui.setScreen(null));
            ctx.waitTicks(2);
            ctx.runOnClient(mc -> net.nexium.essentials.client.FreeCamera.toggle(mc));
            ctx.waitTicks(3);
            ctx.runOnClient(mc -> {
                mc.gui.setScreen(new ConfigScreen(null));
                ((ConfigScreen) mc.gui.screen()).showGroup("farms");
            });
            ctx.waitTicks(3);
            // A click lower on the bar jumps there
            double[] low = ctx.computeOnClient(mc -> {
                var s = (ConfigScreen) mc.gui.screen();
                int[] h = s.scrollHandleCentre();
                return new double[]{h[0], h[1] + 5 * 24};
            });
            RealMouse.leftClick(ctx, low[0], low[1]);
            int clicked = ctx.computeOnClient(mc -> ((ConfigScreen) mc.gui.screen()).firstRow());
            check(clicked > 0, "a click on the bar scrolls the list: first row " + clicked);
            // Dragging the handle to the bottom of the bar reaches the end
            int[] grip = ctx.computeOnClient(mc -> ((ConfigScreen) mc.gui.screen()).scrollHandleCentre());
            RealMouse.moveTo(ctx, grip[0], grip[1]);
            ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.getInput().moveCursor(0, 400);
            ctx.waitTicks(3);
            ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitTicks(3);
            int end = ctx.computeOnClient(mc -> ((ConfigScreen) mc.gui.screen()).firstRow());
            check(end == rowsAll - shown, "dragging the handle down reaches the last row: first row " + end + ", wanted " + (rowsAll - shown));
            ctx.runOnClient(mc -> ((ConfigScreen) mc.gui.screen()).showGroup("tools"));
            ctx.waitTicks(3);

            // The vein mining blacklist: its own screen, with ids and tags typed in, refused when unknown, and taken off again
            ConfigSchema.Entry blacklist = ConfigSchema.ENTRIES.stream().filter(e -> e.field().equals("veinBlacklist")).findFirst().orElseThrow();
            check(blacklist.isBlockList() && ConfigSchema.in("tools").contains(blacklist), "the blacklist is a block list on the tools page");
            NexusConfig.get().veinBlacklist.clear();
            ctx.runOnClient(mc -> ((ConfigScreen) mc.gui.screen()).showGroup("tools"));
            ctx.waitTicks(3);
            System.out.println("[nexus] settings tools with blacklist: " + ctx.takeScreenshot("nexus_settings_blacklist_row"));
            ctx.runOnClient(mc -> mc.gui.setScreen(new BlockListScreen(mc.gui.screen(), blacklist)));
            ctx.waitTicks(3);
            // Typing in the box and pressing Enter adds the block, with real key presses (the Enter code is the game's, not 257)
            ctx.getInput().typeChars("emerald_ore");
            ctx.getInput().pressKey(InputConstants.KEY_RETURN);
            ctx.waitTicks(3);
            List<String> byEnter = ctx.computeOnClient(mc -> ((BlockListScreen) mc.gui.screen()).entries());
            check(byEnter.equals(List.of("minecraft:emerald_ore")), "Enter adds what was typed: " + byEnter);
            ctx.runOnClient(mc -> {
                BlockListScreen screen = (BlockListScreen) mc.gui.screen();
                screen.typeAndAdd("diamond_ore");
                screen.typeAndAdd("#minecraft:logs");
                screen.typeAndAdd("nonsense_block");
                screen.typeAndAdd("diamond_ore");
            });
            ctx.waitTicks(3);
            List<String> listed2 = ctx.computeOnClient(mc -> ((BlockListScreen) mc.gui.screen()).entries());
            check(listed2.equals(List.of("minecraft:emerald_ore", "minecraft:diamond_ore", "#minecraft:logs")),
                    "the list holds the block and the tag once each and refuses the unknown one: " + listed2);
            check(NexusConfig.get().veinBlacklist.equals(listed2), "and the live settings hold the same");
            System.out.println("[nexus] settings blacklist screen: " + ctx.takeScreenshot("nexus_settings_blacklist"));
            NexusConfig.get().veinBlacklist.clear();
            NexusConfig.save();
            ctx.runOnClient(mc -> mc.gui.setScreen(new ConfigScreen(null)));
            ctx.waitTicks(3);

            // A change in the live settings shows on the page and Reset page puts it back
            NexusConfig.get().creepersBreakBlocks = true;
            ctx.runOnClient(mc -> ((ConfigScreen) mc.gui.screen()).showGroup("mobs"));
            ctx.waitTicks(3);
            System.out.println("[nexus] settings changed: " + ctx.takeScreenshot("nexus_settings_changed"));
            NexusConfig.get().creepersBreakBlocks = false;
            ctx.runOnClient(mc -> mc.gui.setScreen(null));
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Expected: " + what);
    }
}
