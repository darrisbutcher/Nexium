package net.nexium.essentials.backpack;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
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
import net.nexium.filter.FilterData;
import net.nexium.filter.FilterHolder;
import net.nexium.filter.FilterMenu;
import net.nexium.registry.ModComponents;
import net.nexium.util.Menus;

import java.util.function.Consumer;

/**
 * A Backpack module. Put it in one of the module slots in the Backpack's screen; the screen also switches it on or off
 * (the switch is the same {@code nexium:module_off} flag the AIOT modules use, kept on the module itself).
 *
 * <p>The Magnet and Void modules have a filter of their own ({@link BackpackModuleType#filtered()}): a list of items and tags, edited in the
 * same screen as a Basic or Advanced Filter, from the Backpack's screen or with the module in hand (right-click). It is kept on the module,
 * so it stays when the module is taken out.
 */
public class BackpackModuleItem extends Item implements FilterHolder {
    private final BackpackModuleType type;

    public BackpackModuleItem(Properties properties, BackpackModuleType type) {
        super(properties);
        this.type = type;
    }

    public BackpackModuleType type() {
        return type;
    }

    /**
     * The filter a module of this type starts with: the Magnet takes everything (a blacklist with nothing listed), the Void destroys nothing
     * (a whitelist with nothing listed).
     */
    public static FilterData defaultFilter(BackpackModuleType type) {
        FilterData empty = FilterData.empty(false);
        return type == BackpackModuleType.MAGNET ? empty.withWhitelist(false) : empty;
    }

    @Override
    public boolean advancedEditor() {
        return true;
    }

    @Override
    public FilterData filterData(ItemStack stack) {
        FilterData set = stack.get(ModComponents.FILTER);
        return set != null ? set : defaultFilter(type);
    }

    /**
     * Whether this module's filter picks the stack out: the Magnet takes what passes the filter, the Void destroys it. A Void with nothing
     * listed destroys nothing, whether it is a whitelist or a blacklist, so a slip of the whitelist button never wipes out everything.
     */
    public static boolean lets(ItemStack module, ItemStack stack) {
        if (!(module.getItem() instanceof BackpackModuleItem item) || !item.type.filtered() || stack.isEmpty()) return false;
        FilterData filter = item.filterData(module);
        if (item.type == BackpackModuleType.VOID && !filter.hasConditions()) return false;
        return filter.matches(ItemVariant.of(stack));
    }

    /** Right-click with a Magnet or Void module in hand: set its filter before it goes in a Backpack. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!type.filtered()) return super.use(level, player, hand);
        if (player instanceof ServerPlayer serverPlayer) {
            ItemStack stack = player.getItemInHand(hand);
            Menus.open(serverPlayer, stack.getHoverName(), new FilterMenu.OpenData(hand.ordinal(), ItemStack.EMPTY),
                    (id, inventory, p) -> new FilterMenu(id, inventory, hand.ordinal()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.nexium." + type.id() + "_module.desc").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.nexium.backpack_module_use").withStyle(ChatFormatting.DARK_GRAY));
        if (type == BackpackModuleType.FEEDING) {
            // What it has been set to, when that is not the default
            if (BackpackFeeding.level(stack) != BackpackFeeding.DEFAULT_LEVEL) {
                tooltip.accept(Component.translatable("tooltip.nexium.feeding_level", BackpackFeeding.level(stack)).withStyle(ChatFormatting.AQUA));
            }
            if (BackpackFeeding.allowsWaste(stack)) {
                tooltip.accept(Component.translatable("tooltip.nexium.feeding_waste").withStyle(ChatFormatting.GOLD));
            }
        }
        if (type.filtered()) appendFilter(stack, tooltip);
        if (stack.has(ModComponents.MODULE_OFF)) {
            tooltip.accept(Component.translatable("tooltip.nexium.module_off").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** What the filter does, then what is on it (the same lines as a Filter's tooltip). */
    private void appendFilter(ItemStack stack, Consumer<Component> tooltip) {
        FilterData filter = filterData(stack);
        boolean listed = filter.hasConditions();
        String mode = !listed ? (filter.whitelist() ? "none" : "open") : filter.whitelist() ? "only" : "except";
        // A Void with nothing listed destroys nothing, in either mode
        if (type == BackpackModuleType.VOID && !listed) mode = "none";
        tooltip.accept(Component.translatable("tooltip.nexium.module_filter." + type.id() + "." + mode)
                .withStyle(type == BackpackModuleType.VOID && listed ? ChatFormatting.RED : ChatFormatting.AQUA));
        if (filter.special() != FilterData.Special.NONE) {
            tooltip.accept(Component.translatable("tooltip.nexium.filter_special." + filter.special().key()).withStyle(ChatFormatting.AQUA));
        }
        for (var tag : filter.tags()) tooltip.accept(Component.literal(" # " + tag).withStyle(ChatFormatting.DARK_AQUA));
        for (ItemStack entry : filter.entries()) {
            if (!entry.isEmpty()) tooltip.accept(Component.literal(" - ").append(entry.getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltip.accept(Component.translatable("tooltip.nexium.module_filter.edit").withStyle(ChatFormatting.DARK_GRAY));
    }
}
