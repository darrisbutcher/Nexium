package net.nexium.essentials.backpack;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.AABB;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.essentials.slots.ExtraSlots;

import java.util.UUID;

/**
 * What the worn Backpack's Magnet and Void modules do to the items lying around you, on the server.
 *
 * <p>The <b>Magnet</b> takes dropped items within {@code backpackMagnetRange} blocks (four times a second) and puts them straight into the
 * Backpack's slots, as many as fit, with the same flight to you as a normal pickup. Items that you pick up by walking over them (or that
 * another magnet pulls in) go there too, before the inventory, when the module's filter lets them through. An item the Backpack has no room
 * for is left for the normal pickup, which puts it in the inventory.
 *
 * <p>The <b>Void</b> destroys what is on its list when you would pick it up: by walking over it, or pulled in by a magnet. It never reaches your
 * inventory or the Backpack. Enchanted, renamed and filled items (a shulker box with things in it) are never destroyed, and
 * the Void wins over the Magnet when an item is on both lists.
 *
 * <p>Both leave alone what you threw yourself (so throwing an item away is still a way to get rid of it) and items the game keeps for another
 * player, and wait for an item's pickup delay like the game does. Both work with the Backpack's screen open too, through the screen's slots.
 */
public final class BackpackPickup {
    /** The Magnet looks for items every 4 ticks (0.2 seconds): too quick to notice, and a quarter of the work of looking every tick. */
    public static final int INTERVAL = 4;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            int tick = server.getTickCount();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                // Offset by the entity id, so the players' scans fall on different ticks
                if (Math.floorMod(tick + player.getId(), INTERVAL) == 0) pull(player);
            }
        });
    }

    /** The Magnet's range in blocks, from the config. */
    public static int range() {
        return Math.max(1, NexusConfig.get().backpackMagnetRange);
    }

    /** Whether this player could pick this item up right now as far as the game's own rules go, and has not thrown it away themselves. */
    private static boolean pickable(ServerPlayer player, ItemEntity item) {
        if (!item.isAlive() || item.hasPickUpDelay() || item.getItem().isEmpty()) return false;
        UUID target = ((ItemEntityAccess) item).nexium$target();
        if (target != null && !target.equals(player.getUUID())) return false;
        Entity thrower = item.getOwner();
        return thrower == null || !thrower.getUUID().equals(player.getUUID());
    }

    /** One look around for the Magnet module: every item in range that its filter lets through goes into the Backpack (public for the game tests). */
    public static void pull(ServerPlayer player) {
        if (Backpacks.activeFor(player, BackpackModuleType.MAGNET).isEmpty()) return;
        int range = range();
        double rangeSqr = (double) range * range;
        ServerLevel level = player.level();
        AABB area = player.getBoundingBox().inflate(range);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area, e -> e.isAlive() && !e.hasPickUpDelay())) {
            if (item.distanceToSqr(player) > rangeSqr) continue;
            // An item on the Void's list is for it to destroy when you touch it, not for the Magnet to bring in
            if (voids(player, item)) continue;
            store(player, item);
        }
    }

    /**
     * The game is about to let this player pick up this item: the Void destroys it, or the Magnet puts what fits in the Backpack. Returns
     * whether the game's own pickup is to be skipped (the item is gone). Anything left over after a partial store goes on to the
     * normal pickup, into the inventory.
     */
    public static boolean intercept(ItemEntity item, ServerPlayer player) {
        // Most players wear no Backpack: out at once
        if (!(ExtraSlots.of(player).backpack().getItem() instanceof BackpackItem)) return false;
        return destroy(player, item) || store(player, item);
    }

    /** Whether the worn Backpack's Void module would destroy this item. */
    public static boolean voids(ServerPlayer player, ItemEntity item) {
        ItemStack backpack = Backpacks.activeFor(player, BackpackModuleType.VOID);
        if (backpack.isEmpty() || !pickable(player, item)) return false;
        ItemStack stack = item.getItem();
        return !isProtected(stack) && BackpackModuleItem.lets(BackpackModules.find(backpack, BackpackModuleType.VOID), stack);
    }

    /** Destroys the item if the Void module would. Returns whether it did. */
    public static boolean destroy(ServerPlayer player, ItemEntity item) {
        if (!voids(player, item)) return false;
        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, item.getX(), item.getY() + 0.25, item.getZ(), 8, 0.12, 0.12, 0.12, 0.05);
        level.playSound(null, item.getX(), item.getY(), item.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.15F, 1.8F);
        item.discard();
        return true;
    }

    /**
     * Puts what fits of this item into the worn Backpack if its Magnet module takes it. Returns whether all of it went in (the item is gone);
     * a part that did not fit stays on the item. The item flies to the player as in a normal pickup.
     */
    public static boolean store(ServerPlayer player, ItemEntity item) {
        ItemStack backpack = Backpacks.activeFor(player, BackpackModuleType.MAGNET);
        if (backpack.isEmpty() || !pickable(player, item)) return false;
        ItemStack stack = item.getItem();
        // A Backpack never goes inside a Backpack (the screen refuses it too): it is left for the normal pickup
        if (stack.getItem() instanceof BackpackItem) return false;
        if (!BackpackModuleItem.lets(BackpackModules.find(backpack, BackpackModuleType.MAGNET), stack)) return false;
        NonNullList<ItemStack> slots = Backpacks.read(player, backpack);
        ItemStack left = BackpackContents.insert(slots, stack.copy(), BackpackContents.stackLimit(backpack));
        int moved = stack.getCount() - left.getCount();
        if (moved <= 0) return false;
        Backpacks.write(player, backpack, slots);

        ItemStack taken = stack.copyWithCount(moved);
        player.take(item, moved);
        if (left.isEmpty()) {
            // As the game does: the item is gone, and what was picked up is what advancements and statistics see
            item.setItem(taken);
            item.discard();
        } else {
            item.setItem(left);
        }
        player.awardStat(Stats.ITEM_PICKED_UP.get(taken.getItem()), moved);
        player.onItemPickup(item);
        return left.isEmpty();
    }

    /**
     * An item the Void module never destroys, even when it is on the list: enchanted or renamed, or holding other items (a shulker box
     * or bundle with things in it, a Backpack with things in it). Something you took the trouble to make special is not junk.
     */
    public static boolean isProtected(ItemStack stack) {
        if (stack.has(DataComponents.CUSTOM_NAME)) return true;
        var enchantments = stack.get(DataComponents.ENCHANTMENTS);
        if (enchantments != null && !enchantments.isEmpty()) return true;
        var stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
        if (stored != null && !stored.isEmpty()) return true;
        ItemContainerContents container = stack.get(DataComponents.CONTAINER);
        if (container != null && container != ItemContainerContents.EMPTY && container.nonEmptyItemCopyStream().findAny().isPresent()) return true;
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && !bundle.isEmpty()) return true;
        return stack.has(net.nexium.essentials.registry.ModComponents.BACKPACK_ITEMS);
    }

    private BackpackPickup() {}
}
