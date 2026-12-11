package net.nexium.gametest;

import com.mojang.serialization.DataResult;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.RegistryOps;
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
import net.nexium.temppad.TemppadOpenPayload;
import net.nexium.temppad.Temppads;

import java.util.List;
import java.util.Optional;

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

    /** Fills a block of stone around a point: three wide, seven high, as the place a player could never stand in. */
    private static void rock(GameTestHelper h, BlockPos centre) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy <= 6; dy++) {
            h.setBlock(centre.offset(dx, dy, dz), Blocks.STONE);
        }
    }

    private static TemppadDoorway doorway(ServerPlayer player, int kind) {
        return TemppadGates.doorways(player).stream().filter(d -> d.kind() == kind).findFirst().orElseThrow();
    }

    @GameTest
    public void aWallAheadBringsTheDoorwayInFrontCloser(GameTestHelper h) {
        ServerPlayer player = player(h);
        settings();
        // A wall two blocks ahead (east), three high and three wide: the doorway that would stand in it comes to one block ahead
        for (int dy = 0; dy <= 2; dy++) for (int dz = -1; dz <= 1; dz++) h.setBlock(HERE.offset(2, dy, dz), Blocks.STONE);
        ItemStack pad = temppad(100_000);
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(spotAt(h, THERE, "There")));
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        Vec3 start = player.position();
        act(player, TemppadActionPayload.OPEN, 0, "");
        h.assertTrue(TemppadGates.hasOpen(player), "it still opens");
        Vec3 near = doorway(player, TemppadDoorway.OUTGOING).position();
        h.assertTrue(Math.abs(near.x - (start.x + 1.0)) < 1e-6 && Math.abs(near.z - start.z) < 1e-6, "the doorway is one block ahead, not in the wall: " + near);
        h.succeed();
    }

    @GameTest
    public void withNoRoomInFrontNothingOpensAndTheOldPairStays(GameTestHelper h) {
        ServerPlayer player = player(h);
        settings();
        ItemStack pad = temppad(100_000);
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(spotAt(h, THERE, "There"), spotAt(h, new BlockPos(5, 1, 9), "Other")));
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        act(player, TemppadActionPayload.OPEN, 0, "");
        h.assertTrue(TemppadGates.hasOpen(player), "the first pair opens in the open");
        List<TemppadDoorway> first = TemppadGates.doorways(player);
        long paid = ItemEnergy.stored(player.getMainHandItem());
        // A wall right in front of the player: no doorway fits between them and it
        for (int dy = 0; dy <= 2; dy++) for (int dz = -1; dz <= 1; dz++) h.setBlock(HERE.offset(1, dy, dz), Blocks.STONE);
        act(player, TemppadActionPayload.OPEN, 1, "");
        h.assertTrue(TemppadGates.hasOpen(player) && TemppadGates.doorways(player).equals(first) && first.stream().noneMatch(TemppadDoorway::isRemoved),
                "the pair they had open is still there");
        h.assertValueEqual(ItemEnergy.stored(player.getMainHandItem()), paid, "and nothing was charged");
        h.succeed();
    }

    @GameTest
    public void aWallBehindTheSavedPlaceMovesItsDoorwayRoundTheSpot(GameTestHelper h) {
        ServerPlayer player = player(h);
        settings();
        // The place faces south, so its doorway would be to the north: a wall is there
        for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy <= 3; dy++) h.setBlock(THERE.offset(dx, dy, -1), Blocks.STONE);
        ItemStack pad = temppad(100_000);
        Spot there = spotAt(h, THERE, "There");
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(there));
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        Vec3 start = player.position();
        act(player, TemppadActionPayload.OPEN, 0, "");
        h.assertTrue(TemppadGates.hasOpen(player), "it opens");
        TemppadDoorway far = doorway(player, TemppadDoorway.RETURN);
        double fromThePlace = far.position().distanceTo(new Vec3(there.x(), there.y(), there.z()));
        h.assertTrue(fromThePlace > 0.7 && fromThePlace < 1.3, "the doorway is beside the place: " + fromThePlace);
        h.assertTrue(Math.abs(far.getZ() - there.z()) < 1e-6, "to the side, not in the wall to the north: " + far.position());
        // Walk into it from the place and come out of the doorway in front, on its near side
        double side = far.getX() > there.x() ? -0.5 : 0.5;
        player.setPos(far.getX() + side, far.getY(), far.getZ());
        h.runAfterDelay(4, () -> {
            h.assertTrue(Math.abs(player.getX() - (start.x + 0.8)) < 0.6 && Math.abs(player.getZ() - start.z) < 0.6,
                    "walking in came out beside where they began (" + start + ") but is at " + player.position());
            h.succeed();
        });
    }

    @GameTest
    public void aPlaceWithoutRoomToStandOpensNothingAndCostsNothing(GameTestHelper h) {
        ServerPlayer player = player(h);
        settings();
        rock(h, THERE);
        ItemStack pad = temppad(100_000);
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(spotAt(h, THERE, "There")));
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        act(player, TemppadActionPayload.OPEN, 0, "");
        h.assertTrue(!TemppadGates.hasOpen(player), "a place inside solid stone does not open");
        h.assertValueEqual(ItemEnergy.stored(player.getMainHandItem()), 100_000L, "and costs nothing");
        h.succeed();
    }

    @GameTest
    public void aBlockedExitLeavesThePlayerWhereTheyAre(GameTestHelper h) {
        ServerPlayer player = player(h);
        settings();
        ItemStack pad = temppad(100_000);
        Spot there = spotAt(h, THERE, "There");
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(there));
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        Vec3 start = player.position();
        act(player, TemppadActionPayload.OPEN, 0, "");
        h.assertTrue(TemppadGates.hasOpen(player), "it opens while the place is free");
        // Then the place is built over, three blocks of stone above it as well
        rock(h, THERE);
        Vec3 nearCentre = new Vec3(start.x + 2.0, start.y, start.z);
        player.setPos(nearCentre.x - 0.5, nearCentre.y, nearCentre.z);
        h.runAfterDelay(4, () -> {
            h.assertTrue(player.position().distanceTo(new Vec3(there.x(), there.y(), there.z())) > 3.0, "they were not put inside the rock: " + player.position());
            h.succeed();
        });
    }

    @GameTest(maxTicks = 200)
    public void backLeadsToWhereTheyStoodBeforeTheLastDoorway(GameTestHelper h) {
        ServerPlayer player = player(h);
        settings();
        ItemStack pad = temppad(100_000);
        Spot there = spotAt(h, THERE, "There");
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(there));
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        h.assertTrue(Temppads.back(player.getMainHandItem()) == null, "nothing is remembered before the first doorway");
        act(player, TemppadActionPayload.BACK, 0, "");
        h.assertTrue(!TemppadGates.hasOpen(player), "Back with nothing remembered opens nothing");
        Vec3 start = player.position();
        act(player, TemppadActionPayload.OPEN, 0, "");
        player.setPos(start.x + 1.5, start.y, start.z);
        Vec3 leftFrom = player.position();
        h.runAfterDelay(4, () -> {
            Spot back = Temppads.back(player.getMainHandItem());
            h.assertTrue(back != null, "going through remembered where they stood");
            h.assertTrue(back.dimension().equals(h.getLevel().dimension()), "in this dimension");
            h.assertTrue(Math.abs(back.x() - leftFrom.x) < 1e-6 && Math.abs(back.y() - leftFrom.y) < 0.5 && Math.abs(back.z() - leftFrom.z) < 1e-6,
                    "where they stood: " + back + " but they stood at " + leftFrom);
            h.assertTrue(Math.abs(back.yaw() - (-90.0F)) < 1e-3, "facing the way they were facing");
        });
        // The pair closes after three seconds; Back then opens a new one to where they came from
        h.runAfterDelay(70, () -> {
            h.assertTrue(!TemppadGates.hasOpen(player), "the first pair has closed");
            long before = ItemEnergy.stored(player.getMainHandItem());
            act(player, TemppadActionPayload.BACK, 0, "");
            h.assertTrue(TemppadGates.hasOpen(player), "Back opens a pair");
            h.assertValueEqual(before - ItemEnergy.stored(player.getMainHandItem()), (long) COST, "for the same price");
            TemppadDoorway far = doorway(player, TemppadDoorway.RETURN);
            h.assertTrue(far.position().distanceTo(leftFrom) > 0.7 && far.position().distanceTo(leftFrom) < 1.3, "its far doorway is beside where they stood before: " + far.position());
            // Walk into the doorway in front of them (they are at the saved place, facing south: it is two blocks south)
            Vec3 near = doorway(player, TemppadDoorway.OUTGOING).position();
            player.setPos(near.x, near.y, near.z - 0.5);
        });
        h.runAfterDelay(76, () -> {
            h.assertTrue(Math.abs(player.getX() - leftFrom.x) < 0.05 && Math.abs(player.getZ() - leftFrom.z) < 0.05,
                    "they came out exactly where they had stood: " + player.position() + " but it was " + leftFrom);
            Spot back = Temppads.back(player.getMainHandItem());
            h.assertTrue(back != null && Math.abs(back.x() - there.x()) < 0.01 && Math.abs(back.z() - (there.z() + 1.5)) < 0.01,
                    "and Back now leads to where they stood at the saved place: " + back);
            h.succeed();
        });
    }

    @GameTest
    public void onlyTheOwnersTripsAreRemembered(GameTestHelper h) {
        ServerPlayer owner = player(h);
        settings();
        ItemStack pad = temppad(100_000);
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(spotAt(h, THERE, "There")));
        owner.setItemInHand(InteractionHand.MAIN_HAND, pad);
        ServerPlayer stranger = player(h);
        Vec3 start = owner.position();
        act(owner, TemppadActionPayload.OPEN, 0, "");
        stranger.setPos(start.x + 1.5, start.y, start.z);
        h.runAfterDelay(4, () -> {
            h.assertTrue(stranger.position().distanceTo(start) > 3.0, "the other player went through: " + stranger.position());
            h.assertTrue(Temppads.back(owner.getMainHandItem()) == null, "but the owner's Temppad does not remember their trip");
            h.succeed();
        });
    }

    @GameTest
    public void aPlaceTellsWhetherItIsClearBlockedUnloadedOrGone(GameTestHelper h) {
        ServerPlayer player = player(h);
        h.assertValueEqual(Temppads.reach(player, spotAt(h, THERE, "Clear")), Temppads.CLEAR, "open ground is clear");
        BlockPos rock = new BlockPos(5, 1, 9);
        rock(h, rock);
        h.assertValueEqual(Temppads.reach(player, spotAt(h, rock, "Rock")), Temppads.BLOCKED, "a place inside stone is blocked");
        h.assertValueEqual(Temppads.reach(player, new Spot("Far", h.getLevel().dimension(), 1_000_000.5, 64.0, 1_000_000.5, 0.0F)), Temppads.UNLOADED,
                "a chunk nobody has loaded is not checked (nothing is loaded just to look)");
        ResourceKey<Level> nowhere = ResourceKey.create(Registries.DIMENSION, Nexium.id("nowhere"));
        h.assertValueEqual(Temppads.reach(player, new Spot("Gone", nowhere, 0, 64, 0, 0)), Temppads.GONE, "a dimension that is not there is gone");
        h.succeed();
    }

    @GameTest
    public void theScreenPayloadAndTheRememberedPlaceSurviveTheNetworkAndTheDisk(GameTestHelper h) {
        Spot a = new Spot("Home", Level.OVERWORLD, 1.5, 64.0, -2.5, 90.0F), b = new Spot("Base", Level.NETHER, 12.5, 70.0, -3.25, 135.0F);
        Spot back = new Spot(Temppads.BACK_NAME, Level.END, 0.5, 49.0, 0.5, -45.0F);
        TemppadOpenPayload payload = new TemppadOpenPayload(true, 1, List.of(new TemppadOpenPayload.Place(a, Temppads.CLEAR), new TemppadOpenPayload.Place(b, Temppads.BLOCKED)),
                Optional.of(new TemppadOpenPayload.Place(back, Temppads.UNLOADED)), 32, 123_456L, 1_000_000L, true, 2000L, 100);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        TemppadOpenPayload.STREAM_CODEC.encode(buf, payload);
        h.assertTrue(payload.equals(TemppadOpenPayload.STREAM_CODEC.decode(buf)), "the screen's payload comes out of the network as it went in");
        TemppadOpenPayload bare = new TemppadOpenPayload(false, 0, List.of(), Optional.empty(), 32, 0L, 0L, false, 2000L, 100);
        RegistryFriendlyByteBuf buf2 = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        TemppadOpenPayload.STREAM_CODEC.encode(buf2, bare);
        h.assertTrue(bare.equals(TemppadOpenPayload.STREAM_CODEC.decode(buf2)), "also with no places and no Back");

        ItemStack pad = temppad(5_000);
        pad.set(ModComponents.TEMPPAD_SPOTS, List.of(a, b));
        pad.set(ModComponents.TEMPPAD_BACK, back);
        RegistryOps<net.minecraft.nbt.Tag> ops = RegistryOps.create(NbtOps.INSTANCE, h.getLevel().registryAccess());
        net.minecraft.nbt.Tag saved = ItemStack.CODEC.encodeStart(ops, pad).getOrThrow();
        ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        h.assertTrue(back.equals(Temppads.back(loaded)) && List.of(a, b).equals(Temppads.spots(loaded)), "the places and the remembered one are saved with the item");
        h.succeed();
    }
}
