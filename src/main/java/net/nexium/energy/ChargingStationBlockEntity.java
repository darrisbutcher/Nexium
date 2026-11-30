package net.nexium.energy;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.nexium.registry.ModBlockEntities;

import java.util.ArrayList;
import java.util.List;

/**
 * Holds up to {@link #SLOTS} battery cells (or Jetpacks and Tablets with a cell in them) and charges them from the energy its buffer takes
 * in from touching Energy Conduits and Batteries: {@link #TOTAL} NE a tick shared by the cells that are charging, so one cell charges at
 * {@link #TOTAL}, two at half that each, and all four at {@link #RATE} each.
 */
public class ChargingStationBlockEntity extends BlockEntity implements ExtendedMenuProvider<BlockPos> {
    public static final int SLOTS = 4;
    /** NE a tick for each slot with all four slots charging; with fewer, the same total is shared out, up to {@value #TOTAL} for one. */
    public static final long RATE = 10_000;
    public static final long TOTAL = RATE * SLOTS;
    public static final long BUFFER = 10_000_000;

    private final EnergyBuffer energy = EnergyBuffer.machine(BUFFER, this::setChanged);
    private final SimpleContainer slots = new SimpleContainer(SLOTS) {
        @Override public void setChanged() {
            super.setChanged();
            ChargingStationBlockEntity.this.setChanged();
        }
    };

    public ChargingStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CHARGING_STATION, pos, state);
    }

    public EnergyBuffer energy() { return energy; }

    /** The battery cell in the screen's slot: backup power when the buffer runs low. */
    private final net.nexium.energy.MachineCell cell = new net.nexium.energy.MachineCell(this::setChanged);

    public net.nexium.energy.MachineCell cell() { return cell; }


    public SimpleContainer slots() { return slots; }

    /** Switched off from its screen: the cells are not charged (kept in the dropped item). */
    private boolean off;

    public boolean isOff() { return off; }

    public void setOff(boolean off) {
        this.off = off;
        energy.setClosed(off);
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ChargingStationBlockEntity station) {
        if (!station.off) {
            station.cell.topUp(station.energy);
            station.charge();
        }
    }

    /** How many slots hold something that can still take charge. */
    public int charging() {
        int n = 0;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = slots.getItem(i);
            if (!stack.isEmpty() && ItemEnergy.chargeable(stack) && ItemEnergy.stored(stack) < ItemEnergy.capacity(stack)) n++;
        }
        return n;
    }

    /** One tick: the cells that are charging share {@link #TOTAL} NE between them, and each takes what it can of its share. */
    public void charge() {
        if (energy.stored() <= 0) return;
        int charging = charging();
        if (charging == 0) return;
        long share = TOTAL / charging;
        for (int i = 0; i < SLOTS && energy.stored() > 0; i++) {
            ItemStack stack = slots.getItem(i);
            if (stack.isEmpty() || !ItemEnergy.chargeable(stack)) continue;
            long room = ItemEnergy.insert(stack, Math.min(share, energy.stored()), true);
            if (room <= 0) continue;
            // Energy leaving the buffer for a cell is used up here: remove, not extract (it is no output to the outside)
            long taken = energy.remove(room, false);
            ItemEnergy.insert(stack, taken, false);
            slots.setChanged();
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ChargingStationMenu(containerId, inventory, this);
    }

    @Override
    public BlockPos getScreenOpeningData(ServerPlayer player) {
        return worldPosition;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) {
            Containers.dropContents(level, pos, slots);
            cell.drop(level, pos);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("energy", energy.stored());
        cell.save(output);
        output.putBoolean("off", off);
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) list.add(slots.getItem(i));
        output.store("slots", ItemStack.OPTIONAL_CODEC.listOf(), list);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        energy.set(input.getLongOr("energy", 0L));
        cell.load(input);
        off = input.getBooleanOr("off", false);
        energy.setClosed(off);
        List<ItemStack> list = input.read("slots", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < SLOTS; i++) slots.setItem(i, i < list.size() ? list.get(i) : ItemStack.EMPTY);
    }

    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (off) components.set(net.nexium.essentials.registry.ModComponents.MACHINE_OFF, net.minecraft.util.Unit.INSTANCE);
    }

    @Override
    protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter components) {
        super.applyImplicitComponents(components);
        if (components.get(net.nexium.essentials.registry.ModComponents.MACHINE_OFF) != null) { off = true; energy.setClosed(true); }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("off");
    }
}
