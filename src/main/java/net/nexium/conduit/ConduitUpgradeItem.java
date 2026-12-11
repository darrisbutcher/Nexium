package net.nexium.conduit;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * The Advanced Conduit Upgrade: right-click a conduit to make it Tier 2 (items, fluids and energy all move faster). The Nexium
 * Conduit Upgrade does the same one step further, from Tier 2 to Tier 3.
 */
public class ConduitUpgradeItem extends Item {
    private final int tier;

    public ConduitUpgradeItem(Properties properties) {
        this(properties, 2);
    }

    public ConduitUpgradeItem(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
    }

    /** The tier this upgrade makes a conduit: 2 (Advanced) or 3 (Nexium). */
    public int tier() { return tier; }

    /** Raises every type the conduit has at Tier 1 to Tier 2. Returns whether anything changed. */
    public static boolean upgrade(ConduitBundleBlockEntity be) {
        return upgrade(be, 2);
    }

    /** Raises every type the conduit has one step, to {@code tier} (Tier 1 to 2, or Tier 2 to 3). Returns whether anything changed. */
    public static boolean upgrade(ConduitBundleBlockEntity be, int tier) {
        boolean changed = false;
        for (ConduitType t : ConduitType.VALUES) {
            if (!be.has(t) || be.tier(t) != tier - 1) continue;
            be.addConduit(t, tier);
            changed = true;
        }
        return changed;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level.getBlockEntity(context.getClickedPos()) instanceof ConduitBundleBlockEntity be)) return InteractionResult.PASS;
        if (be.typeMask() != 0 && !canRaise(be)) {
            // A Nexium upgrade works on Tier 2 only: tell the player to take the step before
            if (tier >= 3 && !level.isClientSide() && context.getPlayer() instanceof net.minecraft.server.level.ServerPlayer player && lacksStep(be)) {
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.nexium.conduit.needs_advanced")
                        .withStyle(net.minecraft.ChatFormatting.RED));
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            upgrade(be, tier);
            Player player = context.getPlayer();
            ItemStack stack = context.getItemInHand();
            if (player == null || !player.getAbilities().instabuild) stack.shrink(1);
            level.playSound(null, context.getClickedPos(), SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1f, 1.4f);
        }
        return InteractionResult.SUCCESS;
    }

    /** Whether some type on the conduit is at the tier just below this upgrade's. */
    private boolean canRaise(ConduitBundleBlockEntity be) {
        for (ConduitType t : ConduitType.VALUES) if (be.has(t) && be.tier(t) == tier - 1) return true;
        return false;
    }

    /** Whether some type on the conduit is still below the step this upgrade needs. */
    private boolean lacksStep(ConduitBundleBlockEntity be) {
        for (ConduitType t : ConduitType.VALUES) if (be.has(t) && be.tier(t) < tier - 1) return true;
        return false;
    }
}
