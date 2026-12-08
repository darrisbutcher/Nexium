package net.nexium.client.screen;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.recipebook.CraftingRecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import com.mojang.blaze3d.platform.InputConstants;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.network.StorageNetwork;
import net.nexium.terminal.TerminalMenu;
import net.nexium.util.Fmt;

/**
 * Crafting Terminal: the network grid, a 3x3 crafting grid with the vanilla recipe book, and your
 * inventory. Recipes the network has ingredients for show as craftable, and clicking one pulls the
 * ingredients from the network. See {@link TerminalView} for the grid controls.
 */
public class CraftingTerminalScreen extends AbstractRecipeBookScreen<TerminalMenu> {
    /** Below this width the open recipe book covers the whole screen (same rule as vanilla). */
    private static final int NARROW_WIDTH = 379;
    /** RecipeBookComponent's own offset left of centre when there is room. */
    private static final int BOOK_X_OFFSET = 86;
    private static final int BOOK_GAP = 4;

    private final TerminalView view;
    private final CraftingRecipeBookComponent recipeBook;
    private Button clearButton;
    private Button craftButton;
    private Button destinationButton;
    /** What the terminal's search and the recipe book's last agreed on. */
    private String bookSynced = "";

    public CraftingTerminalScreen(TerminalMenu menu, Inventory inventory, Component title) {
        this(menu, new CraftingRecipeBookComponent(menu), inventory, title);
    }

    private CraftingTerminalScreen(TerminalMenu menu, CraftingRecipeBookComponent recipeBook, Inventory inventory, Component title) {
        super(menu, recipeBook, inventory, title);
        this.recipeBook = recipeBook;
        // Widened in nexium.accesswidener: the recipe-book screen fixes the size at 176x166.
        this.imageWidth = TerminalMenu.WIDTH;
        this.imageHeight = TerminalMenu.imageHeight(true, menu.rows());
        this.inventoryLabelY = TerminalMenu.inventoryTop(true, menu.rows()) - 11;
        this.view = new TerminalView(menu, this.font);
    }

    /** Where the panel goes: a small gap right of the open recipe book, else centred. */
    private int panelLeft() {
        if (recipeBook.isVisible() && width >= NARROW_WIDTH) {
            // Vanilla's placement assumes a 176-wide screen; ours is wider, so measure from the book.
            int bookRight = (width - RecipeBookComponent.IMAGE_WIDTH) / 2 - BOOK_X_OFFSET + RecipeBookComponent.IMAGE_WIDTH;
            return bookRight + BOOK_GAP;
        }
        return (width - imageWidth) / 2;
    }

    @Override
    protected void init() {
        super.init();
        leftPos = panelLeft();
        titleLabelY = 6;
        view.init(this::addRenderableWidget, leftPos, topPos);
        clearButton = Button.builder(Component.literal("X").withStyle(ChatFormatting.RED), b -> {
            if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, TerminalMenu.CLEAR_GRID);
        }).bounds(leftPos + 8, topPos + TerminalMenu.craftingTop(menu.rows()), 16, 14)
                .tooltip(Tooltip.create(Component.translatable("screen.nexium.clear_grid"))).build();
        addRenderableWidget(clearButton);
        craftButton = Button.builder(Component.translatable("screen.nexium.autocraft.button"), b ->
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new net.nexium.autocraft.AutocraftPayloads.RequestCraftables(net.minecraft.core.BlockPos.ZERO)))
                .bounds(leftPos + imageWidth - 8 - 34, topPos + TerminalMenu.craftingTop(menu.rows()) + 18, 34, 14)
                .tooltip(Tooltip.create(Component.translatable("screen.nexium.autocraft.button.tip"))).build();
        addRenderableWidget(craftButton);
        destinationButton = Button.builder(destinationLabel(), b -> {
            if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, TerminalMenu.TOGGLE_CRAFT_DESTINATION);
        }).bounds(leftPos + 6, topPos + TerminalMenu.craftingTop(menu.rows()) + 40, 22, 14).build();
        addRenderableWidget(destinationButton);
    }

    private Component destinationLabel() {
        return Component.translatable(menu.craftsToNetwork() ? "screen.nexium.craft_to.network" : "screen.nexium.craft_to.inventory");
    }

    @Override
    protected ScreenPosition getRecipeBookButtonPosition() {
        // Left of the crafting grid, level with its middle row
        return new ScreenPosition(panelLeft() + 6, topPos + TerminalMenu.craftingTop(menu.rows()) + 18);
    }

    @Override
    protected void onRecipeBookButtonClick() {
        leftPos = panelLeft();
        view.reposition(leftPos, topPos); // the screen slides right when the book opens
        clearButton.setPosition(leftPos + 8, topPos + TerminalMenu.craftingTop(menu.rows()));
        craftButton.setPosition(leftPos + imageWidth - 8 - 34, topPos + TerminalMenu.craftingTop(menu.rows()) + 18);
        destinationButton.setPosition(leftPos + 6, topPos + TerminalMenu.craftingTop(menu.rows()) + 40);
    }

    /** The search box's place: x, y, width, height in GUI pixels (for the client test). */
    public int[] searchBounds() {
        return view.searchBounds();
    }

    /** The terminal's search text (for the client test). */
    public String searchText() {
        return view.searchText();
    }

    /** Types into the terminal's search (for the client test). */
    public void setSearchText(String text) {
        view.setSearchText(text);
    }

    /** The names in the grid, in the order shown (for the client test). */
    public java.util.List<String> gridNames() {
        return view.gridNames();
    }

    @Override
    public void containerTick() {
        destinationButton.setMessage(destinationLabel());
        destinationButton.setTooltip(Tooltip.create(Component.translatable(menu.craftsToNetwork() ? "screen.nexium.craft_to.network.tip" : "screen.nexium.craft_to.inventory.tip")));
        super.containerTick();
        view.tick();
        syncWithRecipeBook();
    }

    /**
     * Keeps the terminal's search and the recipe book's the same: whichever changed since they last agreed is copied to
     * the other (typing in the terminal's wins if both changed in the same tick). The recipe viewer (JEI, REI) follows the
     * terminal's, so the three stay together. The client setting {@code terminalSearchSync} turns it off.
     */
    private void syncWithRecipeBook() {
        EditBox book = recipeBook.searchBox;
        if (book == null || !NexusConfig.get().terminalSearchSync) return;
        String mine = view.searchText(), theirs = book.getValue();
        if (!mine.equals(bookSynced)) {
            book.setValue(mine);
            bookSynced = mine;
        } else if (!theirs.equals(bookSynced)) {
            view.setSearchText(theirs.length() > 50 ? theirs.substring(0, 50) : theirs);
            bookSynced = view.searchText();
        }
    }

    /** The recipe book's search text (for the client test). */
    public String bookSearchText() {
        return recipeBook.searchBox == null ? "" : recipeBook.searchBox.getValue();
    }

    /** Types into the recipe book's search (for the client test). */
    public void setBookSearchText(String text) {
        if (recipeBook.searchBox != null) recipeBook.searchBox.setValue(text);
    }

    /** The recipe book search box's place: x, y, width, height in GUI pixels (for the client test). */
    public int[] bookSearchBounds() {
        EditBox b = recipeBook.searchBox;
        return b == null ? new int[4] : new int[]{b.getX(), b.getY(), b.getWidth(), b.getHeight()};
    }

    public boolean recipeBookVisible() {
        return recipeBook.isVisible();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        Palette.DARK.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot s : menu.slots) Palette.DARK.slot(g, leftPos + s.x, topPos + s.y);
        view.extractBackground(g, leftPos, topPos);
        g.text(font, "→", leftPos + 94, topPos + TerminalMenu.craftingTop(menu.rows()) + 22, Palette.DARK.text(), false);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, Palette.DARK.text(), false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, Palette.DARK.text(), false);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractContents(g, mouseX, mouseY, partialTick);
        view.extractGrid(g, leftPos, topPos, mouseX, mouseY);
        extractUsage(g, mouseX, mouseY);
    }

    // ---- Capacity: items above the result slot, fluids below it --------------------------------

    private static final float USAGE_SCALE = 0.75f;

    private void extractUsage(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        StorageNetwork.Usage u = menu.clientUsage();
        int x = leftPos + 98, right = leftPos + imageWidth - 8;
        int top = topPos + TerminalMenu.craftingTop(menu.rows());
        long bucket = FluidConstants.BUCKET;
        usageBlock(g, mouseX, mouseY, x, right, top + 1, "screen.nexium.usage_items",
                Fmt.compact(u.items()) + "/" + Fmt.compact(u.itemCapacity()), u.items(), u.itemCapacity(),
                Component.translatable("screen.nexium.usage_items_tip", exact(u.items()), exact(u.itemCapacity()), percent(u.items(), u.itemCapacity())));
        usageBlock(g, mouseX, mouseY, x, right, top + 39, "screen.nexium.usage_fluids",
                Fmt.compact(u.fluid() / bucket) + "/" + Fmt.compact(u.fluidCapacity() / bucket) + " B", u.fluid(), u.fluidCapacity(),
                Component.translatable("screen.nexium.usage_fluids_tip", exact(u.fluid() / bucket), exact(u.fluidCapacity() / bucket),
                        percent(u.fluid(), u.fluidCapacity())));
    }

    /** A small label with used/total and a fill bar under it; hovering shows the exact numbers. */
    private void usageBlock(GuiGraphicsExtractor g, int mouseX, int mouseY, int x, int right, int y, String labelKey,
                            String numbers, long used, long capacity, Component tooltip) {
        Component text = Component.translatable(labelKey).append(" " + numbers);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(USAGE_SCALE, USAGE_SCALE);
        g.text(font, text, 0, 0, Palette.DARK.text(), false);
        g.pose().popMatrix();
        int barY = y + 8, width = right - x;
        g.fill(x, barY, right, barY + 4, Palette.DARK.slotDark());
        double fraction = capacity <= 0 ? 0 : Math.min(1.0, (double) used / capacity);
        int fill = (int) Math.round(width * fraction);
        int color = fraction < 0.75 ? 0xFF4CAF50 : fraction < 0.9 ? 0xFFE0C040 : 0xFFE05050;
        if (fill > 0) g.fill(x, barY, x + fill, barY + 4, color);
        if (mouseX >= x && mouseX < right && mouseY >= y && mouseY < barY + 4) {
            net.nexium.client.Tooltips.show(g, font, java.util.List.of(tooltip), mouseX, mouseY);
        }
    }

    private static String exact(long n) {
        return String.format(java.util.Locale.ROOT, "%,d", n);
    }

    private static String percent(long used, long capacity) {
        return capacity <= 0 ? "0" : Long.toString(Math.min(100, used * 100 / capacity));
    }

    /**
     * Same sequence as AbstractRecipeBookScreen, which calls super.extractContents directly and so
     * would skip the network grid drawn in our extractContents.
     */
    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (recipeBook.isVisible() && width < NARROW_WIDTH) {
            extractBackground(g, mouseX, mouseY, partialTick);
        } else {
            extractContents(g, mouseX, mouseY, partialTick);
        }
        g.nextStratum();
        recipeBook.extractRenderState(g, mouseX, mouseY, partialTick);
        g.nextStratum();
        extractCarriedItem(g, mouseX, mouseY);
        extractTooltip(g, mouseX, mouseY);
        recipeBook.extractTooltip(g, mouseX, mouseY, hoveredSlot);
    }

    /** The item in the grid cell under the mouse, for a recipe viewer's recipe and usage lookup. */
    public net.minecraft.world.item.ItemStack gridItemAt(double mouseX, double mouseY) {
        return view.itemAt(leftPos, topPos, mouseX, mouseY);
    }

    /** Where that cell is on the screen: {x, y} of its 16x16 icon, or null. */
    public int @org.jspecify.annotations.Nullable [] gridCellAt(double mouseX, double mouseY) {
        return view.cellCorner(leftPos, topPos, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // A right-click on the open recipe book's search box clears it too (the terminal's follows)
        EditBox bookBox = recipeBook.searchBox;
        if (bookBox != null && recipeBook.isVisible() && event.button() == InputConstants.MOUSE_BUTTON_RIGHT
                && bookBox.isMouseOver(event.x(), event.y())) {
            bookBox.setValue("");
            setFocused(bookBox);
            bookBox.setFocused(true);
            return true;
        }
        var cleared = view.clearSearchIfRightClicked(event);
        if (cleared != null) {
            setFocused(cleared);
            cleared.setFocused(true);
            return true;
        }
        if (view.blurSearchIfClickedOutside(event)) setFocused(null);
        boolean bookCoversScreen = recipeBook.isVisible() && width < NARROW_WIDTH;
        if (!bookCoversScreen && view.mouseClicked(event, leftPos, topPos)) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return view.mouseReleased() || super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return view.mouseDragged() || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return view.mouseScrolled(scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return view.searchConsumesKey(event) || super.keyPressed(event);
    }
}
