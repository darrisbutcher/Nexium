package net.nexium.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.nexium.quest.QuestBook;
import net.nexium.quest.QuestBook.Chapter;
import net.nexium.quest.QuestBook.Quest;
import net.nexium.quest.QuestRequestPayload;
import net.nexium.quest.QuestStatePayload;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The quest book: the chapters down the left (with how many quests are done), and the quests of the chosen chapter on the right,
 * each with its item, what to do, a progress bar, and a tick when done. Nothing is locked: any chapter can be opened at any time.
 * The mouse wheel scrolls a long chapter. Progress comes from the server once a second.
 */
public class QuestScreen extends Screen {
    private static final int PANEL_W = 400, SIDE = 112, ROW = 40, PAD = 8;
    private static final int GREEN = 0xFF55D86B, GOLD = 0xFFFFBE3C, TEXT = 0xFFE0E0E0, DIM = 0xFF8C8C98, PANEL = 0xE0101016, EDGE = 0xFF50505F, BAR_BG = 0xFF1A1A22;

    private static int lastChapter;

    private final Map<String, QuestStatePayload.Entry> state = new HashMap<>();
    private int chapter, scroll, left, top, panelH, rows, sinceRequest, sideScroll, sideRows;
    private final java.util.List<Button> chapterButtons = new java.util.ArrayList<>();

    public QuestScreen(QuestStatePayload data) {
        super(Component.translatable("screen.nexium.quests"));
        chapter = Mth.clamp(lastChapter, 0, Math.max(0, QuestBook.chapters().size() - 1));
        update(data);
    }

    public void update(QuestStatePayload data) {
        state.clear();
        for (QuestStatePayload.Entry e : data.entries()) state.put(e.key(), e);
        refresh();
    }

    // ---- state for tests ---------------------------------------------------------------------------------------------

    public int chapterIndex() {
        return chapter;
    }

    public void showChapter(int index) {
        if (index < 0 || index >= QuestBook.chapters().size()) return;
        chapter = index;
        lastChapter = index;
        scroll = 0;
        scrollSideTo(index);
        refresh();
    }

    public boolean done(Quest q) {
        QuestStatePayload.Entry e = state.get(q.key());
        return e != null && e.done();
    }

    /** Whether a chapter is still closed: every quest of the chapters before it has to be done first. */
    public boolean locked(int index) {
        List<Chapter> chapters = QuestBook.chapters();
        for (int i = 0; i < index && i < chapters.size(); i++) {
            if (!chapters.get(i).quests().stream().allMatch(this::done)) return true;
        }
        return false;
    }

    /** The first chapter that has to be finished before chapter {@code index} opens. */
    private Chapter blocker(int index) {
        List<Chapter> chapters = QuestBook.chapters();
        for (int i = 0; i < index && i < chapters.size(); i++) {
            if (!chapters.get(i).quests().stream().allMatch(this::done)) return chapters.get(i);
        }
        return chapters.get(Math.max(0, index - 1));
    }

    /** Whether the quest is finished and its reward waits to be claimed. */
    public boolean claimable(Quest q) {
        QuestStatePayload.Entry e = state.get(q.key());
        return e != null && e.claimable();
    }

    /** The Claim button of the quest in row {@code i} (left, top, right, bottom). */
    private int[] claimRect(int i) {
        int x = left + PAD + SIDE + 12, w = PANEL_W - PAD - SIDE - 12 - PAD - 8;
        int y = top + 36 + i * ROW;
        return new int[]{x + w - 50, y + 1, x + w, y + 12};
    }

    /** Presses the Claim button of a quest (what a click on it does), if it can be claimed. */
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

    @Override
    protected void init() {
        rows = Mth.clamp((height - 8 - 36 - 28) / ROW, 2, 6);
        panelH = 36 + rows * ROW + 28;
        left = (width - PANEL_W) / 2;
        top = Math.max(4, (height - panelH) / 2);
        chapterButtons.clear();
        List<Chapter> chapters = QuestBook.chapters();
        // The chapter list scrolls when there are more chapters than fit beside the quests
        sideRows = Math.max(1, (panelH - 34) / 22);
        for (int i = 0; i < chapters.size(); i++) {
            final int index = i;
            chapterButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> showChapter(index))
                    .bounds(left + PAD, top + 30, SIDE, 20).build()));
        }
        scrollSideTo(chapter);
        refresh();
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
        List<Chapter> chapters = QuestBook.chapters();
        for (int i = 0; i < chapterButtons.size() && i < chapters.size(); i++) {
            Chapter c = chapters.get(i);
            long done = c.quests().stream().filter(this::done).count();
            Button b = chapterButtons.get(i);
            b.active = i != chapter;
            Component name = Component.translatable(c.nameKey());
            net.minecraft.network.chat.MutableComponent label = Component.literal(name.getString() + "  " + done + "/" + c.quests().size());
            b.setMessage(locked(i) ? label.withStyle(ChatFormatting.DARK_GRAY) : label);
        }
        int total = QuestBook.chapters().get(chapter).quests().size();
        scroll = Mth.clamp(scroll, 0, Math.max(0, total - rows));
    }

    @Override
    public void tick() {
        if (++sinceRequest >= 20) {
            sinceRequest = 0;
            ClientPlayNetworking.send(new QuestRequestPayload(false));
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX < left + PAD + SIDE + 4 && chapterButtons.size() > sideRows) {
            sideScroll = Mth.clamp(sideScroll - (int) Math.signum(scrollY), 0, chapterButtons.size() - sideRows);
            scrollSideTo(sideScroll);
            return true;
        }
        int total = QuestBook.chapters().get(chapter).quests().size();
        if (total > rows) {
            scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, total - rows);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && !QuestBook.chapters().isEmpty()) {
            Chapter c = QuestBook.chapters().get(chapter);
            for (int i = 0; i < rows && scroll + i < c.quests().size(); i++) {
                Quest q = c.quests().get(scroll + i);
                int[] r = claimRect(i);
                if (claimable(q) && event.x() >= r[0] && event.x() < r[2] && event.y() >= r[1] && event.y() < r[3]) return claim(q);
            }
        }
        boolean handled = super.mouseClicked(event, doubleClick);
        refresh();
        return handled;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(left, top, left + PANEL_W, top + panelH, EDGE);
        g.fill(left + 1, top + 1, left + PANEL_W - 1, top + panelH - 1, PANEL);
        g.fill(left + PAD + SIDE + 4, top + 26, left + PAD + SIDE + 5, top + panelH - 8, EDGE);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.text(font, title.copy().withStyle(ChatFormatting.BOLD), left + PAD, top + 10, GOLD, false);
        List<Chapter> chapters = QuestBook.chapters();
        if (chapters.isEmpty()) return;
        for (int i = sideScroll; i < chapters.size() && i < sideScroll + sideRows; i++) g.item(new ItemStack(chapters.get(i).icon()), left + PAD + SIDE - 18, top + 32 + (i - sideScroll) * 22);

        Chapter c = chapters.get(chapter);
        int x = left + PAD + SIDE + 12, w = PANEL_W - PAD - SIDE - 12 - PAD - 8;
        g.text(font, Component.translatable(c.nameKey()).withStyle(ChatFormatting.BOLD), x, top + 10, TEXT, false);
        long done = c.quests().stream().filter(this::done).count();
        Component count = Component.translatable("screen.nexium.quests.progress", done, c.quests().size());
        g.text(font, count, left + PANEL_W - PAD - 8 - font.width(count), top + 10, done == c.quests().size() ? GREEN : DIM, false);
        boolean closed = locked(chapter);
        if (closed) g.text(font, font.plainSubstrByWidth(Component.translatable("screen.nexium.quests.locked_hint", Component.translatable(blocker(chapter).nameKey())).getString(), w), x, top + 22, 0xFFE05050, false);
        else g.text(font, font.plainSubstrByWidth(Component.translatable(c.descKey()).getString(), w), x, top + 22, DIM, false);

        for (int i = 0; i < rows && scroll + i < c.quests().size(); i++) {
            Quest q = c.quests().get(scroll + i);
            int y = top + 36 + i * ROW;
            boolean isDone = done(q);
            boolean claimable = claimable(q);
            g.fill(x - 2, y, x + w + 2, y + ROW - 4, claimable ? 0x40806A20 : isDone ? 0x40305A38 : closed ? 0x18FFFFFF : 0x30FFFFFF);
            g.item(new ItemStack(q.item()), x + 2, y + 4);
            g.text(font, Component.translatable(q.nameKey()).withStyle(isDone ? ChatFormatting.GREEN : ChatFormatting.WHITE), x + 24, y + 3, TEXT, false);
            if (claimable) {
                int[] r = claimRect(i);
                boolean hover = mouseX >= r[0] && mouseX < r[2] && mouseY >= r[1] && mouseY < r[3];
                g.fill(r[0], r[1], r[2], r[3], hover ? 0xFFFFD866 : GOLD);
                Component label = Component.translatable("screen.nexium.quests.claim");
                g.text(font, label, (r[0] + r[2] - font.width(label)) / 2, r[1] + 2, 0xFF2A1E00, false);
            }
            List<FormattedCharSequence> desc = font.split(Component.translatable(q.descKey()), w - 28);
            for (int l = 0; l < desc.size() && l < 2; l++) g.text(font, desc.get(l), x + 24, y + 13 + l * 9, DIM, false);
            // Progress bar and count
            int barX = x + 24, barY = y + ROW - 9, barW = w - 70;
            int cur = isDone ? q.count() : closed ? 0 : current(q);
            g.fill(barX, barY, barX + barW, barY + 3, BAR_BG);
            g.fill(barX, barY, barX + barW * cur / Math.max(1, q.count()), barY + 3, isDone ? GREEN : 0xFF3FB8FF);
            String label = claimable ? "" : isDone ? Component.translatable("screen.nexium.quests.done").getString()
                    : closed ? Component.translatable("screen.nexium.quests.locked").getString() : cur + " / " + q.count();
            g.text(font, label, x + w - font.width(label) - 2, barY - 3, isDone ? GREEN : DIM, false);
        }
        if (c.quests().size() > rows) {
            int trackH = rows * ROW, thumb = Math.max(10, trackH * rows / c.quests().size());
            int thumbY = top + 36 + (trackH - thumb) * scroll / Math.max(1, c.quests().size() - rows);
            g.fill(left + PANEL_W - 8, top + 36, left + PANEL_W - 5, top + 36 + trackH, 0xFF2A2A36);
            g.fill(left + PANEL_W - 8, thumbY, left + PANEL_W - 5, thumbY + thumb, 0xFF8C8CAA);
        }
        // Footer: the reward, and that nothing is locked
        g.text(font, Component.translatable("screen.nexium.quests.reward"), x, top + panelH - 22, GOLD, false);
        g.text(font, font.plainSubstrByWidth(Component.translatable("screen.nexium.quests.hint").getString(), PANEL_W - PAD * 2), left + PAD, top + panelH - 12, DIM, false);
    }
}
