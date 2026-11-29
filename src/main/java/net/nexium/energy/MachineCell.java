package net.nexium.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A slot for a battery cell in a farm or machine: backup power. The machine runs on what its conduits and generators give it, and only when
 * its own buffer runs low does it take Nexus Energy from the cell. The cell is only drained (the machine never charges it) and
 * cannot be reached from outside: only the machine's own screen puts a cell in or takes it out.
 */
public final class MachineCell {
    private final SimpleContainer slot;

    public MachineCell(Runnable onChange) {
        this.slot = new SimpleContainer(1) {
            @Override
            public boolean canPlaceItem(int index, ItemStack stack) {
                return stack.getItem() instanceof BatteryCellItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setChanged() {
                super.setChanged();
                onChange.run();
            }
        };
    }

    public SimpleContainer container() { return slot; }

    public ItemStack stack() { return slot.getItem(0); }

    /** The slot as a menu slot: only a cell goes in. */
    public static Slot slot(net.minecraft.world.Container container, int x, int y) {
        return new Slot(container, 0, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof BatteryCellItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        };
    }

    /**
     * Backup: when the buffer is nearly empty, moves energy from the cell into it, up to half of what the buffer holds when full.
     * Called by the machine every tick it runs.
     */
    public void topUp(EnergyBuffer buffer) {
        ItemStack cell = slot.getItem(0);
        if (cell.isEmpty() || buffer.stored() >= buffer.capacity() / 10) return;
        long want = Math.max(1, buffer.capacity() / 2 - buffer.stored());
        long got = ItemEnergy.extract(cell, want, false);
        if (got <= 0) return;
        buffer.add(got, false);
        slot.setChanged();
    }

    public void save(ValueOutput output) {
        output.store("cell", ItemStack.OPTIONAL_CODEC, slot.getItem(0));
    }

    public void load(ValueInput input) {
        slot.setItem(0, input.read("cell", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
    }

    public void drop(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, slot);
    }
}
