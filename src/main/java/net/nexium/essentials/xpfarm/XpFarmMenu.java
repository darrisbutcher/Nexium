package net.nexium.essentials.xpfarm;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.nexium.essentials.farm.Overclock;
import net.nexium.essentials.registry.ModMenus;
import org.jspecify.annotations.Nullable;

/**
 * The Experience Farm screen: the bank and the energy, and three buttons to collect. There are no item slots but the
 * player's own. Values travel as 16-bit numbers, so the bank and the energy are each sent as two halves of 15 bits.
 */
public class XpFarmMenu extends AbstractContainerMenu {
    public static final int WIDTH = 176, HEIGHT = 224;
    /** Switches the machine off or on. */
    public static final int BTN_SWITCH = 9;
    public static final int INVENTORY_TOP = 142;
    /** The slot for a battery cell (backup power), in a row of its own under the buttons. */
    public static final int CELL_X = 8, CELL_Y = 112;
    /** Buttons: collect everything, or just enough for 1 or 10 levels. */
    public static final int BTN_COLLECT_ALL = 0, BTN_LEVEL_1 = 1, BTN_LEVEL_10 = 2;
    /** Menu buttons: step the overclock forward or back. */
    public static final int BTN_OVERCLOCK = 3, BTN_OVERCLOCK_BACK = 4;

    private static final int D_XP = 0, D_ENERGY = 2, D_FLAGS = 4, D_OVERCLOCK = 5, D_OFF = 6, D_COUNT = 7;
    private static final int FLAG_FULL = 1, FLAG_PAUSED = 2, FLAG_UNPOWERED = 4, FLAG_WORKING = 8, FLAG_TURNED_OFF = 16;

    private final ContainerData data;
    private final @Nullable XpFarmBlockEntity farm;
    private final BlockPos pos;

    /** Client side. */
    public XpFarmMenu(int id, Inventory inventory, BlockPos pos) {
        this(id, inventory, null, new SimpleContainer(1), pos);
    }

    /** Server side. */
    public XpFarmMenu(int id, Inventory inventory, XpFarmBlockEntity farm) {
        this(id, inventory, farm, farm.cell().container(), farm.getBlockPos());
    }

    private XpFarmMenu(int id, Inventory inventory, @Nullable XpFarmBlockEntity farm, Container cellContainer, BlockPos pos) {
        super(ModMenus.XP_FARM, id);
        this.farm = farm;
        this.pos = pos;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_TOP + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_TOP + 58));
        addSlot(net.nexium.energy.MachineCell.slot(cellContainer, CELL_X, CELL_Y));
        data = farm == null ? new SimpleContainerData(D_COUNT) : new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case D_XP -> (int) (farm.experience() & 0x7FFF);
                    case D_XP + 1 -> (int) (farm.experience() >> 15);
                    case D_ENERGY -> (int) (farm.energy().stored() & 0x7FFF);
                    case D_ENERGY + 1 -> (int) (farm.energy().stored() >> 15);
                    case D_FLAGS -> (farm.isFull() ? FLAG_FULL : 0) | (farm.isPaused() ? FLAG_PAUSED : 0)
                            | (farm.isUnpowered() ? FLAG_UNPOWERED : 0) | (farm.isWorking() ? FLAG_WORKING : 0)
                            | (farm.isTurnedOff() ? FLAG_TURNED_OFF : 0);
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

    public BlockPos pos() { return pos; }

    /** Experience points banked. */
    public long experience() { return data.get(D_XP) | (long) data.get(D_XP + 1) << 15; }
    public long energy() { return data.get(D_ENERGY) | (long) data.get(D_ENERGY + 1) << 15; }
    public boolean full() { return (data.get(D_FLAGS) & FLAG_FULL) != 0; }
    public boolean paused() { return (data.get(D_FLAGS) & FLAG_PAUSED) != 0; }
    /** Waiting for Nexus Energy. */
    public boolean unpowered() { return (data.get(D_FLAGS) & FLAG_UNPOWERED) != 0; }
    public boolean working() { return (data.get(D_FLAGS) & FLAG_WORKING) != 0; }
    /** The settings turned the Experience Farm off: it keeps the experience it banked and makes no more. */
    public boolean turnedOff() { return (data.get(D_FLAGS) & FLAG_TURNED_OFF) != 0; }
    /** The overclock level: 0 off, 1 is 2x, 2 is 4x, 3 is 8x, 4 is 16x, 5 is 32x. */
    public int overclock() { return Overclock.clamp(data.get(D_OVERCLOCK)); }

    /** Whether the machine is switched off. */
    public boolean off() { return data.get(D_OFF) != 0; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_SWITCH && farm != null) {
            farm.setOff(!farm.isOff());
            return true;
        }
        if (farm == null) return false;
        switch (id) {
            case BTN_COLLECT_ALL -> farm.takeAll(player);
            case BTN_LEVEL_1 -> farm.takeLevels(player, 1);
            case BTN_LEVEL_10 -> farm.takeLevels(player, 10);
            case BTN_OVERCLOCK -> farm.setOverclock(Overclock.next(farm.overclock()));
            case BTN_OVERCLOCK_BACK -> farm.setOverclock(Overclock.previous(farm.overclock()));
            default -> { return false; }
        }
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return farm == null || (!farm.isRemoved() && player.distanceToSqr(Vec3.atCenterOf(farm.getBlockPos())) <= 64);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        int cell = slots.size() - 1;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index == cell) {
            if (!moveItemStackTo(stack, 0, cell, true)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof net.nexium.energy.BatteryCellItem) {
            if (!moveItemStackTo(stack, cell, cell + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return stack.getCount() == original.getCount() ? ItemStack.EMPTY : original;
    }
}
