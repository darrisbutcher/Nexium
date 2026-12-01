package net.nexium.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.nexium.autocraft.EncoderTagPayload;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Chooses which item tag one input of the Pattern Encoder stands for: the tags the slot's item is in, plus "just this item". A click
 * picks one, tells the server and goes back to the encoder.
 */
public class EncoderTagPickerScreen extends Screen {
    private static final int PANEL_W = 220, ROW = 16, ROWS = 8, PAD = 8;
    private static final int PANEL = 0xE0101016, EDGE = 0xFF50505F, TEXT = 0xFFE0E0E0, DIM = 0xFF8C8C98, GREEN = 0xFF55D86B,
            ROW_BG = 0x30FFFFFF, ROW_HOVER = 0x60FFFFFF, CHOSEN_BG = 0x40305A38;

    /** One choice: a tag id ("" for the item itself) and how many items it holds. */
    public record Choice(String tag, int count) {}

    private final Screen parent;
    private final int slot;
    private final ItemStack stack;
    private final int currentHash;
    private final List<Choice> choices = new ArrayList<>();
    private int left, top, scroll;

    public EncoderTagPickerScreen(Screen parent, int slot, ItemStack stack, int currentHash) {
        super(Component.translatable("screen.nexium.encoder.tag.title"));
        this.parent = parent;
        this.slot = slot;
        this.stack = stack;
        this.currentHash = currentHash;
        choices.add(new Choice("", 1));
        List<Choice> tags = new ArrayList<>();
        for (HolderSet.Named<Item> named : BuiltInRegistries.ITEM.getTags().toList()) {
            if (named.stream().map(Holder::value).anyMatch(item -> item == stack.getItem())) tags.add(new Choice(named.key().location().toString(), named.size()));
        }
        tags.sort(Comparator.comparing(Choice::tag));
        choices.addAll(tags);
    }

    /** The centre of the row for {@code tag} on screen (for tests), or null if it is not listed or scrolled out of view. */
    public int[] rowCentre(String tag) {
        for (int i = 0; i < choices.size(); i++) {
            if (!choices.get(i).tag().equals(tag)) continue;
            int row = i - scroll;
            if (row < 0 || row >= ROWS) return null;
            return new int[]{left + PANEL_W / 2, top + 36 + row * ROW + ROW / 2};
        }
        return null;
    }

    private int panelH() {
        return PAD * 2 + 36 + Math.min(ROWS, choices.size()) * ROW + 24;
    }

    @Override
    protected void init() {
        left = (width - PANEL_W) / 2;
        top = Math.max(4, (height - panelH()) / 2);
        addRenderableWidget(Button.builder(Component.translatable("screen.nexium.tag_picker.done"), b -> onClose())
                .bounds(left + PANEL_W - PAD - 56, top + panelH() - PAD - 16, 56, 16).build());
    }

    private boolean chosen(Choice c) {
        return c.tag().isEmpty() ? currentHash == 0 : net.nexium.autocraft.Pattern.tagKey(c.tag()) == currentHash;
    }

    private int rowAt(double x, double y) {
        int y0 = top + 36;
        if (x < left + PAD || x >= left + PANEL_W - PAD || y < y0 || y >= y0 + Math.min(ROWS, choices.size()) * ROW) return -1;
        int row = (int) ((y - y0) / ROW);
        return scroll + row < choices.size() ? row : -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        int row = rowAt(event.x(), event.y());
        if (row < 0 || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        ClientPlayNetworking.send(new EncoderTagPayload(slot, choices.get(scroll + row).tag()));
        onClose();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, choices.size() - ROWS));
        return true;
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        int h = panelH();
        g.fill(left, top, left + PANEL_W, top + h, EDGE);
        g.fill(left + 1, top + 1, left + PANEL_W - 1, top + h - 1, PANEL);
        g.text(font, title, left + PAD, top + 8, 0xFFFFBE3C, false);
        g.item(stack, left + PANEL_W - PAD - 16, top + 4);
        g.text(font, Component.translatable("screen.nexium.encoder.tag.hint"), left + PAD, top + 22, DIM, false);
        for (var child : children()) {
            if (child instanceof net.minecraft.client.gui.components.AbstractWidget w) w.extractRenderState(g, mouseX, mouseY, partialTick);
        }
        int hovered = rowAt(mouseX, mouseY);
        for (int i = 0; i < ROWS && scroll + i < choices.size(); i++) {
            Choice c = choices.get(scroll + i);
            boolean on = chosen(c);
            int y = top + 36 + i * ROW;
            g.fill(left + PAD, y, left + PANEL_W - PAD, y + ROW - 1, on ? CHOSEN_BG : i == hovered ? ROW_HOVER : ROW_BG);
            g.fill(left + PAD + 3, y + 3, left + PAD + 12, y + 12, on ? GREEN : 0xFF000000);
            g.fill(left + PAD + 4, y + 4, left + PAD + 11, y + 11, on ? 0xFF2E8B45 : 0xFF202028);
            Component label = c.tag().isEmpty() ? Component.translatable("screen.nexium.encoder.tag.own") : Component.literal("#" + c.tag());
            g.text(font, font.plainSubstrByWidth(label.getString(), PANEL_W - PAD * 2 - 60), left + PAD + 18, y + 4, on ? GREEN : TEXT, false);
            if (!c.tag().isEmpty()) {
                String n = Integer.toString(c.count());
                g.text(font, n, left + PANEL_W - PAD - 4 - font.width(n), y + 4, DIM, false);
            }
        }
        if (hovered >= 0) {
            Choice c = choices.get(scroll + hovered);
            net.nexium.client.Tooltips.show(g, font, c.tag().isEmpty()
                    ? List.of(Component.translatable("screen.nexium.encoder.tag.own"), Component.translatable("screen.nexium.encoder.tag.own.tip").withStyle(ChatFormatting.GRAY))
                    : List.of(Component.literal("#" + c.tag()), Component.translatable("screen.nexium.tag_picker.items", c.count()).withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
