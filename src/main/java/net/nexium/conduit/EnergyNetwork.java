package net.nexium.conduit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.nexium.energy.BatteryBlockEntity;
import net.nexium.energy.NexusEnergy;
import net.nexium.util.StorageEvents;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The energy of a run of touching Energy Conduits, shared like Mekanism's cable networks: every conduit adds to one pool
 * (a Tier 1 segment holds {@value #CAPACITY_TIER_1} NE, a Tier 2 segment {@value #CAPACITY_TIER_2}, a Tier 3 one {@value #CAPACITY_TIER_3}) and the pool, not the
 * individual conduit, is what generators fill and machines draw from. The energy is kept in the conduits themselves, so it
 * survives the run being cut or joined; breaking a conduit loses its share.
 *
 * <p>Each tick the network (once, whichever member ticks first) pulls from the generators on its extracting sides, then
 * gives to the machines on its inserting sides: higher priority first, equal priorities sharing evenly. Batteries are
 * the backup: they give only what the generators leave short of the machines' demand, and they take whatever is left over,
 * so a Battery neither starves a machine nor drains itself into the pool for nothing.
 */
public final class EnergyNetwork {
    public static final long CAPACITY_TIER_1 = 10_000, CAPACITY_TIER_2 = 200_000, CAPACITY_TIER_3 = 4_000_000;

    private static final int MAX_MEMBERS = 4096;

    private final List<ConduitBundleBlockEntity> members;
    private final long version;
    private long lastTick = Long.MIN_VALUE;

    // ---- What the Power Meter shows: counted as the network runs, read once a second ----
    public enum Role { PRODUCER, CONSUMER, BATTERY }

    /**
     * One block on the network. {@code direct} is a machine that no conduit touches but a Battery on the network feeds by touching it:
     * it is listed with what it takes, but its priority and switch are not the network's to set.
     * {@code perTick} is NE per tick over the last second: what a producer made, a consumer took, or (battery) charged minus given. */
    public record Endpoint(BlockPos pos, Role role, float perTick, int priority, boolean paused, boolean direct) {
        public Endpoint(BlockPos pos, Role role, float perTick, int priority, boolean paused) {
            this(pos, role, perTick, priority, paused, false);
        }
    }

    /** The network over the last second, and a minute of history (oldest first, NE per tick). */
    public record Report(long stored, long capacity, long batteryStored, long batteryCapacity, float produced, float used,
                         float batteryNet, boolean deficit, int secondsLeft, List<Endpoint> endpoints,
                         float[] producedHistory, float[] usedHistory) {}

    /** Seconds of history kept. */
    public static final int HISTORY = 60;
    private static final int WINDOW = 20;

    private static final class Seen {
        Direction dir;
        int priority;
        boolean paused;
        /** Fed by a Battery touching it, not by a conduit side. */
        boolean direct;
        /** Seen by the network during this window; one that was not is dropped when the window ends. */
        boolean touched;
        /** What the block had taken in and given out when this second began, to tell how much moved by every route (-1: it does not count). */
        long baseIn = -1, baseOut = -1;

        Seen copy() {
            Seen c = new Seen();
            c.dir = dir;
            c.priority = priority;
            c.paused = paused;
            c.direct = direct;
            c.touched = touched;
            c.baseIn = baseIn;
            c.baseOut = baseOut;
            return c;
        }
    }

    private final Map<BlockPos, Seen> seen = new HashMap<>();
    private final Map<BlockPos, long[]> flow = new HashMap<>();
    private final float[] producedHistory = new float[HISTORY], usedHistory = new float[HISTORY];
    private int windowTicks, starvedTicks;
    /** The game tick last counted towards the second. Kept when the network is built again, which {@code lastTick} is not. */
    private long countedTick = Long.MIN_VALUE;
    private Report report;

    private EnergyNetwork(List<ConduitBundleBlockEntity> members, long version) {
        this.members = members;
        this.version = version;
    }

    /** The network this conduit belongs to, built again when any conduit has changed. */
    public static EnergyNetwork of(ConduitBundleBlockEntity start) {
        long version = StorageEvents.conduitVersion();
        EnergyNetwork known = start.cachedEnergyNetwork();
        if (known != null && known.version == version) return known;
        List<ConduitBundleBlockEntity> found = new ArrayList<>();
        Set<ConduitBundleBlockEntity> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<ConduitBundleBlockEntity> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty() && found.size() < MAX_MEMBERS) {
            ConduitBundleBlockEntity b = queue.poll();
            found.add(b);
            for (Direction d : Direction.values()) {
                if (!b.connectsTo(ConduitType.ENERGY, d)) continue;
                if (b.getLevel() != null && b.getLevel().getBlockEntity(b.getBlockPos().relative(d)) instanceof ConduitBundleBlockEntity next
                        && seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        // The networks these conduits were on until now: any conduit changed anywhere builds every network again
        Set<EnergyNetwork> before = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (ConduitBundleBlockEntity b : found) {
            EnergyNetwork old = b.cachedEnergyNetwork();
            if (old != null && old.version != version) before.add(old);
        }
        EnergyNetwork network = new EnergyNetwork(found, version);
        network.carryOver(before, known);
        for (ConduitBundleBlockEntity b : found) b.setCachedEnergyNetwork(network);
        return network;
    }

    /**
     * Takes over what the networks these conduits were on had counted, so a Power Meter does not start again from nothing (its second,
     * its minute of history, and what each block had taken in when the second began) whenever a conduit changes somewhere. A network
     * that was cut in two carries on in both halves: the blocks of the other half drop off the list at the end of the second. Networks
     * that were joined are counted together, their histories added up.
     */
    private void carryOver(Set<EnergyNetwork> before, EnergyNetwork known) {
        if (before.isEmpty()) return;
        EnergyNetwork main = known != null && before.contains(known) ? known
                : before.stream().max(Comparator.comparingInt(EnergyNetwork::size)).orElseThrow();
        countedTick = main.countedTick;
        windowTicks = main.windowTicks;
        starvedTicks = main.starvedTicks;
        // Joined networks have no last second in common: theirs is counted from here
        report = before.size() == 1 ? main.report : null;
        List<EnergyNetwork> olds = new ArrayList<>(before.size());
        olds.add(main);
        for (EnergyNetwork old : before) if (old != main) olds.add(old);
        for (EnergyNetwork old : olds) {
            for (Map.Entry<BlockPos, Seen> e : old.seen.entrySet()) seen.putIfAbsent(e.getKey(), e.getValue().copy());
            for (Map.Entry<BlockPos, long[]> e : old.flow.entrySet()) {
                long[] f = flow.computeIfAbsent(e.getKey(), k -> new long[2]);
                f[0] += e.getValue()[0];
                f[1] += e.getValue()[1];
            }
            for (int i = 0; i < HISTORY; i++) {
                producedHistory[i] += old.producedHistory[i];
                usedHistory[i] += old.usedHistory[i];
            }
        }
    }

    public int size() { return members.size(); }

    /** NE in the pool. */
    public long stored() {
        long sum = 0;
        for (ConduitBundleBlockEntity m : members) sum += m.energyStored();
        return sum;
    }

    /** NE the pool holds when full. */
    public long capacity() {
        long sum = 0;
        for (ConduitBundleBlockEntity m : members) sum += m.energyCapacity();
        return sum;
    }

    /** Puts up to {@code amount} into the pool and returns how much fitted. */
    public long insert(long amount) {
        long left = amount;
        for (ConduitBundleBlockEntity m : members) {
            if (left <= 0) break;
            left -= m.addEnergy(left);
        }
        return amount - left;
    }

    /** Takes up to {@code amount} out of the pool and returns how much came out. */
    public long extract(long amount) {
        long left = amount;
        for (ConduitBundleBlockEntity m : members) {
            if (left <= 0) break;
            left -= m.removeEnergy(left);
        }
        return amount - left;
    }

    private record Side(ConduitBundleBlockEntity member, Direction dir, BlockPos pos, int priority, long rate, boolean battery) {}

    /** Runs one tick of the network, once however many of its conduits call it. */
    public void tick(Level level) {
        long now = level.getGameTime();
        if (now == lastTick) return;
        lastTick = now;
        step(level);
        // Built again in a tick it had already run in, it runs again, but the second counts each game tick once
        if (now == countedTick) return;
        countedTick = now;
        if (++windowTicks >= WINDOW) finishWindow(level);
    }

    /** The last full second, or what has been counted so far on a network that has only just been built. */
    public Report report(Level level) {
        return report != null ? report : build(level);
    }

    /** Sets the priority (-10 to 10, higher first) and the off switch of every conduit side that feeds the block at {@code pos}. */
    public boolean control(Level level, BlockPos pos, int priority, boolean paused) {
        boolean found = false;
        for (ConduitBundleBlockEntity m : members) {
            if (m.isRemoved()) continue;
            for (Direction d : Direction.values()) {
                if (!m.getBlockPos().relative(d).equals(pos) || level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity) continue;
                SideConfig cfg = m.config(ConduitType.ENERGY, d);
                if (cfg.mode == SideConfig.Mode.DISABLED) continue;
                cfg.priority = Math.max(-SideConfig.MAX_PRIORITY, Math.min(SideConfig.MAX_PRIORITY, priority));
                cfg.paused = paused;
                m.setChanged();
                found = true;
            }
        }
        if (found) {
            Seen s = seen.get(pos);
            if (s != null) {
                s.priority = priority;
                s.paused = paused;
            }
            report = null;
        }
        return found;
    }

    /**
     * The blocks that a Battery or a machine on the network touches, for the Power Meter: machines a Battery feeds, generators that fill a
     * Battery or sit on the far side of a farm or other machine that a conduit feeds, and the Batteries beside such a machine. They are not
     * on a conduit side, so nothing else sees them.
     */
    private void addDirect(Level level, BlockPos hub, boolean hubIsBattery) {
        for (Direction d : Direction.values()) {
            BlockPos next = hub.relative(d);
            Seen already = seen.get(next);
            if (already != null) {
                already.touched = true;
                continue;
            }
            var be = level.getBlockEntity(next);
            if (be instanceof ConduitBundleBlockEntity || (hubIsBattery && be instanceof BatteryBlockEntity)) continue;
            NexusEnergy there = NexusEnergy.SIDED.find(level, next, d.getOpposite());
            if (there == null || !(there.takesIn() || there.givesOut())) continue;
            Seen s = new Seen();
            s.dir = d;
            s.direct = true;
            s.touched = true;
            s.baseIn = there.totalIn();
            s.baseOut = there.totalOut();
            seen.put(next, s);
        }
    }

    private void addFlow(BlockPos pos, long in, long out) {
        long[] f = flow.computeIfAbsent(pos, k -> new long[2]);
        f[0] += in;
        f[1] += out;
    }

    private Report build(Level level) {
        int ticks = Math.max(1, windowTicks);
        List<Endpoint> endpoints = new ArrayList<>();
        float produced = 0, used = 0, batteryNet = 0;
        long batteryStored = 0, batteryCapacity = 0;
        for (Map.Entry<BlockPos, Seen> e : seen.entrySet()) {
            BlockPos pos = e.getKey();
            Seen s = e.getValue();
            // Not seen during this second: no longer on the network (or on the other half of one that was cut)
            if (!s.touched) continue;
            long[] f = flow.getOrDefault(pos, new long[2]);
            NexusEnergy target = NexusEnergy.SIDED.find(level, pos, s.dir.getOpposite());
            Role role;
            if (level.getBlockEntity(pos) instanceof BatteryBlockEntity battery) {
                role = Role.BATTERY;
                batteryStored += battery.energy().stored();
                batteryCapacity += battery.energy().capacity();
            } else {
                if (target == null) continue;
                role = target.givesOut() && !target.takesIn() ? Role.PRODUCER : Role.CONSUMER;
            }
            // What went in and out in this second, by every route: the conduits, and a generator or Battery handing it straight to a
            // block that touches it (which the network never sees). A holder that does not count falls back to what the network moved.
            long in = f[0], out = f[1];
            if (target != null && s.baseIn >= 0 && target.totalIn() >= 0) {
                in = target.totalIn() - s.baseIn;
                out = target.totalOut() - s.baseOut;
            }
            float perTick = switch (role) {
                case PRODUCER -> (float) out / ticks;
                case CONSUMER -> (float) in / ticks;
                case BATTERY -> (float) (in - out) / ticks;
            };
            switch (role) {
                case PRODUCER -> produced += perTick;
                case CONSUMER -> used += perTick;
                case BATTERY -> batteryNet += perTick;
            }
            endpoints.add(new Endpoint(pos, role, perTick, s.priority, s.paused, s.direct));
        }
        // Producers first, then consumers by priority, then batteries
        endpoints.sort(Comparator.comparingInt((Endpoint e) -> e.role().ordinal()).thenComparingInt(e -> -e.priority())
                .thenComparingDouble(e -> -Math.abs(e.perTick())));
        boolean deficit = starvedTicks * 4 >= ticks && starvedTicks > 0;
        // How long the stored energy lasts at the present rate, if it is running down
        float drain = used - produced;
        long reserve = batteryStored + stored();
        int secondsLeft = drain > 0.01f && reserve > 0 ? (int) Math.min(Integer.MAX_VALUE, (long) (reserve / (drain * 20f))) : -1;
        return new Report(stored(), capacity(), batteryStored, batteryCapacity, produced, used, batteryNet, deficit, secondsLeft,
                endpoints, producedHistory.clone(), usedHistory.clone());
    }

    private void finishWindow(Level level) {
        Report r = build(level);
        System.arraycopy(producedHistory, 1, producedHistory, 0, HISTORY - 1);
        System.arraycopy(usedHistory, 1, usedHistory, 0, HISTORY - 1);
        producedHistory[HISTORY - 1] = r.produced();
        usedHistory[HISTORY - 1] = r.used();
        report = new Report(r.stored(), r.capacity(), r.batteryStored(), r.batteryCapacity(), r.produced(), r.used(), r.batteryNet(),
                r.deficit(), r.secondsLeft(), r.endpoints(), producedHistory.clone(), usedHistory.clone());
        flow.clear();
        // The next second is counted from here, with nothing lost between two windows: what a block takes in and gives out is read again now,
        // not when the network next looks at it (a generator that ticks before the network would otherwise lose a tick's output in every
        // window, and a 40 NE/t generator would show 38).
        seen.values().removeIf(s -> !s.touched);
        for (Map.Entry<BlockPos, Seen> e : seen.entrySet()) {
            Seen s = e.getValue();
            s.touched = false;
            NexusEnergy there = NexusEnergy.SIDED.find(level, e.getKey(), s.dir.getOpposite());
            if (there != null && there.totalIn() >= 0) {
                s.baseIn = there.totalIn();
                s.baseOut = there.totalOut();
            } else {
                s.baseIn = -1;
                s.baseOut = -1;
            }
        }
        windowTicks = 0;
        starvedTicks = 0;
    }

    private void step(Level level) {
        List<Side> sources = new ArrayList<>();
        List<Side> sinks = new ArrayList<>();
        for (ConduitBundleBlockEntity m : members) {
            if (m.isRemoved()) continue;
            boolean powered = level.hasNeighborSignal(m.getBlockPos());
            long rate = ConduitBundleBlockEntity.energyRate(m.tier(ConduitType.ENERGY));
            for (Direction d : Direction.values()) {
                BlockPos next = m.getBlockPos().relative(d);
                if (level.getBlockEntity(next) instanceof ConduitBundleBlockEntity || !m.connectsTo(ConduitType.ENERGY, d)) continue;
                SideConfig cfg = m.config(ConduitType.ENERGY, d);
                boolean battery = level.getBlockEntity(next) instanceof BatteryBlockEntity;
                Seen s = seen.get(next);
                if (s == null) {
                    s = new Seen();
                    NexusEnergy there = NexusEnergy.SIDED.find(level, next, d.getOpposite());
                    if (there != null) {
                        s.baseIn = there.totalIn();
                        s.baseOut = there.totalOut();
                    }
                    seen.put(next, s);
                }
                s.dir = d;
                s.direct = false;
                s.touched = true;
                // A Battery or a machine (a farm, the Freezer...) shows what is on its other sides too; looked at a few times a second
                if (windowTicks % 5 == 0) {
                    if (battery) addDirect(level, next, true);
                    else {
                        NexusEnergy hub = NexusEnergy.SIDED.find(level, next, d.getOpposite());
                        if (hub != null && hub.takesIn()) addDirect(level, next, false);
                    }
                }
                s.priority = cfg.priority;
                s.paused = cfg.paused;
                if (cfg.paused) continue;
                if (cfg.mode.extracts() && cfg.redstone.allows(powered)) sources.add(new Side(m, d, next, cfg.priority, rate, battery));
                if (cfg.mode.inserts() && cfg.redstone.allows(powered)) sinks.add(new Side(m, d, next, cfg.priority, rate, battery));
            }
        }
        if (sources.isEmpty() && sinks.isEmpty()) return;

        Set<BlockPos> gave = new HashSet<>();
        List<Side> machines = new ArrayList<>(), batteries = new ArrayList<>();
        for (Side s : sinks) (s.battery ? batteries : machines).add(s);
        machines.sort(Comparator.comparingInt((Side s) -> -s.priority));

        // 1. The generators fill the pool: their energy is free, so it is always taken first
        for (Side s : sources) if (!s.battery) pull(level, s, s.rate, gave);

        // 2. What the machines would take this tick, and how much of that the pool can't cover
        long demand = 0;
        for (Side s : machines) {
            NexusEnergy dest = NexusEnergy.SIDED.find(level, s.pos, s.dir.getOpposite());
            if (dest != null) demand += dest.insert(s.rate, true);
        }
        long shortfall = demand - stored();

        // 3. Batteries only give what the generators leave short
        for (Side s : sources) {
            if (shortfall <= 0) break;
            if (s.battery) shortfall -= pull(level, s, shortfall, gave);
        }

        // 4. The machines, highest priority first, equal priorities evenly
        int i = 0;
        while (i < machines.size()) {
            int j = i;
            while (j < machines.size() && machines.get(j).priority == machines.get(i).priority) j++;
            give(level, machines.subList(i, j), 0);
            i = j;
        }

        // A machine still empty after being served means there was not enough for everyone. Only something that takes energy in counts:
        // a generator on a Both side is emptied by the pull every tick and would otherwise always look like a machine going without.
        for (Side s : machines) {
            NexusEnergy dest = NexusEnergy.SIDED.find(level, s.pos, s.dir.getOpposite());
            if (dest != null && dest.takesIn() && dest.capacity() > 0 && dest.stored() == 0) {
                starvedTicks++;
                break;
            }
        }

        // 5. Whatever is left charges the batteries (not one that just gave)
        List<Side> charging = new ArrayList<>();
        for (Side s : batteries) if (!gave.contains(s.pos)) charging.add(s);
        give(level, charging, 0);
    }

    /** Moves up to {@code limit} NE (and no more than the side's rate and the pool's room) from the block on this side into the pool. */
    private long pull(Level level, Side side, long limit, Set<BlockPos> gave) {
        NexusEnergy source = NexusEnergy.SIDED.find(level, side.pos, side.dir.getOpposite());
        if (source == null) return 0;
        long take = Math.min(Math.min(side.rate, limit), source.extract(side.rate, true));
        if (take <= 0) return 0;
        long fits = insert(take);
        if (fits <= 0) return 0;
        long got = source.extract(fits, false);
        if (got < fits) extract(fits - got); // the source gave less than it promised: hand the rest back
        if (got > 0) {
            gave.add(side.pos);
            addFlow(side.pos, 0, got);
        }
        return got;
    }

    /** Shares the pool, above {@code keep}, evenly between these sides, up to each one's rate. */
    private void give(Level level, List<Side> group, long keep) {
        if (group.isEmpty()) return;
        long[] left = new long[group.size()];
        for (int k = 0; k < left.length; k++) left[k] = group.get(k).rate;
        for (int pass = 0; pass < 4; pass++) {
            long pool = stored() - keep;
            if (pool <= 0) return;
            int active = 0;
            for (long l : left) if (l > 0) active++;
            if (active == 0) return;
            long share = Math.max(1, pool / active);
            boolean any = false;
            for (int k = 0; k < left.length; k++) {
                if (left[k] <= 0) continue;
                Side s = group.get(k);
                NexusEnergy dest = NexusEnergy.SIDED.find(level, s.pos, s.dir.getOpposite());
                if (dest == null) { left[k] = 0; continue; }
                long want = Math.min(Math.min(share, left[k]), Math.max(0, stored() - keep));
                long room = dest.insert(want, true);
                if (room <= 0) { left[k] = 0; continue; }
                long taken = extract(room);
                long moved = dest.insert(taken, false);
                if (moved < taken) insert(taken - moved);
                left[k] -= moved;
                if (moved > 0) {
                    any = true;
                    addFlow(s.pos, moved, 0);
                }
            }
            if (!any) return;
        }
    }
}
