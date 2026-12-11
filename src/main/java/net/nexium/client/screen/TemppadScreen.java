package net.nexium.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.nexium.temppad.Spot;
import net.nexium.temppad.TemppadActionPayload;
import net.nexium.temppad.TemppadOpenPayload;
import net.nexium.temppad.Temppads;

import java.util.List;
import java.util.Locale;

/**
 * The Temppad: a name box and a button that saves the spot you stand on, a Back entry that leads to where you stood before the last
 * doorway you went through, then the saved places. Click a place to open a pair of doorways to it, the small X beside it to forget
 * it. Hover a place to see where it is, how far, and whether there is room there now. The mouse wheel scrolls a long list.
 */
public class TemppadScreen extends Screen {
    private static final int WIDTH = 220, ROW = 20, ROWS = 6, TOP = 68;
    private TemppadOpenPayload data;
    private int left, top, panelHeight, scroll;
    private EditBox nameBox;
    private Button saveButton, backButton;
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
        panelHeight = TOP + (ROWS + 1) * ROW + 8;
        left = (width - WIDTH) / 2;
        top = (height - panelHeight) / 2;
        nameBox = new EditBox(font, left + 8, top + 40, WIDTH - 16 - 76, 14, Component.translatable("screen.nexium.temppad.name"));
        nameBox.setMaxLength(Spot.MAX_NAME);
        nameBox.setHint(Component.translatable("screen.nexium.temppad.name_hint"));
        addRenderableWidget(nameBox);
        saveButton = addRenderableWidget(Button.builder(Component.translatable("screen.nexium.temppad.save"), b -> save())
                .bounds(left + WIDTH - 8 - 72, top + 39, 72, 16).build());
        backButton = addRenderableWidget(Button.builder(Component.empty(), b -> back())
                .bounds(left + 8, top + TOP, WIDTH - 16, ROW - 2).build());
        for (int i = 0; i < ROWS; i++) {
            final int row = i;
            int y = top + TOP + (i + 1) * ROW;
            rows[i] = addRenderableWidget(Button.builder(Component.empty(), b -> go(shown[row]))
                    .bounds(left + 8, y, WIDTH - 16 - 22, ROW - 2).build());
            deletes[i] = addRenderableWidget(Button.builder(Component.literal("X").withStyle(ChatFormatting.RED), b -> delete(shown[row]))
                    .bounds(left + WIDTH - 8 - 20, y, 20, ROW - 2)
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

    /** Presses the Back entry (for the client test). */
    public void pressBack() {
        back();
    }

    /** The bounds of a row's button on the screen, as {x, y, width, height}: -1 is the Back entry (for the client test). */
    public int[] rowBounds(int row) {
        Button button = row < 0 ? backButton : rows[row];
        return new int[]{button.getX(), button.getY(), button.getWidth(), button.getHeight()};
    }

    /** Whether a row's button can be pressed: -1 is the Back entry (for the client test). */
    public boolean rowActive(int row) {
        return (row < 0 ? backButton : rows[row]).active;
    }

    private void go(int index) {
        if (index < 0 || index >= data.places().size()) return;
        ClientPlayNetworking.send(new TemppadActionPayload(TemppadActionPayload.OPEN, data.source(), index, ""));
        onClose();
    }

    private void back() {
        if (data.back().isEmpty()) return;
        ClientPlayNetworking.send(new TemppadActionPayload(TemppadActionPayload.BACK, data.source(), 0, ""));
        onClose();
    }

    private void delete(int index) {
        if (index < 0 || index >= data.places().size()) return;
        ClientPlayNetworking.send(new TemppadActionPayload(TemppadActionPayload.DELETE, data.source(), index, ""));
    }

    private boolean canOpen() {
        return data.hasCell() && data.stored() >= data.perTick();
    }

    private static boolean fits(int reach) {
        return reach != Temppads.BLOCKED && reach != Temppads.GONE;
    }

    private static String where(Spot spot) {
        return String.format(Locale.ROOT, "%.0f, %.0f, %.0f", spot.x(), spot.y(), spot.z());
    }

    /** A dimension's name as a player knows it: the three of the game in their own words, any other from its id. */
    static Component dimensionName(ResourceKey<Level> dimension) {
        String path = dimension.identifier().getPath();
        if (dimension.identifier().getNamespace().equals("minecraft") && (path.equals("overworld") || path.equals("the_nether") || path.equals("the_end"))) {
            return Component.translatable("screen.nexium.temppad.dim." + path);
        }
        StringBuilder words = new StringBuilder();
        for (String word : path.split("_")) {
            if (word.isEmpty()) continue;
            if (!words.isEmpty()) words.append(' ');
            words.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return Component.literal(words.toString());
    }

    /** How far the place is from the player, or that it is in another dimension. */
    private static Component distance(Spot spot) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null) return Component.empty();
        if (!me.level().dimension().equals(spot.dimension())) return Component.translatable("screen.nexium.temppad.other_world");
        double blocks = Math.sqrt(me.distanceToSqr(spot.x(), spot.y(), spot.z()));
        return blocks < 2.0 ? Component.translatable("screen.nexium.temppad.here")
                : Component.translatable("screen.nexium.temppad.distance", String.format(Locale.ROOT, "%,d", Math.round(blocks)));
    }

    /** What the server found out about the place: whether a doorway and a player fit there now. */
    private static Component reachLine(int reach) {
        return switch (reach) {
            case Temppads.CLEAR -> Component.translatable("screen.nexium.temppad.reach.clear").withStyle(ChatFormatting.GREEN);
            case Temppads.BLOCKED -> Component.translatable("screen.nexium.temppad.reach.blocked").withStyle(ChatFormatting.RED);
            case Temppads.GONE -> Component.translatable("screen.nexium.temppad.reach.gone").withStyle(ChatFormatting.RED);
            default -> Component.translatable("screen.nexium.temppad.reach.unloaded").withStyle(ChatFormatting.YELLOW);
        };
    }

    /** Everything worth knowing about a place before opening a doorway to it: what, where, how far, room there, and what it costs. */
    private Tooltip details(Component title, TemppadOpenPayload.Place place) {
        Spot spot = place.spot();
        MutableComponent tip = title.copy().withStyle(ChatFormatting.WHITE);
        tip.append(Component.literal("\n").append(dimensionName(spot.dimension())).withStyle(ChatFormatting.GRAY));
        tip.append(Component.literal("\n" + where(spot)).withStyle(ChatFormatting.GRAY));
        tip.append(Component.literal("\n").append(distance(spot)).withStyle(ChatFormatting.GRAY));
        tip.append(Component.literal("\n").append(reachLine(place.reach())));
        // What it costs, unless there is no point: a place nothing can be put in cannot be opened whatever the cell holds
        if (fits(place.reach())) {
            String cost = String.format(Locale.ROOT, "%,d", data.perTick());
            tip.append(Component.literal("\n").append(canOpen()
                    ? Component.translatable("screen.nexium.temppad.open.tip", cost, data.gateTicks() / 20).withStyle(ChatFormatting.DARK_GRAY)
                    : Component.translatable("screen.nexium.temppad.no_power.tip", cost, data.gateTicks() / 20).withStyle(ChatFormatting.RED)));
        }
        return Tooltip.create(tip);
    }

    private void refresh() {
        List<TemppadOpenPayload.Place> places = data.places();
        scroll = Math.clamp(scroll, 0, Math.max(0, places.size() - ROWS));
        saveButton.active = places.size() < data.max();
        saveButton.setTooltip(saveButton.active ? null : Tooltip.create(Component.translatable("screen.nexium.temppad.full", data.max())));
        Component backName = Component.translatable("screen.nexium.temppad.back");
        if (data.back().isPresent()) {
            TemppadOpenPayload.Place back = data.back().get();
            backButton.setMessage(backName.copy().append(Component.literal("  " + where(back.spot()) + "  ").append(dimensionName(back.spot().dimension()))
                    .withStyle(ChatFormatting.GRAY)));
            backButton.active = canOpen() && fits(back.reach());
            backButton.setTooltip(details(Component.translatable("screen.nexium.temppad.back.title"), back));
        } else {
            backButton.setMessage(backName.copy().append(Component.literal("  ").append(Component.translatable("screen.nexium.temppad.back.nowhere")).withStyle(ChatFormatting.GRAY)));
            backButton.active = false;
            backButton.setTooltip(Tooltip.create(Component.translatable("screen.nexium.temppad.back.none")));
        }
        for (int i = 0; i < ROWS; i++) {
            int index = scroll + i;
            TemppadOpenPayload.Place place = index < places.size() ? places.get(index) : null;
            shown[i] = place == null ? -1 : index;
            rows[i].visible = deletes[i].visible = place != null;
            if (place == null) continue;
            Spot spot = place.spot();
            rows[i].setMessage(Component.literal(spot.name()).append(Component.literal("  " + where(spot) + "  ").append(dimensionName(spot.dimension()))
                    .withStyle(ChatFormatting.GRAY)));
            rows[i].active = canOpen() && fits(place.reach());
            rows[i].setTooltip(details(Component.literal(spot.name()), place));
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (data.places().size() > ROWS) {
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
        Component count = Component.translatable("screen.nexium.temppad.count", data.places().size(), data.max());
        g.text(font, count, left + WIDTH - 8 - font.width(count), top + 8, 0xFFA0A0A0, false);
        Component charge = data.hasCell()
                ? Component.translatable("screen.nexium.cell.charge", String.format(Locale.ROOT, "%,d", data.stored()), String.format(Locale.ROOT, "%,d", data.capacity()))
                : Component.translatable("screen.nexium.cell.empty");
        g.text(font, charge, left + 8, top + 20, data.hasCell() ? 0xFFA0E0A0 : 0xFFFF6060, false);
        Component cost = Component.translatable("screen.nexium.temppad.cost", String.format(Locale.ROOT, "%,d", data.perTick()), data.gateTicks() / 20);
        g.text(font, cost, left + 8, top + 30, 0xFF909090, false);
        if (data.places().isEmpty()) {
            Component none = Component.translatable("screen.nexium.temppad.none");
            g.text(font, none, left + (WIDTH - font.width(none)) / 2, top + TOP + ROW + 8, 0xFF808080, false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
