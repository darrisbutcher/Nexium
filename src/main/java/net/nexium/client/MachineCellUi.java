package net.nexium.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.nexium.registry.ModItems;

import java.util.List;

/** What every machine screen shows for its battery cell slot: a faded cell while the slot is empty, and what the slot is for. */
public final class MachineCellUi {
    /** A faded cell in the empty slot at ({@code x}, {@code y}) (the slot's top left). */
    public static void hint(GuiGraphicsExtractor g, int x, int y) {
        g.fakeItem(new ItemStack(ModItems.IRON_CELL), x, y);
        g.fill(x, y, x + 16, y + 16, 0xB0333333);
    }

    public static List<Component> tooltip() {
        return List.of(Component.translatable("screen.nexium.cell_slot"),
                Component.translatable("screen.nexium.cell_slot.tip").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    /** Draws the hint and the tip of the cell slot {@code cell} (the faded cell shows while it is empty). Returns whether the tip was shown. */
    public static boolean tip(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, net.minecraft.world.inventory.Slot hovered,
                              net.minecraft.world.inventory.Slot cell, int mouseX, int mouseY) {
        if (hovered == null || hovered != cell || cell.hasItem()) return false;
        Tooltips.show(g, font, tooltip(), mouseX, mouseY);
        return true;
    }

    private MachineCellUi() {}
}
