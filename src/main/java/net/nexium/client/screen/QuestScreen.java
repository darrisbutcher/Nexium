package net.nexium.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.nexium.client.Tooltips;
import net.nexium.quest.QuestBook;
import net.nexium.quest.QuestBook.Chapter;
import net.nexium.quest.QuestBook.Quest;
import net.nexium.quest.QuestBook.Spot;
import net.nexium.quest.QuestRequestPayload;
import net.nexium.quest.QuestStatePayload;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The quest book: the chapters down the left (with how many quests are done), and the chosen chapter on the right as a map of its
 * quests, each an icon joined by lines to the quests it needs. Green is done, gold is done with a reward to claim (click it), blue is
 * open, and grey is locked until what it needs is done; a purple corner marks a quest that waits on another chapter. Hovering a quest
 * says what to do, how far along it is and what it still needs. A map too big for the panel is moved by dragging or the mouse wheel.
 * Progress comes from the server once a second.
 */
public class QuestScreen extends Screen {
    private static final int SIDE = 112, PAD = 8, NODE = 22, COL_W = 44, ROW_H = 26, MARGIN = 4;
    private static final int GREEN = 0xFF55D86B, GOLD = 0xFFFFBE3C, TEXT = 0xFFE0E0E0, DIM = 0xFF8C8C98, PANEL = 0xE0101016, EDGE = 0xFF50505F,
            BLUE = 0xFF3FB8FF, OTHER = 0xFFB07CFF, MAP = 0xFF0C0C12;

    private static int lastChapter;

    private final Map<String, QuestStatePayload.Entry> state = new HashMap<>();
    private int chapter, left, top, panelW, panelH, sinceRequest, sideScroll, sideRows;
    /** How far the map is moved from its top left corner, when it is bigger than the space for it. */
    private double panX, panY;
    private boolean dragging;
    private Map<Quest, Spot> spots = Map.of();
    private final List<Button> chapterButtons = new ArrayList<>();
    /** The book as played (see {@link QuestBook#inPlay()}): it changes when the server's settings turn a farm off or on. */
    private List<Chapter> book = QuestBook.inPlay();

    public QuestScreen(QuestStatePayload data) {
        super(Component.translatable("screen.nexium.quests"));
        chapter = Mth.clamp(lastChapter, 0, Math.max(0, book.size() - 1));
        update(data);
    }

    public void update(QuestStatePayload data) {
        state.clear();
        for (QuestStatePayload.Entry e : data.entries()) state.put(e.key(), e);
        // The server turned a farm off or on since the screen was laid out: lay it out again for the book as it is now
        if (minecraft != null && QuestBook.inPlay() != book) rebuildWidgets();
        refresh();
    }

    // ---- state for tests ---------------------------------------------------------------------------------------------

    public int chapterIndex() {
        return chapter;
    }

    public void showChapter(int index) {
        if (index < 0 || index >= book.size()) return;
        chapter = index;
        lastChapter = index;
        spots = QuestBook.layout(book.get(index));
        focus();
        scrollSideTo(index);
        refresh();
    }

    /** Moves the map to where the player is in the chapter: the first quest that is open and not done (or the first not done, or the first). */
    private void focus() {
        if (book.isEmpty()) return;
        List<Quest> quests = book.get(chapter).quests();
        Quest at = quests.stream().filter(q -> !done(q) && !locked(q)).findFirst()
                .orElse(quests.stream().filter(q -> !done(q)).findFirst().orElse(quests.isEmpty() ? null : quests.getFirst()));
        panX = panY = 0;
        if (at != null) centerOn(at);
    }

    public boolean done(Quest q) {
        QuestStatePayload.Entry e = state.get(q.key());
        return e != null && e.done();
    }

    private boolean done(String key) {
        QuestStatePayload.Entry e = state.get(key);
        return e != null && e.done();
    }

    /** Whether a quest is still closed: some quest it needs, in its chapter or another, is not done. A finished quest is never closed. */
    public boolean locked(Quest quest) {
        if (done(quest)) return false;
        for (String need : quest.needs()) if (!done(need)) return true;
        return false;
    }

    /** Whether the quest is finished and its reward waits to be claimed. */
    public boolean claimable(Quest q) {
        QuestStatePayload.Entry e = state.get(q.key());
        return e != null && e.claimable();
    }

    /** Claims the reward of a quest (what a click on its gold icon does), if it can be claimed. */
    public boolean claim(Quest q) {
        if (!claimable(q)) return false;
        ClientPlayNetworking.send(new QuestRequestPayload(false, q.key()));
        QuestStatePayload.Entry e = state.get(q.key());
        state.put(q.key(), new QuestStatePayload.Entry(e.key(), e.current(), e.done(), false));
        return true;
    }

    public int current(Quest q) {
        QuestStatePayload.Entry e = state.get(q.key());
        return e == null ? 0 : e.current();
    }

    /** Where the icon of a quest of the shown chapter is drawn (its top left corner), or null if it is not in that chapter. */
    public int[] nodeAt(Quest q) {
        Spot s = spots.get(q);
        if (s == null) return null;
        return new int[]{originX() + s.column() * COL_W, originY() + Math.round(s.row() * ROW_H)};
    }

    /** Whether the icon of a quest of the shown chapter is wholly inside the map's space (not moved out of sight). */
    public boolean inView(Quest q) {
        int[] at = nodeAt(q);
        return at != null && at[0] >= mapX0() && at[1] >= mapY0() && at[0] + NODE <= mapX1() && at[1] + NODE <= mapY1();
    }

    /** Moves the map so that a quest's icon is in the middle (as far as the map goes). */
    public void centerOn(Quest q) {
        Spot s = spots.get(q);
        if (s == null) return;
        panX = s.column() * COL_W + NODE / 2.0 + MARGIN - (mapX1() - mapX0()) / 2.0;
        panY = s.row() * ROW_H + NODE / 2.0 + MARGIN - (mapY1() - mapY0()) / 2.0;
        clampPan();
    }

    // ---- layout ------------------------------------------------------------------------------------------------------

    @Override
    protected void init() {
        panelW = Math.min(width - 8, 460);
        panelH = Math.min(height - 8, 300);
        left = (width - panelW) / 2;
        top = Math.max(4, (height - panelH) / 2);
        chapterButtons.clear();
        book = QuestBook.inPlay();
        List<Chapter> chapters = book;
        chapter = Mth.clamp(chapter, 0, Math.max(0, chapters.size() - 1));
        // The chapter list scrolls when there are more chapters than fit beside the map
        sideRows = Math.max(1, (panelH - 34 - 24) / 22);
        for (int i = 0; i < chapters.size(); i++) {
            final int index = i;
            chapterButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> showChapter(index))
                    .bounds(left + PAD, top + 30, SIDE, 20).build()));
        }
        if (!chapters.isEmpty()) spots = QuestBook.layout(chapters.get(chapter));
        focus();
        scrollSideTo(chapter);
        refresh();
    }

    private int mapX0() {
        return left + PAD + SIDE + 10;
    }

    private int mapX1() {
        return left + panelW - PAD;
    }

    private int mapY0() {
        return top + 34;
    }

    private int mapY1() {
        return top + panelH - 26;
    }

    private int contentW() {
        int columns = 0;
        for (Spot s : spots.values()) columns = Math.max(columns, s.column());
        return columns * COL_W + NODE + 2 * MARGIN;
    }

    private int contentH() {
        float rows = 0;
        for (Spot s : spots.values()) rows = Math.max(rows, s.row());
        return Math.round(rows * ROW_H) + NODE + 2 * MARGIN;
    }

    /** The left edge of the map's first column: in the middle when the map fits, moved by the pan when it does not. */
    private int originX() {
        int room = mapX1() - mapX0() - contentW();
        return mapX0() + MARGIN + (room >= 0 ? room / 2 : -(int) Math.round(panX));
    }

    private int originY() {
        int room = mapY1() - mapY0() - contentH();
        return mapY0() + MARGIN + (room >= 0 ? room / 2 : -(int) Math.round(panY));
    }

    private void clampPan() {
        panX = Mth.clamp(panX, 0, Math.max(0, contentW() - (mapX1() - mapX0())));
        panY = Mth.clamp(panY, 0, Math.max(0, contentH() - (mapY1() - mapY0())));
    }

    /** Keeps the chapter list scrolled so that chapter {@code index} is in view, and lines the buttons up. */
    private void scrollSideTo(int index) {
        int max = Math.max(0, chapterButtons.size() - sideRows);
        if (index < sideScroll) sideScroll = index;
        if (index >= sideScroll + sideRows) sideScroll = index - sideRows + 1;
        sideScroll = Mth.clamp(sideScroll, 0, max);
        for (int i = 0; i < chapterButtons.size(); i++) {
            Button b = chapterButtons.get(i);
            int row = i - sideScroll;
            b.visible = row >= 0 && row < sideRows;
            b.setPosition(left + PAD, top + 30 + row * 22);
        }
    }

    private void refresh() {
        List<Chapter> chapters = book;
        for (int i = 0; i < chapterButtons.size() && i < chapters.size(); i++) {
            Chapter c = chapters.get(i);
            long done = c.quests().stream().filter(this::done).count();
            Button b = chapterButtons.get(i);
            b.active = i != chapter;
            b.setMessage(Component.literal(Component.translatable(c.nameKey()).getString() + "  " + done + "/" + c.quests().size()));
        }
    }

    // ---- input -------------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        if (++sinceRequest >= 20) {
            sinceRequest = 0;
            ClientPlayNetworking.send(new QuestRequestPayload(false));
        }
    }

    private boolean overMap(double x, double y) {
        return x >= mapX0() && x < mapX1() && y >= mapY0() && y < mapY1();
    }

    /** The quest of the shown chapter whose icon is under the mouse, or null. */
    private Quest questAt(double x, double y) {
        if (!overMap(x, y)) return null;
        for (Quest q : spots.keySet()) {
            int[] at = nodeAt(q);
            if (x >= at[0] && x < at[0] + NODE && y >= at[1] && y < at[1] + NODE) return q;
        }
        return null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX < left + PAD + SIDE + 4 && chapterButtons.size() > sideRows) {
            sideScroll = Mth.clamp(sideScroll - (int) Math.signum(scrollY), 0, chapterButtons.size() - sideRows);
            scrollSideTo(sideScroll);
            return true;
        }
        if (overMap(mouseX, mouseY)) {
            // The wheel moves the map up and down, or sideways when it is only too wide (or with a sideways wheel)
            boolean tall = contentH() > mapY1() - mapY0();
            if (scrollX != 0 || !tall || hasShiftDown()) panX -= (scrollX != 0 ? scrollX : scrollY) * ROW_H;
            else panY -= scrollY * ROW_H;
            clampPan();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private static boolean hasShiftDown() {
        return net.minecraft.client.Minecraft.getInstance().hasShiftDown();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            Quest q = questAt(event.x(), event.y());
            if (q != null && claimable(q)) return claim(q);
            if (overMap(event.x(), event.y())) {
                dragging = true;
                return true;
            }
        }
        boolean handled = super.mouseClicked(event, doubleClick);
        refresh();
        return handled;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging) {
            panX -= dx;
            panY -= dy;
            clampPan();
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- drawing -----------------------------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(left, top, left + panelW, top + panelH, EDGE);
        g.fill(left + 1, top + 1, left + panelW - 1, top + panelH - 1, PANEL);
        g.fill(mapX0() - 1, mapY0() - 1, mapX1() + 1, mapY1() + 1, EDGE);
        g.fill(mapX0(), mapY0(), mapX1(), mapY1(), MAP);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.text(font, title.copy().withStyle(ChatFormatting.BOLD), left + PAD, top + 10, GOLD, false);
        List<Chapter> chapters = book;
        if (chapters.isEmpty()) return;
        for (int i = sideScroll; i < chapters.size() && i < sideScroll + sideRows; i++) g.item(new ItemStack(chapters.get(i).icon()), left + PAD + SIDE - 18, top + 32 + (i - sideScroll) * 22);

        Chapter c = chapters.get(chapter);
        int x = mapX0(), w = mapX1() - mapX0();
        g.text(font, Component.translatable(c.nameKey()).withStyle(ChatFormatting.BOLD), x, top + 10, TEXT, false);
        long done = c.quests().stream().filter(this::done).count();
        Component count = Component.translatable("screen.nexium.quests.progress", done, c.quests().size());
        g.text(font, count, mapX1() - font.width(count), top + 10, done == c.quests().size() ? GREEN : DIM, false);
        g.text(font, font.plainSubstrByWidth(Component.translatable(c.descKey()).getString(), w), x, top + 21, DIM, false);

        g.enableScissor(mapX0(), mapY0(), mapX1(), mapY1());
        // The links first, so the icons sit on top of them. In the gap before a column, each quest that leads into that column gets its own
        // upright line, side by side, so lines from two quests never run together
        Map<String, Quest> here = new HashMap<>();
        for (Quest q : c.quests()) here.put(q.key(), q);
        Map<Integer, List<Quest>> into = new HashMap<>();
        for (Quest q : c.quests()) {
            for (String need : q.needs()) {
                Quest from = here.get(need);
                if (from == null) continue;
                List<Quest> list = into.computeIfAbsent(spots.get(q).column(), k -> new ArrayList<>());
                if (!list.contains(from)) list.add(from);
            }
        }
        for (List<Quest> list : into.values()) list.sort(java.util.Comparator.comparingDouble((Quest q) -> spots.get(q).column()).thenComparingDouble(q -> spots.get(q).row()));
        for (Quest q : c.quests()) {
            int[] to = nodeAt(q);
            for (String need : q.needs()) {
                Quest from = here.get(need);
                if (from == null) continue;
                List<Quest> list = into.get(spots.get(q).column());
                int n = list.size(), i = list.indexOf(from);
                int offset = n <= 1 ? 0 : Math.round((i * 2f / (n - 1) - 1) * Math.min(6, 2 * (n - 1)));
                link(g, nodeAt(from), to, offset, done(from) ? (done(q) ? GREEN : 0xFF3F8A50) : 0xFF3A3A48);
            }
        }
        Quest hovered = questAt(mouseX, mouseY);
        for (Quest q : c.quests()) node(g, q, nodeAt(q), q == hovered);
        g.disableScissor();

        // Footer: the reward, and how the map works
        g.text(font, Component.translatable("screen.nexium.quests.reward"), x, top + panelH - 21, GOLD, false);
        g.text(font, font.plainSubstrByWidth(Component.translatable("screen.nexium.quests.hint").getString(), panelW - PAD * 2), left + PAD, top + panelH - 11, DIM, false);

        if (hovered != null) Tooltips.show(g, font, tooltip(hovered), mouseX, mouseY);
    }

    /**
     * A line from the right of one icon to the left of another: across, down (or up) in the gap before the second one's column, and
     * across again. {@code offset} moves the upright part left or right of the middle of the gap.
     */
    private static void link(GuiGraphicsExtractor g, int[] from, int[] to, int offset, int colour) {
        int x0 = from[0] + NODE, y0 = from[1] + NODE / 2, x1 = to[0], y1 = to[1] + NODE / 2;
        int mid = x1 - (COL_W - NODE) / 2 + offset;
        g.fill(x0, y0 - 1, mid + 1, y0 + 1, colour);
        g.fill(mid - 1, Math.min(y0, y1) - 1, mid + 1, Math.max(y0, y1) + 1, colour);
        g.fill(mid - 1, y1 - 1, x1, y1 + 1, colour);
    }

    private void node(GuiGraphicsExtractor g, Quest q, int[] at, boolean hover) {
        int x = at[0], y = at[1];
        boolean isDone = done(q), claimable = claimable(q), closed = locked(q);
        int edge = claimable ? GOLD : isDone ? GREEN : closed ? 0xFF3A3A48 : BLUE;
        int inside = claimable ? 0xFF4A3A10 : isDone ? 0xFF1C3A24 : closed ? 0xFF16161D : 0xFF1A2A3A;
        if (hover) edge = 0xFFFFFFFF;
        g.fill(x, y, x + NODE, y + NODE, edge);
        g.fill(x + 1, y + 1, x + NODE - 1, y + NODE - 1, inside);
        g.item(new ItemStack(q.item()), x + 3, y + 3);
        // A locked quest's item is faded; an open one that takes more than one shows how far along it is
        if (closed) g.fill(x + 1, y + 1, x + NODE - 1, y + NODE - 1, 0xA0101016);
        else if (!isDone && q.count() > 1) {
            g.fill(x + 2, y + NODE - 3, x + NODE - 2, y + NODE - 2, 0xFF0A0A10);
            g.fill(x + 2, y + NODE - 3, x + 2 + (NODE - 4) * Math.min(current(q), q.count()) / q.count(), y + NODE - 2, BLUE);
        }
        // A purple corner: it waits on a quest of another chapter
        if (closed && waitsOnOtherChapter(q)) {
            g.fill(x, y, x + 5, y + 2, OTHER);
            g.fill(x, y, x + 2, y + 5, OTHER);
        }
        if (claimable) {
            g.nextStratum();
            g.text(font, "!", x + NODE - 5, y + 1, GOLD, true);
        }
    }

    private boolean waitsOnOtherChapter(Quest q) {
        for (String need : q.needs()) if (!need.startsWith(q.chapter() + ".") && !done(need)) return true;
        return false;
    }

    private List<Component> tooltip(Quest q) {
        List<Component> lines = new ArrayList<>();
        boolean isDone = done(q), closed = locked(q);
        lines.add(Component.translatable(q.nameKey()).withStyle(isDone ? ChatFormatting.GREEN : closed ? ChatFormatting.GRAY : ChatFormatting.WHITE));
        lines.add(Component.translatable(q.descKey()).withStyle(ChatFormatting.GRAY));
        if (claimable(q)) lines.add(Component.translatable("screen.nexium.quests.click_claim").withStyle(ChatFormatting.GOLD));
        else if (isDone) lines.add(Component.translatable("screen.nexium.quests.done").withStyle(ChatFormatting.GREEN));
        else if (closed) {
            lines.add(Component.translatable("screen.nexium.quests.needs").withStyle(ChatFormatting.RED));
            for (String need : q.needs()) {
                if (done(need)) continue;
                Quest n = QuestBook.find(need);
                if (n == null) continue;
                Component name = Component.translatable(n.nameKey());
                lines.add(n.chapter().equals(q.chapter())
                        ? Component.translatable("screen.nexium.quests.need", name).withStyle(ChatFormatting.GRAY)
                        : Component.translatable("screen.nexium.quests.need_other", name, Component.translatable("quest.nexium.chapter." + n.chapter())).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        } else lines.add(Component.literal(current(q) + " / " + q.count()).withStyle(ChatFormatting.AQUA));
        return lines;
    }
}
