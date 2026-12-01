package net.nexium.autocraft;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.nexium.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.nexium.registry.ModComponents;

import java.util.function.Consumer;

/** An encoded pattern: it carries a {@link Pattern} and lists it in its tooltip. */
public class PatternItem extends Item {
    public PatternItem(Properties properties) {
        super(properties);
    }

    public static boolean isEncoded(ItemStack stack) {
        return stack.getItem() instanceof PatternItem && stack.get(ModComponents.PATTERN) != null;
    }

    /** Shift + right-click in the air: an encoded pattern is wiped back to a Blank Pattern. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return clear(level, player, hand) ? InteractionResult.SUCCESS : super.use(level, player, hand);
    }

    /** The same on a block (sneaking skips the block's own use, so this is the item's turn). */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        return clear(context.getLevel(), context.getPlayer(), context.getHand()) ? InteractionResult.SUCCESS : super.useOn(context);
    }

    private static boolean clear(Level level, Player player, InteractionHand hand) {
        if (player == null || !player.isShiftKeyDown() || !isEncoded(player.getItemInHand(hand))) return false;
        if (!level.isClientSide()) {
            player.setItemInHand(hand, new ItemStack(ModItems.BLANK_PATTERN));
            player.sendOverlayMessage(Component.translatable("message.nexium.pattern.cleared"));
        }
        return true;
    }

    /** What the pattern needs of specific items (the inputs that stand for a tag are listed apart). */
    private static java.util.Map<net.fabricmc.fabric.api.transfer.v1.item.ItemVariant, Long> untaggedNeeds(Pattern pattern) {
        java.util.Map<net.fabricmc.fabric.api.transfer.v1.item.ItemVariant, Long> out = new java.util.LinkedHashMap<>();
        for (int n = 0; n < pattern.inputs().size(); n++) {
            ItemStack stack = pattern.inputs().get(n);
            if (!stack.isEmpty() && pattern.tags().get(n).isEmpty()) out.merge(net.fabricmc.fabric.api.transfer.v1.item.ItemVariant.of(stack), (long) stack.getCount(), Long::sum);
        }
        return out;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        Pattern pattern = stack.get(ModComponents.PATTERN);
        if (pattern == null) {
            tooltip.accept(Component.translatable("tooltip.nexium.pattern.empty").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        tooltip.accept(Component.translatable(pattern.processing() ? "tooltip.nexium.pattern.processing" : "tooltip.nexium.pattern.crafting")
                .withStyle(ChatFormatting.AQUA));
        for (int n = 0; n < pattern.inputs().size(); n++) {
            if (pattern.tags().get(n).isEmpty() || pattern.inputs().get(n).isEmpty()) continue;
            tooltip.accept(Component.translatable("tooltip.nexium.pattern.any", pattern.inputs().get(n).getCount(), "#" + pattern.tags().get(n)).withStyle(ChatFormatting.YELLOW));
        }
        for (var entry : untaggedNeeds(pattern).entrySet()) {
            tooltip.accept(Component.literal(entry.getValue() + " x ").append(entry.getKey().toStack().getHoverName()).withStyle(ChatFormatting.GRAY));
        }
        tooltip.accept(Component.translatable("tooltip.nexium.pattern.makes").withStyle(ChatFormatting.DARK_GRAY));
        for (var entry : pattern.yields().entrySet()) {
            tooltip.accept(Component.literal(entry.getValue() + " x ").append(entry.getKey().toStack().getHoverName()).withStyle(ChatFormatting.GREEN));
        }
        tooltip.accept(Component.translatable("tooltip.nexium.pattern.clear").withStyle(ChatFormatting.DARK_GRAY));
    }
}
