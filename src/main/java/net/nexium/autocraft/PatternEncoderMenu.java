package net.nexium.autocraft;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.nexium.registry.ModComponents;
import net.nexium.registry.ModItems;
import net.nexium.registry.ModMenus;
import net.nexium.util.BaseMenu;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.nexium.autocraft.PatternEncoderBlockEntity.*;

/**
 * The Pattern Encoder's screen. The input and output slots are templates: clicking one with an item sets it (clicking again with the
 * same item in processing mode adds one), an empty hand clears it (right-click takes one off), and nothing is taken from you. The
 * Mode button switches between a crafting grid (the result comes from the recipe) and a machine's inputs and outputs, and Encode
 * writes the pattern onto the blank pattern.
 */
public class PatternEncoderMenu extends BaseMenu {
    public static final int BTN_ENCODE = 0, BTN_MODE = 1, BTN_CLEAR = 2;
    public static final int INVENTORY_TOP = 122, GRID_X = 26, GRID_Y = 20, OUT_X = 116, OUT_Y = 20, BLANK_X = 116, BLANK_Y = 78, ENCODED_X = 142;

    private final @Nullable PatternEncoderBlockEntity encoder;
    private final Container slots;
    private final ContainerData data;
    private final Player player;

    /** Client side. */
    public PatternEncoderMenu(int id, Inventory inventory, BlockPos pos) {
        this(id, inventory, (PatternEncoderBlockEntity) null);
    }

    /** Server side. */
    public PatternEncoderMenu(int id, Inventory inventory, @Nullable PatternEncoderBlockEntity encoder) {
        super(ModMenus.PATTERN_ENCODER, id);
        this.encoder = encoder;
        this.player = inventory.player;
        this.slots = encoder != null ? encoder.slots() : new SimpleContainer(SIZE);
        for (int i = 0; i < INPUTS; i++) addCustomSlot(new Template(i, GRID_X + (i % 3) * 18, GRID_Y + (i / 3) * 18));
        for (int i = 0; i < OUTPUTS; i++) addCustomSlot(new Template(INPUTS + i, OUT_X, OUT_Y + i * 18));
        addCustomSlot(new Slot(slots, BLANK, BLANK_X, BLANK_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof PatternItem; }
            @Override public int getMaxStackSize() { return 64; }
        });
        addCustomSlot(new Slot(slots, ENCODED, ENCODED_X, BLANK_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        addPlayerSlots(inventory, 8, INVENTORY_TOP);
        // Index 0: processing mode. 1..9: a key for the item tag each input stands for (0 for none), so the screen can mark them.
        data = encoder == null ? new SimpleContainerData(1 + INPUTS) : new ContainerData() {
            @Override public int get(int index) {
                if (index == 0) return encoder.processing() ? 1 : 0;
                String tag = encoder.tag(index - 1);
                return Pattern.tagKey(tag);
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return 1 + INPUTS; }
        };
        addDataSlots(data);
    }

    public boolean processing() { return data.get(0) == 1; }

    /** A key (see {@link Pattern#tagKey}) for the id of the item tag input {@code slot} stands for, or 0 if it is just its own item. */
    public int tagHash(int slot) { return data.get(1 + slot); }

    /**
     * Server side: makes input {@code slot} stand for every item of {@code tag} (an empty tag puts it back to its own item). It only
     * takes a tag that the slot's item is in.
     */
    public void setTag(int slot, String tag) {
        if (encoder == null || slot < 0 || slot >= INPUTS) return;
        ItemStack there = slots.getItem(slot);
        if (tag.isEmpty() || there.isEmpty() || !Pattern.members(tag).contains(there.getItem())) tag = "";
        encoder.setTag(slot, tag);
        broadcastChanges();
    }

    private void clearTags() {
        if (encoder != null) for (int i = 0; i < INPUTS; i++) encoder.setTag(i, "");
    }

    /** A slot that holds a template, never real items. */
    private final class Template extends Slot {
        final int index;

        Template(int index, int x, int y) {
            super(slots, index, x, y);
            this.index = index;
        }

        @Override public boolean mayPlace(ItemStack stack) { return false; }
        @Override public boolean mayPickup(Player player) { return false; }
        @Override public int getMaxStackSize() { return 64; }

        @Override
        public boolean isActive() {
            // The second and third outputs only exist for a machine; a recipe has one result
            return index <= INPUTS || processing();
        }
    }

    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex < INPUTS + OUTPUTS) {
            // A recipe's result can't be set by hand; in processing mode every template can
            if (input == ContainerInput.PICKUP && (slotIndex < INPUTS || processing())) template(slotIndex, button);
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    private void template(int index, int button) {
        ItemStack carried = getCarried(), there = slots.getItem(index);
        if (carried.isEmpty()) {
            if (button == 1 && there.getCount() > 1) there.shrink(1);
            else slots.setItem(index, ItemStack.EMPTY);
        } else if (processing() && ItemStack.isSameItemSameComponents(there, carried)) {
            there.setCount(Math.min(64, there.getCount() + 1));
        } else {
            slots.setItem(index, carried.copyWithCount(1));
        }
        if (encoder != null && index < INPUTS && !encoder.tag(index).isEmpty()
                && (slots.getItem(index).isEmpty() || !Pattern.members(encoder.tag(index)).contains(slots.getItem(index).getItem()))) encoder.setTag(index, "");
        slots.setChanged();
        updateResult();
    }

    /** Whether a recipe can fill this encoder now: a crafting recipe in either mode, any other (smelting, stonecutting) only in processing mode. */
    public static boolean canFillFrom(net.minecraft.world.item.crafting.display.RecipeDisplay display, boolean processing) {
        if (display instanceof net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay
                || display instanceof net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay) return true;
        return processing && (display instanceof net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay
                || display instanceof net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay);
    }

    /**
     * Fills the template from a recipe a player chose in JEI. A crafting recipe lays its 3x3 grid out as it is (the result follows);
     * in processing mode the ingredients are added up into inputs and the result is the output. Other recipes (smelting, stonecutting) need
     * processing mode. Where an ingredient allows several items, the first is used.
     */
    public boolean fillFrom(net.minecraft.world.item.crafting.RecipeHolder<?> holder) {
        if (!(player.level() instanceof ServerLevel level) || holder.value().display().isEmpty()) return false;
        var display = holder.value().display().getFirst();
        if (!canFillFrom(display, processing())) return false;
        var context = net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(level);
        ItemStack[] grid = new ItemStack[INPUTS];
        java.util.Arrays.fill(grid, ItemStack.EMPTY);
        if (display instanceof net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay shaped) {
            for (int y = 0; y < shaped.height(); y++) for (int x = 0; x < shaped.width(); x++) {
                grid[y * 3 + x] = shaped.ingredients().get(y * shaped.width() + x).resolveForFirstStack(context).copyWithCount(1);
            }
        } else if (display instanceof net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay shapeless) {
            for (int i = 0; i < Math.min(INPUTS, shapeless.ingredients().size()); i++) grid[i] = shapeless.ingredients().get(i).resolveForFirstStack(context).copyWithCount(1);
        } else if (display instanceof net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay furnace) {
            grid[0] = furnace.ingredient().resolveForFirstStack(context).copyWithCount(1);
        } else if (display instanceof net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay cutter) {
            grid[0] = cutter.input().resolveForFirstStack(context).copyWithCount(1);
        }
        for (int i = 0; i < INPUTS + OUTPUTS; i++) slots.setItem(i, ItemStack.EMPTY);
        clearTags();
        if (processing()) {
            // The same item twice is one input with a count, like a machine takes it
            int next = 0;
            for (ItemStack stack : grid) {
                if (stack.isEmpty()) continue;
                boolean merged = false;
                for (int i = 0; i < next; i++) {
                    ItemStack there = slots.getItem(i);
                    if (ItemStack.isSameItemSameComponents(there, stack)) {
                        there.setCount(Math.min(64, there.getCount() + 1));
                        merged = true;
                        break;
                    }
                }
                if (!merged) slots.setItem(next++, stack);
            }
            slots.setItem(INPUTS, display.result().resolveForFirstStack(context));
        } else {
            for (int i = 0; i < INPUTS; i++) slots.setItem(i, grid[i]);
        }
        slots.setChanged();
        updateResult();
        broadcastChanges();
        return true;
    }

    /** In crafting mode the first output is the recipe's result. */
    private void updateResult() {
        if (processing() || !(player.level() instanceof ServerLevel level)) return;
        List<ItemStack> grid = new ArrayList<>(9);
        for (int i = 0; i < INPUTS; i++) grid.add(slots.getItem(i).copyWithCount(1));
        var recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, grid), level);
        slots.setItem(INPUTS, recipe.map(r -> r.value().assemble(CraftingInput.of(3, 3, grid))).orElse(ItemStack.EMPTY));
        slots.setItem(INPUTS + 1, ItemStack.EMPTY);
        slots.setItem(INPUTS + 2, ItemStack.EMPTY);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || encoder == null) return true;
        switch (id) {
            case BTN_MODE -> {
                encoder.setProcessing(!encoder.processing());
                for (int i = INPUTS; i < INPUTS + OUTPUTS; i++) slots.setItem(i, ItemStack.EMPTY);
                for (int i = 0; i < INPUTS; i++) if (!encoder.processing() && !slots.getItem(i).isEmpty()) slots.getItem(i).setCount(1);
                slots.setChanged();
                updateResult();
            }
            case BTN_CLEAR -> {
                for (int i = 0; i < INPUTS + OUTPUTS; i++) slots.setItem(i, ItemStack.EMPTY);
                clearTags();
                slots.setChanged();
            }
            case BTN_ENCODE -> serverPlayer.sendOverlayMessage(Component.translatable(encode() ? "message.nexium.pattern.encoded" : "message.nexium.pattern.cannot"));
            default -> {}
        }
        return true;
    }

    /** Writes the pattern onto the blank pattern in the slot; the encoded pattern goes in the slot beside it. */
    public boolean encode() {
        ItemStack blank = slots.getItem(BLANK);
        if (!(blank.getItem() instanceof PatternItem) || !slots.getItem(ENCODED).isEmpty()) return false;
        List<ItemStack> inputs = new ArrayList<>(), outputs = new ArrayList<>();
        List<String> tags = new ArrayList<>();
        if (processing()) {
            for (int i = 0; i < INPUTS; i++) if (!slots.getItem(i).isEmpty()) {
                inputs.add(slots.getItem(i).copy());
                tags.add(encoder == null ? "" : encoder.tag(i));
            }
            for (int i = INPUTS; i < INPUTS + OUTPUTS; i++) if (!slots.getItem(i).isEmpty()) outputs.add(slots.getItem(i).copy());
        } else {
            for (int i = 0; i < INPUTS; i++) {
                inputs.add(slots.getItem(i).copyWithCount(1));
                tags.add(encoder == null || slots.getItem(i).isEmpty() ? "" : encoder.tag(i));
            }
            if (!slots.getItem(INPUTS).isEmpty()) outputs.add(slots.getItem(INPUTS).copy());
        }
        Pattern pattern = new Pattern(processing(), inputs, outputs, tags);
        if (!pattern.valid()) return false;
        ItemStack made = new ItemStack(ModItems.PATTERN);
        made.set(ModComponents.PATTERN, pattern);
        if (PatternItem.isEncoded(blank)) {
            // Re-encoding a pattern replaces what it said
            slots.setItem(BLANK, ItemStack.EMPTY);
        } else {
            blank.shrink(1);
        }
        slots.setItem(ENCODED, made);
        slots.setChanged();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < INPUTS + OUTPUTS) return ItemStack.EMPTY;
        return super.quickMoveStack(player, index);
    }

    @Override
    public boolean stillValid(Player player) {
        return encoder == null || (!encoder.isRemoved() && player.distanceToSqr(encoder.getBlockPos().getX() + 0.5,
                encoder.getBlockPos().getY() + 0.5, encoder.getBlockPos().getZ() + 0.5) <= 64);
    }
}
