package net.nexium.temppad;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Temppad's doorways, kept in memory (they are never saved: a restart closes them). Opening makes a pair: one in front of the
 * player, one at the saved spot. Walking into either from one side comes out of the other on its far side, so a player who has
 * come through can walk back. Only players are sent through. The pair costs NE every tick from its owner's Temppad and closes after
 * the configured time, or at once when the cell cannot pay, the owner leaves or dies.
 * <p>
 * A pair only opens where it fits: the doorway in front of the player moves closer when a wall is two blocks ahead (and nothing opens if
 * there is no room at all), and the one at the saved spot moves round the place when a wall is behind it, or the place has no room to
 * stand. The owner's last departure is remembered on the Temppad for its Back entry.
 */
public final class TemppadGates {
    /** How far from a doorway's centre a player comes out, and how thick the doorway is for walking into. */
    static final double EXIT = 1.2, THICK = 0.3, HALF_WIDTH = 0.5, HEIGHT = 2.0;
    /** How far in front of the player the near doorway goes: two blocks, or nearer when a wall is in the way. */
    private static final double[] NEAR = {2.0, 1.5, 1.0};
    /** How far from the saved place the far doorway goes (a player comes out at the place itself): as far as fits, a wall brings it closer. */
    private static final double[] FAR = {EXIT, 1.0, 0.8};
    /** Ticks a player who came through is left alone, so the doorway they came out of does not take them straight back. */
    private static final int COOLDOWN = 20;

    /** Where one doorway goes: the middle of its foot, the way it faces, and how far from it a player comes out on either side. */
    record Site(Vec3 centre, Direction normal, double exit) {
        /** Where a player comes out: on the front of the doorway (the way it faces) or on its back. */
        Vec3 arrival(boolean front) {
            double along = front ? exit : -exit;
            return new Vec3(centre.x + normal.getStepX() * along, centre.y, centre.z + normal.getStepZ() * along);
        }

        /** The flat 1 x 2 space a player walks into to go through. */
        AABB box() {
            boolean alongX = normal.getAxis() == Direction.Axis.X;
            double dx = alongX ? THICK : HALF_WIDTH, dz = alongX ? HALF_WIDTH : THICK;
            return new AABB(centre.x - dx, centre.y, centre.z - dz, centre.x + dx, centre.y + HEIGHT, centre.z + dz);
        }
    }

    /** One doorway: a flat 1 x 2 plane at the centre of its foot, facing {@code site.normal()}. */
    static final class Gate {
        final ServerLevel level;
        final Site site;
        /** The glowing portal everyone sees; the doorway itself is this plane, not the entity. */
        final TemppadDoorway doorway;
        /** The way a player faces coming out of the front of this doorway: the saved place's own yaw at the far one, else the doorway's direction. */
        final float exitYaw;

        Gate(ServerLevel level, Site site, int kind, float exitYaw) {
            this.level = level;
            this.site = site;
            this.exitYaw = exitYaw;
            this.doorway = TemppadEntities.DOORWAY.create(level, EntitySpawnReason.TRIGGERED);
            if (doorway != null) {
                doorway.snapTo(site.centre().x, site.centre().y, site.centre().z, site.normal().toYRot(), 0.0F);
                doorway.setKind(kind);
                level.addFreshEntity(doorway);
            }
        }

        /** Whether the portal is still there (a chunk unloading takes it away). */
        boolean present() {
            return doorway != null && !doorway.isRemoved();
        }
    }

    /** The pair one player has open. */
    static final class Pair {
        final UUID owner;
        final int slot;
        final Gate near, far;
        int ticksLeft;

        Pair(UUID owner, int slot, Gate near, Gate far, int ticks) {
            this.owner = owner;
            this.slot = slot;
            this.near = near;
            this.far = far;
            this.ticksLeft = ticks;
        }
    }

    private static final Map<UUID, Pair> OPEN = new HashMap<>();
    private static final Map<UUID, Long> LAST_THROUGH = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(TemppadGates::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            OPEN.clear();
            LAST_THROUGH.clear();
        });
    }

    /** Whether this player has a pair open (for tests). */
    public static boolean hasOpen(ServerPlayer player) {
        return OPEN.containsKey(player.getUUID());
    }

    /** The glowing doorways of the pair this player has open, for tests. */
    public static List<TemppadDoorway> doorways(ServerPlayer player) {
        Pair pair = OPEN.get(player.getUUID());
        List<TemppadDoorway> list = new ArrayList<>();
        if (pair != null) for (Gate gate : List.of(pair.near, pair.far)) if (gate.doorway != null) list.add(gate.doorway);
        return list;
    }

    /**
     * Where the doorway in front of the player goes: two blocks ahead, or nearer when a wall is in the way, as long as the player can walk
     * straight to it. Null when there is no room for one.
     */
    static Site nearSite(ServerPlayer player) {
        Direction ahead = player.getDirection();
        for (double distance : NEAR) {
            Site site = new Site(new Vec3(player.getX() + ahead.getStepX() * distance, player.getY(), player.getZ() + ahead.getStepZ() * distance), ahead, EXIT);
            if (player.level().noCollision(player.getBoundingBox().minmax(site.box()))) return site;
        }
        return null;
    }

    /**
     * Where the doorway at a saved place goes: a player comes out at the place itself (a little higher if it is half buried), so the
     * doorway is up to 1.2 blocks from it, behind it as it was saved or round it, wherever a wall is not. Null when a player cannot stand
     * there or no doorway fits.
     */
    static Site farSite(ServerPlayer player, ServerLevel there, Spot spot) {
        Double y = standingHeight(player, there, spot.x(), spot.y(), spot.z());
        if (y == null) return null;
        AABB standing = standingBox(player, spot.x(), y, spot.z());
        Direction facing = Temppads.facing(spot.yaw());
        for (Direction side : new Direction[]{facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite()}) {
            for (double distance : FAR) {
                Site site = new Site(new Vec3(spot.x() - side.getStepX() * distance, y, spot.z() - side.getStepZ() * distance), side, distance);
                if (there.noCollision(standing.minmax(site.box()))) return site;
            }
        }
        return null;
    }

    /** Whether a doorway and a player fit at this saved place now. Its chunk must be loaded. */
    static boolean roomAt(ServerPlayer player, ServerLevel there, Spot spot) {
        return farSite(player, there, spot) != null;
    }

    /** Opens a pair for this player: in front of them, and at the spot. Replaces the one they had open, unless there is no room for the new one. */
    static void open(ServerPlayer player, int slot, ServerLevel there, Spot spot) {
        ServerLevel here = player.level();
        // The far side's chunk is needed to look at it, and stays loaded while the pair is open
        ChunkPos chunk = ChunkPos.containing(BlockPos.containing(spot.x(), spot.y(), spot.z()));
        there.getChunk(chunk.x(), chunk.z());
        Site nearSite = nearSite(player);
        if (nearSite == null) {
            player.sendOverlayMessage(Component.translatable("message.nexium.temppad.no_room_here").withStyle(ChatFormatting.RED));
            return;
        }
        Site farSite = farSite(player, there, spot);
        if (farSite == null) {
            player.sendOverlayMessage(Component.translatable("message.nexium.temppad.no_room_there").withStyle(ChatFormatting.RED));
            return;
        }
        Pair old = OPEN.remove(player.getUUID());
        if (old != null) close(old);
        if (!Temppads.pay(player, slot)) {
            player.sendOverlayMessage(Component.translatable("message.nexium.temppad.no_charge", Temppads.perTick()).withStyle(ChatFormatting.RED));
            return;
        }
        there.getChunkSource().addTicketWithRadius(TicketType.PORTAL, chunk, 2);
        Pair pair = new Pair(player.getUUID(), slot, new Gate(here, nearSite, TemppadDoorway.OUTGOING, nearSite.normal().toYRot()),
                new Gate(there, farSite, TemppadDoorway.RETURN, spot.yaw()), Temppads.gateTicks());
        OPEN.put(player.getUUID(), pair);
        here.playSound(null, nearSite.centre().x, nearSite.centre().y, nearSite.centre().z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.6F);
        there.playSound(null, farSite.centre().x, farSite.centre().y, farSite.centre().z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.6F);
    }

    private static void close(Pair pair) {
        for (Gate gate : List.of(pair.near, pair.far)) {
            if (gate.doorway != null) gate.doorway.close();
            Vec3 at = gate.site.centre();
            gate.level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6F, 1.8F);
        }
    }

    private static void tick(MinecraftServer server) {
        Iterator<Pair> it = OPEN.values().iterator();
        List<Pair> pairs = new ArrayList<>();
        while (it.hasNext()) {
            Pair pair = it.next();
            ServerPlayer owner = owner(server, pair);
            // Not the first tick: opening paid for that one
            boolean keep = owner != null && owner.isAlive() && pair.near.present() && pair.far.present() && --pair.ticksLeft > 0 && Temppads.pay(owner, pair.slot);
            if (!keep) {
                close(pair);
                if (owner != null && owner.isAlive() && pair.ticksLeft > 0) {
                    owner.sendOverlayMessage(Component.translatable("message.nexium.temppad.no_power").withStyle(ChatFormatting.RED));
                }
                it.remove();
                continue;
            }
            pairs.add(pair);
        }
        for (Pair pair : pairs) {
            travel(server, pair, pair.near, pair.far);
            travel(server, pair, pair.far, pair.near);
        }
        if (server.getTickCount() % 200 == 0) LAST_THROUGH.values().removeIf(t -> server.getTickCount() - t > COOLDOWN * 4);
    }

    /** The pair's owner if they are still on the server: in the player list, or standing in the world the near doorway is in. */
    private static ServerPlayer owner(MinecraftServer server, Pair pair) {
        ServerPlayer owner = server.getPlayerList().getPlayer(pair.owner);
        if (owner == null && pair.near.level.getPlayerByUUID(pair.owner) instanceof ServerPlayer p) owner = p;
        return owner;
    }

    /** Sends the players standing in {@code from} out of {@code to}, on the side opposite the one they came in on. */
    private static void travel(MinecraftServer server, Pair pair, Gate from, Gate to) {
        AABB box = from.site.box();
        for (ServerPlayer player : new ArrayList<>(from.level.players())) {
            if (!player.getBoundingBox().intersects(box)) continue;
            Long last = LAST_THROUGH.get(player.getUUID());
            if (last != null && server.getTickCount() - last < COOLDOWN) continue;
            // Which side they came in on: the side their centre is on, which is where they were when they first touched it
            Vec3 d = player.position().subtract(from.site.centre());
            double side = d.x * from.site.normal().getStepX() + d.z * from.site.normal().getStepZ();
            boolean front = side < 0; // from the back: out of the front of the other, and the other way round
            Vec3 at = to.site.arrival(front);
            Direction travel = front ? to.site.normal() : to.site.normal().getOpposite();
            Double y = standingHeight(player, to.level, at.x, to.site.centre().y, at.z);
            LAST_THROUGH.put(player.getUUID(), (long) server.getTickCount());
            if (y == null) {
                player.sendOverlayMessage(Component.translatable("message.nexium.temppad.blocked").withStyle(ChatFormatting.RED));
                continue;
            }
            from.level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.4F);
            // The owner's Temppad remembers where they stood, for its Back entry
            if (player.getUUID().equals(pair.owner)) Temppads.rememberDeparture(player, pair.slot);
            float yaw = front ? to.exitYaw : travel.toYRot();
            player.teleportTo(to.level, at.x, y, at.z, Set.<Relative>of(), yaw, player.getXRot(), false);
            player.resetFallDistance();
            to.level.playSound(null, at.x, y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.4F);
        }
    }

    /** The space a standing player takes at this point. */
    private static AABB standingBox(ServerPlayer player, double x, double y, double z) {
        return player.getDimensions(Pose.STANDING).makeBoundingBox(x, y, z);
    }

    /** A height from {@code y} up to two blocks higher where a standing player has room, or null. */
    private static Double standingHeight(ServerPlayer player, ServerLevel level, double x, double y, double z) {
        for (int up = 0; up <= 2; up++) {
            if (level.noCollision(standingBox(player, x, y + up, z))) return y + up;
        }
        return null;
    }

    private TemppadGates() {}
}
