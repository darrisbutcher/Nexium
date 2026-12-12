package net.nexium.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.nexium.essentials.config.ConfigSchema;
import net.nexium.essentials.config.ConfigSchema.Entry;
import net.nexium.essentials.config.NexusConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * The Nexium settings screen: every setting in {@code config/nexium.json}, grouped by feature. A switch is a
 * button, a number is a box (clamped to its limits when you leave it), and each setting has its own Reset beside it;
 * "Reset page" and "Reset all" put a whole group or everything back. Changes are saved as they are made. Hover a setting
 * for what it does, its default and whether it is for your own game or for the world you host.
 */
public class ConfigScreen extends Screen {
    private static final int PAD = 8, SIDE = 112, ROW = 24, TOP = 30, BOTTOM_NOTE = 36, CONTROL = 60, RESET = 40;
    private static final int PANEL = 0xD8101016, EDGE = 0xFF50505F, GOLD = 0xFFFFBE3C, TEXT = 0xFFE0E0E0, DIM = 0xFF8C8C98;

    /** The group shown last, so the screen opens where it was left. */
    private static String lastGroup = ConfigSchema.GROUPS.getFirst();

    private final Screen parent;
    private String group;
    private int firstRow;
    private final List<Row> rows = new ArrayList<>();
    private final List<Button> groupButtons = new ArrayList<>();
    private Button resetPage;
    private int listLeft, listRight, listTop, listBottom;

    /** One setting on the page: its label's place and the widgets that edit it. */
    private static final class Row {
        final Entry entry;
        Button toggle;
        EditBox box;
        Button reset;

        Row(Entry entry) {
            this.entry = entry;
        }
    }

    public ConfigScreen(Screen parent) {
        super(Component.translatable("screen.nexium.config"));
        this.parent = parent;
        this.group = lastGroup;
    }

    // ---- state for tests -------------------------------------------------------------------------------------------

    public String group() {
        return group;
    }

    public int rowCount() {
        return rows.size();
    }

    /** The first setting shown on the page, counted from 0 (for tests). */
    public int firstRow() {
        return firstRow;
    }

    /** How many settings fit on the page at once (for tests). */
    public int rowsShown() {
        return visibleRows();
    }

    /** The middle of the scroll bar's handle, in screen coordinates, or null when the page fits and there is no bar (for tests). */
    public int[] scrollHandleCentre() {
        if (rows.size() <= visibleRows()) return null;
        int trackHeight = visibleRows() * ROW;
        int thumb = Math.max(12, trackHeight * visibleRows() / rows.size());
        int thumbY = listTop + (trackHeight - thumb) * firstRow / Math.max(1, rows.size() - visibleRows());
        return new int[]{width - PAD - 5, thumbY + thumb / 2};
    }

    /**
     * The middle of a setting's button (a switch, or Edit for a list) on the current page, scrolling its row into view first; null if
     * the page has no such setting or it has a number box instead (for tests, which click it).
     */
    public int[] controlCentre(String field) {
        int index = page().stream().map(Entry::field).toList().indexOf(field);
        if (index < 0 || rows.get(index).toggle == null) return null;
        if (index < firstRow) firstRow = index;
        if (index >= firstRow + visibleRows()) firstRow = index - visibleRows() + 1;
        refresh();
        Button b = rows.get(index).toggle;
        return new int[]{b.getX() + b.getWidth() / 2, b.getY() + b.getHeight() / 2};
    }

    /** The settings on the current page, in order. */
    public List<Entry> page() {
        return rows.stream().map(r -> r.entry).toList();
    }

    public void showGroup(String id) {
        if (!ConfigSchema.GROUPS.contains(id)) return;
        group = id;
        lastGroup = id;
        firstRow = 0;
        rebuildRows();
    }

    // ---- widgets ---------------------------------------------------------------------------------------------------

    @Override
    protected void init() {
        listLeft = PAD + SIDE + 10;
        listRight = width - PAD - 10;
        listTop = TOP + 4;
        listBottom = height - BOTTOM_NOTE - PAD;

        groupButtons.clear();
        int y = TOP;
        for (String id : ConfigSchema.GROUPS) {
            Button b = addRenderableWidget(Button.builder(Component.translatable("screen.nexium.config.group." + id),
                    button -> showGroup(id)).bounds(PAD, y, SIDE, 20).build());
            groupButtons.add(b);
            y += 22;
        }
        int bottom = height - PAD - 20;
        addRenderableWidget(Button.builder(Component.translatable("screen.nexium.config.done"), b -> onClose())
                .bounds(PAD, bottom, SIDE, 20).build());
        resetPage = addRenderableWidget(Button.builder(Component.translatable("screen.nexium.config.reset_page"), b -> resetPage())
                .bounds(PAD, bottom - 44, SIDE, 20)
                .tooltip(Tooltip.create(Component.translatable("screen.nexium.config.reset_page.tip"))).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.nexium.config.reset_all"), b -> resetAll())
                .bounds(PAD, bottom - 22, SIDE, 20)
                .tooltip(Tooltip.create(Component.translatable("screen.nexium.config.reset_all.tip"))).build());
        rebuildRows();
    }

    private int visibleRows() {
        return Math.max(1, (listBottom - listTop) / ROW);
    }

    private void rebuildRows() {
        for (Row row : rows) {
            if (row.toggle != null) removeWidget(row.toggle);
            if (row.box != null) removeWidget(row.box);
            removeWidget(row.reset);
        }
        rows.clear();
        NexusConfig config = NexusConfig.get();
        for (Entry entry : ConfigSchema.in(group)) {
            Row row = new Row(entry);
            if (entry.isAssemblerList()) {
                row.toggle = addRenderableWidget(Button.builder(Component.empty(), b -> minecraft.gui.setScreen(new AssemblerListScreen(this, entry)))
                        .bounds(0, 0, CONTROL, 18).build());
            } else if (entry.isBlockList()) {
                row.toggle = addRenderableWidget(Button.builder(Component.empty(), b -> minecraft.gui.setScreen(new BlockListScreen(this, entry)))
                        .bounds(0, 0, CONTROL, 18).build());
            } else if (entry.isSwitch()) {
                row.toggle = addRenderableWidget(Button.builder(Component.empty(), b -> {
                    entry.setBoolean(NexusConfig.get(), !entry.getBoolean(NexusConfig.get()));
                    changed();
                }).bounds(0, 0, CONTROL, 18).build());
            } else {
                row.box = new EditBox(font, 0, 0, CONTROL, 18, Component.translatable(entry.nameKey()));
                row.box.setMaxLength(9);
                row.box.setValue(Integer.toString(entry.getInt(config)));
                row.box.setResponder(text -> {
                    try {
                        int value = Integer.parseInt(text.trim());
                        entry.setInt(NexusConfig.get(), value);
                        NexusConfig.save();
                    } catch (NumberFormatException ignored) {
                        // Half-typed: keep the old value until the box is left
                    }
                });
                addRenderableWidget(row.box);
            }
            row.reset = addRenderableWidget(Button.builder(Component.translatable("screen.nexium.config.reset"), b -> {
                entry.reset(NexusConfig.get());
                changed();
            }).bounds(0, 0, RESET, 18)
                    .tooltip(Tooltip.create(Component.translatable("screen.nexium.config.reset.tip"))).build());
            rows.add(row);
        }
        firstRow = Mth.clamp(firstRow, 0, Math.max(0, rows.size() - visibleRows()));
        refresh();
    }

    /** After a setting changed: save, and update every widget to match. */
    private void changed() {
        NexusConfig.save();
        refresh();
    }

    private void resetPage() {
        for (Entry e : ConfigSchema.in(group)) e.reset(NexusConfig.get());
        changed();
    }

    private void resetAll() {
        for (Entry e : ConfigSchema.ENTRIES) e.reset(NexusConfig.get());
        changed();
    }

    /** Puts the widgets where the scroll position says, hides the ones off the page and shows the current values. */
    private void refresh() {
        NexusConfig config = NexusConfig.get();
        int controlX = listRight - RESET - 4 - CONTROL;
        int visible = visibleRows();
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            boolean shown = i >= firstRow && i < firstRow + visible;
            int y = listTop + (i - firstRow) * ROW + 3;
            Entry e = row.entry;
            if (row.toggle != null) {
                row.toggle.setPosition(controlX, y);
                row.toggle.visible = shown;
                if (e.isAssemblerList()) row.toggle.setMessage(Component.translatable("screen.nexium.config.edit_off", e.getList(config).size()));
                else if (e.isBlockList()) row.toggle.setMessage(Component.translatable("screen.nexium.config.edit", e.getList(config).size()));
                else row.toggle.setMessage(Component.translatable(e.getBoolean(config) ? "screen.nexium.config.on" : "screen.nexium.config.off"));
            }
            if (row.box != null) {
                row.box.setPosition(controlX, y);
                row.box.visible = shown;
                if (!row.box.isFocused()) row.box.setValue(Integer.toString(e.getInt(config)));
            }
            row.reset.setPosition(listRight - RESET, y);
            row.reset.visible = shown;
            row.reset.active = !e.isDefault(config);
        }
        for (int i = 0; i < groupButtons.size(); i++) groupButtons.get(i).active = !ConfigSchema.GROUPS.get(i).equals(group);
        if (resetPage != null) resetPage.active = ConfigSchema.in(group).stream().anyMatch(e -> !e.isDefault(config));
    }

    @Override
    public void tick() {
        // A box that has been left shows the real (clamped) value again
        refresh();
    }

    // ---- input and drawing -----------------------------------------------------------------------------------------

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= listLeft - 4 && rows.size() > visibleRows()) {
            firstRow = Mth.clamp(firstRow - (int) Math.signum(scrollY), 0, rows.size() - visibleRows());
            refresh();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Whether the point is on the scroll bar (a little wider than it is drawn, so it is easy to hit). */
    private boolean onScrollBar(double x, double y) {
        return rows.size() > visibleRows() && x >= width - PAD - 9 && x < width - PAD && y >= listTop && y < listTop + visibleRows() * ROW;
    }

    /** Scrolls so the middle of the bar's handle is at {@code y}: a click on the bar, or a drag along it. */
    private void scrollTo(double y) {
        int visible = visibleRows();
        int trackHeight = visible * ROW;
        int thumb = Math.max(12, trackHeight * visible / rows.size());
        int range = rows.size() - visible;
        double fraction = (y - listTop - thumb / 2.0) / Math.max(1, trackHeight - thumb);
        firstRow = Mth.clamp((int) Math.round(fraction * range), 0, range);
        refresh();
    }

    private boolean draggingBar;

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && onScrollBar(event.x(), event.y())) {
            draggingBar = true;
            scrollTo(event.y());
            return true;
        }
        // A click outside the boxes leaves them, so the value is tidied
        boolean handled = super.mouseClicked(event, doubleClick);
        refresh();
        return handled;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingBar) {
            scrollTo(event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        boolean was = draggingBar;
        draggingBar = false;
        return was || super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        NexusConfig.save();
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(PAD - 2, 4, width - PAD + 2, height - 4, PANEL);
        g.fill(PAD - 2, 4, width - PAD + 2, 5, EDGE);
        g.fill(PAD - 2, height - 5, width - PAD + 2, height - 4, EDGE);
        g.fill(PAD + SIDE + 4, TOP, PAD + SIDE + 5, height - PAD - 4, EDGE);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.text(font, title.copy().withStyle(net.minecraft.ChatFormatting.BOLD), PAD + 2, 12, GOLD, false);
        g.text(font, Component.translatable("screen.nexium.config.group." + group), listLeft, 12, TEXT, false);
        NexusConfig config = NexusConfig.get();
        int visible = visibleRows();
        int labelRight = listRight - RESET - 4 - CONTROL - 6;
        Row hovered = null;
        for (int i = firstRow; i < rows.size() && i < firstRow + visible; i++) {
            Row row = rows.get(i);
            int y = listTop + (i - firstRow) * ROW;
            Entry e = row.entry;
            Component name = Component.translatable(e.nameKey());
            int color = e.isDefault(config) ? TEXT : GOLD;
            // Long names are cut to the room there is
            String shown = font.plainSubstrByWidth(name.getString(), labelRight - listLeft);
            g.text(font, shown, listLeft, y + 8, color, false);
            if (mouseX >= listLeft && mouseX < listRight && mouseY >= y && mouseY < y + ROW) hovered = row;
        }
        if (rows.size() > visible) {
            int trackTop = listTop, trackHeight = visible * ROW;
            int thumb = Math.max(12, trackHeight * visible / rows.size());
            int thumbY = trackTop + (trackHeight - thumb) * firstRow / Math.max(1, rows.size() - visible);
            g.fill(width - PAD - 6, trackTop, width - PAD - 3, trackTop + trackHeight, 0xFF2A2A36);
            g.fill(width - PAD - 6, thumbY, width - PAD - 3, thumbY + thumb, 0xFF8C8CAA);
        }
        List<FormattedCharSequence> note = font.split(Component.translatable("screen.nexium.config.note"), listRight - listLeft);
        for (int i = 0; i < note.size() && i < 2; i++) g.text(font, note.get(i), listLeft, height - BOTTOM_NOTE + i * 10, DIM, false);
        if (hovered != null && !(hovered.reset.isHovered())) drawTooltip(g, hovered, mouseX, mouseY);
    }

    private void drawTooltip(GuiGraphicsExtractor g, Row row, int mouseX, int mouseY) {
        Entry e = row.entry;
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(e.nameKey()).withStyle(net.minecraft.ChatFormatting.GOLD));
        lines.add(Component.translatable(e.tipKey()));
        NexusConfig defaults = new NexusConfig();
        Component applies = Component.translatable(e.clientSide() ? "screen.nexium.config.client" : "screen.nexium.config.server");
        if (e.isList()) {
            int count = e.getList(defaults).size();
            lines.add(Component.translatable("screen.nexium.config.default", count == 0 ? Component.translatable("screen.nexium.config.empty")
                    : Component.translatable("screen.nexium.config.entries", count)).withStyle(net.minecraft.ChatFormatting.GRAY));
        } else if (e.isSwitch()) {
            lines.add(Component.translatable("screen.nexium.config.default",
                    Component.translatable(e.getBoolean(defaults) ? "screen.nexium.config.on" : "screen.nexium.config.off"))
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("screen.nexium.config.range", e.min(), e.max(), e.getInt(defaults))
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("screen.nexium.config.applies", applies).withStyle(net.minecraft.ChatFormatting.DARK_AQUA));
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        int room = Math.max(120, width / 2); // a very small screen leaves less than the usual width
        for (Component line : lines) wrapped.addAll(net.nexium.client.Tooltips.split(font, line, room));
        g.setTooltipForNextFrame(font, wrapped, mouseX, mouseY);
    }
}
