package net.nexium.lock;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoubleBlockCombiner;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.scores.PlayerTeam;
import net.nexium.conduit.ConduitBundleBlock;
import net.nexium.conduit.ConduitItem;
import net.nexium.dimension.DimensionalOutputBlock;
import net.nexium.drawer.ControllerSlaveBlock;
import net.nexium.drawer.DrawerControllerBlock;
import net.nexium.drawer.DrawerControllerBlockEntity;
import net.nexium.drawer.FacingDrawerBlock;
import net.nexium.essentials.assembler.FarmAssemblerBlock;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.fluid.FluidIntakeBlock;
import net.nexium.lock.LockRegistry.Lock;
import net.nexium.network.NetworkBlock;
import net.nexium.network.StorageNetwork;
import net.nexium.registry.ModBlocks;
import org.jetbrains.annotations.Nullable;

/**
 * Padlocks: who may open, fill, empty and break a block. A padlock belongs to the player who put it on, and to the vanilla scoreboard team
 * that player is on: only they (and server operators, unless {@code padlockOpsBypass} is off) may use or break the block, and nobody else
 * may build Nexium network blocks, conduits or drawers against it or against a network it belongs to, or put a hopper or a rail (for a
 * hopper minecart) against it.
 *
 * <p>What a padlock covers: the block itself; both halves of a double chest; and every drawer a padlocked Drawer Controller gathers (so one
 * padlock on the controller protects a whole wall, including drawers added later). What it does not cover: hoppers and rails that were
 * there first, other mods' pipes and machines that move items on their own, pistons and explosions. Those are for a claim mod, which Nexium
 * asks before it builds or breaks ({@link Protection}).
 */
public final class Locks {
    /** What a sneak + right-click with the Padlock came to. */
    public enum Result { LOCKED, UNLOCKED, CANNOT, DENIED, COVERED }

    private Locks() {}

    private static @Nullable LockRegistry registry(Level level) {
        MinecraftServer server = level.getServer();
        return server == null ? null : server.overworld().getDataStorage().computeIfAbsent(LockRegistry.TYPE);
    }

    /** Whether the world has no padlock at all (the common case, which every check leaves at once). */
    public static boolean none(Level level) {
        LockRegistry reg = registry(level);
        return reg == null || reg.isEmpty();
    }

    private static GlobalPos key(Level level, BlockPos pos) {
        return GlobalPos.of(level.dimension(), pos.immutable());
    }

    private static Identifier idOf(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock());
    }

    // ---- What is padlocked --------------------------------------------------------------------------

    /** The other half of a double chest, or null for any other block. */
    private static @Nullable BlockPos partner(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock) || ChestBlock.getBlockType(state) == DoubleBlockCombiner.BlockType.SINGLE) return null;
        return pos.relative(ChestBlock.getConnectedDirection(state));
    }

    /** The padlock put on exactly this block, if it is still on it; one that is not goes from the registry. */
    private static @Nullable Lock entry(Level level, LockRegistry reg, BlockPos pos) {
        GlobalPos key = key(level, pos);
        Lock lock = reg.get(key);
        if (lock == null) return null;
        // Not looked at in a chunk that is not loaded (that would load it); it is checked when it is
        if (!level.isLoaded(pos)) return lock;
        if (!idOf(level.getBlockState(pos)).equals(lock.block())) {
            reg.remove(key);
            return null;
        }
        return lock;
    }

    /** Where the padlock that sits on this block is: here, or on the other half of a double chest; null if there is none. */
    private static @Nullable BlockPos entryPos(Level level, LockRegistry reg, BlockPos pos) {
        if (entry(level, reg, pos) != null) return pos;
        BlockPos other = partner(level, pos);
        return other != null && entry(level, reg, other) != null ? other : null;
    }

    /** The padlock that protects this block: its own, its other half's, or its controller's (a drawer), or null. */
    public static @Nullable Lock covering(Level level, BlockPos pos) {
        LockRegistry reg = registry(level);
        return reg == null || reg.isEmpty() ? null : covering(level, reg, pos);
    }

    private static @Nullable Lock covering(Level level, LockRegistry reg, BlockPos pos) {
        BlockPos at = entryPos(level, reg, pos);
        if (at != null) return reg.get(key(level, at));
        if (level.getBlockState(pos).getBlock() instanceof FacingDrawerBlock) {
            for (Lock lock : reg.all()) {
                if (!lock.pos().dimension().equals(level.dimension())) continue;
                BlockPos controllerPos = lock.pos().pos();
                if (!level.isLoaded(controllerPos) || !(level.getBlockEntity(controllerPos) instanceof DrawerControllerBlockEntity controller)) continue;
                if (entry(level, reg, controllerPos) != null && controller.clusterPositions().contains(pos)) return lock;
            }
        }
        return null;
    }

    /** Whether a padlock can be put on this block: one with a block entity (a chest, drawer, machine) or a network block (a Terminal). */
    public static boolean lockable(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getBlock() instanceof ConduitBundleBlock) return false;
        return level.getBlockEntity(pos) != null || state.getBlock() instanceof NetworkBlock;
    }

    // ---- Who may ----------------------------------------------------------------------------------

    /** Whether the player is a server operator and the server lets operators past padlocks. */
    public static boolean bypass(Player player) {
        return NexusConfig.get().padlockOpsBypass && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    /** Whether the player may use, break and take off this padlock: its owner, anyone on the owner's team, an operator. */
    public static boolean allows(Player player, Lock lock) {
        if (player.getUUID().equals(lock.owner()) || bypass(player)) return true;
        PlayerTeam mine = player.getTeam();
        if (mine == null) return false;
        // Teams hold names, so the owner's team is looked up by the name they had when they put the padlock on, even when they are away
        PlayerTeam theirs = player.level().getScoreboard().getPlayersTeam(lock.ownerName());
        return theirs != null && theirs.getName().equals(mine.getName());
    }

    /** Whether this player may use, fill, empty and break the block at {@code pos}: it has no padlock, or the padlock lets them. */
    public static boolean mayUse(Player player, Level level, BlockPos pos) {
        Lock lock = covering(level, pos);
        return lock == null || allows(player, lock);
    }

    /** Tells the player that this is padlocked, with the sound of a locked chest. */
    public static void refuse(ServerPlayer player, Lock lock, BlockPos pos) {
        player.sendOverlayMessage(Component.translatable("message.nexium.padlock.denied", lock.ownerName()).withStyle(ChatFormatting.RED));
        player.level().playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.6F, 1.0F);
    }

    /** The same for a block the player is not at (the terminal of a tablet): the sound is where the player is. */
    public static void refuseFromAfar(ServerPlayer player, Lock lock) {
        player.sendOverlayMessage(Component.translatable("message.nexium.padlock.denied", lock.ownerName()).withStyle(ChatFormatting.RED));
        player.level().playSound(null, player.blockPosition(), SoundEvents.CHEST_LOCKED, SoundSource.PLAYERS, 0.6F, 1.0F);
    }

    // ---- Putting one on and taking it off ---------------------------------------------------------

    /**
     * What a sneak + right-click with the Padlock does to the block at {@code pos}: puts one on, takes the one that is there off (for those
     * it lets), or says why it does neither. The padlock item itself is dealt with by the caller.
     */
    public static Result toggle(ServerPlayer player, ServerLevel level, BlockPos pos) {
        LockRegistry reg = registry(level);
        if (reg == null) return Result.CANNOT;
        BlockPos at = entryPos(level, reg, pos);
        if (at != null) {
            Lock lock = reg.get(key(level, at));
            if (lock == null || !allows(player, lock)) return Result.DENIED;
            reg.remove(key(level, at));
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 1.3F);
            return Result.UNLOCKED;
        }
        Lock cover = covering(level, reg, pos);
        if (cover != null) return allows(player, cover) ? Result.COVERED : Result.DENIED;
        if (!lockable(level, pos)) return Result.CANNOT;
        reg.put(new Lock(key(level, pos), player.getUUID(), player.getScoreboardName(), idOf(level.getBlockState(pos))));
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 1.3F);
        return Result.LOCKED;
    }

    /**
     * A block that carried a padlock has been broken (by a player the padlock let): the padlock goes with it, to the other half if it was a half
     * of a double chest that still stands. Returns whether it is gone, so the caller can drop the padlock item.
     */
    public static boolean broken(ServerLevel level, BlockPos pos, BlockState before) {
        LockRegistry reg = registry(level);
        if (reg == null || reg.isEmpty()) return false;
        Lock lock = reg.get(key(level, pos));
        if (lock == null || !idOf(before).equals(lock.block())) return false;
        reg.remove(key(level, pos));
        if (before.getBlock() instanceof ChestBlock && ChestBlock.getBlockType(before) != DoubleBlockCombiner.BlockType.SINGLE) {
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(before));
            if (level.isLoaded(other) && idOf(level.getBlockState(other)).equals(lock.block())) {
                reg.put(new Lock(key(level, other), lock.owner(), lock.ownerName(), lock.block()));
                return false;
            }
        }
        return true;
    }

    // ---- Building against someone else's ----------------------------------------------------------

    /** The block this item would place, as far as the padlock guard is concerned (the Conduit is not a block item), or null. */
    public static @Nullable Block placing(ItemStack stack) {
        if (stack.getItem() instanceof BlockItem item) return item.getBlock();
        if (stack.getItem() instanceof ConduitItem) return ModBlocks.CONDUIT_BUNDLE;
        return null;
    }

    /** Blocks that join a network, a drawer wall or what stands next to them, and so reach into whatever they touch. */
    public static boolean joins(Block block) {
        return block instanceof NetworkBlock || block instanceof ConduitBundleBlock || block instanceof FacingDrawerBlock
                || block instanceof ControllerSlaveBlock || block instanceof DrawerControllerBlock
                || block instanceof FluidIntakeBlock || block instanceof DimensionalOutputBlock || block instanceof FarmAssemblerBlock;
    }

    /** Blocks that take items out of what they touch on their own: a hopper, and a rail (a hopper minecart on it empties what is above). */
    public static boolean drains(Block block) {
        return block instanceof net.minecraft.world.level.block.HopperBlock || block instanceof net.minecraft.world.level.block.BaseRailBlock;
    }

    /**
     * Whether this player may put {@code block} at {@code place}: a block that joins networks and drawer walls is not let go against a padlocked
     * block or a network with a padlock on it that is not theirs, where it could take what is inside, and a hopper or a rail not against a
     * padlocked block that is not theirs. Returns the padlock in the way, or null.
     */
    public static @Nullable Lock blockedBy(Player player, Level level, BlockPos place, Block block) {
        boolean joins = joins(block);
        if (!joins && !drains(block)) return null;
        LockRegistry reg = registry(level);
        if (reg == null || reg.isEmpty()) return null;
        for (Direction side : Direction.values()) {
            BlockPos next = place.relative(side);
            Lock cover = covering(level, reg, next);
            if (cover != null && !allows(player, cover)) return cover;
            // A hopper or rail reaches only the blocks it touches; a network block reaches the whole network
            if (!joins || !StorageNetwork.linksNetwork(level.getBlockState(next).getBlock())) continue;
            StorageNetwork network = StorageNetwork.find(level, next);
            if (network == null) continue;
            for (BlockPos node : network.nodes()) {
                Lock lock = covering(level, reg, node);
                if (lock != null && !allows(player, lock)) return lock;
            }
        }
        return null;
    }

    /** Forgets a padlock left behind where this block is about to be placed (its block is gone); the lookup does it. */
    public static void forgetStale(Level level, BlockPos place) {
        LockRegistry reg = registry(level);
        if (reg != null && !reg.isEmpty()) entry(level, reg, place);
    }
}
