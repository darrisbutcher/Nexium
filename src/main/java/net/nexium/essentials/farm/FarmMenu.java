package net.nexium.essentials.farm;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.nexium.essentials.registry.ModMenus;
import org.jspecify.annotations.Nullable;

/**
 * The farm screen: the 27 output slots (take only), the input slot for the kinds that have one, and the player
 * inventory. The cycle length travels in 15-bit halves because a menu data slot is 16 bits.
 */
public class FarmMenu extends AbstractContainerMenu {
    public static final int WIDTH = 176, HEIGHT = 194;
    /** Switches the machine off or on. */
    public static final int BTN_SWITCH = 9;
    public static final int INPUT_X = 8, INPUT_Y = 20;
    /** The slot for a battery cell (backup power), where the input slot used to be. */
    public static final int CELL_X = 8, CELL_Y = 20;
    public static final int OUTPUT_TOP = 44;
    public static final int INVENTORY_TOP = 112;
    /** Menu buttons: 0 and 1 step the mode forward and back; 2 and 3 step the overclock forward and back. */
    public static final int BTN_OVERCLOCK = 2, BTN_OVERCLOCK_BACK = 3;

    private static final int FIRST_PLAYER_SLOT = FarmBlockEntity.SIZE;
    private static final int D_PROGRESS = 0, D_FLAGS = 1, D_CYCLE = 2, D_MODE = 4, D_OVERCLOCK = 5, D_OFF = 6, D_COUNT = 7;
    private static final int FLAG_FULL = 1, FLAG_PAUSED = 2, FLAG_STARVED = 4, FLAG_UNPOWERED = 8;

    private final Container container;
    private final ContainerData data;
    private final FarmKind kind;
    private final @Nullable FarmBlockEntity farm;

    /** Client side. */
    public FarmMenu(int id, Inventory inventory, BlockPos pos) {
        this(id, inventory, new SimpleContainer(FarmBlockEntity.SIZE), new SimpleContainer(1), null,
                inventory.player.level().getBlockState(pos).getBlock() instanceof FarmBlock block ? block.kind() : FarmKind.ZOMBIFIED_PIGLIN);
    }

    /** Server side. */
    public FarmMenu(int id, Inventory inventory, FarmBlockEntity farm) {
        this(id, inventory, farm, farm.cell().container(), farm, farm.kind());
    }

    private FarmMenu(int id, Inventory inventory, Container container, Container cellContainer, @Nullable FarmBlockEntity farm, FarmKind kind) {
        super(ModMenus.FARM, id);
        this.container = container;
        this.kind = kind;
        this.farm = farm;
        container.startOpen(inventory.player);
        for (int i = 0; i < FarmBlockEntity.OUTPUT_SLOTS; i++) {
            addSlot(new Slot(container, i, 8 + (i % 9) * 18, OUTPUT_TOP + (i / 9) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        addSlot(new Slot(container, FarmBlockEntity.INPUT_SLOT, INPUT_X, INPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return kind.acceptsInput(stack);
            }

            @Override
            public boolean isActive() {
                return kind.hasInput();
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_TOP + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_TOP + 58));
        addSlot(net.nexium.energy.MachineCell.slot(cellContainer, CELL_X, CELL_Y));

        data = farm == null ? new SimpleContainerData(D_COUNT) : new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case D_PROGRESS -> Math.round(farm.progressFraction() * 1000);
                    case D_FLAGS -> (farm.isFull() ? FLAG_FULL : 0) | (farm.isPaused() ? FLAG_PAUSED : 0) | (farm.isStarved() ? FLAG_STARVED : 0)
                            | (farm.isUnpowered() ? FLAG_UNPOWERED : 0);
                    case D_CYCLE -> farm.cycleTicks() & 0x7FFF;
                    case D_CYCLE + 1 -> farm.cycleTicks() >> 15;
                    case D_MODE -> farm.mode();
                    case D_OVERCLOCK -> farm.overclock();
                    case D_OFF -> farm.isOff() ? 1 : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return D_COUNT;
            }
        };
        addDataSlots(data);
    }

    public FarmKind kind() { return kind; }

    /** Work towards the next cycle, 0 to 1. */
    public float progress() { return data.get(D_PROGRESS) / 1000.0F; }
    public boolean full() { return (data.get(D_FLAGS) & FLAG_FULL) != 0; }
    public boolean paused() { return (data.get(D_FLAGS) & FLAG_PAUSED) != 0; }
    public boolean starved() { return (data.get(D_FLAGS) & FLAG_STARVED) != 0; }
    /** Waiting for Nexus Energy. */
    public boolean unpowered() { return (data.get(D_FLAGS) & FLAG_UNPOWERED) != 0; }
    /** The server's cycle length in ticks, which can differ from this client's config. */
    public int cycleTicks() { return Math.max(1, data.get(D_CYCLE) | data.get(D_CYCLE + 1) << 15); }

    /** The farm's mode, as an index into its kind's modes. */
    public int mode() { return data.get(D_MODE); }

    /** The overclock level: 0 off, 1 is 2x, 2 is 4x, 3 is 8x, 4 is 16x, 5 is 32x. */
    public int overclock() { return Overclock.clamp(data.get(D_OVERCLOCK)); }


    /** Button 0 steps the mode of the farms that have modes. */
    /** Whether the machine is switched off. */
    public boolean off() { return data.get(D_OFF) != 0; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_SWITCH && farm != null) {
            farm.setOff(!farm.isOff());
            return true;
        }
        if (id == 0 && farm != null && !kind.modes().isEmpty()) {
            farm.cycleMode();
            return true;
        }
        if (id == 1 && farm != null && !kind.modes().isEmpty()) {
            farm.previousMode();
            return true;
        }
        if (id == BTN_OVERCLOCK && farm != null) {
            farm.setOverclock(Overclock.next(farm.overclock()));
            return true;
        }
        if (id == BTN_OVERCLOCK_BACK && farm != null) {
            farm.setOverclock(Overclock.previous(farm.overclock()));
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }

    /** Shift-click: output goes to the inventory; input from the inventory goes to the input slot. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int cell = slots.size() - 1;
        if (index == cell) {
            if (!moveItemStackTo(stack, FIRST_PLAYER_SLOT, cell, true)) return ItemStack.EMPTY;
        } else if (index < FIRST_PLAYER_SLOT) {
            if (!moveItemStackTo(stack, FIRST_PLAYER_SLOT, cell, true)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof net.nexium.energy.BatteryCellItem) {
            if (!moveItemStackTo(stack, cell, cell + 1, false)) return ItemStack.EMPTY;
        } else if (kind.acceptsInput(stack)) {
            if (!moveItemStackTo(stack, FarmBlockEntity.INPUT_SLOT, FarmBlockEntity.INPUT_SLOT + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return original;
    }
}
