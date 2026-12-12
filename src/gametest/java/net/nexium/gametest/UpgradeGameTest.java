package net.nexium.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.nexium.drawer.DrawerBlockEntity;
import net.nexium.drawer.DrawerWood;
import net.nexium.registry.ModBlocks;
import net.nexium.registry.ModItems;
import net.nexium.upgrade.UpgradeMenu;
import net.nexium.upgrade.Upgradeable;


/** The upgrade slots (four for capacity, one for the Void Upgrade), and what becomes of the old lock slot: the Lock Upgrade is the Drawer Key now. */
public class UpgradeGameTest {

    @GameTest
    public void thereAreFiveUpgradeSlotsAndTheKeyIsNotAnUpgrade(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, ModBlocks.DRAWERS.get(DrawerWood.OAK)[0]);
        DrawerBlockEntity be = h.getBlockEntity(pos, DrawerBlockEntity.class);
        h.assertValueEqual(Upgradeable.UPGRADE_SLOTS, 5, "five upgrade slots: four capacity and the Void one");
        h.assertValueEqual(be.getUpgrades().size(), 5, "and a drawer has five");
        h.assertTrue(!be.acceptsUpgrade(new ItemStack(ModItems.DRAWER_KEY)), "the key is not an upgrade");
        h.assertTrue(!be.tryInstall(new ItemStack(ModItems.DRAWER_KEY)), "it does not install");
        h.assertTrue(be.tryInstall(new ItemStack(ModItems.IRON_UPGRADE)), "iron installs");
        h.assertTrue(be.getUpgrades().get(0).is(ModItems.IRON_UPGRADE), "iron in the first slot");
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        UpgradeMenu menu = new UpgradeMenu(1, player.getInventory(), be, be);
        h.assertValueEqual(menu.slots.size(), 5 + 36, "the screen has the five slots and the inventory, no lock slot");
        h.assertTrue(!menu.getSlot(0).mayPlace(new ItemStack(ModItems.DRAWER_KEY)), "no slot takes the key");
        h.assertTrue(menu.getSlot(Upgradeable.VOID_SLOT).mayPlace(new ItemStack(ModItems.VOID_UPGRADE)), "the Void slot takes the void upgrade");
        h.assertTrue(!menu.getSlot(3).mayPlace(new ItemStack(ModItems.VOID_UPGRADE)), "a capacity slot does not");
        h.assertTrue(!menu.getSlot(Upgradeable.VOID_SLOT).mayPlace(new ItemStack(ModItems.GOLD_UPGRADE)), "and the Void slot takes no capacity upgrade");
        h.assertTrue(menu.getSlot(3).mayPlace(new ItemStack(ModItems.GOLD_UPGRADE)), "a capacity slot takes capacity upgrades");
        h.succeed();
    }

    @GameTest
    public void theVoidUpgradeHasASlotOfItsOwn(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, ModBlocks.DRAWERS.get(DrawerWood.OAK)[0]);
        DrawerBlockEntity be = h.getBlockEntity(pos, DrawerBlockEntity.class);
        // Four capacity upgrades fill the four capacity slots, and the Void Upgrade still goes in
        for (int i = 0; i < 4; i++) h.assertTrue(be.tryInstall(new ItemStack(ModItems.IRON_UPGRADE)), "capacity upgrade " + (i + 1) + " installs");
        h.assertTrue(!be.tryInstall(new ItemStack(ModItems.IRON_UPGRADE)), "a fifth capacity upgrade has no slot");
        h.assertTrue(be.tryInstall(new ItemStack(ModItems.VOID_UPGRADE)), "but the Void Upgrade installs");
        h.assertTrue(be.getUpgrades().get(Upgradeable.VOID_SLOT).is(ModItems.VOID_UPGRADE), "in the Void slot");
        h.assertTrue(be.isVoid(), "and the drawer voids");
        h.assertTrue(!be.tryInstall(new ItemStack(ModItems.VOID_UPGRADE)), "only one fits");
        h.succeed();
    }
}
