package net.nexium.network;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.nexium.filter.FilterData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Moving items and fluids between a storage network and a block beside it, as a conduit side set to the network does. */
public final class NetworkTransfer {
    /** Moves up to {@code budget} items from {@code source} into the network; returns how many moved. */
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

    /** Moves up to {@code budget} items from the network into {@code target}; returns how many moved. */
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

    /** Moves up to {@code budget} droplets of one fluid from {@code source} into the network; returns how many moved. */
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

    /** Moves up to {@code budget} droplets of one fluid from the network into {@code target}; returns how many moved. */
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

    private NetworkTransfer() {}
}
