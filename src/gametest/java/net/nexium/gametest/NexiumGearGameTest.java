package net.nexium.gametest;

import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.nautilus.Nautilus;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.nexium.gear.NexiumGear;
import net.nexium.gear.NexiumMaterials;
import net.nexium.registry.ModItems;

/**
 * The rest of the Nexium gear: the shield, bow, crossbow, trident, mace, shears and the horse and nautilus armor. Their wear and
 * repair, the smithing upgrades, each one's edge over the vanilla item, and that the Nexium Shears pass for shears everywhere
 * vanilla asks (a sheep, a loot table, a dispenser).
 */
public class NexiumGearGameTest {
    private static final List<Item> WEARING = List.of(ModItems.NEXIUM_SHIELD, ModItems.NEXIUM_BOW, ModItems.NEXIUM_CROSSBOW,
            ModItems.NEXIUM_TRIDENT, ModItems.NEXIUM_MACE, ModItems.NEXIUM_SHEARS);

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        BlockPos stand = h.absolutePos(new BlockPos(5, 1, 5));
        player.snapTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0.0F, 0.0F);
        return player;
    }

    private static Holder<Enchantment> enchantment(GameTestHelper h, ResourceKey<Enchantment> key) {
        return h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    private static ItemStack smith(GameTestHelper h, ItemStack base) {
        SmithingRecipeInput input = new SmithingRecipeInput(ItemStack.EMPTY, base, new ItemStack(ModItems.NEXIUM_INGOT)); // no template: that slot stays empty
        return h.getLevel().recipeAccess().getRecipeFor(RecipeType.SMITHING, input, h.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    private static double attribute(ItemStack stack, Holder<Attribute> attribute, EquipmentSlot slot) {
        double base = Player.createAttributes().build().getBaseValue(attribute);
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).compute(attribute, base, slot) - base;
    }

    // ---------------------------------------------------------------- what they are

    /** The Nexium tools' wear: 2,500 uses, enchantability 18, repaired with Nexium ingots, and proof against fire and lava. */
    @GameTest
    public void theGearWearsLikeTheNexiumTools(GameTestHelper h) {
        for (Item item : WEARING) {
            ItemStack stack = new ItemStack(item);
            h.assertTrue(stack.getMaxDamage() == NexiumMaterials.TOOL.durability() && stack.getMaxDamage() == 2500, item + " lasts 2,500 uses, got " + stack.getMaxDamage());
            h.assertTrue(stack.get(DataComponents.ENCHANTABLE) != null && stack.get(DataComponents.ENCHANTABLE).value() == 18, item + " has enchantability 18");
            h.assertTrue(stack.isValidRepairItem(new ItemStack(ModItems.NEXIUM_INGOT)), item + " is repaired with a Nexium ingot");
            h.assertFalse(stack.isValidRepairItem(new ItemStack(Items.NETHERITE_INGOT)), item + " is not repaired with a netherite ingot");
            h.assertTrue(stack.has(DataComponents.DAMAGE_RESISTANT), item + " survives fire and lava");
        }
        for (Item item : List.of(ModItems.NEXIUM_HORSE_ARMOR, ModItems.NEXIUM_NAUTILUS_ARMOR)) {
            h.assertTrue(new ItemStack(item).has(DataComponents.DAMAGE_RESISTANT), item + " survives fire and lava");
        }
        h.succeed();
    }

    /** The vanilla item and a Nexium ingot, template slot empty, make the Nexium one; its enchantments stay. */
    @GameTest
    public void smithingTurnsTheVanillaItemIntoTheNexiumOne(GameTestHelper h) {
        Map<Item, Item> upgrades = Map.of(Items.SHIELD, ModItems.NEXIUM_SHIELD, Items.BOW, ModItems.NEXIUM_BOW, Items.CROSSBOW, ModItems.NEXIUM_CROSSBOW,
                Items.TRIDENT, ModItems.NEXIUM_TRIDENT, Items.MACE, ModItems.NEXIUM_MACE, Items.SHEARS, ModItems.NEXIUM_SHEARS,
                Items.NETHERITE_HORSE_ARMOR, ModItems.NEXIUM_HORSE_ARMOR, Items.NETHERITE_NAUTILUS_ARMOR, ModItems.NEXIUM_NAUTILUS_ARMOR);
        for (var e : upgrades.entrySet()) {
            ItemStack base = new ItemStack(e.getKey());
            if (base.isEnchantable()) base.enchant(enchantment(h, Enchantments.UNBREAKING), 3);
            ItemStack result = smith(h, base);
            h.assertTrue(result.is(e.getValue()), e.getKey() + " + Nexium ingot = " + e.getValue() + ", got " + result);
            if (base.isEnchanted()) h.assertTrue(result.getEnchantments().getLevel(enchantment(h, Enchantments.UNBREAKING)) == 3, "enchantments stay on " + result);
        }
        // The armor comes from the netherite piece, not an iron one
        h.assertTrue(smith(h, new ItemStack(Items.IRON_HORSE_ARMOR)).isEmpty(), "iron horse armor does not become Nexium");
        h.assertTrue(smith(h, new ItemStack(Items.DIAMOND_HORSE_ARMOR)).isEmpty(), "nor does diamond");
        h.succeed();
    }

    /** What each can be enchanted with, as its vanilla self can. */
    @GameTest
    public void theEnchantmentsOfTheVanillaItemsApply(GameTestHelper h) {
        Map<Item, List<ResourceKey<Enchantment>>> wanted = Map.of(
                ModItems.NEXIUM_SHIELD, List.of(Enchantments.UNBREAKING, Enchantments.MENDING),
                ModItems.NEXIUM_BOW, List.of(Enchantments.POWER, Enchantments.PUNCH, Enchantments.FLAME, Enchantments.INFINITY, Enchantments.UNBREAKING, Enchantments.MENDING),
                ModItems.NEXIUM_CROSSBOW, List.of(Enchantments.QUICK_CHARGE, Enchantments.MULTISHOT, Enchantments.PIERCING, Enchantments.UNBREAKING, Enchantments.MENDING),
                ModItems.NEXIUM_TRIDENT, List.of(Enchantments.LOYALTY, Enchantments.RIPTIDE, Enchantments.CHANNELING, Enchantments.IMPALING, Enchantments.UNBREAKING, Enchantments.MENDING),
                ModItems.NEXIUM_MACE, List.of(Enchantments.DENSITY, Enchantments.BREACH, Enchantments.WIND_BURST, Enchantments.FIRE_ASPECT, Enchantments.UNBREAKING, Enchantments.MENDING),
                ModItems.NEXIUM_SHEARS, List.of(Enchantments.EFFICIENCY, Enchantments.UNBREAKING, Enchantments.MENDING));
        for (var e : wanted.entrySet()) {
            ItemStack stack = new ItemStack(e.getKey());
            for (ResourceKey<Enchantment> key : e.getValue()) {
                h.assertTrue(enchantment(h, key).value().canEnchant(stack), e.getKey() + " takes " + key.identifier());
            }
        }
        h.assertFalse(enchantment(h, Enchantments.POWER).value().canEnchant(new ItemStack(ModItems.NEXIUM_CROSSBOW)), "Power is for bows");
        h.assertFalse(enchantment(h, Enchantments.QUICK_CHARGE).value().canEnchant(new ItemStack(ModItems.NEXIUM_BOW)), "Quick Charge is for crossbows");
        h.assertFalse(enchantment(h, Enchantments.SHARPNESS).value().canEnchant(new ItemStack(ModItems.NEXIUM_MACE)), "a mace takes no Sharpness, as in vanilla");
        h.succeed();
    }

    // ---------------------------------------------------------------- each one's edge

    /** The shield is disabled for half as long as a vanilla shield, and is worn in the off hand. */
    @GameTest
    public void theShieldIsDisabledForLess(GameTestHelper h) {
        BlocksAttacks vanilla = new ItemStack(Items.SHIELD).get(DataComponents.BLOCKS_ATTACKS);
        BlocksAttacks nexium = new ItemStack(ModItems.NEXIUM_SHIELD).get(DataComponents.BLOCKS_ATTACKS);
        h.assertTrue(vanilla != null && nexium != null, "both are shields that block attacks");
        h.assertTrue(vanilla.disableCooldownScale() == 1.0F, "a vanilla shield is disabled for the axe's full time");
        h.assertTrue(nexium.disableCooldownScale() == NexiumGear.SHIELD_DISABLE_SCALE && nexium.disableCooldownScale() == 0.5F, "the Nexium one for half of it");
        h.assertTrue(nexium.blockDelaySeconds() == vanilla.blockDelaySeconds(), "it takes as long to raise");
        h.assertTrue(nexium.damageReductions().equals(vanilla.damageReductions()), "and it blocks what a vanilla shield blocks");
        Equippable equippable = new ItemStack(ModItems.NEXIUM_SHIELD).get(DataComponents.EQUIPPABLE);
        h.assertTrue(equippable != null && equippable.slot() == EquipmentSlot.OFFHAND, "it goes in the off hand");
        // The first-person hand holds a blocking item up as a shield only for a ShieldItem (else it is tilted back like a sword, out of view)
        h.assertTrue(ModItems.NEXIUM_SHIELD instanceof ShieldItem, "it is a shield item, so the raised shield is drawn in front of the player");
        ItemStack dyed = new ItemStack(ModItems.NEXIUM_SHIELD);
        dyed.set(DataComponents.BASE_COLOR, DyeColor.RED);
        h.assertTrue(dyed.getItemName().equals(new ItemStack(ModItems.NEXIUM_SHIELD).getItemName()), "a banner color does not change its name");

        // An axe's blow puts it on cooldown for half the time
        ServerPlayer player = player(h);
        ItemStack shield = new ItemStack(ModItems.NEXIUM_SHIELD);
        ItemStack vanillaShield = new ItemStack(Items.SHIELD);
        nexium.disable(h.getLevel(), player, 5.0F, shield);
        vanilla.disable(h.getLevel(), player, 5.0F, vanillaShield);
        h.assertTrue(player.getCooldowns().isOnCooldown(shield) && player.getCooldowns().isOnCooldown(vanillaShield), "both are put down");
        h.succeed();
    }

    /** Arrows leave a Nexium bow a quarter faster, and it draws in 15 ticks instead of 20. */
    @GameTest
    public void theBowShootsFasterAndDrawsFaster(GameTestHelper h) {
        double vanillaFull = shootBow(h, Items.BOW, 20);
        double nexiumFull = shootBow(h, ModItems.NEXIUM_BOW, 15);
        h.assertTrue(Math.abs(vanillaFull - 3.0) < 0.15, "a vanilla bow's full draw (20 ticks) sends an arrow at 3.0, got " + vanillaFull);
        h.assertTrue(Math.abs(nexiumFull - 3.75) < 0.15, "a Nexium bow's full draw (15 ticks) sends it at 3.75, got " + nexiumFull);
        double vanillaAt15 = shootBow(h, Items.BOW, 15);
        h.assertTrue(vanillaAt15 < 2.5, "a vanilla bow at 15 ticks is not at full draw, got " + vanillaAt15);
        double nexiumLonger = shootBow(h, ModItems.NEXIUM_BOW, 40);
        h.assertTrue(Math.abs(nexiumLonger - 3.75) < 0.15, "holding it longer does not go past full draw, got " + nexiumLonger);
        h.assertTrue(shootBow(h, ModItems.NEXIUM_BOW, 1) < 0, "a tap that a vanilla bow would not shoot on does not shoot");
        h.succeed();
    }

    /** The arrow's speed once drawn for this long; -1 if no arrow left the bow. */
    private static double shootBow(GameTestHelper h, Item bowItem, int heldTicks) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = player(h);
        ItemStack bow = new ItemStack(bowItem);
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        player.getInventory().add(new ItemStack(Items.ARROW, 16));
        for (Arrow old : level.getEntitiesOfClass(Arrow.class, player.getBoundingBox().inflate(6))) old.discard();
        bowItem.releaseUsing(bow, level, player, bow.getUseDuration(player) - heldTicks);
        List<Arrow> arrows = level.getEntitiesOfClass(Arrow.class, player.getBoundingBox().inflate(6));
        double speed = arrows.isEmpty() ? -1.0 : arrows.getFirst().getDeltaMovement().length();
        for (Arrow arrow : arrows) arrow.discard();
        return speed;
    }

    /** Arrows leave a Nexium crossbow a quarter faster, and a firework rocket flies as it does from a vanilla one. */
    @GameTest
    public void theCrossbowShootsFaster(GameTestHelper h) {
        double vanilla = shootCrossbow(h, Items.CROSSBOW, Items.ARROW);
        double nexium = shootCrossbow(h, ModItems.NEXIUM_CROSSBOW, Items.ARROW);
        h.assertTrue(Math.abs(vanilla - 3.15) < 0.15, "a vanilla crossbow sends an arrow at 3.15, got " + vanilla);
        h.assertTrue(Math.abs(nexium - 3.15 * 1.25) < 0.15, "a Nexium crossbow at 3.94, got " + nexium);
        double rocketVanilla = shootCrossbow(h, Items.CROSSBOW, Items.FIREWORK_ROCKET);
        double rocketNexium = shootCrossbow(h, ModItems.NEXIUM_CROSSBOW, Items.FIREWORK_ROCKET);
        h.assertTrue(rocketVanilla > 0 && Math.abs(rocketVanilla - rocketNexium) < 0.2, "a rocket flies the same from both: " + rocketVanilla + " and " + rocketNexium);
        h.succeed();
    }

    /** The projectile's speed from a loaded crossbow fired by a player; -1 if nothing flew. */
    private static double shootCrossbow(GameTestHelper h, Item crossbowItem, Item ammo) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = player(h);
        ItemStack crossbow = new ItemStack(crossbowItem);
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(ammo))));
        player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
        for (Projectile old : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(6))) old.discard();
        ((CrossbowItem) crossbowItem).use(level, player, InteractionHand.MAIN_HAND);
        double speed = -1.0;
        for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(6))) {
            speed = projectile.getDeltaMovement().length();
            projectile.discard();
        }
        return speed;
    }

    /** The trident and the mace hit one harder; the mace's smash bonus is a quarter bigger. */
    @GameTest
    public void theTridentAndTheMaceHitHarder(GameTestHelper h) {
        ItemStack trident = new ItemStack(ModItems.NEXIUM_TRIDENT);
        ItemStack vanillaTrident = new ItemStack(Items.TRIDENT);
        h.assertTrue(attribute(trident, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND) == attribute(vanillaTrident, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND) + 1.0,
                "the trident has one more attack damage than the vanilla one: " + attribute(trident, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND));
        h.assertTrue(attribute(trident, Attributes.ATTACK_SPEED, EquipmentSlot.MAINHAND) == attribute(vanillaTrident, Attributes.ATTACK_SPEED, EquipmentSlot.MAINHAND),
                "and swings as fast");
        ItemStack mace = new ItemStack(ModItems.NEXIUM_MACE);
        ItemStack vanillaMace = new ItemStack(Items.MACE);
        h.assertTrue(attribute(mace, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND) == attribute(vanillaMace, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND) + 1.0,
                "the mace has one more attack damage than the vanilla one: " + attribute(mace, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND));
        h.assertTrue(attribute(mace, Attributes.ATTACK_SPEED, EquipmentSlot.MAINHAND) == attribute(vanillaMace, Attributes.ATTACK_SPEED, EquipmentSlot.MAINHAND),
                "and swings as fast");

        // The smash: a fall of 5 blocks is worth 12 + 2 x 2 = 16 to a vanilla mace and a quarter more to the Nexium one
        ServerPlayer player = player(h);
        Pig target = h.spawn(EntityTypes.PIG, new BlockPos(2, 1, 2));
        DamageSource source = h.getLevel().damageSources().playerAttack(player);
        player.fallDistance = 5.0;
        float vanillaBonus = ((MaceItem) Items.MACE).getAttackDamageBonus(target, 1.0F, source);
        float nexiumBonus = ((MaceItem) ModItems.NEXIUM_MACE).getAttackDamageBonus(target, 1.0F, source);
        h.assertTrue(Math.abs(vanillaBonus - 16.0F) < 0.01F, "a vanilla mace's smash from 5 blocks adds 16, got " + vanillaBonus);
        h.assertTrue(Math.abs(nexiumBonus - 20.0F) < 0.01F, "a Nexium mace's adds 20, got " + nexiumBonus);
        player.fallDistance = 0.0;
        h.assertTrue(((MaceItem) ModItems.NEXIUM_MACE).getAttackDamageBonus(target, 1.0F, source) == 0.0F, "no fall, no smash bonus");
        h.succeed();
    }

    /** A thrown Nexium trident hits for 9, a vanilla one for 8. */
    @GameTest
    public void aThrownNexiumTridentHitsForNine(GameTestHelper h) {
        ServerPlayer player = player(h);
        Pig vanillaTarget = throwTrident(h, player, Items.TRIDENT, new BlockPos(2, 1, 1));
        Pig nexiumTarget = throwTrident(h, player, ModItems.NEXIUM_TRIDENT, new BlockPos(2, 1, 5));
        h.runAfterDelay(15, () -> {
            h.assertTrue(Math.abs(vanillaTarget.getHealth() - 2.0F) < 0.01F, "a thrown vanilla trident takes 8 of a pig's 10, left " + vanillaTarget.getHealth());
            h.assertTrue(Math.abs(nexiumTarget.getHealth() - 1.0F) < 0.01F, "a thrown Nexium trident takes 9, left " + nexiumTarget.getHealth());
            h.succeed();
        });
    }

    private static Pig throwTrident(GameTestHelper h, ServerPlayer player, Item tridentItem, BlockPos pigAt) {
        Pig pig = h.spawn(EntityTypes.PIG, pigAt);
        pig.setNoAi(true);
        ThrownTrident trident = new ThrownTrident(h.getLevel(), player, new ItemStack(tridentItem));
        Vec3 from = pig.position().add(-1.5, 0.5, 0.0);
        trident.setPos(from.x, from.y, from.z);
        trident.setDeltaMovement(1.0, 0.0, 0.0);
        h.getLevel().addFreshEntity(trident);
        return pig;
    }

    // ---------------------------------------------------------------- the shears

    /** The Nexium Shears pass for shears wherever vanilla asks: the item itself, and a set of items a loot table names. */
    @GameTest
    public void theShearsPassForShears(GameTestHelper h) {
        ItemStack nexium = new ItemStack(ModItems.NEXIUM_SHEARS);
        h.assertTrue(nexium.is(Items.SHEARS), "a Nexium Shears is the shears for anything that asks");
        h.assertTrue(nexium.is(ModItems.NEXIUM_SHEARS), "and still itself");
        h.assertTrue(nexium.is(HolderSet.direct(Items.SHEARS.builtInRegistryHolder())), "and is in a set of the shears");
        h.assertFalse(nexium.is(Items.STICK), "but is no stick");
        h.assertFalse(nexium.is(HolderSet.direct(Items.STICK.builtInRegistryHolder())), "and not in a set of sticks");
        h.assertFalse(new ItemStack(Items.SHEARS).is(ModItems.NEXIUM_SHEARS), "the vanilla shears are not the Nexium ones");
        h.assertFalse(new ItemStack(Items.STICK).is(Items.SHEARS), "nor is a stick the shears");
        h.assertFalse(new ItemStack(ModItems.NEXIUM_BOW).is(Items.SHEARS), "nor a Nexium bow");
        h.succeed();
    }

    /** Leaves drop themselves to the Nexium Shears, as to vanilla ones, and drop sticks and saplings to an empty hand. */
    @GameTest
    public void leavesDropToTheShears(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = player(h);
        BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState();
        for (Item shears : List.of(Items.SHEARS, ModItems.NEXIUM_SHEARS)) {
            List<ItemStack> drops = Block.getDrops(leaves, level, pos, null, player, new ItemStack(shears));
            h.assertTrue(drops.stream().anyMatch(s -> s.is(Items.OAK_LEAVES)), shears + " takes the leaves block itself, got " + drops);
        }
        List<ItemStack> bare = Block.getDrops(leaves, level, pos, null, player, ItemStack.EMPTY);
        h.assertFalse(bare.stream().anyMatch(s -> s.is(Items.OAK_LEAVES)), "an empty hand takes no leaves block");
        h.succeed();
    }

    /** A sheep is sheared by them, and they wear. */
    @GameTest
    public void aSheepIsShearedByTheNexiumShears(GameTestHelper h) {
        ServerPlayer player = player(h);
        Sheep sheep = h.spawn(EntityTypes.SHEEP, new BlockPos(2, 1, 2));
        sheep.setNoAi(true);
        ItemStack shears = new ItemStack(ModItems.NEXIUM_SHEARS);
        player.setItemInHand(InteractionHand.MAIN_HAND, shears);
        h.assertFalse(sheep.isSheared(), "the sheep has its wool");
        sheep.interact(player, InteractionHand.MAIN_HAND, sheep.position());
        h.assertTrue(sheep.isSheared(), "the Nexium Shears took it");
        h.assertTrue(shears.getDamageValue() == 1, "and cost one use, got " + shears.getDamageValue());
        h.succeed();
    }

    /** A dispenser shears with them as it does with the vanilla shears. */
    @GameTest
    public void aDispenserUsesTheNexiumShears(GameTestHelper h) {
        h.assertTrue(DispenserBlock.DISPENSER_REGISTRY.get(ModItems.NEXIUM_SHEARS) != null, "a dispenser has a behavior for the Nexium Shears");
        h.assertTrue(DispenserBlock.DISPENSER_REGISTRY.get(ModItems.NEXIUM_SHEARS) == DispenserBlock.DISPENSER_REGISTRY.get(Items.SHEARS),
                "and it is the vanilla shears' one");
        h.succeed();
    }

    // ---------------------------------------------------------------- the armor for a horse and a nautilus

    /** One step past netherite: armor 20, toughness 5, knockback resistance 0.15, worn on the body of a horse or a nautilus only. */
    @GameTest
    public void theMountArmorIsWornByItsMount(GameTestHelper h) {
        for (Item item : List.of(ModItems.NEXIUM_HORSE_ARMOR, ModItems.NEXIUM_NAUTILUS_ARMOR)) {
            ItemStack stack = new ItemStack(item);
            h.assertTrue(attribute(stack, Attributes.ARMOR, EquipmentSlot.BODY) == 20.0, item + " gives 20 armor, got " + attribute(stack, Attributes.ARMOR, EquipmentSlot.BODY));
            h.assertTrue(attribute(stack, Attributes.ARMOR_TOUGHNESS, EquipmentSlot.BODY) == 5.0, item + " gives 5 toughness");
            h.assertTrue(Math.abs(attribute(stack, Attributes.KNOCKBACK_RESISTANCE, EquipmentSlot.BODY) - 0.15) < 1.0E-6, item + " gives 0.15 knockback resistance");
        }
        Horse horse = h.spawn(EntityTypes.HORSE, new BlockPos(2, 1, 2));
        Nautilus nautilus = h.spawn(EntityTypes.NAUTILUS, new BlockPos(4, 1, 4));
        ItemStack horseArmor = new ItemStack(ModItems.NEXIUM_HORSE_ARMOR);
        ItemStack nautilusArmor = new ItemStack(ModItems.NEXIUM_NAUTILUS_ARMOR);
        h.assertTrue(horse.isEquippableInSlot(horseArmor, EquipmentSlot.BODY), "a horse wears the Nexium horse armor");
        h.assertFalse(horse.isEquippableInSlot(nautilusArmor, EquipmentSlot.BODY), "but not the nautilus armor");
        h.assertFalse(nautilus.isEquippableInSlot(nautilusArmor, EquipmentSlot.BODY), "a wild nautilus wears no armor, as in vanilla");
        nautilus.tame(player(h));
        h.assertTrue(nautilus.isEquippableInSlot(nautilusArmor, EquipmentSlot.BODY), "a tame nautilus wears the Nexium nautilus armor");
        h.assertFalse(nautilus.isEquippableInSlot(horseArmor, EquipmentSlot.BODY), "but not the horse armor");
        Equippable worn = horseArmor.get(DataComponents.EQUIPPABLE);
        h.assertTrue(worn != null && worn.assetId().isPresent() && worn.assetId().get().identifier().equals(NexiumMaterials.EQUIPMENT_ASSET.identifier()),
                "it is drawn from the Nexium equipment asset");
        h.succeed();
    }
}
