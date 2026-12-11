package net.nexium.compat.tre;

import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.nexium.energy.NexusEnergy;
import net.nexium.essentials.config.NexusConfig;
import team.reborn.energy.api.EnergyStorage;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Lets Nexus Energy (NE) trade with mods that use Team Reborn Energy (E), one for one, in both directions:
 * <ul>
 *   <li>every block that has Nexus Energy (machines, generators, Batteries) is also a Team Reborn Energy storage, so their cables and
 *       machines can fill and drain ours;</li>
 *   <li>every block that has Team Reborn Energy is also Nexus Energy, so an Energy Conduit connects to it and our generators hand
 *       energy to it.</li>
 * </ul>
 * Only loaded when Team Reborn Energy is installed (see {@code Nexium#onInitialize}); the setting {@code teamRebornEnergy} turns it off.
 */
public final class TeamRebornEnergyBridge {
    /** Set while one side of the bridge looks at the other, so the two never look at each other for ever. */
    private static final ThreadLocal<Boolean> LOOKING = ThreadLocal.withInitial(() -> false);
    /**
     * One view of each Nexus Energy holder, so a transaction that touches it twice sees one set of pending changes. Both ends are weak: the
     * view holds its holder, so a strong value would keep every holder that was ever looked at (a broken machine's too) for ever.
     */
    private static final Map<NexusEnergy, WeakReference<AsTeamReborn>> VIEWS = new WeakHashMap<>();

    public static void init() {
        // Our blocks, for their cables and machines
        EnergyStorage.SIDED.registerFallback((level, pos, state, blockEntity, side) -> {
            if (!enabled() || LOOKING.get()) return null;
            LOOKING.set(true);
            try {
                NexusEnergy energy = NexusEnergy.SIDED.find(level, pos, side);
                return energy == null || energy.foreign() ? null : view(energy);
            } finally {
                LOOKING.set(false);
            }
        });
        // Their blocks, for our conduits and generators
        NexusEnergy.SIDED.registerFallback((level, pos, state, blockEntity, side) -> {
            if (!enabled() || LOOKING.get()) return null;
            LOOKING.set(true);
            try {
                EnergyStorage storage = EnergyStorage.SIDED.find(level, pos, side);
                return storage == null || storage == EnergyStorage.EMPTY || !(storage.supportsInsertion() || storage.supportsExtraction())
                        ? null : new AsNexus(storage);
            } finally {
                LOOKING.set(false);
            }
        });
    }

    private static boolean enabled() {
        return NexusConfig.get().teamRebornEnergy;
    }

    private static AsTeamReborn view(NexusEnergy energy) {
        synchronized (VIEWS) {
            WeakReference<AsTeamReborn> known = VIEWS.get(energy);
            AsTeamReborn view = known == null ? null : known.get();
            if (view == null) {
                view = new AsTeamReborn(energy);
                VIEWS.put(energy, new WeakReference<>(view));
            }
            return view;
        }
    }

    /** {@code a + b}, or as much as fits in a long. */
    private static long add(long a, long b) {
        return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
    }

    /**
     * A Nexus Energy holder as a Team Reborn Energy storage. What goes in or out inside a transaction is only counted (against what the
     * holder says it would take or give), and done when the outermost transaction commits, so a cancelled transaction changes nothing.
     */
    static final class AsTeamReborn extends SnapshotParticipant<long[]> implements EnergyStorage {
        private final NexusEnergy energy;
        private long pendingIn, pendingOut;

        AsTeamReborn(NexusEnergy energy) {
            this.energy = energy;
        }

        @Override
        public boolean supportsInsertion() {
            return energy.takesIn();
        }

        @Override
        public long insert(long maxAmount, TransactionContext transaction) {
            StoragePreconditions.notNegative(maxAmount);
            if (maxAmount == 0 || !energy.takesIn()) return 0;
            long fits = energy.insert(add(pendingIn, maxAmount), true) - pendingIn;
            if (fits <= 0) return 0;
            fits = Math.min(fits, maxAmount);
            updateSnapshots(transaction);
            pendingIn += fits;
            return fits;
        }

        @Override
        public boolean supportsExtraction() {
            return energy.givesOut();
        }

        @Override
        public long extract(long maxAmount, TransactionContext transaction) {
            StoragePreconditions.notNegative(maxAmount);
            if (maxAmount == 0 || !energy.givesOut()) return 0;
            long gives = energy.extract(add(pendingOut, maxAmount), true) - pendingOut;
            if (gives <= 0) return 0;
            gives = Math.min(gives, maxAmount);
            updateSnapshots(transaction);
            pendingOut += gives;
            return gives;
        }

        @Override
        public long getAmount() {
            return Math.clamp(energy.stored() + pendingIn - pendingOut, 0, Math.max(0, energy.capacity()));
        }

        @Override
        public long getCapacity() {
            return energy.capacity();
        }

        @Override
        protected long[] createSnapshot() {
            return new long[]{pendingIn, pendingOut};
        }

        @Override
        protected void readSnapshot(long[] snapshot) {
            pendingIn = snapshot[0];
            pendingOut = snapshot[1];
        }

        @Override
        protected void onFinalCommit() {
            long in = pendingIn, out = pendingOut;
            pendingIn = pendingOut = 0;
            if (in > 0) energy.insert(in, false);
            if (out > 0) energy.extract(out, false);
        }
    }

    /** A Team Reborn Energy storage as Nexus Energy: each call is a transaction of its own, cancelled when it is only a look. */
    static final class AsNexus implements NexusEnergy {
        private final EnergyStorage storage;

        AsNexus(EnergyStorage storage) {
            this.storage = storage;
        }

        @Override
        public long insert(long max, boolean simulate) {
            if (max <= 0 || !storage.supportsInsertion()) return 0;
            try (Transaction transaction = Transaction.openOuter()) {
                long moved = storage.insert(max, transaction);
                if (!simulate && moved > 0) transaction.commit();
                return moved;
            }
        }

        @Override
        public long extract(long max, boolean simulate) {
            if (max <= 0 || !storage.supportsExtraction()) return 0;
            try (Transaction transaction = Transaction.openOuter()) {
                long moved = storage.extract(max, transaction);
                if (!simulate && moved > 0) transaction.commit();
                return moved;
            }
        }

        @Override
        public long stored() {
            return storage.getAmount();
        }

        @Override
        public long capacity() {
            return storage.getCapacity();
        }

        @Override
        public boolean takesIn() {
            return storage.supportsInsertion();
        }

        @Override
        public boolean givesOut() {
            return storage.supportsExtraction();
        }

        @Override
        public boolean foreign() {
            return true;
        }
    }

    private TeamRebornEnergyBridge() {}
}
