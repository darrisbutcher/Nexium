package net.nexium.filter;

import net.minecraft.world.item.ItemStack;

/**
 * An item with a filter on it that the filter editor ({@link FilterMenu}) can edit: the Basic and Advanced Filters, and the Backpack modules that
 * have a filter of their own. The filter is saved in the stack's {@code nexium:filter} component.
 */
public interface FilterHolder {
    /** Whether the editor shows the Advanced Filter's Match and Tags buttons (otherwise the whitelist and exact-match buttons). */
    boolean advancedEditor();

    /** The filter this stack holds: what it was set to, or this item's own starting filter. */
    FilterData filterData(ItemStack stack);
}
