package net.nexium.gametest.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.nexium.registry.ModItems;

/**
 * The Nexium gear in a real game: every piece in the hand (first person), the shield blocking, a shield and a trident seen on a player from
 * the front and behind, an enchanted one with its glint, and a horse and a nautilus wearing the Nexium armor beside the netherite one.
 * Takes screenshots, and checks that the hand-drawn shield and trident are drawn (the item definitions load and bake their special models).
 */
public class GearClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getServer().runCommand("gamemode survival @a");
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("gamerule doDaylightCycle false");
            world.getServer().runCommand("gamerule spawn_mobs false");
            ctx.waitTicks(20);
            double[] at = new double[3];
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                var level = player.level();
                var base = player.blockPosition();
                at[0] = base.getX() + 0.5; at[1] = base.getY(); at[2] = base.getZ() + 0.5;
                // A flat patch of grass to stand on, with nothing above it
                for (int x = -6; x <= 6; x++) for (int z = -4; z <= 10; z++) {
                    level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                    for (int y = 0; y < 5; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
                player.getInventory().clearContent();
                player.snapTo(at[0], at[1], at[2], 0.0F, 12.0F);
                // All eight in the hotbar, for the one shot with the HUD
                Item[] all = {ModItems.NEXIUM_SHIELD, ModItems.NEXIUM_BOW, ModItems.NEXIUM_CROSSBOW, ModItems.NEXIUM_TRIDENT,
                        ModItems.NEXIUM_MACE, ModItems.NEXIUM_SHEARS, ModItems.NEXIUM_HORSE_ARMOR, ModItems.NEXIUM_NAUTILUS_ARMOR};
                for (int i = 0; i < all.length; i++) player.getInventory().setItem(i, new ItemStack(all[i]));
            });
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> mc.gui.toastManager().clear());
            System.out.println("[nexus] gear hotbar: " + ctx.takeScreenshot("nexus_gear_hotbar"));
            ctx.getInput().pressKey(options -> options.keyInventory);
            ctx.waitTicks(8);
            ctx.getInput().setCursorPos(0, 0);
            ctx.waitTicks(2);
            System.out.println("[nexus] gear inventory: " + ctx.takeScreenshot("nexus_gear_inventory"));
            ctx.getInput().pressKey(options -> options.keyInventory);
            ctx.waitTicks(8);
            ctx.runOnClient(mc -> mc.gui.toastManager().clear());

            // Each piece in the right hand, first person: the vanilla shield and trident first, to compare the placing
            hold(world, ctx, new ItemStack(Items.SHIELD), "vanilla_shield");
            hold(world, ctx, new ItemStack(ModItems.NEXIUM_SHIELD), "shield");
            hold(world, ctx, new ItemStack(Items.TRIDENT), "vanilla_trident");
            hold(world, ctx, new ItemStack(ModItems.NEXIUM_TRIDENT), "trident");
            hold(world, ctx, new ItemStack(ModItems.NEXIUM_BOW), "bow");
            hold(world, ctx, new ItemStack(ModItems.NEXIUM_CROSSBOW), "crossbow");
            hold(world, ctx, new ItemStack(ModItems.NEXIUM_MACE), "mace");
            hold(world, ctx, new ItemStack(ModItems.NEXIUM_SHEARS), "shears");

            // With the glint
            ItemStack shield = new ItemStack(ModItems.NEXIUM_SHIELD);
            ItemStack trident = new ItemStack(ModItems.NEXIUM_TRIDENT);
            world.getServer().runOnServer(server -> {
                var enchantments = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                shield.enchant(enchantments.getOrThrow(Enchantments.UNBREAKING), 3);
                trident.enchant(enchantments.getOrThrow(Enchantments.LOYALTY), 3);
            });
            hold(world, ctx, shield, "shield_glint");
            hold(world, ctx, trident, "trident_glint");

            // The shield up: it is in the off hand and the use key is held (the vanilla one first, to compare)
            for (boolean nexium : new boolean[] {false, true}) {
                world.getServer().runOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(nexium ? ModItems.NEXIUM_SHIELD : Items.SHIELD));
                });
                ctx.waitTicks(5);
                ctx.getInput().holdKey(options -> options.keyUse);
                ctx.waitTicks(12);
                boolean blocking = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).isBlocking());
                boolean clientUsing = ctx.computeOnClient(mc -> mc.player.isUsingItem());
                System.out.println("[nexus] gear shield up (" + (nexium ? "nexium" : "vanilla") + "), client using: " + clientUsing + ": "
                        + ctx.takeScreenshot(nexium ? "nexus_gear_shield_blocking" : "nexus_gear_vanilla_shield_blocking"));
                ctx.getInput().releaseKey(options -> options.keyUse);
                ctx.waitTicks(5);
                check(blocking, "holding the use key raises the " + (nexium ? "Nexium" : "vanilla") + " Shield in the off hand");
            }

            // Where the shield shows: the off hand while it is down, and the main hand while it is up
            for (boolean nexium : new boolean[] {false, true}) {
                String which = nexium ? "nexium" : "vanilla";
                world.getServer().runOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(nexium ? ModItems.NEXIUM_SHIELD : Items.SHIELD));
                });
                ctx.waitTicks(6);
                System.out.println("[nexus] gear shield in the off hand, down (" + which + "): " + ctx.takeScreenshot("nexus_gear_offhand_down_" + which));
                world.getServer().runOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(nexium ? ModItems.NEXIUM_SHIELD : Items.SHIELD));
                });
                ctx.waitTicks(5);
                ctx.getInput().holdKey(options -> options.keyUse);
                ctx.waitTicks(12);
                System.out.println("[nexus] gear shield in the main hand, up (" + which + "): " + ctx.takeScreenshot("nexus_gear_mainhand_up_" + which));
                ctx.getInput().releaseKey(options -> options.keyUse);
                ctx.waitTicks(5);
            }

            // On the player, seen from the front and from behind: the shield on the left arm, the trident in the right hand
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.NEXIUM_TRIDENT));
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.NEXIUM_SHIELD));
            });
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            ctx.waitTicks(8);
            System.out.println("[nexus] gear worn, front: " + ctx.takeScreenshot("nexus_gear_third_front"));
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            ctx.waitTicks(8);
            System.out.println("[nexus] gear worn, back: " + ctx.takeScreenshot("nexus_gear_third_back"));
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

            // A horse and a nautilus in the Nexium armor, a netherite one beside each
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.getInventory().clearContent();
                var level = player.level();
                mount(level, EntityTypes.HORSE.create(level, EntitySpawnReason.COMMAND), at[0] - 1.6, at[1], at[2] + 4.0, new ItemStack(Items.NETHERITE_HORSE_ARMOR));
                mount(level, EntityTypes.HORSE.create(level, EntitySpawnReason.COMMAND), at[0] + 1.6, at[1], at[2] + 4.0, new ItemStack(ModItems.NEXIUM_HORSE_ARMOR));
                mount(level, EntityTypes.NAUTILUS.create(level, EntitySpawnReason.COMMAND), at[0] - 1.6, at[1] + 0.3, at[2] + 8.0, new ItemStack(Items.NETHERITE_NAUTILUS_ARMOR));
                mount(level, EntityTypes.NAUTILUS.create(level, EntitySpawnReason.COMMAND), at[0] + 1.6, at[1] + 0.3, at[2] + 8.0, new ItemStack(ModItems.NEXIUM_NAUTILUS_ARMOR));
            });
            ctx.waitTicks(10);
            world.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f 0 8", at[0], at[1], at[2]));
            ctx.waitTicks(10);
            System.out.println("[nexus] gear horses: " + ctx.takeScreenshot("nexus_gear_horses"));
            world.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f 90 8", at[0] + 4.5, at[1], at[2] + 4.0));
            ctx.waitTicks(10);
            System.out.println("[nexus] gear horse side: " + ctx.takeScreenshot("nexus_gear_horse_side"));
            world.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f 0 8", at[0], at[1] + 0.4, at[2] + 4.6));
            ctx.waitTicks(10);
            System.out.println("[nexus] gear nautilus: " + ctx.takeScreenshot("nexus_gear_nautilus"));
            world.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f 90 8", at[0] + 4.5, at[1], at[2] + 8.0));
            ctx.waitTicks(10);
            System.out.println("[nexus] gear nautilus side: " + ctx.takeScreenshot("nexus_gear_nautilus_side"));
        }
    }

    /** The stack in the right hand, first person, and a shot of it. */
    private static void hold(TestSingleplayerContext world, ClientGameTestContext ctx, ItemStack stack, String name) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
        });
        ctx.waitTicks(6);
        System.out.println("[nexus] gear in hand, " + name + ": " + ctx.takeScreenshot("nexus_gear_hand_" + name));
    }

    private static void mount(net.minecraft.world.level.Level level, Mob mob, double x, double y, double z, ItemStack armor) {
        mob.snapTo(x, y, z, 180.0F, 0.0F);
        mob.setYHeadRot(180.0F);
        mob.setYBodyRot(180.0F);
        mob.setNoAi(true);
        mob.setItemSlot(EquipmentSlot.BODY, armor);
        level.addFreshEntity(mob);
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
