package net.nexium.temppad;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.nexium.energy.CellHolder;
import net.nexium.energy.CellSource;
import net.nexium.energy.ItemEnergy;

import java.util.function.Consumer;

/**
 * The Temppad: right-click opens its list of saved places, where you save the spot you stand on and open a pair of doorways to
 * one of them; sneak and right-click puts a battery cell in it. The doorways draw NE from the cell for as long as they are open.
 */
public class TemppadItem extends Item implements CellHolder {
    public TemppadItem(Properties properties) {
        super(properties);
    }

    @Override
    public String useKey() {
        return "screen.nexium.cell.temppad";
    }

    /** The cell's charge changes every tick the doorways are open; that is not a new item in hand. */
    @Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
        return false;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        if (player.isShiftKeyDown()) {
            net.nexium.util.Menus.open(sp, player.getItemInHand(hand).getHoverName(), CellSource.of(hand),
                    (id, inv, p) -> new net.nexium.energy.CellMenu(id, inv, CellSource.of(hand)));
        } else {
            Temppads.open(sp, CellSource.of(hand), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.nexium.temppad").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.nexium.temppad_spots", Temppads.spots(stack).size(), Temppads.maxSpots()).withStyle(ChatFormatting.AQUA));
        long capacity = ItemEnergy.capacity(stack);
        java.text.NumberFormat f = java.text.NumberFormat.getIntegerInstance(java.util.Locale.ROOT);
        tooltip.accept(capacity <= 0 ? Component.translatable("tooltip.nexium.tablet_no_cell").withStyle(ChatFormatting.RED)
                : Component.translatable("tooltip.nexium.cell", f.format(ItemEnergy.stored(stack)), f.format(capacity)).withStyle(ChatFormatting.GRAY));
    }
}
