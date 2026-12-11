package net.nexium.jetpack;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.nexium.energy.ItemEnergy;
import net.nexium.essentials.slots.ExtraSlots;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Flying with a Jetpack, on the game's own flight (the creative kind), so the client moves smoothly and a server does not kick for it:
 * with a Jetpack that has charge worn (wings or chest slot), a player in survival or adventure may fly. A jump while in the air starts it;
 * then jump rises, nothing hovers and sneak sinks (with hover switched off, flight lasts only while jump is held). It costs {@link #THRUST} NE a tick while jump is held and {@link #HOVER} the rest of
 * the time, and when the cell is empty the flight ends and you fall.
 * <p>
 * The tier ({@link JetpackTier}) changes that: the Iron Jetpack never hovers and has only so much thrust between one landing and the next
 * (its hop), the Nexium Jetpack flies faster. While a Jetpack is worn and charged the player may fly, which is also why a fall from the end of a
 * hop does not hurt: the game gives no fall damage to anyone who may fly.
 */
public final class JetpackFlight {
    public static final long THRUST = 8, HOVER = 4;
    public static final int ENGINE = 0, HOVER_SWITCH = 1;

    /** Players whose flight this module switched on, so only that is switched off again. */
    private static final Set<UUID> GRANTED = new HashSet<>();
    /** Players whose flying speed this module changed (a Nexium Jetpack's), so only that is put back. */
    private static final Set<UUID> FAST = new HashSet<>();
    /** Ticks of thrust an Iron Jetpack has given each player since they last touched down: at the hop's length it gives no more. */
    private static final Map<UUID, Integer> HOPS = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) tick(player);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            // Flight and speed saved with the player from an earlier Jetpack are not kept: they are granted again below while one is worn
            if (survivalLike(player)) {
                var abilities = player.getAbilities();
                boolean changed = false;
                if (abilities.mayfly) {
                    abilities.mayfly = false;
                    abilities.flying = false;
                    changed = true;
                }
                if (abilities.getFlyingSpeed() != JetpackTier.BASE_SPEED) {
                    abilities.setFlyingSpeed(JetpackTier.BASE_SPEED);
                    changed = true;
                }
                if (changed) player.onUpdateAbilities();
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            GRANTED.clear();
            FAST.clear();
            HOPS.clear();
        });
    }

    private static void forget(UUID player) {
        GRANTED.remove(player);
        FAST.remove(player);
        HOPS.remove(player);
    }

    private static boolean survivalLike(ServerPlayer player) {
        GameType mode = player.gameMode.getGameModeForPlayer();
        return mode == GameType.SURVIVAL || mode == GameType.ADVENTURE;
    }

    /** The Jetpack this player wears: in the wings slot, else in the chest slot; empty if none. The real stack. */
    public static ItemStack worn(ServerPlayer player) {
        ItemStack wings = ExtraSlots.of(player).wings();
        if (wings.getItem() instanceof JetpackItem) return wings;
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        return chest.getItem() instanceof JetpackItem ? chest : ItemStack.EMPTY;
    }

    /** Standing on something, in water, riding or climbing: an Iron Jetpack's thrust is back. */
    private static boolean touchedDown(ServerPlayer player) {
        return player.onGround() || player.isInWater() || player.isPassenger() || player.onClimbable();
    }

    /** Ticks of thrust this player's Iron Jetpack has given since they last touched down (0 for any other Jetpack). */
    public static int hopTicksUsed(ServerPlayer player) {
        return HOPS.getOrDefault(player.getUUID(), 0);
    }

    /** One tick for this player (public for the game tests). */
    public static void tick(ServerPlayer player) {
        UUID id = player.getUUID();
        var abilities = player.getAbilities();
        // Touching down gives an Iron Jetpack its thrust back, whatever the player wears now (taking it off and on again does not)
        if (!HOPS.isEmpty() && touchedDown(player)) HOPS.remove(id);
        if (!survivalLike(player)) {
            GRANTED.remove(id);
            if (FAST.remove(id)) {
                abilities.setFlyingSpeed(JetpackTier.BASE_SPEED);
                player.onUpdateAbilities();
            }
            return;
        }
        ItemStack jetpack = worn(player);
        JetpackTier tier = JetpackItem.tierOf(jetpack);
        boolean engineOn = tier != null && !jetpack.has(net.nexium.registry.ModComponents.JETPACK_ENGINE_OFF);
        boolean powered = engineOn && player.isAlive() && ItemEnergy.stored(jetpack) >= HOVER;
        if (!powered) {
            boolean changed = false;
            if (GRANTED.remove(id)) {
                abilities.mayfly = false;
                abilities.flying = false;
                changed = true;
            }
            if (FAST.remove(id)) {
                abilities.setFlyingSpeed(JetpackTier.BASE_SPEED);
                changed = true;
            }
            if (changed) player.onUpdateAbilities();
            return;
        }
        boolean changed = false;
        if (!abilities.mayfly) {
            abilities.mayfly = true;
            GRANTED.add(id);
            changed = true;
        }
        // The speed is only touched for a Jetpack that changes it, and put back when that one comes off
        float speed = tier.speed();
        if (speed != JetpackTier.BASE_SPEED) {
            if (abilities.getFlyingSpeed() != speed) {
                abilities.setFlyingSpeed(speed);
                changed = true;
            }
            FAST.add(id);
        } else if (FAST.remove(id)) {
            abilities.setFlyingSpeed(JetpackTier.BASE_SPEED);
            changed = true;
        }
        if (changed) player.onUpdateAbilities();
        Input input = player.getLastClientInput();
        int hop = tier.hopTicks();
        boolean spent = hop > 0 && HOPS.getOrDefault(id, 0) >= hop;
        // A jump in the air starts the flight (a jump from the ground, held on, does too once it is off the ground)
        if (!abilities.flying && !spent && input.jump() && !player.onGround() && !player.isInWater() && !player.isPassenger() && !player.isFallFlying()) {
            abilities.flying = true;
            player.onUpdateAbilities();
        }
        // With hover off (always, for the Iron one), flight lasts only while jump is held: let go and you drop (a jump in the air takes off again)
        boolean hover = tier.canHover() && !jetpack.has(net.nexium.registry.ModComponents.JETPACK_HOVER_OFF);
        if (abilities.flying && (spent || (!hover && !input.jump()))) {
            abilities.flying = false;
            player.onUpdateAbilities();
        }
        if (!abilities.flying) return;
        long cost = input.jump() ? THRUST : HOVER;
        if (ItemEnergy.extract(jetpack, cost, false) < cost) {
            // Out of charge: the flight ends here
            abilities.mayfly = false;
            abilities.flying = false;
            GRANTED.remove(id);
            player.onUpdateAbilities();
            return;
        }
        if (player.level() instanceof ServerLevel level && player.tickCount % 2 == 0) {
            level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.7, player.getZ(), 1, 0.12, 0.0, 0.12, 0.01);
            if (input.jump()) level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 0.6, player.getZ(), 1, 0.12, 0.0, 0.12, 0.01);
        }
        // The Iron Jetpack's hop: this was one more tick of its thrust, and the last one ends the flight (the Jetpack stays ready, so the fall is soft)
        if (hop > 0 && HOPS.merge(id, 1, Integer::sum) >= hop) {
            abilities.flying = false;
            player.onUpdateAbilities();
        }
    }

    /** Switches the worn Jetpack's engine or hover (the keys), with a message saying what it is now. */
    public static void toggle(ServerPlayer player, int which) {
        ItemStack jetpack = worn(player);
        if (jetpack.isEmpty()) return;
        if (which == HOVER_SWITCH && !JetpackItem.tierOf(jetpack).canHover()) {
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.nexium.jetpack.no_hover"));
            return;
        }
        var type = which == ENGINE ? net.nexium.registry.ModComponents.JETPACK_ENGINE_OFF : net.nexium.registry.ModComponents.JETPACK_HOVER_OFF;
        boolean nowOn = jetpack.has(type);
        if (nowOn) jetpack.remove(type);
        else jetpack.set(type, net.minecraft.util.Unit.INSTANCE);
        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                which == ENGINE ? (nowOn ? "message.nexium.jetpack.engine_on" : "message.nexium.jetpack.engine_off")
                        : (nowOn ? "message.nexium.jetpack.hover_on" : "message.nexium.jetpack.hover_off")));
    }

    /** Opens the screen of the Jetpack this player wears, if any (the Open Jetpack key). */
    public static void openWorn(ServerPlayer player) {
        if (ExtraSlots.of(player).wings().getItem() instanceof JetpackItem) {
            JetpackItem.open(player, net.nexium.energy.CellSource.WINGS_SLOT, ExtraSlots.of(player).wings());
        } else if (player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof JetpackItem) {
            JetpackItem.open(player, net.nexium.energy.CellSource.CHEST_SLOT, player.getItemBySlot(EquipmentSlot.CHEST));
        }
    }

    public static boolean isGranted(ServerPlayer player) {
        return GRANTED.contains(player.getUUID());
    }

    private JetpackFlight() {}
}
