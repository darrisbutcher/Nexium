package net.nexium.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.nexium.temppad.Spot;
import net.nexium.temppad.TemppadActionPayload;
import net.nexium.temppad.TemppadOpenPayload;

import java.util.List;
import java.util.Locale;

/**
 * The Temppad: a name box and a button that saves the spot you stand on, then the saved places. Click a place to open a pair of
 * doorways to it, the small X beside it to forget it. The mouse wheel scrolls a long list.
 */
public class TemppadScreen extends Screen {
    private static final int WIDTH = 220, ROW = 20, ROWS = 6, TOP = 68;
    private TemppadOpenPayload data;
    private int left, top, panelHeight, scroll;
    private EditBox nameBox;
    private Button saveButton;
    private final Button[] rows = new Button[ROWS];
    private final Button[] deletes = new Button[ROWS];
    private final int[] shown = new int[ROWS];

    public TemppadScreen(TemppadOpenPayload data) {
        super(Component.translatable("item.nexium.temppad"));
        this.data = data;
    }

    /** A new list from the server after a save or delete. */
    public void update(TemppadOpenPayload next) {
        this.data = next;
        refresh();
    }

    @Override
    protected void init() {
        panelHeight = TOP + ROWS * ROW + 8;
        left = (width - WIDTH) / 2;
        top = (height - panelHeight) / 2;
        nameBox = new EditBox(font, left + 8, top + 40, WIDTH - 16 - 76, 14, Component.translatable("screen.nexium.temppad.name"));
        nameBox.setMaxLength(Spot.MAX_NAME);
        nameBox.setHint(Component.translatable("screen.nexium.temppad.name_hint"));
        addRenderableWidget(nameBox);
        saveButton = addRenderableWidget(Button.builder(Component.translatable("screen.nexium.temppad.save"), b -> save())
                .bounds(left + WIDTH - 8 - 72, top + 39, 72, 16).build());
        for (int i = 0; i < ROWS; i++) {
            final int row = i;
            rows[i] = addRenderableWidget(Button.builder(Component.empty(), b -> go(shown[row]))
                    .bounds(left + 8, top + TOP + i * ROW, WIDTH - 16 - 22, ROW - 2).build());
            deletes[i] = addRenderableWidget(Button.builder(Component.literal("X").withStyle(ChatFormatting.RED), b -> delete(shown[row]))
                    .bounds(left + WIDTH - 8 - 20, top + TOP + i * ROW, 20, ROW - 2)
                    .tooltip(Tooltip.create(Component.translatable("screen.nexium.temppad.delete"))).build());
        }
        refresh();
    }

    /** Saves where the player stands (the name box is the name). */
    public void save() {
        ClientPlayNetworking.send(new TemppadActionPayload(TemppadActionPayload.SAVE, data.source(), 0, nameBox.getValue()));
        nameBox.setValue("");
    }

    /** Presses the spot's button in the list (for the client test). */
    public void pressRow(int row) {
        go(shown[row]);
    }

    private void go(int index) {
        if (index < 0 || index >= data.spots().size()) return;
        ClientPlayNetworking.send(new TemppadActionPayload(TemppadActionPayload.OPEN, data.source(), index, ""));
        onClose();
    }

    private void delete(int index) {
        if (index < 0 || index >= data.spots().size()) return;
        ClientPlayNetworking.send(new TemppadActionPayload(TemppadActionPayload.DELETE, data.source(), index, ""));
    }

    private boolean canOpen() {
        return data.hasCell() && data.stored() >= data.perTick();
    }

    private void refresh() {
        List<Spot> spots = data.spots();
        scroll = Math.clamp(scroll, 0, Math.max(0, spots.size() - ROWS));
        saveButton.active = spots.size() < data.max();
        saveButton.setTooltip(saveButton.active ? null : Tooltip.create(Component.translatable("screen.nexium.temppad.full", data.max())));
        for (int i = 0; i < ROWS; i++) {
            int index = scroll + i;
            Spot spot = index < spots.size() ? spots.get(index) : null;
            shown[i] = spot == null ? -1 : index;
            rows[i].visible = deletes[i].visible = spot != null;
            if (spot == null) continue;
            String where = String.format(Locale.ROOT, "%.0f, %.0f, %.0f", spot.x(), spot.y(), spot.z());
            rows[i].setMessage(Component.literal(spot.name()).append(Component.literal("  " + where + "  " + spot.dimension().identifier().getPath())
                    .withStyle(ChatFormatting.GRAY)));
            rows[i].active = canOpen();
            rows[i].setTooltip(Tooltip.create(Component.translatable(canOpen() ? "screen.nexium.temppad.open.tip" : "screen.nexium.temppad.no_power.tip",
                    String.format(Locale.ROOT, "%,d", data.perTick()), data.gateTicks() / 20)));
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (data.spots().size() > ROWS) {
            scroll -= (int) Math.signum(scrollY);
            refresh();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        Palette.DARK.panel(g, left, top, WIDTH, panelHeight);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.text(font, title, left + 8, top + 8, Palette.DARK.text(), false);
        Component count = Component.translatable("screen.nexium.temppad.count", data.spots().size(), data.max());
        g.text(font, count, left + WIDTH - 8 - font.width(count), top + 8, 0xFFA0A0A0, false);
        Component charge = data.hasCell()
                ? Component.translatable("screen.nexium.cell.charge", String.format(Locale.ROOT, "%,d", data.stored()), String.format(Locale.ROOT, "%,d", data.capacity()))
                : Component.translatable("screen.nexium.cell.empty");
        g.text(font, charge, left + 8, top + 20, data.hasCell() ? 0xFFA0E0A0 : 0xFFFF6060, false);
        Component cost = Component.translatable("screen.nexium.temppad.cost", String.format(Locale.ROOT, "%,d", data.perTick()), data.gateTicks() / 20);
        g.text(font, cost, left + 8, top + 30, 0xFF909090, false);
        if (data.spots().isEmpty()) {
            Component none = Component.translatable("screen.nexium.temppad.none");
            g.text(font, none, left + (WIDTH - font.width(none)) / 2, top + TOP + 8, 0xFF808080, false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
