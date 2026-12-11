package net.nexium.essentials.assembler;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.nexium.essentials.farm.FarmData;
import net.nexium.essentials.farm.FarmDefinition;
import net.nexium.essentials.farm.FarmKind;
import net.nexium.essentials.registry.ModComponents;
import net.nexium.essentials.registry.ModItems;

import java.util.List;

/**
 * A farm a data pack added (see {@link FarmDefinition}): what it costs and what it is called are read from the data each time, so the
 * target is always as current as the last reload. It makes the Custom Farm carrying the farm's name.
 */
public record DataFarmTarget(Identifier farm) implements Buildable {
    @Override
    public String id() {
        return farm.toString();
    }

    @Override
    public List<Requirement> requirements() {
        return FarmData.requirements(farm);
    }

    @Override
    public ItemStack icon() {
        ItemStack stack = new ItemStack(ModItems.FARMS.get(FarmKind.CUSTOM));
        stack.set(ModComponents.FARM_DEFINITION, farm);
        return stack;
    }

    @Override
    public Component displayName() {
        FarmDefinition definition = FarmData.farm(farm);
        return definition != null ? definition.displayName(farm) : Component.literal(farm.toString());
    }

    @Override
    public Component shortName() {
        return displayName();
    }

    @Override
    public Component makes() {
        FarmDefinition definition = FarmData.farm(farm);
        return definition != null ? definition.makes() : Component.empty();
    }

    @Override
    public ItemStack build(ServerLevel level) {
        // A farm whose data pack has gone since it was picked can't be made
        return FarmData.farm(farm) == null ? ItemStack.EMPTY : icon();
    }
}
