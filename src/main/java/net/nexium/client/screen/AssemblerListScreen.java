package net.nexium.client.screen;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.nexium.essentials.assembler.Buildable;
import net.nexium.essentials.assembler.TurnedOff;
import net.nexium.essentials.config.ConfigSchema.Entry;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.essentials.farm.FarmData;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Turns things the Farm Assembler makes off and on (the {@code assemblerDisabled} setting, see {@link TurnedOff}): every farm, the
 * Master Librarian, the Hostile Mob Switch, the AIOTs and the farms data packs add, each with its icon and an On / Off button. An id on
 * the list that names nothing the game has now (a data pack that is gone) is shown too, so it can be taken off. Changes are saved as they
 * are made, and a world this game hosts picks them up within a second.
 */
public class AssemblerListScreen extends Screen {
    private static final int PAD = 8, ROW = 20, WIDTH = 280, BUTTON = 40, HELP_TOP = 38;
    private static final int PANEL = 0xD8101016, EDGE = 0xFF50505F, GOLD = 0xFFFFBE3C, TEXT = 0xFFE0E0E0, DIM = 0xFF8C8C98,
            ROW_ON = 0x30FFFFFF, ROW_OFF = 0x40FF5050;

    private final Screen parent;
    private final Entry entry;
    /** One line of the list: something the Assembler makes, or an id on the list that names nothing now. */
    private record Line(String id, @Nullable Buildable target) {}

    private final List<Line> lines = new ArrayList<>();
    private final List<Button> toggles = new ArrayList<>();
    private Button allOn;
    private int firstRow, listLeft, listTop, listBottom;
    /** The help text above the list, as wrapped to the panel; the list starts under its last line. */
    private List<FormattedCharSequence> help = List.of();

    public AssemblerListScreen(Screen parent, Entry entry) {
        super(Component.translatable(entry.nameKey()));
        this.parent = parent;
        this.entry = entry;
    }

    // ---- state for tests -------------------------------------------------------------------------------------------

    /** The ids of the lines, in order. */
    public List<String> ids() {
        return lines.stream().map(Line::id).toList();
    }

    /** Whether the setting has this id turned off. */
    public boolean isOff(String id) {
        return off().contains(id);
    }

    /** The middle of the On / Off button of this id, scrolling it into view first; null if there is no such line (for tests, which click it). */
    public int[] buttonCentre(String id) {
        int index = ids().indexOf(id);
        if (index < 0) return null;
        if (index < firstRow) firstRow = index;
        if (index >= firstRow + visibleRows()) firstRow = index - visibleRows() + 1;
        layout();
        Button b = toggles.get(index);
        return new int[]{b.getX() + b.getWidth() / 2, b.getY() + b.getHeight() / 2};
    }

    /** The middle of the "Turn all on" button (for tests, which click it). */
    public int[] allOnCentre() {
        return new int[]{allOn.getX() + allOn.getWidth() / 2, allOn.getY() + allOn.getHeight() / 2};
    }

    // ---- widgets ---------------------------------------------------------------------------------------------------

    @Override
    protected void init() {
        listLeft = (width - WIDTH) / 2;
        help = font.split(Component.translatable("screen.nexium.assemblerlist.help"), WIDTH);
        listTop = HELP_TOP + help.size() * 10 + 6;
        listBottom = height - 34;
        int bottom = height - 28;
        allOn = addRenderableWidget(Button.builder(Component.translatable("screen.nexium.assemblerlist.all_on"), b -> setAll())
                .bounds(listLeft, bottom, WIDTH / 2 - 4, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.nexium.config.done"), b -> onClose())
                .bounds(listLeft + WIDTH / 2 + 4, bottom, WIDTH / 2 - 4, 20).build());
        rebuild();
    }

    private int visibleRows() {
        return Math.max(1, (listBottom - listTop) / ROW);
    }

    private List<String> off() {
        return entry.getList(NexusConfig.get());
    }

    /** Lists everything the Assembler makes, then any id on the list that names nothing now. */
    private void rebuild() {
        for (Button b : toggles) removeWidget(b);
        toggles.clear();
        lines.clear();
        List<String> known = new ArrayList<>();
        for (Buildable target : FarmData.buildables()) {
            lines.add(new Line(target.id(), target));
            known.add(target.id());
        }
        for (String id : off()) if (!known.contains(id)) lines.add(new Line(id, null));
        for (Line line : lines) {
            toggles.add(addRenderableWidget(Button.builder(Component.empty(), b -> toggle(line.id())).bounds(0, 0, BUTTON, 16).build()));
        }
        firstRow = Mth.clamp(firstRow, 0, Math.max(0, lines.size() - visibleRows()));
        layout();
    }

    /** Puts the buttons where the scroll position says, with their current label. */
    private void layout() {
        int visible = visibleRows();
        firstRow = Mth.clamp(firstRow, 0, Math.max(0, lines.size() - visible));
        Set<String> off = Set.copyOf(off());
        for (int i = 0; i < toggles.size(); i++) {
            Button b = toggles.get(i);
            boolean shown = i >= firstRow && i < firstRow + visible;
            b.visible = shown;
            b.active = shown;
            b.setPosition(listLeft + WIDTH - BUTTON - (scrolls() ? 6 : 0), listTop + (i - firstRow) * ROW + 2);
            boolean isOff = off.contains(lines.get(i).id());
            b.setMessage(Component.translatable(isOff ? "screen.nexium.config.off" : "screen.nexium.config.on")
                    .withStyle(isOff ? ChatFormatting.RED : ChatFormatting.GREEN));
        }
        if (allOn != null) allOn.active = !off.isEmpty();
    }

    private boolean scrolls() {
        return lines.size() > visibleRows();
    }

    // ---- actions ---------------------------------------------------------------------------------------------------

    /** Turns this id off, or back on. An id that names nothing now goes from the list when turned on, and its line with it. */
    public void toggle(String id) {
        // A new list rather than the old one changed: a hosted world's server reads it every second
        List<String> list = new ArrayList<>(off());
        if (!list.remove(id)) list.add(id);
        entry.setList(NexusConfig.get(), list);
        NexusConfig.save();
        if (lines.stream().anyMatch(l -> l.id().equals(id) && l.target() == null)) rebuild();
        else layout();
    }

    /** Turns everything back on. */
    private void setAll() {
        entry.setList(NexusConfig.get(), List.of());
        NexusConfig.save();
        rebuild();
    }

    // ---- input and drawing -----------------------------------------------------------------------------------------

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrolls()) {
            firstRow = Mth.clamp(firstRow - (int) Math.signum(scrollY), 0, lines.size() - visibleRows());
            layout();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
        int left = listLeft - PAD;
        g.fill(left, 4, left + WIDTH + 2 * PAD, height - 4, PANEL);
        g.fill(left, 4, left + WIDTH + 2 * PAD, 5, EDGE);
        g.fill(left, height - 5, left + WIDTH + 2 * PAD, height - 4, EDGE);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.text(font, title.copy().withStyle(ChatFormatting.BOLD), listLeft, 12, GOLD, false);
        Set<String> off = Set.copyOf(off());
        long offCount = lines.stream().filter(l -> off.contains(l.id())).count();
        g.text(font, Component.translatable("screen.nexium.assemblerlist.count", offCount, lines.size()), listLeft, 26, TEXT, false);
        for (int i = 0; i < help.size(); i++) g.text(font, help.get(i), listLeft, HELP_TOP + i * 10, DIM, false);

        int visible = visibleRows();
        int rowRight = listLeft + WIDTH - BUTTON - 4 - (scrolls() ? 6 : 0);
        Line hovered = null;
        for (int i = firstRow; i < lines.size() && i < firstRow + visible; i++) {
            Line line = lines.get(i);
            int y = listTop + (i - firstRow) * ROW;
            boolean isOff = off.contains(line.id());
            g.fill(listLeft, y, rowRight, y + ROW - 2, isOff ? ROW_OFF : ROW_ON);
            if (line.target() != null) g.item(line.target().icon(), listLeft + 1, y + 1);
            Component name = line.target() != null ? line.target().displayName()
                    : Component.translatable("screen.nexium.assemblerlist.unknown", line.id());
            g.text(font, font.plainSubstrByWidth(name.getString(), rowRight - listLeft - 24), listLeft + 21, y + 5, isOff ? DIM : TEXT, false);
            if (mouseX >= listLeft && mouseX < rowRight && mouseY >= y && mouseY < y + ROW - 2) hovered = line;
        }
        if (scrolls()) {
            int trackHeight = visible * ROW, thumb = Math.max(12, trackHeight * visible / lines.size());
            int thumbY = listTop + (trackHeight - thumb) * firstRow / Math.max(1, lines.size() - visible);
            int x = listLeft + WIDTH - 3;
            g.fill(x, listTop, x + 3, listTop + trackHeight, 0xFF2A2A36);
            g.fill(x, thumbY, x + 3, thumbY + thumb, 0xFF8C8CAA);
        }
        if (hovered != null) {
            List<Component> tip = new ArrayList<>();
            if (hovered.target() != null) {
                tip.add(hovered.target().displayName().copy().withStyle(ChatFormatting.WHITE));
                tip.add(hovered.target().makes().copy().withStyle(ChatFormatting.GRAY));
            } else {
                tip.add(Component.translatable("screen.nexium.assemblerlist.unknown_tip").withStyle(ChatFormatting.GRAY));
            }
            tip.add(Component.translatable("screen.nexium.assemblerlist.id", hovered.id()).withStyle(ChatFormatting.DARK_GRAY));
            net.nexium.client.Tooltips.show(g, font, tip, mouseX, mouseY);
        }
    }
}
