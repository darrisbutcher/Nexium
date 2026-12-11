package net.nexium.essentials.farm;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import net.nexium.essentials.ironfarm.IronFarmItem;
import net.nexium.essentials.registry.ModComponents;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/** A farm as an item: says what it makes and how often. */
public class FarmItem extends BlockItem {
    private final FarmKind kind;

    public FarmItem(FarmKind kind, Block block, Properties properties) {
        super(block, properties);
        this.kind = kind;
    }

    /** The data pack farm this is (only a Custom Farm carries one), as long as its data pack is there. */
    private @Nullable FarmDefinition definition(ItemStack stack) {
        Identifier id = kind == FarmKind.CUSTOM ? stack.get(ModComponents.FARM_DEFINITION) : null;
        return id == null ? null : FarmData.farm(id);
    }

    @Override
    public Component getName(ItemStack stack) {
        FarmDefinition definition = definition(stack);
        return definition != null ? definition.displayName(stack.get(ModComponents.FARM_DEFINITION)) : super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        FarmDefinition definition = definition(stack);
        tooltip.accept((definition != null ? definition.makes().copy() : Component.translatable("tooltip.nexium." + kind.lang("makes"))).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.nexium.farm_every", IronFarmItem.time(definition != null ? definition.cycleTicks() : kind.cycleTicks())).withStyle(ChatFormatting.GRAY));
        if (kind.hasInput()) tooltip.accept(Component.translatable("tooltip.nexium." + kind.lang("input")).withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.translatable("tooltip.nexium.farm_hopper").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable("tooltip.nexium.iron_farm_redstone").withStyle(ChatFormatting.DARK_GRAY));
    }
}
