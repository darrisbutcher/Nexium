package net.nexium.aiot.module;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.nexium.Nexium;
import net.nexium.aiot.AiotItem;
import net.nexium.essentials.bedrock.BedrockBreaking;
import net.nexium.essentials.config.NexusConfig;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Vein mining (the Vein Mine key, no module) and the 3x3 Mining module. When a player mines a block with a tool that vein mines or an AIOT that has
 * a module on, the extra blocks are mined as if the player had mined each one: same drops (Fortune, Silk Touch, a Nexus Link), 1 durability each, spawn
 * protection and the like respected. Sneaking mines just the one block.
 * <ul>
 *   <li><b>Vein mining</b>, with any tool or an empty hand, for any block the tool is right for, stone included, and for grasses,
 *       ferns, bushes and leaf litter ({@code #nexium:vein_plants}, which vein together as one kind), blocks with contents too (chests,
 *       hoppers, conduits, machines: they drop what they hold as usual); never those in {@code #nexium:vein_excluded} (empty unless a data pack fills it) or those on the config's {@code veinBlacklist}:
 *       every block of the same kind touching it, corners included, up to the size set in an AIOT's tool menu (any other tool: the
 *       config's limit), never above the config's limit, in all. Only while the player holds the Vein Mine key; needs no module.</li>
 *   <li><b>3x3 mining</b>, for anything else the AIOT is made for: the 3x3 around it, facing the player (a wall when
 *       looking ahead, the floor or ceiling when looking down or up). Only blocks the AIOT is made for and no harder
 *       than about twice the mined block; never blocks with contents, such as chests. With a tunnel length set in the
 *       tool menu, the same 3x3 in each of that many layers going away from the player. Under the Bedrock Breaker effect, bedrock
 *       counts as obsidian (as hard, and only for an AIOT that can mine obsidian), so mining bedrock clears the bedrock around it;
 *       vein mining still leaves bedrock alone.</li>
 * </ul>
 * With both on, holding the Vein Mine key vein mines; without it, the 3x3 module mines.
 */
public final class AiotMining {
    /** Blocks vein mining leaves alone: empty by default, for data packs. */
    public static final TagKey<Block> VEIN_EXCLUDED = TagKey.create(Registries.BLOCK, Nexium.id("vein_excluded"));
    /** Grasses, ferns, bushes and leaf litter: vein mined with any AIOT, and as one kind, so a mixed patch clears at once. */
    public static final TagKey<Block> VEIN_PLANTS = TagKey.create(Registries.BLOCK, Nexium.id("vein_plants"));

    /** Set while mining the extra blocks, so they don't set off more of their own. */
    private static boolean busy;
    /** While mining the extra blocks with {@code aiotDropsAtFirstBlock} on: the first block's position, where their drops appear. */
    private static @org.jspecify.annotations.Nullable BlockPos dropOrigin;

    /** Where the drops of the blocks being mined along with the first appear, or null (each drops where it was). */
    public static @org.jspecify.annotations.Nullable BlockPos dropOrigin() {
        return dropOrigin;
    }

    public static void init() {
        VeinKey.init();
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (!busy && player instanceof ServerPlayer serverPlayer) afterBreak(level, serverPlayer, pos, state);
        });
    }

    private static void afterBreak(Level level, ServerPlayer player, BlockPos pos, BlockState state) {
        ItemStack tool = player.getMainHandItem();
        List<BlockPos> extra = extraBlocks(level, player, tool, pos, state, VeinKey.held(player));
        if (extra.isEmpty()) return;
        Item item = tool.getItem();
        busy = true;
        if (NexusConfig.get().aiotDropsAtFirstBlock) dropOrigin = pos.immutable();
        try {
            // A Nexus Link sends the whole swing's drops to the network in one go
            NexusLink.batch(player, () -> {
                for (BlockPos target : extra) {
                    // Stop if the tool breaks or is put away part of the way through
                    if (player.getMainHandItem().getItem() != item) break;
                    // Spawn protection and the world border, which vanilla checks before the first block only
                    if (!level.mayInteract(player, target)) continue;
                    player.gameMode.destroyBlock(target);
                }
            });
        } finally {
            busy = false;
            dropOrigin = null;
        }
    }

    /**
     * The blocks mined along with {@code pos} when {@code player} mines it with {@code tool}: a vein, a 3x3 or a tunnel,
     * or none (an empty list). Shared by the server, which mines them, and the client, which outlines them as a preview.
     */
    public static List<BlockPos> extraBlocks(Level level, Player player, ItemStack tool, BlockPos pos, BlockState state, boolean veinKeyHeld) {
        if (player.isSecondaryUseActive()) return List.of();
        NexusConfig config = NexusConfig.get();
        boolean aiot = tool.getItem() instanceof AiotItem;
        // Vein mining works with any tool or an empty hand; an AIOT's own size comes from its tool menu
        if (config.aiotVeinMining && veinKeyHeld && veinable(level, pos, state, tool)) {
            return vein(level, pos, state, aiot ? AiotModules.veinSize(tool) : config.aiotVeinMaxBlocks);
        }
        if (aiot && config.aiotAreaMining && AiotModules.areaOn(tool) && tool.getDestroySpeed(minedAs(player, state)) > 1.0F) {
            return area(level, player, pos, state, tool, AiotModules.tunnelLength(tool));
        }
        return List.of();
    }

    /**
     * Whether vein mining takes this block: not one that can't be broken or one on the blacklist (blocks with contents, chests, hoppers,
     * conduits and machines included: they break and drop what they hold as usual), and either
     * a grass, fern, bush or leaf litter ({@link #VEIN_PLANTS}), or one the tool is right for: it mines it faster (or, for a tool
     * with no speed bonus on it and an empty hand, it is a block that needs no tool at all, such as dirt), and where the block
     * needs a tool to drop anything (obsidian), the tool is strong enough to.
     */
    private static boolean veinable(Level level, BlockPos pos, BlockState state, ItemStack tool) {
        if (blocked(state) || state.getDestroySpeed(level, pos) < 0) return false;
        if (state.is(VEIN_PLANTS)) return true;
        boolean rightTool = !state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state);
        if (tool.getItem() instanceof AiotItem) return tool.getDestroySpeed(state) > 1.0F && rightTool;
        // Any other tool, or a bare hand: faster than a hand on this block, or a block a hand can take (dirt, sand, wool...)
        return rightTool && (tool.getDestroySpeed(state) > 1.0F || !state.requiresCorrectToolForDrops());
    }

    /** Whether vein mining leaves this block alone: the {@code #nexium:vein_excluded} tag, or the config's blacklist (block ids and {@code #tags}). */
    public static boolean blocked(BlockState state) {
        return state.is(VEIN_EXCLUDED) || NexusConfig.get().veinBlacklisted(state);
    }

    /** The ore group a block belongs to ({@code #c:ores/diamond} and the like), or null if it stands alone. */
    private static @Nullable TagKey<Block> oreGroup(BlockState state) {
        return state.tags()
                .filter(tag -> tag.location().getNamespace().equals("c") && tag.location().getPath().startsWith("ores/"))
                .findFirst().orElse(null);
    }

    /**
     * The other blocks of this kind connected to {@code start} (corners count), nearest first, up to {@code size}
     * blocks in all. Blocks of the same ore group count as one kind, so the deepslate and stone variants of an ore join up;
     * so do all the plants in {@link #VEIN_PLANTS}.
     * Only loaded chunks are looked at, so a vein never makes the server load or generate one.
     */
    static List<BlockPos> vein(Level level, BlockPos start, BlockState startState, int size) {
        int limit = size - 1;
        Block block = startState.getBlock();
        TagKey<Block> group = startState.is(VEIN_PLANTS) ? VEIN_PLANTS : oreGroup(startState);
        List<BlockPos> found = new ArrayList<>();
        LongSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        seen.add(start.asLong());
        queue.enqueue(start.asLong());
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty() && found.size() < limit) {
            long current = queue.dequeueLong();
            int cx = BlockPos.getX(current), cy = BlockPos.getY(current), cz = BlockPos.getZ(current);
            for (int dx = -1; dx <= 1 && found.size() < limit; dx++) {
                for (int dy = -1; dy <= 1 && found.size() < limit; dy++) {
                    for (int dz = -1; dz <= 1 && found.size() < limit; dz++) {
                        next.set(cx + dx, cy + dy, cz + dz);
                        if (!level.hasChunkAt(next) || !seen.add(next.asLong())) continue;
                        BlockState state = level.getBlockState(next);
                        if (!state.is(block) && (group == null || !state.is(group))) continue;
                        if (blocked(state)) continue;
                        found.add(next.immutable());
                        queue.enqueue(next.asLong());
                    }
                }
            }
        }
        return found;
    }

    /**
     * The other blocks of the 3x3 around {@code center}, across the direction the player is looking, and with
     * {@code layers} above 1, of the same 3x3 in each of the next layers further in: a tunnel {@code layers} deep. Nearest
     * layer first. Only loaded chunks are looked at.
     */
    static List<BlockPos> area(Level level, Player player, BlockPos center, BlockState centerState, ItemStack tool, int layers) {
        Direction facing = Direction.orderedByNearest(player)[0];
        float centerHardness = hardness(level, player, center, centerState);
        List<BlockPos> found = new ArrayList<>();
        for (int layer = 0; layer < layers; layer++) {
            BlockPos middle = center.relative(facing, layer);
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (layer == 0 && a == 0 && b == 0) continue;
                    BlockPos pos = switch (facing.getAxis()) {
                        case X -> middle.offset(0, a, b);
                        case Y -> middle.offset(a, 0, b);
                        case Z -> middle.offset(a, b, 0);
                    };
                    if (!level.hasChunkAt(pos)) continue;
                    BlockState state = level.getBlockState(pos);
                    BlockState as = minedAs(player, state);
                    float hardness = hardness(level, player, pos, state);
                    if (state.isAir() || hardness < 0 || hardness > centerHardness * 2 + 0.5F) continue;
                    if (state.hasBlockEntity() || tool.getDestroySpeed(as) <= 1.0F) continue;
                    // Bedrock needs a tool that can mine obsidian, as it does on its own
                    if (as != state && !tool.isCorrectToolForDrops(as)) continue;
                    found.add(pos);
                }
            }
        }
        return found;
    }

    /** The block a block is mined as: bedrock under the Bedrock Breaker effect is obsidian, anything else is itself. */
    private static BlockState minedAs(Player player, BlockState state) {
        return BedrockBreaking.applies(state, player) ? Blocks.OBSIDIAN.defaultBlockState() : state;
    }

    /** How hard a block is for the 3x3: bedrock under the Bedrock Breaker effect is as hard as obsidian. */
    private static float hardness(Level level, Player player, BlockPos pos, BlockState state) {
        return BedrockBreaking.applies(state, player) ? BedrockBreaking.HARDNESS : state.getDestroySpeed(level, pos);
    }

    private AiotMining() {}
}
