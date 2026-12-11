package net.nexium.lock;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.nexium.Nexium;
import net.nexium.lock.LockRegistry.Lock;
import net.nexium.registry.ModItems;

/**
 * Padlocks and the order of Nexium's click handlers among other mods'.
 *
 * <p>The padlock checks run in the {@link #EARLY} phase of the click, hit and break events, ahead of everything else: a padlocked block is
 * not used, hit, built against or broken by anyone it does not let. What Nexium itself does on a click (harvesting a crop, taking from a drawer,
 * picking up a mob) runs in the {@link #LATE} phase, after the listeners of other mods that guard blocks, so that a claim that says no is heard
 * first. (Events run listeners in registration order within a phase, so without this it would depend on which mod loaded first.)
 */
public final class LockEvents {
    public static final Identifier EARLY = Nexium.id("early");
    public static final Identifier LATE = Nexium.id("late");

    private LockEvents() {}

    public static void init() {
        UseBlockCallback.EVENT.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);
        UseBlockCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, LATE);
        AttackBlockCallback.EVENT.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);
        AttackBlockCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, LATE);
        UseEntityCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, LATE);
        PlayerBlockBreakEvents.BEFORE.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);

        UseBlockCallback.EVENT.register(EARLY, LockEvents::onUse);
        AttackBlockCallback.EVENT.register(EARLY, LockEvents::onAttack);
        PlayerBlockBreakEvents.BEFORE.register(EARLY, (level, player, pos, state, blockEntity) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer) || Locks.none(level)) return true;
            Lock lock = Locks.covering(level, pos);
            if (lock == null || Locks.allows(player, lock)) return true;
            Locks.refuse(serverPlayer, lock, pos);
            return false;
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            // The padlock goes with the block, and comes back as an item
            if (!(level instanceof ServerLevel server) || Locks.none(level)) return;
            if (Locks.broken(server, pos, state) && !player.hasInfiniteMaterials()) Block.popResource(server, pos, new ItemStack(ModItems.PADLOCK));
        });
    }

    private static InteractionResult onUse(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer) || player.isSpectator() || Locks.none(level)) return InteractionResult.PASS;
        BlockPos pos = hit.getBlockPos();
        Lock lock = Locks.covering(level, pos);
        if (lock != null && !Locks.allows(player, lock)) {
            Locks.refuse(serverPlayer, lock, pos);
            return InteractionResult.FAIL;
        }
        // A block that reaches into what it touches does not go against someone else's padlocked block or network
        ItemStack stack = player.getItemInHand(hand);
        Block block = Locks.placing(stack);
        if (block != null) {
            BlockPos place = new BlockPlaceContext(player, hand, stack, hit).getClickedPos();
            Lock blocking = Locks.blockedBy(player, level, place, block);
            if (blocking != null) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.nexium.padlock.network", blocking.ownerName()).withStyle(ChatFormatting.RED));
                level.playSound(null, place, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.6F, 1.0F);
                return InteractionResult.FAIL;
            }
            // A padlock left where something stood that is gone goes now, so it does not catch the block placed there
            Locks.forgetStale(level, place);
        }
        return InteractionResult.PASS;
    }

    private static InteractionResult onAttack(Player player, Level level, InteractionHand hand, BlockPos pos, Direction direction) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer) || Locks.none(level)) return InteractionResult.PASS;
        Lock lock = Locks.covering(level, pos);
        if (lock == null || Locks.allows(player, lock)) return InteractionResult.PASS;
        Locks.refuse(serverPlayer, lock, pos);
        return InteractionResult.FAIL;
    }
}
