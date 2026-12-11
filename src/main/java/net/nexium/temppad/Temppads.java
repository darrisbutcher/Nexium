package net.nexium.temppad;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.nexium.energy.CellSource;
import net.nexium.energy.ItemEnergy;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.registry.ModComponents;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The server side of the Temppad: its saved places, its screen's buttons, and opening a pair of doorways. */
public final class Temppads {
    /** What the server found out about a place before its screen lists it: a doorway and a player fit there, they do not, its chunk is not loaded, its dimension is gone. */
    public static final int CLEAR = 0, BLOCKED = 1, UNLOADED = 2, GONE = 3;
    /** The name the place remembered for Back carries (the screen shows its own words for it). */
    public static final String BACK_NAME = "Back";

    public static int maxSpots() {
        return Math.max(1, NexusConfig.get().temppadMaxSpots);
    }

    /** NE a tick while the doorways are open. */
    public static long perTick() {
        return Math.max(0, NexusConfig.get().temppadEnergyPerTick);
    }

    /** How many ticks the doorways stay open. */
    public static int gateTicks() {
        return Math.max(1, NexusConfig.get().temppadGateSeconds) * 20;
    }

    /** The places saved on this Temppad. */
    public static List<Spot> spots(ItemStack stack) {
        return stack.getOrDefault(ModComponents.TEMPPAD_SPOTS, List.of());
    }

    /** Where the owner stood before the last doorway they went through, or null if this Temppad has not seen one. */
    public static Spot back(ItemStack stack) {
        return stack.get(ModComponents.TEMPPAD_BACK);
    }

    /** The Temppad in this hand (the real stack), or empty. */
    private static ItemStack temppad(ServerPlayer player, int source) {
        if (source != CellSource.MAIN_HAND && source != CellSource.OFF_HAND) return ItemStack.EMPTY;
        ItemStack stack = CellSource.find(player, source);
        return stack.getItem() instanceof TemppadItem ? stack : ItemStack.EMPTY;
    }

    /** Sends the Temppad's screen (open it, or refresh the one that is open). */
    public static void open(ServerPlayer player, int source, boolean open) {
        ItemStack stack = temppad(player, source);
        if (stack.isEmpty()) return;
        List<TemppadOpenPayload.Place> places = new ArrayList<>();
        for (Spot spot : spots(stack)) places.add(new TemppadOpenPayload.Place(spot, reach(player, spot)));
        Spot back = back(stack);
        ServerPlayNetworking.send(player, new TemppadOpenPayload(open, source, List.copyOf(places),
                Optional.ofNullable(back).map(spot -> new TemppadOpenPayload.Place(spot, reach(player, spot))), maxSpots(), ItemEnergy.stored(stack),
                ItemEnergy.capacity(stack), !ItemEnergy.cell(stack).isEmpty(), perTick(), gateTicks()));
    }

    /** Whether a doorway and a player fit at this place now, as far as can be told without loading anything (see {@link #CLEAR}). */
    public static int reach(ServerPlayer player, Spot spot) {
        MinecraftServer server = player.level().getServer();
        ServerLevel there = server == null ? null : server.getLevel(spot.dimension());
        if (there == null) return GONE;
        if (!there.hasChunkAt(BlockPos.containing(spot.x(), spot.y(), spot.z()))) return UNLOADED;
        return TemppadGates.roomAt(player, there, spot) ? CLEAR : BLOCKED;
    }

    /** A button in the screen. */
    public static void handle(ServerPlayer player, TemppadActionPayload payload) {
        ItemStack stack = temppad(player, payload.source());
        if (stack.isEmpty()) return;
        List<Spot> spots = new ArrayList<>(spots(stack));
        switch (payload.action()) {
            case TemppadActionPayload.SAVE -> {
                if (spots.size() >= maxSpots()) {
                    player.sendOverlayMessage(Component.translatable("message.nexium.temppad.full", maxSpots()).withStyle(ChatFormatting.RED));
                    return;
                }
                String name = payload.name().trim();
                if (name.isEmpty()) name = Component.translatable("screen.nexium.temppad.default_name", spots.size() + 1).getString();
                spots.add(new Spot(name, player.level().dimension(), player.getX(), player.getY(), player.getZ(), player.getYRot()));
                stack.set(ModComponents.TEMPPAD_SPOTS, List.copyOf(spots));
                player.sendOverlayMessage(Component.translatable("message.nexium.temppad.saved", name).withStyle(ChatFormatting.GREEN));
                open(player, payload.source(), false);
            }
            case TemppadActionPayload.DELETE -> {
                if (payload.index() < 0 || payload.index() >= spots.size()) return;
                spots.remove(payload.index());
                if (spots.isEmpty()) stack.remove(ModComponents.TEMPPAD_SPOTS);
                else stack.set(ModComponents.TEMPPAD_SPOTS, List.copyOf(spots));
                open(player, payload.source(), false);
            }
            case TemppadActionPayload.OPEN -> {
                if (payload.index() < 0 || payload.index() >= spots.size()) return;
                openGates(player, payload.source(), stack, spots.get(payload.index()));
            }
            case TemppadActionPayload.BACK -> {
                Spot back = back(stack);
                if (back != null) openGates(player, payload.source(), stack, back);
            }
            default -> {}
        }
    }

    /** Opens a doorway in front of the player and another at the spot, if the cell can pay for it. */
    private static void openGates(ServerPlayer player, int source, ItemStack stack, Spot spot) {
        MinecraftServer server = player.level().getServer();
        ServerLevel there = server == null ? null : server.getLevel(spot.dimension());
        if (there == null) {
            player.sendOverlayMessage(Component.translatable("message.nexium.temppad.no_world").withStyle(ChatFormatting.RED));
            return;
        }
        if (ItemEnergy.cell(stack).isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.nexium.temppad.no_cell").withStyle(ChatFormatting.RED));
            return;
        }
        if (ItemEnergy.stored(stack) < perTick()) {
            player.sendOverlayMessage(Component.translatable("message.nexium.temppad.no_charge", perTick()).withStyle(ChatFormatting.RED));
            return;
        }
        int slot = source == CellSource.OFF_HAND ? Inventory.SLOT_OFFHAND : player.getInventory().getSelectedSlot();
        TemppadGates.open(player, slot, there, spot);
    }

    /** Pays one tick of the doorways from the owner's Temppad (the slot it was opened from first, then any other). False if it cannot. */
    static boolean pay(ServerPlayer owner, int slot) {
        long cost = perTick();
        if (cost <= 0) return true;
        ItemStack first = owner.getInventory().getItem(slot);
        if (first.getItem() instanceof TemppadItem && ItemEnergy.extract(first, cost, true) >= cost) {
            ItemEnergy.extract(first, cost, false);
            return true;
        }
        for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
            ItemStack s = owner.getInventory().getItem(i);
            if (s.getItem() instanceof TemppadItem && ItemEnergy.extract(s, cost, true) >= cost) {
                ItemEnergy.extract(s, cost, false);
                return true;
            }
        }
        return false;
    }

    /** Remembers where the owner stands, just before they go through a doorway: the Temppad's Back entry leads there. */
    static void rememberDeparture(ServerPlayer owner, int slot) {
        ItemStack pad = owner.getInventory().getItem(slot);
        if (!(pad.getItem() instanceof TemppadItem)) {
            pad = ItemStack.EMPTY;
            for (int i = 0; i < owner.getInventory().getContainerSize() && pad.isEmpty(); i++) {
                if (owner.getInventory().getItem(i).getItem() instanceof TemppadItem) pad = owner.getInventory().getItem(i);
            }
        }
        if (pad.isEmpty()) return;
        pad.set(ModComponents.TEMPPAD_BACK, new Spot(BACK_NAME, owner.level().dimension(), owner.getX(), owner.getY(), owner.getZ(), owner.getYRot()));
    }

    /** The side of the world a yaw faces, snapped to the four horizontal directions. */
    static Direction facing(float yaw) {
        return Direction.fromYRot(yaw);
    }

    private Temppads() {}
}
