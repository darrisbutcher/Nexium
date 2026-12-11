package net.nexium.gear;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;

/**
 * The Nexium Shield. It has to be a {@link ShieldItem}: the first-person hand only holds a blocking item up in front of the player
 * as a shield when it is one (any other item that blocks is tilted back like a sword), so a plain item with the blocking component is
 * drawn out of view while it is raised.
 */
public class NexiumShieldItem extends ShieldItem {
    public NexiumShieldItem(Properties properties) {
        super(properties);
    }

    /** Vanilla names a banner-dyed shield "<color> Shield" from a lang key the Nexium Shield does not have: it keeps its own name, as any item does. */
    @Override
    public Component getName(ItemStack stack) {
        return stack.getComponents().getOrDefault(DataComponents.ITEM_NAME, CommonComponents.EMPTY);
    }
}
