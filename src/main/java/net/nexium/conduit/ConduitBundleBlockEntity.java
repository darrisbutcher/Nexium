package net.nexium.conduit;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.nexium.dimension.DimensionalOutputBlock;
import net.nexium.filter.FilterData;
import net.nexium.filter.FilterItem;
import net.nexium.registry.ModBlockEntities;
import net.nexium.registry.ModItems;
import net.nexium.util.StorageEvents;
import net.nexium.util.SyncedBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * One block space holding item, fluid and/or energy conduits (Ender IO style).
 * Every side has its own settings per conduit type: mode, colour channel, redstone control,
 * priority, round-robin, filter and speed upgrades.
 */
public class ConduitBundleBlockEntity extends SyncedBlockEntity {
    private static final int MAX_NETWORK = 1024;
    private static final int FLUID_INTERVAL = 5;
    private static final long DROPLETS_PER_MB = 81;
    /** Nexus Energy an Energy Conduit moves each tick, per extracting side. */
    public static final long ENERGY_TIER_1 = 2_500, ENERGY_TIER_2 = 50_000, ENERGY_TIER_3 = 1_000_000;
    /** Item conduits by speed level: ticks between moves, and items a move. Each tier and each speed upgrade is one level (to the fifth). */
    private static final int[] ITEM_INTERVAL = {10, 10, 5, 2, 1}, ITEM_BATCH = {4, 16, 32, 64, 64};
    /** mB a tick a fluid conduit moves a side, by tier. */
    private static final long[] FLUID_RATE = {100, 2_000, 40_000};

    private final int[] tiers = new int[ConduitType.VALUES.length];
    private final SideConfig[][] configs = new SideConfig[ConduitType.VALUES.length][6];
    private @Nullable BlockState facade;

    private record Target(BlockPos invPos, Direction side, SideConfig cfg, int distance, BlockPos conduit) {}

    private final Map<Integer, List<Target>> targetCache = new HashMap<>();
    /**
     * The energy network this conduit last found itself in. It is kept here, not in a static map, so it goes when the conduit does:
     * a map keyed by block entities whose values hold those same block entities is never emptied, and would keep every conduit (and
     * with them the whole level) alive after its chunk unloads or the world is left.
     */
    private @Nullable EnergyNetwork energyNetwork;
    // Client-side cache for the channel markers drawn on each arm
    private final int[][] markers = new int[ConduitType.VALUES.length][6];
    private long markersAt = -1;
    private long cacheVersion = -1;

    public ConduitBundleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONDUIT_BUNDLE, pos, state);
        for (ConduitType t : ConduitType.VALUES) {
            for (Direction d : Direction.values()) configs[t.ordinal()][d.get3DDataValue()] = new SideConfig(t);
        }
    }

    /** The energy network found for this conduit, if it is still current (see {@link EnergyNetwork#of}). */
    @Nullable EnergyNetwork cachedEnergyNetwork() {
        return energyNetwork;
    }

    void setCachedEnergyNetwork(@Nullable EnergyNetwork network) {
        energyNetwork = network;
    }

    /** Broken, or its chunk unloaded: forget the network, and let the conduits beside it find theirs again without this one. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        energyNetwork = null;
        StorageEvents.conduitsChanged();
    }

    // ---- Contents ---------------------------------------------------------------------------

    public boolean has(ConduitType t) { return tiers[t.ordinal()] > 0; }
    public int tier(ConduitType t) { return tiers[t.ordinal()]; }

    /** NE a tick an Energy Conduit of this tier moves, per extracting side: 2,500, 50,000 or 1,000,000. */
    public static long energyRate(int tier) {
        return tier >= 3 ? ENERGY_TIER_3 : tier == 2 ? ENERGY_TIER_2 : ENERGY_TIER_1;
    }

    /** The speed level (0 to 4) of an Item Conduit of this tier with this many speed upgrades on a side. */
    public static int itemSpeed(int tier, int upgrades) {
        return Math.max(0, Math.min(4, tier - 1 + upgrades));
    }

    /** Ticks between the moves of an Item Conduit at this speed level. */
    public static int itemInterval(int speed) { return ITEM_INTERVAL[speed]; }

    /** Items a move of an Item Conduit at this speed level carries. */
    public static int itemBatch(int speed) { return ITEM_BATCH[speed]; }

    /** mB a tick a Fluid Conduit of this tier moves, per side, before speed upgrades: 100, 2,000 or 40,000. */
    public static long fluidRate(int tier) {
        return FLUID_RATE[Math.max(1, Math.min(3, tier)) - 1];
    }
    public SideConfig config(ConduitType t, Direction d) { return configs[t.ordinal()][d.get3DDataValue()]; }
    public @Nullable BlockState facade() { return facade; }
    public int typeMask() { return (has(ConduitType.ITEM) ? 1 : 0) | (has(ConduitType.FLUID) ? 2 : 0) | (has(ConduitType.ENERGY) ? 4 : 0); }

    /** Adds or upgrades a conduit. Returns the tier that was there before (0 = none). */
    public int addConduit(ConduitType t, int tier) {
        int old = tiers[t.ordinal()];
        tiers[t.ordinal()] = Math.max(old, tier);
        changed();
        return old;
    }

    public void setFacade(@Nullable BlockState state) {
        facade = state;
        changed();
    }

    /** Call after any configuration change. */
    public void changed() {
        StorageEvents.conduitsChanged();
        if (level != null && !level.isClientSide()) {
            BlockState updated = ConduitBundleBlock.computeState(getBlockState(), level, worldPosition, this);
            if (updated != getBlockState()) level.setBlock(worldPosition, updated, Block.UPDATE_ALL);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
        sync();
    }

    // ---- Connections ------------------------------------------------------------------------

    public boolean connectsTo(ConduitType t, Direction dir) {
        if (!has(t) || level == null) return false;
        if (config(t, dir).mode == SideConfig.Mode.DISABLED) return false;
        BlockPos np = worldPosition.relative(dir);
        BlockEntity nbe = level.getBlockEntity(np);
        if (nbe instanceof ConduitBundleBlockEntity other) {
            return other.has(t) && other.config(t, dir.getOpposite()).mode != SideConfig.Mode.DISABLED;
        }
        return canAttach(t, level, np, dir.getOpposite());
    }

    private static boolean canAttach(ConduitType t, Level level, BlockPos pos, Direction side) {
        return switch (t) {
            // Dimensional Outputs have no inventory, but push into adjacent conduits
            case ITEM -> ItemStorage.SIDED.find(level, pos, side) != null
                    || level.getBlockState(pos).getBlock() instanceof DimensionalOutputBlock;
            case FLUID -> FluidStorage.SIDED.find(level, pos, side) != null;
            case ENERGY -> net.nexium.energy.NexusEnergy.SIDED.find(level, pos, side) != null;
        };
    }

    /**
     * Client display: the colour channels of each connected side per conduit type
     * ([type][side], -1 when that type does not connect there or the neighbour is another conduit), packed by {@link #packMarker}.
     * Re-checked every half second.
     */
    public int[][] channelMarkers(long gameTime) {
        if (gameTime - markersAt >= 10 || markersAt < 0) {
            markersAt = gameTime;
            for (ConduitType t : ConduitType.VALUES) {
                for (Direction d : Direction.values()) {
                    markers[t.ordinal()][d.get3DDataValue()] = connectsTo(t, d) && !isBundle(worldPosition.relative(d))
                            ? packMarker(config(t, d)) : -1;
                }
            }
        }
        return markers;
    }

    /** Insert channel in bits 0-3, mode in bits 4-5, the set of extract channels (one bit each) in bits 6-21. */
    public static int packMarker(SideConfig cfg) {
        return cfg.channel | cfg.mode.ordinal() << 4 | cfg.extractChannels << 6;
    }

    public int connectionMask() {
        int mask = 0;
        for (Direction d : Direction.values()) {
            // A conduit is also a storage network cable: it links to network blocks and to every conduit beside it
            if (linksNetwork(d)) {
                mask |= 1 << d.get3DDataValue();
                continue;
            }
            for (ConduitType t : ConduitType.VALUES) {
                if (connectsTo(t, d)) {
                    mask |= 1 << d.get3DDataValue();
                    break;
                }
            }
        }
        return mask;
    }

    /** Whether the block on this side is part of the storage network the conduit carries along. */
    public boolean linksNetwork(Direction d) {
        return level != null && net.nexium.network.StorageNetwork.linksNetwork(level.getBlockState(worldPosition.relative(d)).getBlock());
    }

    private boolean isBundle(BlockPos pos) {
        return level != null && level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity;
    }

    // ---- Ticking ----------------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, ConduitBundleBlockEntity be) {
        long time = level.getGameTime();
        // Bundles saved before tiers were part of the block state show up untiered; fix once.
        if (time % 20 == 0 && (state.getValue(ConduitBundleBlock.ITEM_TIER) != be.tier(ConduitType.ITEM)
                || state.getValue(ConduitBundleBlock.FLUID_TIER) != be.tier(ConduitType.FLUID)
                || state.getValue(ConduitBundleBlock.ENERGY_TIER) != be.tier(ConduitType.ENERGY))) {
            be.changed();
        }
        int phase = (int) Math.floorMod(pos.asLong(), 20L);
        boolean powered = level.hasNeighborSignal(pos);

        if (be.has(ConduitType.ITEM)) {
            for (Direction d : Direction.values()) {
                SideConfig cfg = be.config(ConduitType.ITEM, d);
                boolean takes = cfg.mode.extracts(), gives = cfg.network && cfg.mode.inserts();
                if (!(takes || gives) || !cfg.redstone.allows(powered) || be.isBundle(pos.relative(d))) continue;
                int speed = itemSpeed(be.tier(ConduitType.ITEM), cfg.speedUpgrades());
                int interval = itemInterval(speed);
                int batch = itemBatch(speed);
                if ((time + phase) % interval != 0) continue;
                if (takes) be.transferItems(d, cfg, batch);
                if (gives) be.exportItemsFromNetwork(d, cfg, batch);
            }
        }
        // Energy moves through the network's shared pool, once a tick for the whole run of conduits
        if (be.has(ConduitType.ENERGY)) EnergyNetwork.of(be).tick(level);
        if (be.has(ConduitType.FLUID) && (time + phase) % FLUID_INTERVAL == 0) {
            for (Direction d : Direction.values()) {
                SideConfig cfg = be.config(ConduitType.FLUID, d);
                boolean takes = cfg.mode.extracts(), gives = cfg.network && cfg.mode.inserts();
                if (!(takes || gives) || !cfg.redstone.allows(powered) || be.isBundle(pos.relative(d))) continue;
                long mbPerTick = fluidRate(be.tier(ConduitType.FLUID)) * (1L << cfg.speedUpgrades());
                long budget = mbPerTick * FLUID_INTERVAL * DROPLETS_PER_MB;
                if (takes) be.transferFluids(d, cfg, budget);
                if (gives) be.exportFluidsFromNetwork(d, cfg, budget);
            }
        }
    }

    /** The inserters on any of the channels in {@code mask} (bit n is channel n), best first: by priority, then nearest. */
    private List<Target> targetsOn(ConduitType type, int mask) {
        if (Integer.bitCount(mask) == 1) return targets(type, Integer.numberOfTrailingZeros(mask));
        List<Target> out = new ArrayList<>();
        for (int c = 0; c < 16; c++) {
            if ((mask >> c & 1) != 0) out.addAll(targets(type, c));
        }
        out.sort(Comparator.comparingInt((Target t) -> -t.cfg.priority).thenComparingInt(Target::distance));
        return out;
    }

    private List<Target> targets(ConduitType type, int channel) {
        long v = StorageEvents.conduitVersion();
        if (v != cacheVersion) {
            targetCache.clear();
            cacheVersion = v;
        }
        int key = type.ordinal() * 16 + channel;
        List<Target> cached = targetCache.get(key);
        if (cached != null) return cached;

        List<Target> out = new ArrayList<>();
        Map<BlockPos, Integer> dist = new HashMap<>();
        Deque<ConduitBundleBlockEntity> queue = new ArrayDeque<>();
        dist.put(worldPosition, 0);
        queue.add(this);
        while (!queue.isEmpty() && dist.size() < MAX_NETWORK) {
            ConduitBundleBlockEntity b = queue.poll();
            int d0 = dist.get(b.worldPosition);
            for (Direction d : Direction.values()) {
                if (!b.connectsTo(type, d)) continue;
                BlockPos np = b.worldPosition.relative(d);
                if (level.getBlockEntity(np) instanceof ConduitBundleBlockEntity nb) {
                    if (!dist.containsKey(np)) {
                        dist.put(np, d0 + 1);
                        queue.add(nb);
                    }
                } else {
                    SideConfig cfg = b.config(type, d);
                    if (cfg.mode.inserts() && cfg.insertsOn(channel)) out.add(new Target(np, d.getOpposite(), cfg, d0, b.worldPosition));
                }
            }
        }
        out.sort(Comparator.comparingInt((Target t) -> -t.cfg.priority).thenComparingInt(Target::distance));
        targetCache.put(key, out);
        return out;
    }

    /** Whether the redstone setting of the inserting side lets it take things in now (the signal at the conduit the side is on). */
    private boolean open(Target t) {
        return level != null && t.cfg.redstone.allows(level.hasNeighborSignal(t.conduit));
    }

    private static @Nullable FilterData filterOf(SideConfig cfg) {
        return cfg.filter.getItem() instanceof FilterItem fi ? fi.data(cfg.filter) : null;
    }

    private List<Target> ordered(List<Target> all, BlockPos sourcePos, SideConfig cfg) {
        List<Target> list = new ArrayList<>();
        for (Target t : all) if (!t.invPos.equals(sourcePos)) list.add(t);
        if (cfg.roundRobin && !list.isEmpty()) {
            int start = Math.floorMod(cfg.rrIndex, list.size());
            List<Target> rotated = new ArrayList<>(list.subList(start, list.size()));
            rotated.addAll(list.subList(0, start));
            return rotated;
        }
        return list;
    }

    private void transferItems(Direction dir, SideConfig cfg, long budget) {
        BlockPos sourcePos = worldPosition.relative(dir);
        Storage<ItemVariant> source = ItemStorage.SIDED.find(level, sourcePos, dir.getOpposite());
        if (source == null) return;
        FilterData extractFilter = filterOf(cfg);
        for (Target t : ordered(targetsOn(ConduitType.ITEM, cfg.extractChannels), sourcePos, cfg)) {
            if (budget <= 0) break;
            if (!open(t)) continue;
            Storage<ItemVariant> dest = ItemStorage.SIDED.find(level, t.invPos, t.side);
            if (dest == null) continue;
            FilterData insertFilter = filterOf(t.cfg);
            Predicate<ItemVariant> ok = v -> (extractFilter == null || extractFilter.matches(v))
                    && (insertFilter == null || insertFilter.matches(v));
            long moved = StorageUtil.move(source, dest, ok, budget, null);
            budget -= moved;
            if (moved > 0 && cfg.roundRobin) {
                cfg.rrIndex++;
                return;
            }
        }
        // The storage network as one more place to send to, once the colours are served
        if (budget > 0 && cfg.network && !linksNetwork(dir)) {
            var store = net.nexium.network.StorageNetwork.find(level, worldPosition);
            if (store != null) net.nexium.network.NetworkBusBlockEntity.importItems(store, source, extractFilter, budget);
        }
    }

    /** An inserting side that uses the storage network: fills the block it faces from the network, like an Export Bus. */
    private void exportItemsFromNetwork(Direction dir, SideConfig cfg, long budget) {
        if (linksNetwork(dir)) return;
        Storage<ItemVariant> target = ItemStorage.SIDED.find(level, worldPosition.relative(dir), dir.getOpposite());
        var store = net.nexium.network.StorageNetwork.find(level, worldPosition);
        if (target != null && store != null) net.nexium.network.NetworkBusBlockEntity.exportItems(store, target, filterOf(cfg), budget);
    }

    private void exportFluidsFromNetwork(Direction dir, SideConfig cfg, long budget) {
        if (linksNetwork(dir)) return;
        Storage<FluidVariant> target = FluidStorage.SIDED.find(level, worldPosition.relative(dir), dir.getOpposite());
        var store = net.nexium.network.StorageNetwork.find(level, worldPosition);
        if (target != null && store != null) net.nexium.network.NetworkBusBlockEntity.exportFluids(store, target, filterOf(cfg), budget);
    }

    /**
     * Items pushed in through {@code side} by a neighbour (a Dimensional Output) travel the
     * item conduit line like extracted items would: to Insert sides on the same colour channel,
     * through both sides' filters. Disabled sides refuse. Returns how many went in.
     */
    public long acceptPushed(Direction side, ItemVariant variant, long amount, TransactionContext tx) {
        if (!has(ConduitType.ITEM) || level == null) return 0;
        SideConfig cfg = config(ConduitType.ITEM, side);
        if (cfg.mode == SideConfig.Mode.DISABLED) return 0;
        FilterData sourceFilter = filterOf(cfg);
        if (sourceFilter != null && !sourceFilter.matches(variant)) return 0;
        BlockPos sourcePos = worldPosition.relative(side);
        long moved = 0;
        for (Target t : ordered(targetsOn(ConduitType.ITEM, cfg.sourceChannels()), sourcePos, cfg)) {
            if (moved >= amount) break;
            FilterData targetFilter = filterOf(t.cfg);
            if (targetFilter != null && !targetFilter.matches(variant)) continue;
            if (!open(t)) continue;
            Storage<ItemVariant> dest = ItemStorage.SIDED.find(level, t.invPos, t.side);
            if (dest == null) continue;
            long n = dest.insert(variant, amount - moved, tx);
            moved += n;
            if (n > 0 && cfg.roundRobin) {
                cfg.rrIndex++;
                break;
            }
        }
        return moved;
    }

    // ---- Energy: this conduit's share of its network's pool ---------------------------------------

    private long energy;

    /** NE this conduit holds (its share of the network's pool). */
    public long energyStored() { return energy; }

    /** NE this conduit holds when full: 10,000 at Tier 1, 200,000 at Tier 2, 4,000,000 at Tier 3, nothing without an Energy Conduit. */
    public long energyCapacity() {
        int tier = tier(ConduitType.ENERGY);
        return tier <= 0 ? 0 : tier >= 3 ? EnergyNetwork.CAPACITY_TIER_3 : tier == 2 ? EnergyNetwork.CAPACITY_TIER_2 : EnergyNetwork.CAPACITY_TIER_1;
    }

    long addEnergy(long max) {
        long fits = Math.max(0, Math.min(max, energyCapacity() - energy));
        if (fits > 0) {
            energy += fits;
            setChanged();
        }
        return fits;
    }

    long removeEnergy(long max) {
        long took = Math.max(0, Math.min(max, energy));
        if (took > 0) {
            energy -= took;
            setChanged();
        }
        return took;
    }

    /** Test helper: sets this conduit's share. */
    public void setEnergy(long value) {
        energy = Math.max(0, Math.min(value, energyCapacity()));
        setChanged();
    }

    private void transferFluids(Direction dir, SideConfig cfg, long budget) {
        BlockPos sourcePos = worldPosition.relative(dir);
        Storage<FluidVariant> source = FluidStorage.SIDED.find(level, sourcePos, dir.getOpposite());
        if (source == null) return;
        FilterData extractFilter = filterOf(cfg);
        for (Target t : ordered(targetsOn(ConduitType.FLUID, cfg.extractChannels), sourcePos, cfg)) {
            if (budget <= 0) break;
            if (!open(t)) continue;
            Storage<FluidVariant> dest = FluidStorage.SIDED.find(level, t.invPos, t.side);
            if (dest == null) continue;
            FilterData insertFilter = filterOf(t.cfg);
            Predicate<FluidVariant> ok = v -> (extractFilter == null || extractFilter.matches(v))
                    && (insertFilter == null || insertFilter.matches(v));
            long moved = StorageUtil.move(source, dest, ok, budget, null);
            budget -= moved;
            if (moved > 0 && cfg.roundRobin) {
                cfg.rrIndex++;
                return;
            }
        }
        if (budget > 0 && cfg.network && !linksNetwork(dir)) {
            var store = net.nexium.network.StorageNetwork.find(level, worldPosition);
            if (store != null) net.nexium.network.NetworkBusBlockEntity.importFluids(store, source, extractFilter, budget);
        }
    }

    // ---- Save / load / drops ------------------------------------------------------------------

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        for (ConduitType t : ConduitType.VALUES) {
            output.putInt(t.key() + "_tier", tiers[t.ordinal()]);
            output.store(t.key() + "_sides", SideConfig.codec(t).listOf(), List.of(configs[t.ordinal()]));
        }
        if (facade != null) output.store("facade", BlockState.CODEC, facade);
        output.putInt("tier_format", 2);
        output.putLong("energy", energy);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        for (ConduitType t : ConduitType.VALUES) {
            tiers[t.ordinal()] = input.getIntOr(t.key() + "_tier", 0);
            input.read(t.key() + "_sides", SideConfig.codec(t).listOf()).ifPresent(list -> {
                for (int i = 0; i < 6 && i < list.size(); i++) configs[t.ordinal()][i] = list.get(i);
            });
        }
        facade = input.read("facade", BlockState.CODEC).orElse(null);
        energy = Math.max(0, Math.min(input.getLongOr("energy", 0L), energyCapacity()));
        // Before 1.0.14 fluid conduits had three tiers; the old Tier 2 and 3 are now Tier 2.
        if (input.getIntOr("tier_format", 1) < 2) {
            tiers[ConduitType.FLUID.ordinal()] = Math.min(tiers[ConduitType.FLUID.ordinal()], 2);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null) return;
        List<ItemStack> drops = new ArrayList<>();
        // One Conduit for the block (whatever it carries): a Nexium Conduit if every type it has is Tier 3, an Advanced Conduit if
        // every type is Tier 2 or more, else a Conduit. A type that was raised gives back the upgrade that raised it: an Advanced
        // Conduit Upgrade for Tier 2 (unless the Advanced Conduit already stands for it) and a Nexium Conduit Upgrade for Tier 3
        // (unless the Nexium Conduit does).
        if (typeMask() != 0) {
            boolean any2 = false, any3 = false, all2 = true, all3 = true;
            for (ConduitType t : ConduitType.VALUES) {
                if (!has(t)) continue;
                if (tier(t) >= 2) any2 = true;
                else all2 = false;
                if (tier(t) >= 3) any3 = true;
                else all3 = false;
            }
            if (all3) drops.add(new ItemStack(ModItems.NEXIUM_CONDUIT));
            else {
                drops.add(new ItemStack(all2 ? ModItems.ADVANCED_CONDUIT : ModItems.CONDUIT));
                if (any2 && !all2) drops.add(new ItemStack(ModItems.ADVANCED_CONDUIT_UPGRADE));
                if (any3) drops.add(new ItemStack(ModItems.NEXIUM_CONDUIT_UPGRADE));
            }
        }
        for (ConduitType t : ConduitType.VALUES) {
            for (SideConfig c : configs[t.ordinal()]) {
                if (!c.filter.isEmpty()) drops.add(c.filter);
                if (!c.upgrades.isEmpty()) drops.add(c.upgrades);
            }
        }
        if (facade != null) drops.add(new ItemStack(facade.getBlock()));
        for (ItemStack s : drops) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), s);
        StorageEvents.conduitsChanged();
    }
}
