package net.nexium.gear;

import net.minecraft.core.HolderLookup;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.List;
import java.util.Optional;

/**
 * The rest of the Nexium gear: a shield, a bow, a crossbow, a trident, a mace, shears, and horse and nautilus armor.
 * <p>
 * Like the Nexium tools they are the vanilla item one tier up: {@link NexiumMaterials#TOOL}'s 2,500 uses and enchantability 18,
 * repaired with Nexium ingots, and they survive fire and lava. Made at a smithing table from the vanilla item (the armor from
 * the netherite piece) and a Nexium ingot, template slot empty. Each also gets one edge over its vanilla self, kept to numbers
 * that are easy to say: arrows leave a Nexium bow or crossbow a quarter faster (so they hit a quarter harder and fly flatter), the
 * bow draws in 15 ticks instead of 20, the shield is disabled for half as long by an axe, the trident hits one harder (in the hand and thrown), and
 * the mace's smash adds a quarter more.
 */
public final class NexiumGear {
    /** Arrows leave a Nexium bow or crossbow this many times as fast, so their damage and range grow the same. */
    public static final float ARROW_SPEED = 1.25F;
    /** The Nexium bow draws this many times as fast: it reaches full power after 15 ticks, not 20. */
    public static final float BOW_DRAW_SPEED = 4.0F / 3.0F;
    /** The Nexium mace's smash attack adds this many times what a vanilla mace's does. */
    public static final float SMASH_BONUS = 1.25F;
    /** What an axe's hit disables the Nexium shield for, as a share of what it disables a vanilla shield for. */
    public static final float SHIELD_DISABLE_SCALE = 0.5F;
    /** Melee attack damage added by the Nexium trident and mace (vanilla: 8 and 5), shown in the tooltip as 1 more. */
    public static final double TRIDENT_DAMAGE = 9.0, MACE_DAMAGE = 6.0;
    /** A thrown Nexium trident hits for this much more than a thrown vanilla one's 8. */
    public static final float THROWN_TRIDENT_BONUS = 1.0F;

    /** A dispenser shears with the Nexium Shears as it does with the vanilla ones (sheep, mooshrooms, snow golems, beehives). */
    public static void init() {
        net.minecraft.world.level.block.DispenserBlock.registerBehavior(net.nexium.registry.ModItems.NEXIUM_SHEARS,
                net.minecraft.world.level.block.DispenserBlock.DISPENSER_REGISTRY.get(net.minecraft.world.item.Items.SHEARS));
    }

    /** What the Nexium tools' wear, enchantability, repair and fire-proofing give to the gear that isn't a tool in the vanilla sense. */
    public static Item.Properties properties(Item.Properties base) {
        return base.durability(NexiumMaterials.TOOL.durability()).repairable(NexiumMaterials.TOOL_MATERIALS)
                .enchantable(NexiumMaterials.TOOL.enchantmentValue()).fireResistant();
    }

    /** A vanilla shield blocks what comes within 90 degrees of where it faces; the Nexium one does too but is disabled for less. */
    public static BlocksAttacks shieldBlocking(HolderLookup.Provider lookup) {
        return new BlocksAttacks(0.25F, SHIELD_DISABLE_SCALE, List.of(new BlocksAttacks.DamageReduction(90.0F, Optional.empty(), 0.0F, 1.0F)),
                new BlocksAttacks.ItemDamageFunction(3.0F, 1.0F, 1.0F), Optional.of(lookup.getOrThrow(DamageTypeTags.BYPASSES_SHIELD)),
                Optional.of(SoundEvents.SHIELD_BLOCK), Optional.of(SoundEvents.SHIELD_BREAK));
    }

    /** A trident's melee attributes with one more attack damage than the vanilla trident's (9 against 8, plus the hand's 1). */
    public static ItemAttributeModifiers tridentAttributes() {
        return melee(TRIDENT_DAMAGE, -2.9F);
    }

    /** A mace's melee attributes with one more attack damage than the vanilla mace's (6 against 5, plus the hand's 1). */
    public static ItemAttributeModifiers maceAttributes() {
        return melee(MACE_DAMAGE, -3.4F);
    }

    /** The speed is a float, as in vanilla (-2.9F is -2.9000000953674316 as a double), so the Nexium item swings exactly as fast as the vanilla one. */
    private static ItemAttributeModifiers melee(double damage, float speed) {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, speed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
    }

    private NexiumGear() {}
}
