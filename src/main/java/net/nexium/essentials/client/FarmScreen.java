package net.nexium.essentials.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.nexium.essentials.farm.FarmBlockEntity;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.essentials.farm.FarmMenu;
import net.nexium.essentials.farm.Overclock;
import net.nexium.essentials.ironfarm.IronFarmItem;

import java.util.List;

/**
 * The screen of every {@link FarmKind} farm, drawn with plain rectangles like the Iron Farm's: the input slot (when the
 * kind has one), a bar towards the next cycle, what it is doing, and the output.
 */
public class FarmScreen extends AbstractContainerScreen<FarmMenu> {
    private static final int OUTLINE = 0xFF000000, BODY = 0xFF535353, HIGHLIGHT = 0xFF6B6B6B, SHADOW = 0xFF262626;
    private static final int SLOT_FILL = 0xFF333333, SLOT_DARK = 0xFF262626, SLOT_LIGHT = 0xFF6B6B6B;
    private static final int TEXT = 0xFFE0E0E0, MUTED = 0xFFA0A0A0;
    private static final int WORKING = 0xFFE8B23A, BLOCKED = 0xFFE05050;
    private static final int BAR_X = 30, BAR_Y = 21, BAR_W = 138, BAR_H = 6;
    /** The top of the Outputs button: below the status line, which runs from {@code BAR_Y + BAR_H + 4} down 9. */
    private static final int OUTPUTS_Y = 43;

    public FarmScreen(FarmMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, FarmMenu.WIDTH, menu.height());
        inventoryLabelY = menu.inventoryTop() - 11;
    }

    private Button outputsButton, overclockButton;
    private Button switchButton;
    /** The Outputs menu is open in front of this screen: the farm's menu stays open behind it. */
    private boolean picking;
    /** The picks the Outputs button's tooltip was made for. */
    private int tipPicked = -1;

    @Override
    protected void init() {
        super.init();
        overclockButton = addRenderableWidget(OverclockUi.create(leftPos, topPos, imageWidth, menu.containerId, FarmMenu.BTN_OVERCLOCK, FarmMenu.BTN_OVERCLOCK_BACK));
        switchButton = addRenderableWidget(net.nexium.essentials.client.PowerSwitchUi.create(leftPos, topPos, imageWidth, menu.containerId, FarmMenu.BTN_SWITCH, menu.inventoryTop()));
        OverclockUi.refresh(overclockButton, menu.overclock(), menu.shownEnergyPerTick());
        net.nexium.essentials.client.PowerSwitchUi.refresh(switchButton, menu.off());
        if (menu.kind().hasOutputs()) {
            // On a row of its own under the status line (whatever that says, it is never covered), as wide as the slots: opens the menu that picks what the farm makes
            outputsButton = addRenderableWidget(Button.builder(Component.empty(), b -> openOutputs())
                    .bounds(leftPos + 8, topPos + OUTPUTS_Y, 160, 13).build());
            tipPicked = -1;
            refreshOutputsButton();
        }
    }

    private void openOutputs() {
        if (minecraft == null) return;
        picking = true;
        minecraft.gui.setScreen(new FarmOutputsScreen(this, menu));
    }

    /** The Outputs menu is done: this screen is shown again and behaves as usual. */
    void outputsClosed() {
        picking = false;
    }

    @Override
    public void removed() {
        // Hiding this screen behind the Outputs menu must not close the farm's menu
        if (!picking) super.removed();
    }

    /** "Outputs 3/8" on the button, and in its tooltip what is picked. */
    private void refreshOutputsButton() {
        FarmKind kind = menu.kind();
        outputsButton.setMessage(Component.translatable("screen.nexium.farm.outputs", menu.pickedCount(), kind.outputs().size()));
        int picked = menu.picked();
        if (picked == tipPicked) return;
        tipPicked = picked;
        net.minecraft.network.chat.MutableComponent names = Component.empty();
        for (int i = 0; i < kind.outputs().size(); i++) {
            if ((picked >> i & 1) == 0) continue;
            if (!names.getSiblings().isEmpty()) names.append(Component.literal(", "));
            names.append(kind.outputs().get(i).name());
        }
        net.minecraft.network.chat.MutableComponent tip = Component.translatable("screen.nexium.farm.outputs_title").withStyle(ChatFormatting.WHITE)
                .append(Component.literal("\n"))
                .append(Component.translatable(kind.byPick() ? "screen.nexium.farm.outputs_tip_pick" : "screen.nexium.farm.outputs_tip_keep").withStyle(ChatFormatting.GRAY))
                .append(Component.literal("\n"));
        tip.append(picked == 0 ? Component.translatable("screen.nexium.farm_nothing").withStyle(ChatFormatting.RED) : names.withStyle(ChatFormatting.GREEN));
        outputsButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(tip));
    }

    /** The middle of the Outputs button in GUI pixels (for the client test), or null on a farm without one. */
    public int[] outputsCentre() {
        return outputsButton == null ? null : new int[]{outputsButton.getX() + outputsButton.getWidth() / 2, outputsButton.getY() + outputsButton.getHeight() / 2};
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (outputsButton != null) refreshOutputsButton();
        OverclockUi.refresh(overclockButton, menu.overclock(), menu.shownEnergyPerTick());
        net.nexium.essentials.client.PowerSwitchUi.refresh(switchButton, menu.off());
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, TEXT, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
        Component status;
        int colour = BLOCKED;
        if (menu.paused()) {
            status = Component.translatable("screen.nexium.farm_paused");
        } else if (menu.missing()) {
            status = Component.translatable("screen.nexium.farm_missing");
        } else if (menu.nothingPicked()) {
            status = Component.translatable("screen.nexium.farm_nothing");
        } else if (menu.full()) {
            status = Component.translatable("screen.nexium.farm_full");
        } else if (menu.unpowered()) {
            status = Component.translatable("screen.nexium.no_power", net.nexium.energy.MachineEnergy.grouped(menu.shownEnergyPerTick()));
        } else if (menu.starved()) {
            status = Component.translatable("screen.nexium." + menu.kind().lang("needs"));
        } else {
            // Overclocked, the same work takes that many times fewer ticks
            int left = Math.round((1.0F - menu.progress()) * menu.cycleTicks() / Overclock.multiplier(menu.overclock()));
            status = Component.translatable("screen.nexium.farm_next", IronFarmItem.time(left));
            colour = MUTED;
        }
        g.text(font, status, BAR_X, BAR_Y + BAR_H + 4, colour, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        g.fill(x, y, x + w, y + h, OUTLINE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, BODY);
        g.fill(x + 1, y + 1, x + w - 2, y + 2, HIGHLIGHT);
        g.fill(x + 1, y + 1, x + 2, y + h - 2, HIGHLIGHT);
        g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, SHADOW);
        g.fill(x + w - 2, y + 2, x + w - 1, y + h - 1, SHADOW);
        for (Slot s : menu.slots) {
            if (s.isActive()) slot(g, leftPos + s.x, topPos + s.y);
        }

        // A faded item shows what the input slot is for
        FarmKind kind = menu.kind();
        if (kind.hasInput() && menu.slots.get(FarmBlockEntity.INPUT_SLOT).getItem().isEmpty()) {
            int ix = leftPos + FarmMenu.INPUT_X, iy = topPos + FarmMenu.INPUT_Y;
            g.fakeItem(new ItemStack(kind.inputIcon()), ix, iy);
            g.fill(ix, iy, ix + 16, iy + 16, 0xB0333333);
        }

        // The battery cell slot: a faded cell shows what it is for
        if (menu.slots.getLast().getItem().isEmpty()) net.nexium.client.MachineCellUi.hint(g, leftPos + FarmMenu.CELL_X, topPos + FarmMenu.CELL_Y);

        // Progress towards the next cycle
        int barX = leftPos + BAR_X, barY = topPos + BAR_Y;
        int barW = BAR_W;
        g.fill(barX - 1, barY - 1, barX + barW + 1, barY + BAR_H + 1, SLOT_DARK);
        g.fill(barX, barY, barX + barW, barY + BAR_H, SLOT_FILL);
        int filled = Math.round(menu.progress() * barW);
        if (filled > 0) g.fill(barX, barY, barX + filled, barY + BAR_H, menu.full() || menu.paused() || menu.starved() || menu.unpowered() || menu.nothingPicked() || menu.missing() ? BLOCKED : WORKING);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        FarmKind kind = menu.kind();
        int barX = BAR_X;
        int barW = BAR_W;
        if (hoveredSlot != null && hoveredSlot == menu.slots.getLast() && !hoveredSlot.hasItem()) {
            net.nexium.client.Tooltips.show(g, font, net.nexium.client.MachineCellUi.tooltip(), mouseX, mouseY);
        } else if (isHovering(barX - 1, BAR_Y - 1, barW + 2, BAR_H + 2, mouseX, mouseY)) {
            net.nexium.client.Tooltips.show(g, font, List.of(
                    Component.translatable("screen.nexium.farm_progress", Math.round(menu.progress() * 100)),
                    menu.makes().copy().withStyle(ChatFormatting.GRAY),
                    Component.translatable("tooltip.nexium.farm_every", IronFarmItem.time(Math.max(1, menu.cycleTicks() / Overclock.multiplier(menu.overclock())))).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (kind.hasInput() && hoveredSlot != null && hoveredSlot.index == FarmBlockEntity.INPUT_SLOT && !hoveredSlot.hasItem()) {
            net.nexium.client.Tooltips.show(g, font, List.of(
                    Component.translatable("tooltip.nexium." + kind.lang("input")).withStyle(ChatFormatting.GOLD)
            ), mouseX, mouseY);
        }
    }

    private FarmKind kind0() {
        return menu.kind();
    }

    private static void slot(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, SLOT_DARK);
        g.fill(x, y, x + 17, y + 17, SLOT_LIGHT);
        g.fill(x, y, x + 16, y + 16, SLOT_FILL);
    }

    /** The middle of the Overclock button in GUI pixels (for the client test). */
    public int[] overclockCentre() {
        return new int[]{overclockButton.getX() + overclockButton.getWidth() / 2, overclockButton.getY() + overclockButton.getHeight() / 2};
    }
}
