package net.nexium.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.nexium.aiot.module.NexusLink;
import net.nexium.builder.BuilderItem;
import net.nexium.builder.BuilderService;
import net.nexium.builder.BuilderTier;
import net.nexium.drawer.DrawerBlockEntity;
import net.nexium.drawer.DrawerClickPayload;
import net.nexium.drawer.DrawerInteraction;
import net.nexium.drawer.DrawerWood;
import net.nexium.elevator.Elevators;
import net.nexium.energy.ItemEnergy;
import net.nexium.essentials.backpack.AutoTorch;
import net.nexium.essentials.backpack.BackpackContents;
import net.nexium.essentials.backpack.BackpackModuleType;
import net.nexium.essentials.backpack.BackpackModules;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.essentials.harvest.CropHarvest;
import net.nexium.essentials.slots.ExtraSlots;
import net.nexium.fluid.FluidTankItem;
import net.nexium.lock.LockRegistry;
import net.nexium.lock.LockRegistry.Lock;
import net.nexium.lock.Locks;
import net.nexium.lock.Protection;
import net.nexium.registry.ModBlocks;
import net.nexium.registry.ModComponents;
import net.nexium.registry.ModItems;
import net.nexium.tablet.StorageTabletItem;
import net.nexium.terminal.TerminalMenu;

/**
 * The Padlock: who it lets, what it covers, what it keeps strangers from building, and what Nexium asks a claim mod before it does for a
 * player. The claim mod is stood in for by {@link Claim}: listeners in the ordinary phase of Fabric's events, as another mod's would be,
 * that refuse every block and mob inside a box while one is set.
 */
public class LockGameTest {
    private static final BlockPos CHEST = new BlockPos(2, 1, 2);

    // ---------------------------------------------------------------- the stand-ins and helpers

    /** A claim mod: while {@link #over} has set an area, its listeners say no to everything in it, in the phase another mod would use. */
    private static final class Claim {
        private static boolean installed;
        private static AABB area;

        static void over(AABB box) {
            if (!installed) {
                installed = true;
                UseBlockCallback.EVENT.register((player, level, hand, hit) -> covers(hit.getBlockPos()) ? InteractionResult.FAIL : InteractionResult.PASS);
                AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> covers(pos) ? InteractionResult.FAIL : InteractionResult.PASS);
                PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !covers(pos));
                UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> covers(entity.blockPosition()) ? InteractionResult.FAIL : InteractionResult.PASS);
            }
            area = box;
        }

        static void lift() {
            area = null;
        }

        private static boolean covers(BlockPos pos) {
            return area != null && area.contains(Vec3.atCenterOf(pos));
        }
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        BlockPos stand = h.absolutePos(new BlockPos(5, 1, 5));
        player.snapTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0.0F, 0.0F);
        return player;
    }

    private static LockRegistry registry(GameTestHelper h) {
        return h.getLevel().getServer().overworld().getDataStorage().computeIfAbsent(LockRegistry.TYPE);
    }

    /** Takes the padlocks that stand in this test's area off: ones an earlier test left (the same blocks may stand in the same places), and this test's own at its end. */
    private static void clear(GameTestHelper h) {
        LockRegistry reg = registry(h);
        AABB area = h.getBounds().inflate(2);
        for (Lock lock : reg.all()) {
            if (lock.pos().dimension().equals(h.getLevel().dimension()) && area.contains(Vec3.atCenterOf(lock.pos().pos()))) reg.remove(lock.pos());
        }
    }

    /** A test body with this test's area free of padlocks before and after, and no claim over anything after. */
    private static void run(GameTestHelper h, Runnable body) {
        clear(h);
        try {
            body.run();
        } finally {
            Claim.lift();
            clear(h);
        }
    }

    private static Lock lockAt(GameTestHelper h, BlockPos rel) {
        return Locks.covering(h.getLevel(), h.absolutePos(rel));
    }

    /** A padlock put on by someone else (a made-up player), under the name the scoreboard knows them by. */
    private static void lockedBy(GameTestHelper h, BlockPos rel, String name) {
        BlockPos abs = h.absolutePos(rel);
        registry(h).put(new Lock(GlobalPos.of(h.getLevel().dimension(), abs), UUID.randomUUID(), name, BuiltInRegistries.BLOCK.getKey(h.getLevel().getBlockState(abs).getBlock())));
    }

    /** A real right-click on the top of the block with this stack in the hand. */
    private static InteractionResult click(GameTestHelper h, ServerPlayer player, BlockPos rel, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos abs = h.absolutePos(rel);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false);
        return player.gameMode.useItemOn(player, h.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
    }

    /** Sneak + right-click with the Padlock, which is what puts one on and takes it off. */
    private static InteractionResult padlock(GameTestHelper h, ServerPlayer player, BlockPos rel, ItemStack padlocks) {
        player.setShiftKeyDown(true);
        try {
            return click(h, player, rel, padlocks);
        } finally {
            player.setShiftKeyDown(false);
        }
    }

    private static int padlocksOnTheGround(GameTestHelper h, BlockPos rel) {
        int n = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(rel)).inflate(3))) {
            if (e.getItem().is(ModItems.PADLOCK)) n += e.getItem().getCount();
        }
        return n;
    }

    private static InteractionResult attack(GameTestHelper h, ServerPlayer player, BlockPos rel) {
        return AttackBlockCallback.EVENT.invoker().interact(player, h.getLevel(), InteractionHand.MAIN_HAND, h.absolutePos(rel), Direction.NORTH);
    }

    // ---------------------------------------------------------------- putting one on and taking it off

    @GameTest
    public void aPadlockLocksAChestAndUnlocksItAndIsGivenBack(GameTestHelper h) {
        run(h, () -> {
            h.setBlock(CHEST, Blocks.CHEST);
            ServerPlayer owner = player(h);
            ItemStack padlocks = new ItemStack(ModItems.PADLOCK, 2);

            // A plain right-click is the chest's own: it opens, and nothing is locked
            h.assertTrue(click(h, owner, CHEST, padlocks).consumesAction() && owner.containerMenu instanceof ChestMenu, "a plain click opens the chest");
            owner.closeContainer();
            h.assertTrue(lockAt(h, CHEST) == null && padlocks.getCount() == 2, "and puts no padlock on it");

            h.assertTrue(padlock(h, owner, CHEST, padlocks).consumesAction(), "sneaking, the click is the Padlock's");
            Lock lock = lockAt(h, CHEST);
            h.assertTrue(lock != null && lock.owner().equals(owner.getUUID()), "the chest is locked, to the player who did it");
            h.assertValueEqual(padlocks.getCount(), 1, "one Padlock is used up");
            h.assertFalse(owner.containerMenu instanceof ChestMenu, "and the chest did not open");

            h.assertTrue(padlock(h, owner, CHEST, padlocks).consumesAction(), "again, to take it off");
            h.assertTrue(lockAt(h, CHEST) == null, "unlocked");
            h.assertValueEqual(padlocks.getCount(), 2, "and the Padlock is back");
            h.succeed();
        });
    }

    @GameTest
    public void creativePlayersNeitherUseUpNorGetPadlocks(GameTestHelper h) {
        run(h, () -> {
            h.setBlock(CHEST, Blocks.CHEST);
            ServerPlayer owner = player(h);
            owner.setGameMode(GameType.CREATIVE);
            ItemStack padlocks = new ItemStack(ModItems.PADLOCK, 2);
            padlock(h, owner, CHEST, padlocks);
            h.assertTrue(lockAt(h, CHEST) != null, "locked");
            h.assertValueEqual(padlocks.getCount(), 2, "and none used up");
            padlock(h, owner, CHEST, padlocks);
            h.assertTrue(lockAt(h, CHEST) == null, "unlocked");
            h.assertValueEqual(padlocks.getCount(), 2, "and none given");
            h.succeed();
        });
    }

    @GameTest
    public void aPadlockFitsOnlyWhatHoldsThingsOrJoinsTheNetwork(GameTestHelper h) {
        run(h, () -> {
            BlockPos stone = new BlockPos(1, 1, 1), terminal = new BlockPos(3, 1, 1);
            h.setBlock(stone, Blocks.STONE);
            h.setBlock(terminal, ModBlocks.CRAFTING_TERMINAL);
            ServerPlayer owner = player(h);
            ItemStack padlocks = new ItemStack(ModItems.PADLOCK, 2);
            h.assertTrue(!padlock(h, owner, stone, padlocks).consumesAction(), "a plain block takes no padlock");
            h.assertTrue(lockAt(h, stone) == null && padlocks.getCount() == 2, "and none is used up");
            h.assertTrue(padlock(h, owner, terminal, padlocks).consumesAction() && lockAt(h, terminal) != null, "a Terminal, which has no block entity, does");
            h.succeed();
        });
    }

    @GameTest
    public void ironAndATripwireHookMakeAPadlock(GameTestHelper h) {
        ItemStack i = new ItemStack(Items.IRON_INGOT), t = new ItemStack(Items.TRIPWIRE_HOOK), e = ItemStack.EMPTY;
        List<ItemStack> grid = new ArrayList<>(List.of(e, i, e, i, t, i, i, i, i));
        CraftingInput input = CraftingInput.of(3, 3, grid);
        ItemStack made = h.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
        h.assertTrue(made.is(ModItems.PADLOCK) && made.getCount() == 1, "iron ingots around a tripwire hook make a Padlock");
        h.succeed();
    }

    // ---------------------------------------------------------------- who it lets

    @GameTest
    public void onlyTheOwnerOpensHitsAndBreaksAPadlockedChest(GameTestHelper h) {
        run(h, () -> {
            h.setBlock(CHEST, Blocks.CHEST);
            BlockPos abs = h.absolutePos(CHEST);
            ServerPlayer owner = player(h), stranger = player(h);
            padlock(h, owner, CHEST, new ItemStack(ModItems.PADLOCK));
            h.assertTrue(lockAt(h, CHEST) != null, "locked");

            h.assertTrue(click(h, stranger, CHEST, ItemStack.EMPTY) == InteractionResult.FAIL, "a stranger's click is refused");
            h.assertFalse(stranger.containerMenu instanceof ChestMenu, "so the chest does not open for them");
            h.assertTrue(attack(h, stranger, CHEST) == InteractionResult.FAIL, "a left click is refused too");
            h.assertFalse(Protection.canBreak(stranger, h.getLevel(), abs), "and asking whether they may break it says no");
            h.assertFalse(stranger.gameMode.destroyBlock(abs), "they cannot break it");
            h.assertTrue(h.getBlockState(CHEST).is(Blocks.CHEST), "which stands");

            h.assertTrue(click(h, owner, CHEST, ItemStack.EMPTY).consumesAction() && owner.containerMenu instanceof ChestMenu, "the owner opens it");
            owner.closeContainer();
            h.assertTrue(attack(h, owner, CHEST) == InteractionResult.PASS, "and hits it");
            h.assertTrue(owner.gameMode.destroyBlock(abs), "and breaks it");
            h.assertTrue(h.getBlockState(CHEST).isAir(), "it is gone");
            h.assertTrue(registry(h).get(GlobalPos.of(h.getLevel().dimension(), abs)) == null, "and so is its padlock");
            h.assertValueEqual(padlocksOnTheGround(h, CHEST), 1, "which comes back as an item");
            h.succeed();
        });
    }

    @GameTest
    public void theOwnersTeamIsLetInAndOthersAreNot(GameTestHelper h) {
        run(h, () -> {
            h.setBlock(CHEST, Blocks.CHEST);
            lockedBy(h, CHEST, "padlock_alice");
            ServerPlayer player = player(h);
            String name = player.getScoreboardName();
            Scoreboard scoreboard = h.getLevel().getScoreboard();
            PlayerTeam red = scoreboard.addPlayerTeam("nexium_lock_red");
            PlayerTeam blue = scoreboard.addPlayerTeam("nexium_lock_blue");
            try {
                h.assertFalse(Locks.mayUse(player, h.getLevel(), h.absolutePos(CHEST)), "with no team, a stranger is not let");
                scoreboard.addPlayerToTeam("padlock_alice", red);
                h.assertFalse(Locks.mayUse(player, h.getLevel(), h.absolutePos(CHEST)), "on no team while the owner is on one");
                scoreboard.addPlayerToTeam(name, blue);
                h.assertFalse(Locks.mayUse(player, h.getLevel(), h.absolutePos(CHEST)), "on another team");
                scoreboard.addPlayerToTeam(name, red);
                h.assertTrue(Locks.mayUse(player, h.getLevel(), h.absolutePos(CHEST)), "on the owner's team");
                h.assertTrue(click(h, player, CHEST, ItemStack.EMPTY).consumesAction() && player.containerMenu instanceof ChestMenu, "a team mate opens it");
                player.closeContainer();
                scoreboard.removePlayerFromTeam("padlock_alice", red);
                h.assertFalse(Locks.mayUse(player, h.getLevel(), h.absolutePos(CHEST)), "the owner left the team: it follows the team as it is now");
            } finally {
                scoreboard.removePlayerFromTeam(name);
                scoreboard.removePlayerFromTeam("padlock_alice");
                scoreboard.removePlayerTeam(red);
                scoreboard.removePlayerTeam(blue);
            }
            h.succeed();
        });
    }

    @GameTest
    public void operatorsPassPadlocksUnlessTheSettingIsOff(GameTestHelper h) {
        run(h, () -> {
            h.setBlock(CHEST, Blocks.CHEST);
            lockedBy(h, CHEST, "padlock_alice");
            ServerPlayer player = player(h);
            BlockPos abs = h.absolutePos(CHEST);
            h.assertFalse(Locks.bypass(player), "a test player is not an operator");
            h.assertFalse(Locks.mayUse(player, h.getLevel(), abs), "so the padlock keeps it out");
            boolean was = NexusConfig.get().padlockOpsBypass;
            var server = h.getLevel().getServer();
            // the test server's default operator level is 'none', so give this one the game master level the padlock asks for
            server.getPlayerList().op(player.nameAndId(), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
            try {
                h.assertTrue(Locks.bypass(player) && Locks.mayUse(player, h.getLevel(), abs), "an operator is let");
                h.assertTrue(click(h, player, CHEST, ItemStack.EMPTY).consumesAction(), "and opens it");
                player.closeContainer();
                NexusConfig.get().padlockOpsBypass = false;
                h.assertFalse(Locks.bypass(player) || Locks.mayUse(player, h.getLevel(), abs), "with the setting off, not even an operator");
            } finally {
                NexusConfig.get().padlockOpsBypass = was;
                server.getPlayerList().deop(player.nameAndId());
            }
            h.assertFalse(Locks.bypass(player), "and they are not one any more");
            h.succeed();
        });
    }

    // ---------------------------------------------------------------- what one covers

    private static void doubleChest(GameTestHelper h, BlockPos left, BlockPos right) {
        BlockState base = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        h.setBlock(left, base.setValue(ChestBlock.TYPE, ChestType.LEFT));
        h.setBlock(right, base.setValue(ChestBlock.TYPE, ChestType.RIGHT));
    }

    @GameTest
    public void aDoubleChestIsCoveredWholeAndTheLockStaysWithTheHalfLeft(GameTestHelper h) {
        run(h, () -> {
            BlockPos left = new BlockPos(1, 1, 2), right = new BlockPos(2, 1, 2);
            doubleChest(h, left, right);
            ServerPlayer owner = player(h), stranger = player(h);
            padlock(h, owner, left, new ItemStack(ModItems.PADLOCK));
            h.assertTrue(lockAt(h, left) != null && lockAt(h, right) != null, "locked from one half, both are covered");
            h.assertTrue(click(h, stranger, right, ItemStack.EMPTY) == InteractionResult.FAIL, "the other half is closed to a stranger");

            // The half that carries the padlock is broken: it moves to the half that is left, and is not given back
            h.assertTrue(owner.gameMode.destroyBlock(h.absolutePos(left)), "the owner breaks the locked half");
            h.assertTrue(lockAt(h, right) != null, "the other half is still padlocked");
            h.assertValueEqual(padlocksOnTheGround(h, right), 0, "and no Padlock came back");
            h.assertTrue(click(h, stranger, right, ItemStack.EMPTY) == InteractionResult.FAIL, "it is still closed to a stranger");
            h.assertTrue(owner.gameMode.destroyBlock(h.absolutePos(right)), "the owner breaks that one too");
            h.assertValueEqual(padlocksOnTheGround(h, right), 1, "now the Padlock comes back");
            h.succeed();
        });
    }

    @GameTest
    public void aDoubleChestIsUnlockedFromEitherHalf(GameTestHelper h) {
        run(h, () -> {
            BlockPos left = new BlockPos(1, 1, 2), right = new BlockPos(2, 1, 2);
            doubleChest(h, left, right);
            ServerPlayer owner = player(h);
            ItemStack padlocks = new ItemStack(ModItems.PADLOCK, 3);
            padlock(h, owner, left, padlocks);
            h.assertValueEqual(padlocks.getCount(), 2, "one used up for the pair");
            padlock(h, owner, right, padlocks);
            h.assertTrue(lockAt(h, left) == null && lockAt(h, right) == null, "the other half takes it off");
            h.assertValueEqual(padlocks.getCount(), 3, "and the Padlock is back");
            h.succeed();
        });
    }

    @GameTest
    public void aControllersPadlockCoversItsDrawersAndTheOnesAddedLater(GameTestHelper h) {
        run(h, () -> {
            BlockPos controller = new BlockPos(1, 1, 1), first = new BlockPos(2, 1, 1), second = new BlockPos(3, 1, 1), later = new BlockPos(4, 1, 1), lone = new BlockPos(1, 1, 4);
            h.setBlock(controller, ModBlocks.DRAWER_CONTROLLER);
            for (BlockPos pos : List.of(first, second, lone)) h.setBlock(pos, ModBlocks.DRAWERS.get(DrawerWood.OAK)[0]);
            ServerPlayer owner = player(h), stranger = player(h);
            ItemStack padlocks = new ItemStack(ModItems.PADLOCK, 3);

            padlock(h, owner, controller, padlocks);
            h.assertTrue(lockAt(h, controller) != null && lockAt(h, first) != null && lockAt(h, second) != null, "the controller and the drawers it gathers are covered");
            h.assertTrue(lockAt(h, lone) == null, "a drawer it does not reach is not");
            h.setBlock(later, ModBlocks.DRAWERS.get(DrawerWood.OAK)[0]);
            h.assertTrue(lockAt(h, later) != null, "and one added afterwards is");

            h.assertTrue(click(h, stranger, first, ItemStack.EMPTY) == InteractionResult.FAIL, "a stranger cannot use a covered drawer");
            h.assertTrue(click(h, stranger, lone, ItemStack.EMPTY) != InteractionResult.FAIL, "but the lone one is not covered");

            // The left click that takes items out, as the client sends it
            DrawerBlockEntity drawer = h.getBlockEntity(first, DrawerBlockEntity.class);
            try (Transaction tx = Transaction.openOuter()) {
                drawer.slot(0).insert(ItemVariant.of(Items.COBBLESTONE), 640, tx);
                tx.commit();
            }
            BlockPos abs = h.absolutePos(first);
            stranger.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() - 0.5, 0.0F, 0.0F);
            owner.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() - 0.5, 0.0F, 0.0F);
            DrawerInteraction.handleClick(stranger, new DrawerClickPayload(abs, 0));
            h.assertValueEqual(drawer.slot(0).getAmount(), 640L, "a stranger's left click takes nothing");
            DrawerInteraction.handleClick(owner, new DrawerClickPayload(abs, 0));
            h.assertValueEqual(drawer.slot(0).getAmount(), 640L - 64, "the owner's takes a stack");

            // A drawer under the controller's padlock is already covered: a second one does not go on it
            padlock(h, owner, first, padlocks);
            h.assertValueEqual(padlocks.getCount(), 2, "no second padlock is used on a covered drawer");

            padlock(h, owner, controller, padlocks);
            h.assertTrue(lockAt(h, first) == null && lockAt(h, later) == null, "taking the controller's off frees them all");
            h.assertTrue(click(h, stranger, first, ItemStack.EMPTY) != InteractionResult.FAIL, "and a stranger can use them again");
            h.succeed();
        });
    }

    @GameTest
    public void aPadlockLapsesWithItsBlockAndDoesNotCatchWhatIsPlacedThereLater(GameTestHelper h) {
        run(h, () -> {
            h.setBlock(CHEST, Blocks.CHEST);
            BlockPos abs = h.absolutePos(CHEST);
            ServerPlayer owner = player(h), stranger = player(h);
            padlock(h, owner, CHEST, new ItemStack(ModItems.PADLOCK));
            h.assertTrue(lockAt(h, CHEST) != null, "locked");
            // Gone some other way than a player breaking it (a blast, say)
            h.setBlock(CHEST, Blocks.AIR);
            h.assertTrue(lockAt(h, CHEST) == null, "the padlock is not on the empty space");
            h.assertTrue(registry(h).get(GlobalPos.of(h.getLevel().dimension(), abs)) == null, "and has been forgotten");

            // And with a chest placed there next, by the stranger, it is not the old owner's
            padlock(h, owner, CHEST, new ItemStack(ModItems.PADLOCK));
            h.assertTrue(lockAt(h, CHEST) == null, "nothing there to lock");
            h.setBlock(CHEST, Blocks.CHEST);
            padlock(h, owner, CHEST, new ItemStack(ModItems.PADLOCK));
            h.setBlock(CHEST, Blocks.AIR);
            // The entry is still in the registry (nobody looked): a chest put down there by right-click clears it first
            h.assertTrue(registry(h).get(GlobalPos.of(h.getLevel().dimension(), abs)) != null, "the old padlock is still on the books until someone looks");
            h.setBlock(new BlockPos(2, 0, 2), Blocks.STONE);
            click(h, stranger, new BlockPos(2, 0, 2), new ItemStack(Items.CHEST));
            h.assertTrue(h.getBlockState(CHEST).is(Blocks.CHEST), "the stranger's chest is placed");
            h.assertTrue(lockAt(h, CHEST) == null, "and it is theirs: the old padlock did not catch it");
            h.assertTrue(click(h, stranger, CHEST, ItemStack.EMPTY).consumesAction(), "they open it");
            stranger.closeContainer();
            h.succeed();
        });
    }

    @GameTest
    public void thePadlocksAreSavedWithTheWorld(GameTestHelper h) {
        LockRegistry reg = new LockRegistry();
        Lock lock = new Lock(GlobalPos.of(h.getLevel().dimension(), new BlockPos(5, 6, 7)), UUID.randomUUID(), "padlock_alice", BuiltInRegistries.BLOCK.getKey(Blocks.CHEST));
        Lock other = new Lock(GlobalPos.of(h.getLevel().dimension(), new BlockPos(-1, 64, 9)), UUID.randomUUID(), "padlock_bob", BuiltInRegistries.BLOCK.getKey(ModBlocks.CRAFTING_TERMINAL));
        reg.put(lock);
        reg.put(other);
        var codec = LockRegistry.TYPE.codec();
        var saved = codec.encodeStart(NbtOps.INSTANCE, reg).getOrThrow();
        LockRegistry loaded = codec.parse(NbtOps.INSTANCE, saved).getOrThrow();
        h.assertTrue(lock.equals(loaded.get(lock.pos())) && other.equals(loaded.get(other.pos())), "both come back as they were");
        h.assertValueEqual(loaded.all().size(), 2, "and only those");
        h.assertTrue(loaded.remove(lock.pos()) && !loaded.remove(lock.pos()), "one can be taken off");
        h.succeed();
    }

    // ---------------------------------------------------------------- what strangers may not build against it

    @GameTest
    public void strangersCannotBuildNetworkBlocksAgainstAPadlockedNetwork(GameTestHelper h) {
        run(h, () -> {
            BlockPos terminal = new BlockPos(1, 1, 1), connector = new BlockPos(2, 1, 1), chest = new BlockPos(3, 1, 1);
            h.setBlock(terminal, ModBlocks.CRAFTING_TERMINAL);
            h.setBlock(connector, ModBlocks.STORAGE_CONNECTOR);
            h.setBlock(chest, Blocks.CHEST);
            for (int x = 0; x <= 6; x++) for (int z = 0; z <= 6; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            ServerPlayer owner = player(h), stranger = player(h);
            padlock(h, owner, terminal, new ItemStack(ModItems.PADLOCK));
            h.assertTrue(lockAt(h, terminal) != null, "the Terminal is padlocked");

            BlockPos besideTerminal = new BlockPos(1, 1, 2), besideConnector = new BlockPos(2, 1, 2), far = new BlockPos(5, 1, 2);
            ItemStack connectors = new ItemStack(ModBlocks.STORAGE_CONNECTOR.asItem(), 8);
            ItemStack conduits = new ItemStack(ModItems.CONDUIT, 8);
            h.assertFalse(Protection.canPlace(stranger, h.getLevel(), h.absolutePos(besideTerminal), ModBlocks.STORAGE_CONNECTOR), "asking, a stranger may not put a connector against it");
            h.assertTrue(Protection.canPlace(stranger, h.getLevel(), h.absolutePos(besideTerminal), Blocks.STONE), "but a plain block is fine");
            h.assertTrue(Protection.canPlace(owner, h.getLevel(), h.absolutePos(besideTerminal), ModBlocks.STORAGE_CONNECTOR), "and the owner may");

            h.assertTrue(click(h, stranger, besideTerminal.below(), connectors) == InteractionResult.FAIL, "a stranger's connector against the Terminal is refused");
            h.assertTrue(h.getBlockState(besideTerminal).isAir(), "nothing was placed");
            h.assertTrue(click(h, stranger, besideConnector.below(), conduits) == InteractionResult.FAIL, "so is a conduit against the network's connector");
            h.assertTrue(h.getBlockState(besideConnector).isAir(), "nothing was placed");
            h.assertTrue(click(h, stranger, far.below(), connectors).consumesAction() && h.getBlockState(far).is(ModBlocks.STORAGE_CONNECTOR), "a connector far from it is placed");
            h.assertTrue(click(h, stranger, besideTerminal.below(), new ItemStack(Items.STONE)).consumesAction() && h.getBlockState(besideTerminal).is(Blocks.STONE), "and so is a plain block against it");

            h.assertTrue(click(h, owner, besideConnector.below(), conduits).consumesAction() && h.getBlockState(besideConnector).is(ModBlocks.CONDUIT_BUNDLE), "the owner builds on to their own network");
            h.succeed();
        });
    }

    @GameTest
    public void strangersCannotPutAHopperOrARailAgainstAPadlockedChest(GameTestHelper h) {
        run(h, () -> {
            BlockPos chest = new BlockPos(2, 1, 2);
            for (int x = 0; x <= 6; x++) for (int z = 0; z <= 6; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            h.setBlock(chest, Blocks.CHEST);
            ServerPlayer owner = player(h), stranger = player(h);
            padlock(h, owner, chest, new ItemStack(ModItems.PADLOCK));
            h.assertTrue(lockAt(h, chest) != null, "the chest is padlocked");

            BlockPos west = new BlockPos(1, 1, 2), east = new BlockPos(3, 1, 2), north = new BlockPos(2, 1, 1), far = new BlockPos(5, 1, 2);
            h.assertTrue(click(h, stranger, west.below(), new ItemStack(Items.HOPPER)) == InteractionResult.FAIL, "a stranger's hopper against the chest is refused");
            h.assertTrue(h.getBlockState(west).isAir(), "nothing was placed");
            h.assertTrue(click(h, stranger, east.below(), new ItemStack(Items.RAIL)) == InteractionResult.FAIL, "so is a rail, for a hopper minecart");
            h.assertTrue(click(h, stranger, east.below(), new ItemStack(Items.POWERED_RAIL)) == InteractionResult.FAIL, "and any other rail");
            h.assertTrue(h.getBlockState(east).isAir(), "nothing was placed");
            h.assertFalse(Protection.canPlace(stranger, h.getLevel(), h.absolutePos(west), Blocks.HOPPER), "asking says the same");

            h.assertTrue(click(h, stranger, far.below(), new ItemStack(Items.HOPPER)).consumesAction() && h.getBlockState(far).is(Blocks.HOPPER), "a hopper away from it is placed");
            h.assertTrue(click(h, owner, west.below(), new ItemStack(Items.HOPPER)).consumesAction() && h.getBlockState(west).is(Blocks.HOPPER), "the owner puts a hopper against their own chest");
            h.assertTrue(click(h, owner, north.below(), new ItemStack(Items.RAIL)).consumesAction() && h.getBlockState(north).is(Blocks.RAIL), "and a rail");
            h.succeed();
        });
    }

    // ---------------------------------------------------------------- remote ways in

    @GameTest
    public void aTabletAndANexusLinkDoNotOpenAPadlockedTerminalForStrangers(GameTestHelper h) {
        run(h, () -> {
            BlockPos terminal = new BlockPos(1, 1, 1);
            h.setBlock(terminal, ModBlocks.CRAFTING_TERMINAL);
            GlobalPos link = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(terminal));
            ServerPlayer owner = player(h), stranger = player(h);
            padlock(h, owner, terminal, new ItemStack(ModItems.PADLOCK));

            ItemStack tablet = new ItemStack(ModItems.CRAFTING_TABLET);
            tablet.set(ModComponents.TERMINAL_LINK, link);
            ItemStack cell = new ItemStack(ModItems.IRON_CELL);
            cell.set(ModComponents.BATTERY_CHARGE, 10_000L);
            ItemEnergy.setCell(tablet, cell);

            stranger.setItemInHand(InteractionHand.MAIN_HAND, tablet);
            h.assertTrue(tablet.getItem().use(h.getLevel(), stranger, InteractionHand.MAIN_HAND) == InteractionResult.FAIL, "a stranger's tablet does not open it");
            h.assertFalse(stranger.containerMenu instanceof TerminalMenu, "no screen");
            h.assertValueEqual(ItemEnergy.stored(tablet), 10_000L, "and costs nothing");
            h.assertTrue(NexusLink.network(stranger, link) == null, "nor does a Nexus Link reach its network");

            ItemStack ownersTablet = tablet.copy();
            owner.setItemInHand(InteractionHand.MAIN_HAND, ownersTablet);
            h.assertTrue(ownersTablet.getItem().use(h.getLevel(), owner, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS && owner.containerMenu instanceof TerminalMenu, "the owner's does");
            h.assertTrue(NexusLink.network(owner, link) != null, "and so does their Nexus Link");
            h.succeed();
        });
    }

    @GameTest
    public void aPadlockedElevatorDoesNotCarryAStranger(GameTestHelper h) {
        run(h, () -> {
            BlockPos low = new BlockPos(1, 1, 1), high = low.above(3);
            h.setBlock(low, ModBlocks.ELEVATOR);
            h.setBlock(high, ModBlocks.ELEVATOR);
            ServerPlayer owner = player(h), stranger = player(h);
            padlock(h, owner, low, new ItemStack(ModItems.PADLOCK));
            h.assertTrue(lockAt(h, low) != null, "the elevator is padlocked");
            BlockPos abs = h.absolutePos(low);
            stranger.snapTo(abs.getX() + 0.5, abs.getY() + 0.25, abs.getZ() + 0.5, 0.0F, 0.0F);
            owner.snapTo(abs.getX() + 0.5, abs.getY() + 0.25, abs.getZ() + 0.5, 0.0F, 0.0F);
            h.assertFalse(Elevators.go(stranger, abs, abs.getY() + 3), "a stranger is not carried");
            h.assertTrue(stranger.getY() < abs.getY() + 1, "they stay where they are");
            h.assertTrue(Elevators.go(owner, abs, abs.getY() + 3), "the owner is");
            h.succeed();
        });
    }

    // ---------------------------------------------------------------- asking the mods that guard blocks

    private static void wheat(GameTestHelper h, BlockPos rel, int age) {
        h.setBlock(rel.below(), Blocks.FARMLAND);
        h.setBlock(rel, ((CropBlock) Blocks.WHEAT).getStateForAge(age));
    }

    @GameTest
    public void aClaimThatSaysNoIsHeardBeforeACropIsHarvested(GameTestHelper h) {
        run(h, () -> {
            BlockPos one = new BlockPos(1, 2, 3), two = new BlockPos(2, 2, 3), three = new BlockPos(3, 2, 3);
            for (BlockPos pos : List.of(one, two, three)) wheat(h, pos, 7);
            ServerPlayer player = player(h);
            Claim.over(new AABB(h.absolutePos(three)));

            h.assertTrue(click(h, player, three, ItemStack.EMPTY) == InteractionResult.FAIL, "a click on a crop in the claim is refused");
            h.assertBlockProperty(three, CropBlock.AGE, 7);
            h.assertTrue(click(h, player, one, ItemStack.EMPTY).consumesAction(), "and one outside it is taken");
            h.assertBlockProperty(one, CropBlock.AGE, 0);

            h.assertValueEqual(CropHarvest.harvest(h.getLevel(), player, h.absolutePos(two), true), 1, "a whole patch is harvested but for the part in the claim");
            h.assertBlockProperty(two, CropBlock.AGE, 0);
            h.assertBlockProperty(three, CropBlock.AGE, 7);

            Claim.lift();
            h.assertValueEqual(CropHarvest.harvest(h.getLevel(), player, h.absolutePos(three), true), 1, "with the claim gone it is harvested");
            h.assertBlockProperty(three, CropBlock.AGE, 0);
            h.succeed();
        });
    }

    @GameTest
    public void askingTheClaimNeverMakesNexiumDoItsWork(GameTestHelper h) {
        run(h, () -> {
            BlockPos crop = new BlockPos(1, 2, 3), drawerPos = new BlockPos(3, 1, 1);
            wheat(h, crop, 7);
            h.setBlock(drawerPos, ModBlocks.DRAWERS.get(DrawerWood.OAK)[0]);
            DrawerBlockEntity drawer = h.getBlockEntity(drawerPos, DrawerBlockEntity.class);
            try (Transaction tx = Transaction.openOuter()) {
                drawer.slot(0).insert(ItemVariant.of(Items.COBBLESTONE), 640, tx);
                tx.commit();
            }
            ServerPlayer player = player(h);
            h.assertTrue(Protection.canClick(player, h.getLevel(), h.absolutePos(crop)), "nothing says no to a click on a ripe crop");
            h.assertBlockProperty(crop, CropBlock.AGE, 7);
            h.assertTrue(Protection.canAttack(player, h.getLevel(), h.absolutePos(drawerPos), Direction.NORTH), "or to a hit on a drawer");
            h.assertValueEqual(drawer.slot(0).getAmount(), 640L, "and neither did anything: asking is not doing");
            h.assertFalse(Protection.probing(), "the question is over");
            h.succeed();
        });
    }

    @GameTest
    public void aClaimThatSaysNoKeepsADrawerClosedToLeftClicks(GameTestHelper h) {
        run(h, () -> {
            BlockPos drawerPos = new BlockPos(2, 1, 1);
            h.setBlock(drawerPos, ModBlocks.DRAWERS.get(DrawerWood.OAK)[0]);
            DrawerBlockEntity drawer = h.getBlockEntity(drawerPos, DrawerBlockEntity.class);
            try (Transaction tx = Transaction.openOuter()) {
                drawer.slot(0).insert(ItemVariant.of(Items.COBBLESTONE), 640, tx);
                tx.commit();
            }
            ServerPlayer player = player(h);
            BlockPos abs = h.absolutePos(drawerPos);
            player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() - 0.5, 0.0F, 0.0F);
            Claim.over(new AABB(abs));
            DrawerInteraction.handleClick(player, new DrawerClickPayload(abs, 0));
            h.assertValueEqual(drawer.slot(0).getAmount(), 640L, "nothing comes out of a drawer in a claim");
            Claim.lift();
            DrawerInteraction.handleClick(player, new DrawerClickPayload(abs, 0));
            h.assertValueEqual(drawer.slot(0).getAmount(), 640L - 64, "and a stack does once it is not");
            h.succeed();
        });
    }

    @GameTest
    public void theBuilderBuildsNothingInAClaimAndKeepsItsBlocks(GameTestHelper h) {
        run(h, () -> {
            for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            ServerPlayer player = player(h);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuilderItem.of(BuilderTier.IRON)));
            player.getInventory().add(new ItemStack(Items.STONE, 20));
            BlockPos center = h.absolutePos(new BlockPos(2, 1, 2));

            Claim.over(h.getBounds());
            h.assertValueEqual(BuilderService.build(h.getLevel(), player, player.getMainHandItem(), center, Direction.UP), 0, "nothing is built in a claim");
            h.assertTrue(h.getBlockState(new BlockPos(2, 2, 2)).isAir(), "so there is no block there");
            h.assertValueEqual(countOf(player, Items.STONE), 20, "and no stone was taken");
            h.assertValueEqual(player.getMainHandItem().getDamageValue(), 0, "or durability");

            Claim.lift();
            h.assertValueEqual(BuilderService.build(h.getLevel(), player, player.getMainHandItem(), center, Direction.UP), 9, "without it, the whole face");

            Claim.over(h.getBounds());
            h.assertValueEqual(BuilderService.undo(player), 0, "taking it back is a break, which the claim refuses too");
            h.assertTrue(h.getBlockState(new BlockPos(2, 2, 2)).is(Blocks.STONE), "so the blocks stand");
            h.succeed();
        });
    }

    private static int countOf(ServerPlayer player, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(item)) n += player.getInventory().getItem(i).getCount();
        return n;
    }

    @GameTest
    public void aFluidTankDoesNotScoopOrPourWhereAClaimSaysNo(GameTestHelper h) {
        run(h, () -> {
            BlockPos water = h.absolutePos(new BlockPos(1, 2, 1)), stone = h.absolutePos(new BlockPos(3, 2, 3));
            h.getLevel().setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
            h.getLevel().setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
            ServerPlayer player = player(h);
            ItemStack tank = new ItemStack(ModItems.IRON_FLUID_TANK);
            BlockHitResult source = new BlockHitResult(Vec3.atCenterOf(water), Direction.UP, water, false);

            Claim.over(new AABB(water));
            h.assertFalse(FluidTankItem.scoop(h.getLevel(), player, tank, source), "the tank does not scoop water in a claim");
            h.assertTrue(h.getLevel().getBlockState(water).getFluidState().isSource(), "which stays");
            Claim.lift();
            h.assertTrue(FluidTankItem.scoop(h.getLevel(), player, tank, source), "and does once it is not");
            h.assertValueEqual(FluidTankItem.contents(tank).amount(), FluidConstants.BUCKET, "a bucket");

            // Pouring goes on the far side of the block that was clicked: that spot is asked, not only the block
            BlockHitResult onStone = new BlockHitResult(Vec3.atCenterOf(stone), Direction.UP, stone, false);
            Claim.over(new AABB(stone.above()));
            h.assertFalse(FluidTankItem.pour(h.getLevel(), player, tank, onStone), "it does not pour where a claim says no");
            h.assertTrue(h.getLevel().getBlockState(stone.above()).isAir(), "so nothing flows");
            h.assertValueEqual(FluidTankItem.contents(tank).amount(), FluidConstants.BUCKET, "and the bucket stays in the tank");
            Claim.lift();
            h.assertTrue(FluidTankItem.pour(h.getLevel(), player, tank, onStone), "and it does once it is not");
            h.succeed();
        });
    }

    @GameTest
    public void aClaimThatSaysNoKeepsAMobFromBeingPickedUp(GameTestHelper h) {
        run(h, () -> {
            Cow cow = h.spawn(EntityTypes.COW, new BlockPos(2, 1, 2));
            ServerPlayer player = player(h);
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Claim.over(new AABB(cow.blockPosition()).inflate(2));
            InteractionResult refused = UseEntityCallback.EVENT.invoker().interact(player, h.getLevel(), InteractionHand.MAIN_HAND, cow, null);
            h.assertTrue(refused == InteractionResult.FAIL && !cow.isRemoved(), "a mob in a claim is left where it is");
            Claim.lift();
            InteractionResult taken = UseEntityCallback.EVENT.invoker().interact(player, h.getLevel(), InteractionHand.MAIN_HAND, cow, null);
            h.assertTrue(taken.consumesAction() && cow.isRemoved(), "and picked up once it is not");
            player.setShiftKeyDown(false);
            h.succeed();
        });
    }

    // ---------------------------------------------------------------- the Auto Torch module

    private static void room(ServerLevel level, BlockPos origin, int min, int max) {
        for (int x = min - 1; x <= max + 1; x++) {
            for (int z = min - 1; z <= max + 1; z++) {
                for (int y = -1; y <= 4; y++) {
                    boolean inside = x >= min && x <= max && z >= min && z <= max && y >= 0 && y <= 3;
                    level.setBlock(origin.offset(x, y, z), inside ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2);
                }
            }
        }
    }

    private static boolean chunksLoaded(ServerLevel level, BlockPos origin, int radius) {
        for (int cx = (origin.getX() - radius) >> 4; cx <= (origin.getX() + radius) >> 4; cx++) {
            for (int cz = (origin.getZ() - radius) >> 4; cz <= (origin.getZ() + radius) >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null || !chunk.isLightCorrect()) return false;
            }
        }
        return true;
    }

    private static void forceChunks(ServerLevel level, BlockPos origin, int radius, boolean on) {
        for (int cx = (origin.getX() - radius) >> 4; cx <= (origin.getX() + radius) >> 4; cx++) {
            for (int cz = (origin.getZ() - radius) >> 4; cz <= (origin.getZ() + radius) >> 4; cz++) level.setChunkForced(cx, cz, on);
        }
    }

    private static int torchesAround(ServerLevel level, BlockPos origin, int radius) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius), origin.offset(radius, radius, radius))) {
            if (level.getBlockState(pos).is(Blocks.TORCH)) n++;
        }
        return n;
    }

    @GameTest(environment = "nexium:isolated", padding = 40, maxTicks = 200)
    public void autoTorchPlacesNoTorchWhereAClaimSaysNo(GameTestHelper h) {
        clear(h);
        ServerPlayer player = player(h);
        ServerLevel level = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(4, 2, 4));
        player.setPos(Vec3.atBottomCenterOf(origin));
        ItemStack backpack = new ItemStack(net.nexium.essentials.registry.ModItems.BACKPACK);
        List<ItemStack> modules = new ArrayList<>();
        modules.add(new ItemStack(net.nexium.essentials.registry.ModItems.BACKPACK_MODULES.get(BackpackModuleType.AUTO_TORCH)));
        while (modules.size() < BackpackModules.SLOTS) modules.add(ItemStack.EMPTY);
        BackpackModules.setSlots(backpack, modules);
        List<ItemStack> slots = new ArrayList<>();
        for (int i = 0; i < BackpackContents.SIZE; i++) slots.add(ItemStack.EMPTY);
        slots.set(0, new ItemStack(Items.TORCH, 32));
        BackpackContents.write(backpack, slots);
        ExtraSlots.of(player).setItem(ExtraSlots.BACKPACK, backpack);
        h.startSequence()
                .thenExecute(() -> forceChunks(level, origin, 20, true))
                .thenWaitUntil(() -> h.assertTrue(chunksLoaded(level, origin, 20), "waiting for the chunks around the room"))
                .thenExecute(() -> {
                    room(level, origin, -6, 6);
                    Claim.over(new AABB(origin).inflate(30));
                    h.assertValueEqual(AutoTorch.sweepNow(player), 0, "in a claim, a sweep places no torch");
                    h.assertValueEqual(torchesAround(level, origin, 32), 0, "so none stands");
                    h.assertValueEqual(BackpackContents.count(ExtraSlots.of(player).backpack(), Items.TORCH), 32, "and none was taken from the Backpack");
                    Claim.lift();
                    h.assertTrue(AutoTorch.sweepNow(player) >= 1, "without the claim it places them");
                })
                .thenExecute(() -> {
                    forceChunks(level, origin, 20, false);
                    Claim.lift();
                    clear(h);
                })
                .thenSucceed();
    }
}
