package net.nexium.essentials.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.essentials.farm.FarmMenu;
import net.nexium.essentials.farm.FarmOutputs;

import java.util.ArrayList;
import java.util.List;

/**
 * The Outputs menu of a farm: every item the farm can make, one slot each. A click picks it or drops it (each change goes to the server
 * at once, as a menu button of the farm's own menu, which stays open behind this screen); All and None pick every one or none. The
 * Generator and the Tree Farm make exactly what is picked, each pick at its own power cost; the other farms keep what is picked of what
 * they make. Done (or Escape) goes back to the farm.
 */
public class FarmOutputsScreen extends Screen {
    private static final int W = 176, COLUMNS = 9, SLOT = 18, GRID_TOP = 54;
    private static final int OUTLINE = 0xFF000000, BODY = 0xFF535353, HIGHLIGHT = 0xFF6B6B6B, SHADOW = 0xFF262626;
    private static final int SLOT_FILL = 0xFF333333, SLOT_DARK = 0xFF262626, SLOT_LIGHT = 0xFF6B6B6B;
    private static final int PICK_FILL = 0xFF2D5233, PICK_EDGE = 0xFF4FD060, PICK_LIGHT = 0xFF8FE39A;
    private static final int TEXT = 0xFFE0E0E0, MUTED = 0xFFA0A0A0, GREEN = 0xFF55FF55, RED = 0xFFE05050;

    private final FarmScreen parent;
    private final FarmMenu menu;
    private final FarmKind kind;
    private final List<FarmOutputs.Entry> entries;
    private int left, top, height, footerY;

    public FarmOutputsScreen(FarmScreen parent, FarmMenu menu) {
        super(Component.translatable("screen.nexium.farm.outputs_title"));
        this.parent = parent;
        this.menu = menu;
        this.kind = menu.kind();
        this.entries = kind.outputs();
    }

    private int rows() {
        return (entries.size() + COLUMNS - 1) / COLUMNS;
    }

    @Override
    protected void init() {
        height = GRID_TOP + rows() * SLOT + 8 + 13 + 8;
        left = (width - W) / 2;
        top = Math.max(2, (this.height - height) / 2);
        footerY = top + GRID_TOP + rows() * SLOT + 8;
        addRenderableWidget(Button.builder(Component.translatable("screen.nexium.farm.outputs_done"), b -> onClose())
                .bounds(left + 122, top + 3, 46, 13).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.nexium.farm.outputs_all"), b -> send(FarmMenu.BTN_PICK_ALL))
                .bounds(left + 108, footerY, 28, 13).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.nexium.farm.outputs_none"), b -> send(FarmMenu.BTN_PICK_NONE))
                .bounds(left + 140, footerY, 28, 13).build());
    }

    private void send(int button) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode != null) mc.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    // ---- where things are (also for the tests, which click with the real mouse) -----------------------------------------

    /** The top left of an output's slot, in screen coordinates. */
    private int slotX(int index) {
        return left + 8 + (index % COLUMNS) * SLOT;
    }

    private int slotY(int index) {
        return top + GRID_TOP + (index / COLUMNS) * SLOT;
    }

    /** The middle of an output's slot, in screen coordinates. */
    public int[] slotCentre(int index) {
        return new int[]{slotX(index) + 8, slotY(index) + 8};
    }

    /** The middle of the All button. */
    public int[] allCentre() {
        return new int[]{left + 108 + 14, footerY + 6};
    }

    /** The middle of the None button. */
    public int[] noneCentre() {
        return new int[]{left + 140 + 14, footerY + 6};
    }

    /** The middle of the Done button. */
    public int[] doneCentre() {
        return new int[]{left + 122 + 23, top + 3 + 6};
    }

    /** Whether this output is picked, as the server last said. */
    public boolean isPicked(int index) {
        return menu.isPicked(index);
    }

    private int slotAt(double mouseX, double mouseY) {
        for (int i = 0; i < entries.size(); i++) {
            if (mouseX >= slotX(i) && mouseX < slotX(i) + 16 && mouseY >= slotY(i) && mouseY < slotY(i) + 16) return i;
        }
        return -1;
    }

    // ---- input ---------------------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        int slot = slotAt(event.x(), event.y());
        if (slot < 0 || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        send(FarmMenu.BTN_PICK + slot);
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        // The menu behind this screen was closed (the farm is too far away, or gone): close this too
        if (minecraft != null && minecraft.player != null && minecraft.player.containerMenu != menu) minecraft.gui.setScreen(null);
    }

    @Override
    public void onClose() {
        if (minecraft == null) return;
        parent.outputsClosed();
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- drawing -------------------------------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = left, y = top, w = W, h = height;
        g.fill(x, y, x + w, y + h, OUTLINE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, BODY);
        g.fill(x + 1, y + 1, x + w - 2, y + 2, HIGHLIGHT);
        g.fill(x + 1, y + 1, x + 2, y + h - 2, HIGHLIGHT);
        g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, SHADOW);
        g.fill(x + w - 2, y + 2, x + w - 1, y + h - 1, SHADOW);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.text(font, title, left + 8, top + 6, TEXT, false);
        // What the picks mean, in two lines
        g.text(font, hint(0), left + 8, top + 22, MUTED, false);
        g.text(font, hint(1), left + 8, top + 32, MUTED, false);
        for (int i = 0; i < entries.size(); i++) drawSlot(g, i);
        // How many are picked, and what that costs
        int picked = menu.pickedCount();
        Component footer;
        int colour = TEXT;
        if (picked == 0) {
            footer = Component.translatable("screen.nexium.farm_nothing");
            colour = RED;
        } else if (kind.byPick()) {
            footer = Component.translatable("screen.nexium.farm.outputs_footer_power", picked, menu.shownEnergyPerTick());
        } else {
            footer = Component.translatable("screen.nexium.farm.outputs_footer", picked, entries.size());
        }
        g.text(font, font.plainSubstrByWidth(footer.getString(), 98), left + 8, footerY + 3, colour, false);
        int hovered = slotAt(mouseX, mouseY);
        if (hovered >= 0) net.nexium.client.Tooltips.show(g, font, tooltip(hovered), mouseX, mouseY);
    }

    private Component hint(int line) {
        return Component.translatable("screen.nexium.farm.outputs_hint_" + (kind.byPick() ? "pick" : "keep") + "_" + (line + 1),
                kind.shownEnergyPerTick(1));
    }

    private void drawSlot(GuiGraphicsExtractor g, int index) {
        int x = slotX(index), y = slotY(index);
        boolean on = menu.isPicked(index);
        g.fill(x - 1, y - 1, x + 17, y + 17, on ? PICK_EDGE : SLOT_DARK);
        g.fill(x, y, x + 17, y + 17, on ? PICK_LIGHT : SLOT_LIGHT);
        g.fill(x, y, x + 16, y + 16, on ? PICK_FILL : SLOT_FILL);
        g.item(new ItemStack(entries.get(index).icon()), x, y);
        // The ones that are not picked are faded, as the input slot's hint is
        if (!on) g.fill(x, y, x + 16, y + 16, 0xB0333333);
        else tick(g, x, y);
    }

    /** A small green check mark at the bottom right of the slot. */
    private static void tick(GuiGraphicsExtractor g, int x, int y) {
        int[][] points = {{10, 12}, {11, 13}, {12, 12}, {13, 11}, {14, 10}, {15, 9}};
        g.nextStratum();
        for (int[] p : points) g.fill(x + p[0] + 1, y + p[1] + 1, x + p[0] + 2, y + p[1] + 2, OUTLINE);
        for (int[] p : points) g.fill(x + p[0], y + p[1], x + p[0] + 1, y + p[1] + 1, GREEN);
    }

    private List<Component> tooltip(int index) {
        FarmOutputs.Entry entry = entries.get(index);
        boolean on = menu.isPicked(index);
        List<Component> lines = new ArrayList<>();
        lines.add(entry.name().copy().withStyle(ChatFormatting.WHITE));
        if (kind.byPick()) {
            if (entry.count() > 0) lines.add(Component.translatable("screen.nexium.farm.outputs_makes", entry.count()).withStyle(ChatFormatting.GRAY));
            if (entry.weight() > 1) lines.add(Component.translatable("screen.nexium.farm.outputs_weight", entry.weight()).withStyle(ChatFormatting.GRAY));
        } else if (entry.gear()) {
            lines.add(Component.translatable("farm.output.gear.tip").withStyle(ChatFormatting.GRAY));
        }
        String click = kind.byPick() ? (on ? "stop" : "make") : (on ? "drop" : "keep");
        lines.add(Component.translatable("screen.nexium.farm.outputs_click_" + click).withStyle(on ? ChatFormatting.RED : ChatFormatting.GREEN));
        return lines;
    }
}
