package net.nexium.drawer;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.nexium.lock.LockEvents;
import net.nexium.lock.Protection;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Hit testing for drawer fronts, double-click detection and left-click extraction. */
public final class DrawerInteraction {
    private static final int DOUBLE_CLICK_TICKS = 10;
    /**
     * While the attack button is held, the client re-sends the attack every tick, so a
     * single click arrives 2-3 times. Attacks on the same block closer together than this
     * count as the same click.
     */
    private static final int HELD_ATTACK_TICKS = 3;
    private static final Map<UUID, Click> LAST_CLICK = new HashMap<>();
    private static final Map<UUID, Click> LAST_ATTACK = new HashMap<>();

    private record Click(BlockPos pos, long time) {}

    public static void init() {
        // A player who leaves is forgotten, so these maps do not grow with every name that ever joined
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            LAST_CLICK.remove(handler.getPlayer().getUUID());
            LAST_ATTACK.remove(handler.getPlayer().getUUID());
        });
        // Late, after other mods' listeners, so a claim that says no is heard before a drawer gives anything up
        AttackBlockCallback.EVENT.register(LockEvents.LATE, (player, level, hand, pos, direction) -> {
            if (Protection.probing()) return InteractionResult.PASS;
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof FacingDrawerBlock)) return InteractionResult.PASS;
            if (direction != state.getValue(BlockStateProperties.HORIZONTAL_FACING)) return InteractionResult.PASS;
            BlockEntity be = level.getBlockEntity(pos);
            if (!(be instanceof ItemDrawer drawer)) return InteractionResult.PASS;
            if (!level.isClientSide() && isNewAttack(player, pos, level.getGameTime())) {
                int slot = slotFromLook(player, state, pos, drawer.slotCount());
                if (slot >= 0) drawer.extractToPlayer(slot, player, player.isShiftKeyDown());
            }
            return InteractionResult.SUCCESS;
        });
    }

    /** A left click sent by the client for one real mouse press (see {@link DrawerClickPayload}). */
    public static void handleClick(Player player, DrawerClickPayload click) {
        BlockPos pos = click.pos();
        if (!player.isWithinBlockInteractionRange(pos, 1.0)) return;
        BlockState state = player.level().getBlockState(pos);
        if (!(state.getBlock() instanceof FacingDrawerBlock)) return;
        if (!(player.level().getBlockEntity(pos) instanceof ItemDrawer drawer)) return;
        if (click.slot() < 0 || click.slot() >= drawer.slotCount()) return;
        // This stands for the left click on the drawer: a padlock, or a claim, that does not let the player hit it does not let them take from it
        if (!Protection.canAttack(player, player.level(), pos, state.getValue(BlockStateProperties.HORIZONTAL_FACING))) return;
        drawer.extractToPlayer(click.slot(), player, player.isShiftKeyDown());
    }

    /** The drawer slot under the crosshair, or -1 when it isn't an item drawer's front. */
    public static int frontSlot(BlockState state, BlockEntity be, BlockHitResult hit) {
        if (!(state.getBlock() instanceof FacingDrawerBlock) || !(be instanceof ItemDrawer drawer)) return -1;
        return hitSlot(state, hit, drawer.slotCount());
    }

    /** False for the repeats the client sends while the attack button stays held. Records the attack. */
    static boolean isNewAttack(Player player, BlockPos pos, long gameTime) {
        Click last = LAST_ATTACK.put(player.getUUID(), new Click(pos.immutable(), gameTime));
        return last == null || !last.pos.equals(pos) || gameTime - last.time > HELD_ATTACK_TICKS;
    }

    /** True when the same player clicked the same block within half a second. Records the click. */
    public static boolean isDoubleClick(Player player, BlockPos pos, long gameTime) {
        Click last = LAST_CLICK.get(player.getUUID());
        LAST_CLICK.put(player.getUUID(), new Click(pos.immutable(), gameTime));
        return last != null && last.pos.equals(pos) && gameTime - last.time <= DOUBLE_CLICK_TICKS;
    }

    public static int hitSlot(BlockState state, BlockHitResult hit, int slots) {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (hit.getDirection() != facing) return -1;
        Vec3 local = hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getBlockPos()));
        return slotAt(slots, horizontal(facing, local), local.y);
    }

    private static int slotFromLook(Player player, BlockState state, BlockPos pos, int slots) {
        HitResult hit = player.pick(player.blockInteractionRange(), 1.0f, false);
        if (hit instanceof BlockHitResult bhr && bhr.getBlockPos().equals(pos)) {
            return hitSlot(state, bhr, slots);
        }
        return 0;
    }

    /** 0..1 across the drawer front, left to right as the player sees it. */
    public static double horizontal(Direction facing, Vec3 local) {
        Direction right = facing.getCounterClockWise();
        if (right.getStepX() != 0) return right.getStepX() > 0 ? local.x : 1 - local.x;
        return right.getStepZ() > 0 ? local.z : 1 - local.z;
    }

    /**
     * Slot layout (as seen from the front):
     * 1 slot: whole face. 2 slots: top 0, bottom 1. 4 slots: 0 1 / 2 3.
     * 3 slots (compacting): top 0 (largest form), bottom-left 1, bottom-right 2 (smallest).
     */
    public static int slotAt(int slots, double u, double v) {
        boolean top = v >= 0.5;
        boolean right = u >= 0.5;
        return switch (slots) {
            case 2 -> top ? 0 : 1;
            case 3 -> top ? 0 : (right ? 2 : 1);
            case 4 -> (top ? 0 : 2) + (right ? 1 : 0);
            default -> 0;
        };
    }

    /** Gives a stack to the player, dropping whatever does not fit. */
    public static void give(Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) player.drop(stack, false, Prediction.SERVER_ONLY);
    }

    private DrawerInteraction() {}
}
