package net.nexium.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.nexium.autocraft.PatternEncoderBlockEntity;
import net.nexium.autocraft.PatternEncoderMenu;

/** The Pattern Encoder: a ghost grid (or input list), the result, a blank pattern slot, and Encode / Mode / Clear buttons. */
public class PatternEncoderScreen extends BaseScreen<PatternEncoderMenu> {
    private Button mode;

    public PatternEncoderScreen(PatternEncoderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, PatternEncoderMenu.INVENTORY_TOP + 82, PatternEncoderMenu.INVENTORY_TOP);
    }

    @Override
    protected void init() {
        super.init();
        mode = addRenderableWidget(Button.builder(modeText(), b -> press(PatternEncoderMenu.BTN_MODE))
                .bounds(leftPos + 8, topPos + 82, 60, 16).tooltip(Tooltip.create(Component.translatable("screen.nexium.encoder.mode.tip"))).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.nexium.encoder.clear"), b -> press(PatternEncoderMenu.BTN_CLEAR))
                .bounds(leftPos + 72, topPos + 82, 36, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.nexium.encoder.encode"), b -> press(PatternEncoderMenu.BTN_ENCODE))
                .bounds(leftPos + 116, topPos + 98, 52, 16).build());
    }

    private void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private Component modeText() {
        return Component.translatable(menu.processing() ? "screen.nexium.encoder.processing" : "screen.nexium.encoder.crafting");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (mode != null) mode.setMessage(modeText());
    }

    /** The tag button of an input: a small square in the top-right corner of its slot. */
    private static final int TAG_SIZE = 6;

    /** The centre of the tag button of input {@code i}, in screen coordinates (for tests). */
    public int[] tagButtonCentre(int i) { return new int[]{tagX(i) + TAG_SIZE / 2, tagY(i) + TAG_SIZE / 2}; }

    private int tagX(int i) { return leftPos + PatternEncoderMenu.GRID_X + (i % 3) * 18 + 16 - TAG_SIZE; }

    private int tagY(int i) { return topPos + PatternEncoderMenu.GRID_Y + (i / 3) * 18; }

    /** The input whose tag button is at the mouse, or -1. Only a slot holding an item has one. */
    private int tagButtonAt(double x, double y) {
        for (int i = 0; i < PatternEncoderBlockEntity.INPUTS; i++) {
            if (menu.getSlot(i).getItem().isEmpty()) continue;
            if (x >= tagX(i) && x < tagX(i) + TAG_SIZE && y >= tagY(i) && y < tagY(i) + TAG_SIZE) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        int i = tagButtonAt(event.x(), event.y());
        if (i >= 0 && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && minecraft != null) {
            minecraft.gui.setScreen(new EncoderTagPickerScreen(this, i, menu.getSlot(i).getItem(), menu.tagHash(i)));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** The id of the tag input {@code i} stands for, found among the tags of its item (the menu only carries a hash of it), or "". */
    private String tagOf(int i) {
        int hash = menu.tagHash(i);
        if (hash == 0) return "";
        net.minecraft.world.item.Item item = menu.getSlot(i).getItem().getItem();
        for (var named : net.minecraft.core.registries.BuiltInRegistries.ITEM.getTags().toList()) {
            String id = named.key().location().toString();
            if (net.nexium.autocraft.Pattern.tagKey(id) == hash && named.stream().anyMatch(h -> h.value() == item)) return id;
        }
        return "";
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        int hover = tagButtonAt(mouseX, mouseY);
        for (int i = 0; i < PatternEncoderBlockEntity.INPUTS; i++) {
            if (menu.getSlot(i).getItem().isEmpty()) continue;
            boolean tagged = menu.tagHash(i) != 0;
            int x = tagX(i), y = tagY(i);
            g.fill(x, y, x + TAG_SIZE, y + TAG_SIZE, 0xFF000000);
            g.fill(x + 1, y + 1, x + TAG_SIZE - 1, y + TAG_SIZE - 1, tagged ? 0xFF2E8B45 : i == hover ? 0xFFB0B0C0 : 0xFF70707C);
            if (tagged) g.fill(x + 2, y + 2, x + TAG_SIZE - 2, y + TAG_SIZE - 2, 0xFF55D86B);
        }
        if (hover >= 0) {
            String tag = tagOf(hover);
            net.nexium.client.Tooltips.show(g, font, tag.isEmpty()
                    ? java.util.List.of(Component.translatable("screen.nexium.encoder.tag.button"), Component.translatable("screen.nexium.encoder.tag.button.tip").withStyle(net.minecraft.ChatFormatting.GRAY))
                    : java.util.List.of(Component.translatable("screen.nexium.encoder.tag.any", "#" + tag), Component.translatable("screen.nexium.encoder.tag.button.tip").withStyle(net.minecraft.ChatFormatting.GRAY)), mouseX, mouseY);
        } else {
            for (int i = 0; i < PatternEncoderBlockEntity.INPUTS; i++) {
                Slot s = menu.getSlot(i);
                if (menu.tagHash(i) != 0 && !s.getItem().isEmpty() && mouseX >= leftPos + s.x && mouseX < leftPos + s.x + 16 && mouseY >= topPos + s.y && mouseY < topPos + s.y + 16) {
                    String tag = tagOf(i);
                    if (!tag.isEmpty()) net.nexium.client.Tooltips.show(g, font, java.util.List.of(Component.translatable("screen.nexium.encoder.tag.any", "#" + tag)), mouseX, mouseY);
                }
            }
        }
    }

    @Override
    protected void renderExtraBg(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, Component.translatable("screen.nexium.encoder.arrow"), leftPos + 92, topPos + 24, palette().text(), false);
    }
}
