package net.nexium.essentials.farm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.nexium.essentials.assembler.Requirement;
import net.nexium.essentials.ironfarm.IronFarmRecipe;
import net.nexium.essentials.librarian.Librarian;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * One line of what a farm costs at the Farm Assembler, as a data pack writes it (see {@link FarmDefinition}): how many, and what counts.
 * Exactly one of these says what counts:
 * <ul>
 *   <li>{@code item}: that item;</li>
 *   <li>{@code tag}: any item in that item tag;</li>
 *   <li>{@code mob}: a spawn egg or a Captured Mob of that entity type;</li>
 *   <li>{@code mob_tag}: the same for any entity type in that entity type tag;</li>
 *   <li>{@code mob_category}: the same for any mob of that category ({@code monster} is the hostile mobs).</li>
 * </ul>
 * A line made of an item or a mob is named after it unless {@code name} says otherwise, and shown as it (a mob as its spawn egg) unless
 * {@code icon} names another item. A line made of a tag, a tag of mobs or a category needs both a {@code name} and an {@code icon}. A made
 * Master Librarian never counts as a mob here: she is not material for another recipe.
 */
public record FarmPart(Optional<Component> name, int count, Optional<Identifier> item, Optional<Identifier> tag, Optional<Identifier> mob,
                       Optional<Identifier> mobTag, Optional<MobCategory> mobCategory, Optional<Identifier> icon) {
    /** The most one line can ask for: what the Assembler counts travels in menu data slots, which are 16 bits. */
    public static final int MAX_COUNT = Short.MAX_VALUE;

    public static final Codec<FarmPart> CODEC = RecordCodecBuilder.<FarmPart>create(i -> i.group(
            ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(FarmPart::name),
            Codec.intRange(1, MAX_COUNT).fieldOf("count").forGetter(FarmPart::count),
            Identifier.CODEC.optionalFieldOf("item").forGetter(FarmPart::item),
            Identifier.CODEC.optionalFieldOf("tag").forGetter(FarmPart::tag),
            Identifier.CODEC.optionalFieldOf("mob").forGetter(FarmPart::mob),
            Identifier.CODEC.optionalFieldOf("mob_tag").forGetter(FarmPart::mobTag),
            MobCategory.CODEC.optionalFieldOf("mob_category").forGetter(FarmPart::mobCategory),
            Identifier.CODEC.optionalFieldOf("icon").forGetter(FarmPart::icon)
    ).apply(i, FarmPart::new)).validate(FarmPart::check);

    private static DataResult<FarmPart> check(FarmPart part) {
        int ways = (part.item.isPresent() ? 1 : 0) + (part.tag.isPresent() ? 1 : 0) + (part.mob.isPresent() ? 1 : 0)
                + (part.mobTag.isPresent() ? 1 : 0) + (part.mobCategory.isPresent() ? 1 : 0);
        if (ways != 1) return DataResult.error(() -> "a part needs exactly one of item, tag, mob, mob_tag and mob_category, not " + ways);
        // An item or a mob names itself and shows itself; a group of them can't
        if (part.item.isEmpty() && part.mob.isEmpty() && (part.name.isEmpty() || part.icon.isEmpty())) {
            return DataResult.error(() -> "a part made of a tag, a mob tag or a mob category needs both a name and an icon");
        }
        return DataResult.success(part);
    }

    /** An item, shown as itself. */
    public static FarmPart ofItem(int count, Item item) {
        return new FarmPart(Optional.empty(), count, Optional.of(BuiltInRegistries.ITEM.getKey(item)), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty());
    }

    /**
     * The line the Assembler shows and checks, or why this game can't make it (an item or a mob it doesn't have: the data pack is for
     * another mod, or has a typo).
     */
    public DataResult<Requirement> requirement() {
        Item shown = null;
        if (icon.isPresent()) {
            Optional<Item> found = BuiltInRegistries.ITEM.getOptional(icon.get());
            if (found.isEmpty()) return DataResult.error(() -> "unknown icon item " + icon.get());
            shown = found.get();
        }
        if (item.isPresent()) {
            Optional<Item> found = BuiltInRegistries.ITEM.getOptional(item.get());
            if (found.isEmpty()) return DataResult.error(() -> "unknown item " + item.get());
            Item counted = found.get();
            // The name from the item's id: its components are not there yet while the data packs load
            return DataResult.success(new Requirement(name.orElseGet(() -> Component.translatable(counted.getDescriptionId())), count,
                    s -> s.is(counted), shown != null ? shown : counted, false));
        }
        if (tag.isPresent()) {
            if (shown == null) return DataResult.error(() -> "a tag needs an icon");
            TagKey<Item> key = TagKey.create(Registries.ITEM, tag.get());
            return DataResult.success(new Requirement(name.orElseThrow(), count, s -> s.is(key), shown, false));
        }
        if (mob.isPresent()) {
            Optional<EntityType<?>> found = BuiltInRegistries.ENTITY_TYPE.getOptional(mob.get());
            if (found.isEmpty()) return DataResult.error(() -> "unknown mob " + mob.get());
            EntityType<?> type = found.get();
            // Which item is its spawn egg is found when it is first shown: an item's components are not there yet while the data packs load
            Item given = shown;
            Supplier<Item> egg = given != null ? () -> given
                    : lazily(() -> SpawnEggItem.byId(type).map(Holder::value).orElse(Items.BARRIER));
            return DataResult.success(new Requirement(name.orElseGet(type::getDescription), count,
                    s -> IronFarmRecipe.mobOf(s) == type && !Librarian.isMade(s), egg, true));
        }
        if (shown == null) return DataResult.error(() -> "a group of mobs needs an icon");
        if (mobTag.isPresent()) {
            TagKey<EntityType<?>> key = TagKey.create(Registries.ENTITY_TYPE, mobTag.get());
            return DataResult.success(new Requirement(name.orElseThrow(), count, s -> {
                EntityType<?> type = IronFarmRecipe.mobOf(s);
                return type != null && type.builtInRegistryHolder().is(key) && !Librarian.isMade(s);
            }, shown, true));
        }
        MobCategory category = mobCategory.orElseThrow();
        return DataResult.success(new Requirement(name.orElseThrow(), count, s -> {
            EntityType<?> type = IronFarmRecipe.mobOf(s);
            return type != null && type.getCategory() == category && !Librarian.isMade(s);
        }, shown, true));
    }

    /** Works it out the first time it is asked for, and not again. */
    private static Supplier<Item> lazily(Supplier<Item> supplier) {
        return new Supplier<>() {
            private volatile @Nullable Item value;

            @Override
            public Item get() {
                Item known = value;
                if (known == null) {
                    known = supplier.get();
                    value = known;
                }
                return known;
            }
        };
    }
}
