package net.nexium.network;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.nexium.filter.FilterData;
import net.nexium.filter.FilterItem;
import net.nexium.registry.ModBlockEntities;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The work of an Import/Export Bus: every half second, up to 32 items and a bucket of fluid. */
public class NetworkBusBlockEntity extends BlockEntity {
    private static final int INTERVAL = 10;
    public static final int ITEMS_PER_RUN = 32;
    public static final long FLUID_PER_RUN = FluidConstants.BUCKET;

    private final SimpleContainer filterSlot = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            NetworkBusBlockEntity.this.setChanged();
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.getItem() instanceof FilterItem;
        }
    };

    public NetworkBusBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NETWORK_BUS, pos, state);
    }

    public SimpleContainer filterContainer() { return filterSlot; }

    public boolean exporting() {
        return getBlockState().getValue(NetworkBusBlock.EXPORT);
    }

    public void toggleMode() {
        if (level != null) level.setBlock(worldPosition, getBlockState().cycle(NetworkBusBlock.EXPORT), 3);
    }

    /**
     * The sides with something the bus could work with (an inventory or a tank, not a network block), one bit each:
     * bit {@code i} is {@code Direction.from3DDataValue(i)}.
     */
    public int workableFaces() {
        if (level == null) return 0;
        int mask = 0;
        for (Direction d : Direction.values()) {
            BlockPos target = worldPosition.relative(d);
            if (StorageNetwork.linksNetwork(level.getBlockState(target).getBlock())) continue;
            if (ItemStorage.SIDED.find(level, target, d.getOpposite()) != null
                    || FluidStorage.SIDED.find(level, target, d.getOpposite()) != null) {
                mask |= 1 << d.get3DDataValue();
            }
        }
        return mask;
    }

    /** Turns the bus to face this side, if there is something there to work with. Returns whether it turned. */
    public boolean face(Direction face) {
        if (level == null || level.isClientSide()) return false;
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof NetworkBusBlock block) || state.getValue(NetworkBusBlock.FACING) == face) return false;
        if ((workableFaces() & 1 << face.get3DDataValue()) == 0) return false;
        level.setBlock(worldPosition, block.turnedTo(state, level, worldPosition, face), 3);
        return true;
    }

    private @Nullable FilterData filterData() {
        ItemStack s = filterSlot.getItem(0);
        return s.getItem() instanceof FilterItem fi ? fi.data(s) : null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, NetworkBusBlockEntity be) {
        // The Import/Export Bus is retired: a conduit side on the same face does its work, so a bus still in a world becomes one
        if (be.convertToConduit(level, pos, state)) return;
        if ((level.getGameTime() + pos.asLong()) % INTERVAL != 0) return;
        be.run(level, pos, state);
    }

    /**
     * Replaces this bus with a conduit that has an Item, a Fluid and an Energy Conduit (Tier 2) whose side on the bus's face does what the bus did:
     * Import is an extracting side and Export an inserting side, both on the storage network, with the bus's filter. A bus with a
     * filter turns only the item side on, so it still moves only what the filter allows. Returns whether it converted.
     */
    public boolean convertToConduit(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel) || !level.hasChunkAt(pos)) return false;
        Direction face = state.getValue(NetworkBusBlock.FACING);
        boolean export = state.getValue(NetworkBusBlock.EXPORT);
        ItemStack filter = filterSlot.getItem(0).copy();
        filterSlot.setItem(0, ItemStack.EMPTY);
        level.setBlock(pos, net.nexium.registry.ModBlocks.CONDUIT_BUNDLE.defaultBlockState(), 3);
        if (!(level.getBlockEntity(pos) instanceof net.nexium.conduit.ConduitBundleBlockEntity conduit)) return true;
        conduit.addConduit(net.nexium.conduit.ConduitType.ITEM, 2);
        conduit.addConduit(net.nexium.conduit.ConduitType.FLUID, 2);
        // And an Energy Conduit, its side on the bus's face giving to the machine (and taking from it, if it makes power)
        conduit.addConduit(net.nexium.conduit.ConduitType.ENERGY, 2);
        var mode = export ? net.nexium.conduit.SideConfig.Mode.INSERT : net.nexium.conduit.SideConfig.Mode.EXTRACT;
        var items = conduit.config(net.nexium.conduit.ConduitType.ITEM, face);
        items.mode = mode;
        items.network = true;
        items.filter = filter;
        var fluids = conduit.config(net.nexium.conduit.ConduitType.FLUID, face);
        fluids.mode = filter.isEmpty() ? mode : net.nexium.conduit.SideConfig.Mode.DISABLED;
        fluids.network = true;
        conduit.config(net.nexium.conduit.ConduitType.ENERGY, face).mode = net.nexium.conduit.SideConfig.Mode.BOTH;
        conduit.changed();
        return true;
    }

    /** One transfer pass; public so tests can run it without waiting for the tick. */
    public void run(Level level, BlockPos pos, BlockState state) {
        Direction face = state.getValue(NetworkBusBlock.FACING);
        BlockPos target = pos.relative(face);
        if (StorageNetwork.linksNetwork(level.getBlockState(target).getBlock())) return;
        StorageNetwork net = StorageNetwork.find(level, pos);
        if (net == null) return;
        FilterData filter = filterData();
        boolean export = state.getValue(NetworkBusBlock.EXPORT);

        Storage<ItemVariant> items = ItemStorage.SIDED.find(level, target, face.getOpposite());
        if (items != null) {
            if (export) exportItems(net, items, filter);
            else importItems(net, items, filter);
        }
        Storage<FluidVariant> fluids = FluidStorage.SIDED.find(level, target, face.getOpposite());
        if (fluids != null) {
            if (export) exportFluids(net, fluids, filter);
            else importFluids(net, fluids, filter);
        }
    }

    // ---- Items --------------------------------------------------------------------------------

    private static void importItems(StorageNetwork net, Storage<ItemVariant> source, @Nullable FilterData filter) {
        importItems(net, source, filter, ITEMS_PER_RUN);
    }

    /** Moves up to {@code budget} items from {@code source} into the network; returns how many moved. Also used by conduit sides. */
    public static long importItems(StorageNetwork net, Storage<ItemVariant> source, @Nullable FilterData filter, long budget) {
        List<ItemVariant> found = new ArrayList<>();
        for (StorageView<ItemVariant> view : source) {
            if (view.isResourceBlank() || view.getAmount() <= 0) continue;
            ItemVariant v = view.getResource();
            if ((filter == null || filter.matches(v)) && !found.contains(v)) found.add(v);
        }
        long left = budget;
        for (ItemVariant v : found) {
            if (left <= 0) break;
            long fits;
            try (Transaction sim = Transaction.openOuter()) {
                fits = net.insertItem(v, left, sim);
            }
            if (fits <= 0) continue;
            try (Transaction tx = Transaction.openOuter()) {
                long taken = source.extract(v, fits, tx);
                if (taken > 0 && net.insertItem(v, taken, tx) == taken) {
                    tx.commit();
                    left -= taken;
                }
            }
        }
        return budget - left;
    }

    private static void exportItems(StorageNetwork net, Storage<ItemVariant> target, @Nullable FilterData filter) {
        exportItems(net, target, filter, ITEMS_PER_RUN);
    }

    /** Moves up to {@code budget} items from the network into {@code target}; returns how many moved. Also used by conduit sides. */
    public static long exportItems(StorageNetwork net, Storage<ItemVariant> target, @Nullable FilterData filter, long budget) {
        long left = budget;
        for (Map.Entry<ItemVariant, Long> e : net.listItems().entrySet()) {
            if (left <= 0) break;
            ItemVariant v = e.getKey();
            if (filter != null && !filter.matches(v)) continue;
            long want = Math.min(left, e.getValue());
            long fits;
            try (Transaction sim = Transaction.openOuter()) {
                fits = target.insert(v, want, sim);
            }
            if (fits <= 0) continue;
            try (Transaction tx = Transaction.openOuter()) {
                long taken = net.extractItem(v, fits, tx);
                if (taken > 0 && target.insert(v, taken, tx) == taken) {
                    tx.commit();
                    left -= taken;
                }
            }
        }
        return budget - left;
    }

    // ---- Fluids -------------------------------------------------------------------------------

    private static void importFluids(StorageNetwork net, Storage<FluidVariant> source, @Nullable FilterData filter) {
        importFluids(net, source, filter, FLUID_PER_RUN);
    }

    /** Moves up to {@code budget} droplets of one fluid from {@code source} into the network; returns how many moved. Also used by conduit sides. */
    public static long importFluids(StorageNetwork net, Storage<FluidVariant> source, @Nullable FilterData filter, long budget) {
        for (StorageView<FluidVariant> view : source) {
            if (view.isResourceBlank() || view.getAmount() <= 0) continue;
            FluidVariant v = view.getResource();
            if (filter != null && !filter.matches(v)) continue;
            long fits;
            try (Transaction sim = Transaction.openOuter()) {
                fits = net.insertFluid(v, budget, sim);
            }
            if (fits <= 0) continue;
            try (Transaction tx = Transaction.openOuter()) {
                long taken = source.extract(v, fits, tx);
                if (taken > 0 && net.insertFluid(v, taken, tx) == taken) {
                    tx.commit();
                    return taken;
                }
            }
        }
        return 0;
    }

    private static void exportFluids(StorageNetwork net, Storage<FluidVariant> target, @Nullable FilterData filter) {
        exportFluids(net, target, filter, FLUID_PER_RUN);
    }

    /** Moves up to {@code budget} droplets of one fluid from the network into {@code target}; returns how many moved. Also used by conduit sides. */
    public static long exportFluids(StorageNetwork net, Storage<FluidVariant> target, @Nullable FilterData filter, long budget) {
        for (Map.Entry<FluidVariant, Long> e : net.listFluids().entrySet()) {
            FluidVariant v = e.getKey();
            if (filter != null && !filter.matches(v)) continue;
            long want = Math.min(budget, e.getValue());
            long fits;
            try (Transaction sim = Transaction.openOuter()) {
                fits = target.insert(v, want, sim);
            }
            if (fits <= 0) continue;
            try (Transaction tx = Transaction.openOuter()) {
                long taken = net.extractFluid(v, fits, tx);
                if (taken > 0 && target.insert(v, taken, tx) == taken) {
                    tx.commit();
                    return taken;
                }
            }
        }
        return 0;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("filter", ItemStack.OPTIONAL_CODEC, filterSlot.getItem(0));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        filterSlot.setItem(0, input.read("filter", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) Containers.dropContents(level, pos, filterSlot);
    }
}
