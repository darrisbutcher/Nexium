package net.nexium.lock;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Asking the mods that guard blocks (claims, protected regions) before Nexium does something to a block for a player on its own: builds,
 * harvests, takes items from a drawer. Those mods listen to Fabric's events for clicks and breaks, so a feature that changes blocks without
 * a click of its own has to ask the same events, as a player's click or break would, and do nothing if one says no. The padlocks are among
 * the listeners ({@link LockEvents}), so asking covers them too.
 *
 * <p>Nexium's own listeners for what players click ({@link LockEvents#LATE}) stand aside while {@link #probing()}, so asking never makes
 * them do their work.
 */
public final class Protection {
    private static boolean probing;

    private Protection() {}

    /** True while one of these questions is being put to the events: Nexium's own click handlers do nothing then. */
    public static boolean probing() {
        return probing;
    }

    /** Whether {@code player} may break the block at {@code pos}: no listener of the break event says no. */
    public static boolean canBreak(Player player, Level level, BlockPos pos) {
        if (level.isClientSide() || !(player instanceof ServerPlayer)) return true;
        BlockState state = level.getBlockState(pos);
        return PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, state, level.getBlockEntity(pos));
    }

    /**
     * Whether {@code player} may put {@code block} at {@code pos}: it does not go against a padlock that is not theirs, and no listener of the click
     * event, asked as for a click on that spot, says anything but pass.
     */
    public static boolean canPlace(Player player, Level level, BlockPos pos, Block block) {
        if (level.isClientSide() || !(player instanceof ServerPlayer)) return true;
        // A padlock left where something stood that is gone goes now, so it does not catch what is built there
        Locks.forgetStale(level, pos);
        if (Locks.blockedBy(player, level, pos, block) != null) return false;
        return canClick(player, level, pos);
    }

    /** Whether {@code player} may click the block at {@code pos}: use it, open it, put something against it. */
    public static boolean canClick(Player player, Level level, BlockPos pos) {
        if (level.isClientSide() || !(player instanceof ServerPlayer)) return true;
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        boolean was = probing;
        probing = true;
        try {
            return UseBlockCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, hit) == InteractionResult.PASS;
        } finally {
            probing = was;
        }
    }

    /** Whether {@code player} may hit the block at {@code pos} from {@code face}: the left click a drawer takes items with. */
    public static boolean canAttack(Player player, Level level, BlockPos pos, Direction face) {
        if (level.isClientSide() || !(player instanceof ServerPlayer)) return true;
        boolean was = probing;
        probing = true;
        try {
            return AttackBlockCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, pos, face) == InteractionResult.PASS;
        } finally {
            probing = was;
        }
    }
}
