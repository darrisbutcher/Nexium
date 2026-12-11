package net.nexium.lock;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.nexium.registry.ModItems;

/**
 * The Padlock. Sneak + right-click a chest, drawer, terminal, machine or any block with a block entity to put it on: from then on only you and
 * your scoreboard team (and server operators) can use, fill, empty or break that block, and nobody else builds Nexium network blocks, conduits or
 * drawers against it. Sneak + right-click again to take it off. One Padlock is used up for each block and comes back when it is taken off or the
 * block is broken (creative mode neither uses nor gives them). See {@link Locks}.
 */
public class PadlockItem extends Item {
    public PadlockItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        // Only while sneaking: a plain right-click is the block's own (a chest opens)
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level) || !(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        BlockPos pos = context.getClickedPos();
        switch (Locks.toggle(serverPlayer, level, pos)) {
            case LOCKED -> {
                if (!player.hasInfiniteMaterials()) context.getItemInHand().shrink(1);
                tell(serverPlayer, "locked", ChatFormatting.GREEN);
                return InteractionResult.SUCCESS;
            }
            case UNLOCKED -> {
                if (!player.hasInfiniteMaterials()) player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.PADLOCK), false, Prediction.SERVER_ONLY);
                tell(serverPlayer, "unlocked", ChatFormatting.GREEN);
                return InteractionResult.SUCCESS;
            }
            case COVERED -> tell(serverPlayer, "covered", ChatFormatting.GOLD);
            case DENIED -> {
                // (Someone it does not let never gets this far: the click is refused first.)
                var lock = Locks.covering(level, pos);
                if (lock != null) Locks.refuse(serverPlayer, lock, pos);
            }
            case CANNOT -> tell(serverPlayer, "cannot", ChatFormatting.RED);
        }
        return InteractionResult.FAIL;
    }

    private static void tell(ServerPlayer player, String what, ChatFormatting colour) {
        player.sendOverlayMessage(Component.translatable("message.nexium.padlock." + what).withStyle(colour));
    }
}
