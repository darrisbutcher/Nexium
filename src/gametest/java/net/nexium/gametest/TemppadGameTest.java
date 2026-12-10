package net.nexium.gametest;

import com.mojang.serialization.DataResult;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.nexium.Nexium;
import net.nexium.energy.CellSource;
import net.nexium.energy.ItemEnergy;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.registry.ModComponents;
import net.nexium.registry.ModItems;
import net.nexium.temppad.Spot;
import net.nexium.temppad.TemppadActionPayload;
import net.nexium.temppad.TemppadDoorway;
import net.nexium.temppad.TemppadGates;
import net.nexium.temppad.Temppads;

import java.util.List;

/**
 * The Temppad: it saves places (up to a limit set in the settings), opens a pair of doorways, one in front of the player and one at a
 * saved place, for NE a tick from its cell, closes them after a set time or the moment the cell cannot pay, and lets only players
 * walk through, out of the other doorway.
 */
public class TemppadGameTest {
    private static final int COST = 100, SECONDS = 3;
    private static final BlockPos HERE = new BlockPos(2, 1, 2), THERE = new BlockPos(9, 1, 9);

    private static ServerPlayer player(GameTestHelper h) {
        @SuppressWarnings("removal")
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(HERE)));
        player.setYRot(-90.0F); // looking east, along +x
        return player;
    }

    private static ItemStack temppad(long charge) {
        ItemStack stack = new ItemStack(ModItems.TEMPPAD);
        if (charge >= 0) {
            ItemStack cell = new ItemStack(ModItems.IRON_CELL);
            if (charge > 0) cell.set(ModComponents.BATTERY_CHARGE, charge);
            ItemEnergy.setCell(stack, cell);
        }
        return stack;
    }

    /**
     * The tests that run doorways use these settings: 100 NE a tick, open for 3 seconds. Game tests of one batch run side by side
     * and share the one settings object, so each sets the same values and none puts them back.
     */
    private static void settings() {
        NexusConfig.get().temppadEnergyPerTick = COST;
        NexusConfig.get().temppadGateSeconds = SECONDS;
    }

    private static void act(ServerPlayer player, int action, int index, String name) {
        Temppads.handle(player, new TemppadActionPayload(action, CellSource.MAIN_HAND, index, name));
    }

    /** A spot at this test position, facing south (yaw 0), in the test's own world. */
    private static Spot spotAt(GameTestHelper h, BlockPos pos, String name) {
        Vec3 at = h.absoluteVec(Vec3.atBottomCenterOf(pos));
        return new Spot(name, h.getLevel().dimension(), at.x, at.y, at.z, 0.0F);
    }

    @GameTest
    public void saveKeepsTheNameAndWhereThePlayerStandsUpToTheLimit(GameTestHelper h) {
        ServerPlayer player = player(h);
        player.setItemInHand(InteractionHand.MAIN_HAND, temppad(-1));
        int old = NexusConfig.get().temppadMaxSpots;
        NexusConfig.get().temppadMaxSpots = 2;
        try {
            act(player, TemppadActionPayload.SAVE, 0, "  Home ");
            List<Spot> spots = Temppads.spots(player.getMainHandItem());
            h.assertValueEqual(spots.size(), 1, "one place saved");
            Spot home = spots.get(0);
            h.assertValueEqual(home.name(), "Home", "the name is trimmed");
            h.assertTrue(home.dimension().equals(h.getLevel().dimension()), "it remembers the dimension");
            h.assertTrue(Math.abs(home.x() - player.getX()) < 1e-6 && Math.abs(home.y() - player.getY()) < 1e-6 && Math.abs(home.z() - player.getZ()) < 1e-6,
                    "it remembers exactly where the player stood");
            h.assertTrue(Math.abs(home.yaw() - (-90.0F)) < 1e-3, "and which way they faced");
            act(player, TemppadActionPayload.SAVE, 0, "");
            h.assertValueEqual(Temppads.spots(player.getMainHandItem()).size(), 2, "a blank name still saves");
            h.assertTrue(!Temppads.spots(player.getMainHandItem()).get(1).name().isBlank(), "and gets a name of its own");
            act(player, TemppadActionPayload.SAVE, 0, "Third");
            h.assertValueEqual(Temppads.spots(player.getMainHandItem()).size(), 2, "the limit from the settings stops a third place");
            NexusConfig.get().temppadMaxSpots = 3;
            act(player, TemppadActionPayload.SAVE, 0, "Third");
            h.assertValueEqual(Temppads.spots(player.getMainHandItem()).size(), 3, "raising the limit lets it save again");
        } finally {
            NexusConfig.get().temppadMaxSpots = old;
        }
        h.succeed();
    }

    @GameTest
    public void deleteRemovesOnePlaceAndBadButtonsAreIgnored(GameTestHelper h) {
        ServerPlayer player = player(h);
        player.setItemInHand(InteractionHand.MAIN_HAND, temppad(-1));
        act(player, TemppadActionPayload.SAVE, 0, "A");
        act(player, TemppadActionPayload.SAVE, 0, "B");
        act(player, TemppadActionPayload.DELETE, 5, "");
        act(player, TemppadActionPayload.DELETE, -1, "");
        h.assertValueEqual(Temppads.spots(player.getMainHandItem()).size(), 2, "a delete that points at nothing does nothing");
        act(player, TemppadActionPayload.DELETE, 0, "");
        List<Spot> left = Temppads.spots(player.getMainHandItem());
        h.assertTrue(left.size() == 1 && left.get(0).name().equals("B"), "the first place is gone, the second stays");
        act(player, TemppadActionPayload.DELETE, 0, "");
        h.assertTrue(!player.getMainHandItem().has(ModComponents.TEMPPAD_SPOTS), "with none left the component is gone");
        // Buttons only work on a Temppad in the hand they name
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.STICK));
        act(player, TemppadActionPayload.SAVE, 0, "Nope");
        h.assertTrue(!player.getMainHandItem().has(ModComponents.TEMPPAD_SPOTS), "nothing is saved on another item");
        player.setItemInHand(InteractionHand.MAIN_HAND, temppad(-1));
        Temppads.handle(player, new TemppadActionPayload(TemppadActionPayload.SAVE, 9, 0, "Nope"));
        h.assertTrue(!player.getMainHandItem().has(ModComponents.TEMPPAD_SPOTS), "nor from a place that is not a hand");
        h.succeed();
    }

    @GameTest
    public void aSavedPlaceSurvivesSavingToDisk(GameTestHelper h) {
        Spot spot = new Spot("Base", Level.NETHER, 12.5, 70.0, -3.25, 135.0F);
        DataResult<net.minecraft.nbt.Tag> encoded = Spot.CODEC.encodeStart(NbtOps.INSTANCE, spot);
        h.assertTrue(encoded.result().isPresent(), "a place encodes");
        Spot back = Spot.CODEC.parse(NbtOps.INSTANCE, encoded.result().get()).result().orElse(null);
        h.assertTrue(spot.equals(back), "and decodes to the same place: " + back);
        h.succeed();
    }

    @GameTest
    public void withoutACellOrChargeTheDoorwaysDoNotOpen(GameTestHelper h) {
        ServerPlayer player = player(h);
        ItemStack bare = temppad(-1);
        bare.set(ModComponents.TEMPPAD_SPOTS, List.of(spotAt(h, THERE, "There")));
        player.setItemInHand(InteractionHand.MAIN_HAND, bare);
        act(player, TemppadActionPayload.OPEN, 0, "");
        h.assertTrue(!TemppadGates.hasOpen(player), "no cell: nothing opens");
        ItemStack low = temppad(Temppads.perTick() - 1);
        low.set(ModComponents.TEMPPAD_SPOTS, List.of(spotAt(h, THERE, "There")));
        player.setItemInHand(InteractionHand.MAIN_HAND, low);
        act(player, TemppadActionPayload.OPEN, 0, "");
        h.assertTrue(!TemppadGates.hasOpen(player), "less than a tick of charge: nothing opens");
        h.assertValueEqual(ItemEnergy.stored(player.getMainHandItem()), Temppads.perTick() - 1, "and nothing is taken");
        h.succeed();
    }

    @GameTest
    public void aPlaceInAWorldThatIsGoneDoesNotOpen(GameTestHelper h) {
        ServerPlayer player = player(h);
        ItemStack pad = temppad(10_000);
        ResourceKey<Level> nowhere = ResourceKey.create(Registries.DIMENSION, Nexium.id("nowhere"));
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(new Spot("Gone", nowhere, 0, 64, 0, 0)));
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        act(player, TemppadActionPayload.OPEN, 0, "");
        h.assertTrue(!TemppadGates.hasOpen(player), "a dimension that does not exist opens nothing");
        h.assertValueEqual(ItemEnergy.stored(player.getMainHandItem()), 10_000L, "and costs nothing");
        h.succeed();
    }

    @GameTest(maxTicks = 120)
    public void theDoorwaysCostEnergyEveryTickAndCloseAfterTheSetTime(GameTestHelper h) {
        ServerPlayer player = player(h);
        settings();
        ItemStack pad = temppad(10_000);
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(spotAt(h, THERE, "There")));
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        act(player, TemppadActionPayload.OPEN, 0, "");
        boolean open = TemppadGates.hasOpen(player);
        List<TemppadDoorway> doorwaysOpened = TemppadGates.doorways(player);
        long afterOpening = ItemEnergy.stored(player.getMainHandItem());
        h.runAfterDelay(8, () -> {
            h.assertTrue(open, "the doorways opened");
            h.assertValueEqual(afterOpening, 9_900L, "opening paid the first tick");
            h.assertTrue(TemppadGates.hasOpen(player), "still open a few ticks later");
            List<TemppadDoorway> doorways = TemppadGates.doorways(player);
            h.assertValueEqual(doorways.size(), 2, "two glowing doorways are in the world");
            h.assertTrue(doorways.stream().anyMatch(d -> d.kind() == TemppadDoorway.OUTGOING) && doorways.stream().anyMatch(d -> d.kind() == TemppadDoorway.RETURN),
                    "one is the doorway you open and one is the return doorway at the place");
            h.assertTrue(ItemEnergy.stored(player.getMainHandItem()) < afterOpening, "every tick they stay open costs NE");
        });
        h.runAfterDelay(90, () -> {
            h.assertTrue(!TemppadGates.hasOpen(player), "after the three seconds they have closed by themselves");
            h.assertTrue(doorwaysOpened.stream().allMatch(TemppadDoorway::isRemoved), "and the glowing doorways are gone");
            h.assertValueEqual(ItemEnergy.stored(player.getMainHandItem()), 10_000L - SECONDS * 20 * (long) COST, "having cost 100 NE for each of the 60 ticks");
            h.succeed();
        });
    }

    @GameTest
    public void theDoorwaysCloseAtOnceWhenTheCellRunsOut(GameTestHelper h) {
        ServerPlayer player = player(h);
        settings();
        ItemStack pad = temppad(250);
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(spotAt(h, THERE, "There")));
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        act(player, TemppadActionPayload.OPEN, 0, "");
        h.assertTrue(TemppadGates.hasOpen(player), "with 250 NE and 100 a tick they open");
        h.runAfterDelay(10, () -> {
            h.assertTrue(!TemppadGates.hasOpen(player), "two ticks later the cell cannot pay and they close, long before the three seconds");
            h.assertValueEqual(ItemEnergy.stored(player.getMainHandItem()), 50L, "the cell kept what it could not pay");
            h.succeed();
        });
    }

    @GameTest
    public void openingASecondPairReplacesTheFirst(GameTestHelper h) {
        ServerPlayer player = player(h);
        settings();
        ItemStack pad = temppad(10_000);
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(spotAt(h, THERE, "There"), spotAt(h, new BlockPos(5, 1, 9), "Other")));
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        act(player, TemppadActionPayload.OPEN, 0, "");
        act(player, TemppadActionPayload.OPEN, 1, "");
        h.assertTrue(TemppadGates.hasOpen(player), "a player has one pair open");
        h.assertValueEqual(ItemEnergy.stored(player.getMainHandItem()), 10_000L - 2 * COST, "and each opening paid its first tick");
        h.succeed();
    }

    @GameTest(maxTicks = 120)
    public void walkingIntoOneDoorwayComesOutOfTheOtherAndBackAgain(GameTestHelper h) {
        ServerPlayer player = player(h);
        settings();
        ItemStack pad = temppad(100_000);
        Spot there = spotAt(h, THERE, "There");
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(there));
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        Vec3 start = player.position();
        act(player, TemppadActionPayload.OPEN, 0, "");
        h.assertTrue(TemppadGates.hasOpen(player), "the doorways are open");
        // The near doorway is two blocks ahead (east); walk into it from behind
        Vec3 nearCentre = new Vec3(start.x + 2.0, start.y, start.z);
        player.setPos(nearCentre.x - 0.5, nearCentre.y, nearCentre.z);
        h.runAfterDelay(4, () -> {
            h.assertTrue(Math.abs(player.getX() - there.x()) < 0.6 && Math.abs(player.getZ() - there.z()) < 0.6,
                    "the player came out at the saved place (" + there.x() + ", " + there.z() + ") but is at (" + player.getX() + ", " + player.getZ() + ")");
            h.assertTrue(Math.abs(Math.abs(player.getYRot()) - 0.0F) < 1.0F, "facing the way they were facing when it was saved: yaw " + player.getYRot());
        });
        h.runAfterDelay(30, () -> {
            // Walk back into the far doorway, which is 1.2 blocks behind the saved place (it faces south, so it is to the north)
            Vec3 farCentre = new Vec3(there.x(), there.y(), there.z() - 1.2);
            player.setPos(farCentre.x, farCentre.y, farCentre.z + 0.5);
        });
        h.runAfterDelay(36, () -> {
            // The way back leaves the near doorway on its western side: where the player started, 0.8 blocks on
            h.assertTrue(Math.abs(player.getX() - (start.x + 0.8)) < 0.6 && Math.abs(player.getZ() - start.z) < 0.6,
                    "walking back came out beside where they began (" + start + ") but is at " + player.position());
            h.succeed();
        });
    }

    @GameTest
    public void aBlockedExitLeavesThePlayerWhereTheyAre(GameTestHelper h) {
        ServerPlayer player = player(h);
        settings();
        // The saved place is inside solid stone, three blocks of it above as well
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy <= 6; dy++) {
            h.setBlock(THERE.offset(dx, dy, dz), Blocks.STONE);
        }
        ItemStack pad = temppad(100_000);
        Spot there = spotAt(h, THERE, "There");
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(there));
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        Vec3 start = player.position();
        act(player, TemppadActionPayload.OPEN, 0, "");
        Vec3 nearCentre = new Vec3(start.x + 2.0, start.y, start.z);
        player.setPos(nearCentre.x - 0.5, nearCentre.y, nearCentre.z);
        h.runAfterDelay(4, () -> {
            h.assertTrue(player.position().distanceTo(new Vec3(there.x(), there.y(), there.z())) > 3.0, "they were not put inside the rock: " + player.position());
            h.succeed();
        });
    }
}
