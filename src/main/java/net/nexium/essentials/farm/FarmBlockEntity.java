package net.nexium.essentials.farm;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.phys.Vec3;
import net.nexium.Nexium;
import net.nexium.essentials.capture.MobCapture;
import net.nexium.essentials.registry.ModBlockEntities;
import net.nexium.essentials.registry.ModComponents;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;
import java.util.stream.IntStream;

/**
 * The block entity of every {@link FarmKind} farm (the kind comes from its block): 27 output slots hoppers can only take
 * from below, and an input slot for the kinds that have one (hoppers feed it from the top and sides). Every cycle it makes
 * what its kind makes. A full output, a missing input or a redstone signal pauses the cycle. The progress is kept in the
 * dropped item.
 */
public class FarmBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, ExtendedMenuProvider<BlockPos>,
        net.nexium.util.ComparatorReadable {
    public static final int OUTPUT_SLOTS = 27;
    public static final int INPUT_SLOT = OUTPUT_SLOTS;
    public static final int SIZE = OUTPUT_SLOTS + 1;

    private static final int[] OUTPUT = IntStream.range(0, OUTPUT_SLOTS).toArray();
    private static final int[] INPUT = {INPUT_SLOT};
    private static final int[] NO_SLOTS = new int[0];

    /** Skull, ingot and shell odds are vanilla's plus Looting V: 2.5% + 5 x 1%, and 50% + 5 x 6.25%. */
    private static final float SKULL_CHANCE = 0.075F, INGOT_CHANCE = 0.075F, SHELL_CHANCE = 0.8125F;
    /** A barter gives one Ancient Debris about once in 250 trades. */
    public static final float DEBRIS_CHANCE = 1F / 250F;
    /** The Monster Farm's Totem of Undying: this often per cycle, not the evoker's every time. */
    public static final float TOTEM_CHANCE = 0.02F;

    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private int progress;
    /** Which of the farm's {@link FarmKind#outputs()} are picked, as a bit mask; -1 until a farm is given picks (then it has the kind's default). */
    private int picked = -1;
    /** Cycles left on the bone meal in use (the Crop Farm runs twice as fast on it, the Moss Farm needs it). */
    private int boostLeft;
    /** Not saved; worked out again every tick. */
    private boolean full, starved;
    /** No energy for this tick's work (not saved; worked out again every tick). */
    private boolean unpowered;
    /** Nothing is picked, so there is nothing to make (not saved; worked out again every tick). */
    private boolean nothingPicked;
    /** The Nexus Energy it runs on: ten seconds' worth, filled by Energy Conduits and generators beside it. */
    private final net.nexium.energy.EnergyBuffer energy;
    /** Not saved: items a cycle made that found no room. */
    private int overflow;
    /** The overclock level: 0 off, then 2x, 4x, 8x, 16x and 32x (see {@link Overclock}). */
    private int overclock;
    /** Which farm a data pack added this is (the name of its {@code nexium_farms} file): only a {@link FarmKind#CUSTOM} farm has one. */
    private @Nullable Identifier farmId;
    /** A data pack farm whose data pack is gone (not saved; worked out again every tick). */
    private boolean missing;
    /** The data pack farms whose loot tables failed, so each is said once in the log and not every cycle. */
    private static final java.util.Set<Identifier> BROKEN = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public FarmBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FARM, pos, state);
        FarmKind kind = state.getBlock() instanceof FarmBlock block ? block.kind() : FarmKind.ZOMBIFIED_PIGLIN;
        energy = net.nexium.energy.EnergyBuffer.machine(kind.energyPerTick() * ENERGY_TICKS, this::setChanged);
    }

    /** How many ticks of work a full energy buffer lasts. */
    public static final long ENERGY_TICKS = 200;

    public net.nexium.energy.EnergyBuffer energy() { return energy; }

    /** The battery cell in the screen's slot: backup power when the buffer runs low. */
    private final net.nexium.energy.MachineCell cell = new net.nexium.energy.MachineCell(this::setChanged);

    public net.nexium.energy.MachineCell cell() { return cell; }


    /** The overclock level: 0 off, 1 is 2x, 2 is 4x, 3 is 8x, 4 is 16x, 5 is 32x. */
    public int overclock() { return overclock; }

    /** Sets the overclock level; the energy buffer is resized to hold ten seconds of work at the new speed. */
    public void setOverclock(int level) {
        overclock = Overclock.clamp(level);
        resizeEnergy();
        setChanged();
    }

    /** The energy buffer holds ten seconds of work at the current picks and overclock. */
    private void resizeEnergy() {
        energy.setCapacity(Overclock.capacity(energyPerTick(), overclock));
    }

    /** Nexus Energy the farm uses each tick it works: with the picks it makes (see {@link FarmKind#energyPerTick(int)}), times the machine energy multiplier. */
    public int energyPerTick() {
        return net.nexium.energy.MachineEnergy.scale(baseEnergyPerTick());
    }

    /** The same before the machine energy multiplier: what its data pack says for a data pack farm. */
    public int baseEnergyPerTick() {
        FarmDefinition definition = definition();
        return definition != null ? definition.energyPerTick() : kind().baseEnergyPerTick(picked());
    }

    /** Which farm a data pack added this is; null for a farm of Nexium's own. */
    public @Nullable Identifier farmId() { return farmId; }

    /** What its data pack says it is: null for a farm of Nexium's own, and for one whose data pack has gone. */
    public @Nullable FarmDefinition definition() {
        return farmId == null ? null : FarmData.farm(farmId);
    }

    /** Makes this one the data pack farm of this name (the energy buffer follows the farm's power use). */
    public void setFarmId(@Nullable Identifier id) {
        farmId = id;
        resizeEnergy();
        setChanged();
    }

    /** Whether this is a data pack farm whose data pack is gone: it keeps what it holds and does nothing. */
    public boolean isMissing() { return missing; }

    /** Whether the farm is waiting for Nexus Energy. */
    public boolean isUnpowered() { return unpowered; }

    public FarmKind kind() {
        return getBlockState().getBlock() instanceof FarmBlock block ? block.kind() : FarmKind.ZOMBIFIED_PIGLIN;
    }

    /** Switched off from its screen: no work and no power use (kept in the dropped item). */
    private boolean off;

    public boolean isOff() { return off; }

    public void setOff(boolean off) {
        this.off = off;
        energy.setClosed(off);
        setChanged();
    }

    // ---------------------------------------------------------------- working

    public static void serverTick(Level level, BlockPos pos, BlockState state, FarmBlockEntity farm) {
        if (farm.off) return;
        if (level instanceof ServerLevel serverLevel) farm.work(serverLevel);
    }

    private void work(ServerLevel level) {
        FarmKind kind = kind();
        cell.topUp(energy);
        missing = kind == FarmKind.CUSTOM && definition() == null;
        boolean wasFull = full;
        full = !hasRoom(kind);
        // A comparator reads 15 while the farm is stopped for lack of room
        if (full != wasFull) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        // Overclocked, it does as many ticks of work as the energy it holds can pay for, up to its setting
        int perTick = energyPerTick();
        int run = Overclock.ticksOfWork(overclock, energy.stored(), perTick);
        // A farm with an Outputs menu does nothing, and uses nothing, while nothing is picked
        nothingPicked = kind.hasOutputs() && picked() == 0;
        unpowered = run < 1 && !nothingPicked && !missing;
        // A farm saved by an older version may still hold an input item: it is dropped
        if (!items.get(INPUT_SLOT).isEmpty()) {
            ItemStack old = items.get(INPUT_SLOT);
            items.set(INPUT_SLOT, ItemStack.EMPTY);
            net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5, old);
            setChanged();
        }
        starved = false;
        boostLeft = 0;
        if (!full && !isPaused() && !unpowered && !nothingPicked && !missing) {
            energy.use(Overclock.energyFor(overclock, perTick, run));
            progress += run;
            if (progress >= cycleTicks()) {
                // What went past the end of the cycle counts towards the next one
                progress = Math.min(progress - cycleTicks(), run - 1);
                cycle(level, kind, level.getRandom());
            }
            setChanged();
        }
    }

    /** Runs one cycle now, whatever the progress (tests use it). Takes the input and makes the output. */
    public void cycle(ServerLevel level, FarmKind kind, RandomSource random) {
        switch (kind) {
            case VILLAGER_BREEDER -> {
                insert(adultVillager(level));
            }
            case PIGLIN_BARTER -> {
                LootParams params = new LootParams.Builder(level).create(LootContextParamSets.EMPTY);
                for (ItemStack loot : level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.PIGLIN_BARTERING).getRandomItems(params)) {
                    insert(loot);
                }
                if (random.nextFloat() < DEBRIS_CHANCE) insert(new ItemStack(Items.ANCIENT_DEBRIS));
            }
            case ZOMBIFIED_PIGLIN -> {
                // Gold nuggets 0-1 plus Looting V's 0-5, and the rare ingot
                int nuggets = random.nextInt(2) + Math.round(5 * random.nextFloat());
                if (nuggets > 0) insert(new ItemStack(Items.GOLD_NUGGET, nuggets));
                if (random.nextFloat() < INGOT_CHANCE) insert(new ItemStack(Items.GOLD_INGOT));
            }
            case WITHER_SKELETON -> {
                int coal = random.nextInt(2), bones = random.nextInt(3);
                if (coal > 0) insert(new ItemStack(Items.COAL, coal));
                if (bones > 0) insert(new ItemStack(Items.BONE, bones));
                if (random.nextFloat() < SKULL_CHANCE) insert(new ItemStack(Items.WITHER_SKELETON_SKULL));
            }
            case SHULKER -> {
                if (random.nextFloat() < SHELL_CHANCE) insert(new ItemStack(Items.SHULKER_SHELL));
            }
            case WITCH -> roll(level, EntityTypes.WITCH, null);
            case SUGAR_CANE -> insert(new ItemStack(Items.SUGAR_CANE, 3));
            case BAMBOO -> insert(new ItemStack(Items.BAMBOO, 4));
            case NETHER_WART -> insert(new ItemStack(Items.NETHER_WART, 4));
            case MONSTER -> {
                // The monsters' loot, and the raiders'
                roll(level, EntityTypes.ZOMBIE, null);
                roll(level, EntityTypes.SKELETON, null);
                roll(level, EntityTypes.SPIDER, null);
                roll(level, EntityTypes.CREEPER, null);
                roll(level, EntityTypes.PILLAGER, null);
                roll(level, EntityTypes.VINDICATOR, null);
                // An evoker always drops its totem; here it is a rare find instead
                roll(level, EntityTypes.EVOKER, null, loot -> !loot.is(Items.TOTEM_OF_UNDYING));
                if (random.nextFloat() < TOTEM_CHANCE) insert(new ItemStack(Items.TOTEM_OF_UNDYING));
            }
            case NETHER_MOB -> {
                roll(level, EntityTypes.BLAZE, null);
                roll(level, EntityTypes.GHAST, null);
                roll(level, EntityTypes.MAGMA_CUBE, e -> ((net.minecraft.world.entity.monster.cubemob.AbstractCubeMob) e).setSize(2, true));
            }
            case OCEAN -> {
                roll(level, EntityTypes.GUARDIAN, null);
                roll(level, EntityTypes.DROWNED, null);
                roll(level, EntityTypes.COD, null);
            }
            case SLIME -> roll(level, EntityTypes.SLIME, e -> ((net.minecraft.world.entity.monster.cubemob.AbstractCubeMob) e).setSize(1, true));
            case LIVESTOCK -> {
                roll(level, EntityTypes.COW, null);
                roll(level, EntityTypes.SHEEP, e -> ((net.minecraft.world.entity.animal.sheep.Sheep) e).setColor(sheepColour(random)));
                roll(level, EntityTypes.CHICKEN, null);
                insert(new ItemStack(Items.EGG));
                roll(level, EntityTypes.PIG, null);
                roll(level, EntityTypes.RABBIT, null);
            }
            case CROP -> {
                insert(new ItemStack(Items.WHEAT, 3));
                insert(new ItemStack(Items.WHEAT_SEEDS, 1));
                insert(new ItemStack(Items.CARROT, 3));
                insert(new ItemStack(Items.POTATO, 3));
                insert(new ItemStack(Items.BEETROOT, 3));
                insert(new ItemStack(Items.BEETROOT_SEEDS, 1));
            }
            case GOURD -> {
                insert(new ItemStack(Items.MELON_SLICE, 12));
                insert(new ItemStack(Items.PUMPKIN, 3));
                insert(new ItemStack(Items.CACTUS, 4));
                insert(new ItemStack(Items.KELP, 6));
            }
            case GENERATOR, TREE -> makePicks(kind, random);
            case BEE -> {
                insert(new ItemStack(Items.HONEYCOMB, 1 + random.nextInt(3)));
                insert(new ItemStack(Items.HONEY_BOTTLE, 2));
            }
            case FROGLIGHT -> {
                insert(new ItemStack(Items.OCHRE_FROGLIGHT, FarmKind.FROGLIGHTS_PER_COLOUR));
                insert(new ItemStack(Items.VERDANT_FROGLIGHT, FarmKind.FROGLIGHTS_PER_COLOUR));
                insert(new ItemStack(Items.PEARLESCENT_FROGLIGHT, FarmKind.FROGLIGHTS_PER_COLOUR));
            }
            case GEM -> {
                insert(new ItemStack(Items.DIAMOND, FarmKind.DIAMONDS_PER_CYCLE));
                insert(new ItemStack(Items.EMERALD, FarmKind.EMERALDS_PER_CYCLE));
            }
            case CUSTOM -> rollFarm(level);
            case MOSS -> {
                insert(new ItemStack(Items.MOSS_BLOCK, 3));
                insert(new ItemStack(Items.MOSS_CARPET, 2));
                insert(new ItemStack(Items.PALE_MOSS_BLOCK, 3));
                insert(new ItemStack(Items.PALE_MOSS_CARPET, 2));
                insert(new ItemStack(Items.PALE_HANGING_MOSS, 2));
                insert(new ItemStack(Items.RESIN_CLUMP, 6));
                if (random.nextFloat() < 0.1F) insert(new ItemStack(random.nextBoolean() ? Items.AZALEA : Items.FLOWERING_AZALEA));
            }
        }
    }

    /**
     * What a data pack farm makes: its loot table, rolled once (with the farm's position, for the tables that ask where). A table that can't
     * be rolled (it needs something a farm can't give) makes nothing and is said once in the log: it never stops the server.
     */
    private void rollFarm(ServerLevel level) {
        FarmDefinition definition = definition();
        if (definition == null || definition.lootTable().isEmpty()) return;
        try {
            LootTable table = level.getServer().reloadableRegistries().getLootTable(definition.lootTable().get());
            ContextKeySet set = table.getParamSet();
            LootParams.Builder builder = new LootParams.Builder(level);
            if (set.allowed().contains(LootContextParams.ORIGIN)) builder.withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition));
            for (ItemStack loot : table.getRandomItems(builder.create(set))) insert(loot);
        } catch (RuntimeException e) {
            if (BROKEN.add(farmId)) Nexium.LOG.warn("The loot table {} of the farm {} can't be rolled by a farm: {}", definition.lootTable().get().identifier(), farmId, e.getMessage());
        }
    }

    /** What a Generator or a Tree Farm makes: every picked entry, at its own count (they are what was asked for, so the picks are not asked again). */
    private void makePicks(FarmKind kind, RandomSource random) {
        java.util.List<FarmOutputs.Entry> entries = kind.outputs();
        int mask = picked();
        for (int i = 0; i < entries.size(); i++) {
            if ((mask >> i & 1) == 0) continue;
            FarmOutputs.Entry entry = entries.get(i);
            if (kind == FarmKind.TREE && entry.id().equals("chorus")) {
                store(new ItemStack(Items.CHORUS_FRUIT, FarmKind.CHORUS_FRUIT));
                if (random.nextFloat() < FarmKind.CHORUS_FLOWER_CHANCE) store(new ItemStack(Items.CHORUS_FLOWER));
            } else {
                store(new ItemStack(entry.icon(), entry.count()));
            }
        }
    }

    /**
     * Rolls the loot table of one mob as if a player killed it (no Looting, and the drops that need a player kill included),
     * into the output. {@code setup} gives the mob its size or colour first.
     */
    private void roll(ServerLevel level, EntityType<?> type, java.util.function.@org.jspecify.annotations.Nullable Consumer<Entity> setup) {
        roll(level, type, setup, loot -> true);
    }

    /** The same, keeping only the drops that pass {@code keep}. */
    private void roll(ServerLevel level, EntityType<?> type, java.util.function.@org.jspecify.annotations.Nullable Consumer<Entity> setup,
                      java.util.function.Predicate<ItemStack> keep) {
        Entity mob = type.create(level, EntitySpawnReason.SPAWNER);
        if (!(mob instanceof LivingEntity)) return;
        mob.setPos(worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5);
        // Spawned as the game would (natural gear, a random size for a slime...), then given its size or colour
        if (mob instanceof net.minecraft.world.entity.Mob gear) dropWornGear(level, gear);
        if (setup != null) setup.accept(mob);
        var table = mob.getLootTable();
        if (table.isEmpty()) return;
        var killer = FakePlayer.get(level);
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, mob)
                .withParameter(LootContextParams.ORIGIN, mob.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().playerAttack(killer))
                .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, killer)
                .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, killer)
                .withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, killer)
                .create(LootContextParamSets.ENTITY);
        for (ItemStack loot : level.getServer().reloadableRegistries().getLootTable(table.get()).getRandomItems(params)) {
            if (keep.test(loot)) insert(loot);
        }
    }

    /**
     * What a mob wears and holds can drop when it is killed by a player: the mob gets its natural random gear, and each piece drops at the
     * mob's own chance (8.5%, as in vanilla). A piece that drops is worn out as in vanilla (random damage) and carries every enchantment it can take.
     */
    private void dropWornGear(ServerLevel level, net.minecraft.world.entity.Mob mob) {
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(worldPosition), EntitySpawnReason.SPAWNER, null);
        // A baby zombie on a chicken, a skeleton on a spider: the mounts and riders finalizing may have made are not wanted
        for (Entity passenger : new java.util.ArrayList<>(mob.getPassengers())) passenger.discard();
        if (mob.getVehicle() != null) mob.getVehicle().discard();
        int gear = FarmOutputs.gearIndex(kind());
        for (ItemStack drop : gearDrops(level, mob)) {
            if (gear < 0 || kept(1 << gear)) store(drop);
        }
    }

    /** The pieces a mob drops from what it wears and holds, each at the mob's own chance, worn out and fully enchanted. */
    public static java.util.List<ItemStack> gearDrops(ServerLevel level, net.minecraft.world.entity.Mob mob) {
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        RandomSource random = level.getRandom();
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.VALUES) {
            if (slot == net.minecraft.world.entity.EquipmentSlot.BODY || slot == net.minecraft.world.entity.EquipmentSlot.SADDLE) continue;
            ItemStack worn = mob.getItemBySlot(slot);
            if (worn.isEmpty() || random.nextFloat() >= mob.getDropChances().byEquipment(slot)) continue;
            ItemStack drop = worn.copy();
            if (drop.isDamageableItem()) {
                int max = drop.getMaxDamage();
                drop.setDamageValue(Math.min(max - 1, max - random.nextInt(1 + random.nextInt(Math.max(max - 3, 1)))));
            }
            net.nexium.quest.Quests.enchantFully(drop, level.registryAccess(), random);
            out.add(drop);
        }
        return out;
    }

    /** A sheep colour: all sixteen, equally likely. */
    public static DyeColor sheepColour(RandomSource random) {
        return DyeColor.byId(random.nextInt(DyeColor.values().length));
    }

    /** A grown villager of the local kind (by biome) with no job, as a Captured Mob: released, it is ready for a profession block. */
    private ItemStack adultVillager(ServerLevel level) {
        Villager villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.BREEDING);
        if (villager == null) return ItemStack.EMPTY;
        villager.setBaby(false);
        villager.setVillagerData(villager.getVillagerData().withType(level.registryAccess(), VillagerType.byBiome(level.getBiome(worldPosition))));
        return MobCapture.capture(villager);
    }

    /**
     * Whether the output can still take anything: the farm keeps working until every slot holds a full stack, and a drop that finds no
     * room is simply lost.
     */
    private boolean hasRoom(FarmKind kind) {
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            ItemStack s = items.get(i);
            if (s.isEmpty() || s.getCount() < s.getMaxStackSize()) return true;
        }
        return false;
    }

    /**
     * What a comparator reads: how full the 27 output slots are, as for a chest, and 15 as soon as there is no room for
     * another cycle (which is when the farm stops).
     */
    @Override
    public int comparatorSignal() {
        return full ? 15 : net.nexium.util.ComparatorReadable.signal(outputFill(items, OUTPUT_SLOTS));
    }

    /** How full the first {@code slots} slots are, 0 to 1, each slot by its own stack size. */
    public static double outputFill(java.util.List<ItemStack> items, int slots) {
        double sum = 0;
        for (int i = 0; i < slots; i++) {
            ItemStack stack = items.get(i);
            if (!stack.isEmpty()) sum += (double) stack.getCount() / stack.getMaxStackSize();
        }
        return sum / slots;
    }

    /** Whether the input slot holds what one cycle takes. */
    private boolean hasInput(FarmKind kind) {
        ItemStack stack = items.get(INPUT_SLOT);
        return !stack.isEmpty() && kind.acceptsInput(stack) && stack.getCount() >= kind.inputPerCycle(stack);
    }

    /** Puts what the farm made into the output, unless its Outputs menu has that item unpicked (then it is thrown away). */
    private void insert(ItemStack stack) {
        if (stack.isEmpty()) return;
        FarmKind kind = kind();
        if (kind.hasOutputs() && !kind.byPick()) {
            // With everything picked (the default) even what no entry names is kept; otherwise only what an entry names and has picked
            int entry = picked() == kind.allPicked() ? -2 : FarmOutputs.entryOf(kind, stack);
            if (entry == -1 || entry >= 0 && !kept(1 << entry)) return;
        }
        store(stack);
    }

    /** Whether any of these entries (a mask) is picked. */
    private boolean kept(int entries) {
        return (picked() & entries) != 0;
    }

    /** Puts the stack into the output, filling stacks first; what does not fit is lost. */
    private void store(ItemStack stack) {
        if (stack.isEmpty()) return;
        for (int i = 0; i < OUTPUT_SLOTS && !stack.isEmpty(); i++) {
            ItemStack s = items.get(i);
            if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, stack)) {
                int move = Math.min(stack.getCount(), s.getMaxStackSize() - s.getCount());
                s.grow(move);
                stack.shrink(move);
            }
        }
        for (int i = 0; i < OUTPUT_SLOTS && !stack.isEmpty(); i++) {
            if (items.get(i).isEmpty()) items.set(i, stack.split(stack.getMaxStackSize()));
        }
        // What does not fit is lost: the farm runs until every slot is a full stack
        overflow += stack.getCount();
    }

    /** How many items have not fitted the output since the farm was placed or loaded (they are lost; for the tests). */
    public int overflow() { return overflow; }

    // ---------------------------------------------------------------- what the screen and tests read

    /** Work towards the next cycle, 0 to 1. */
    public float progressFraction() {
        return Math.min(1.0F, (float) progress / cycleTicks());
    }

    /** Ticks per cycle: what its data pack says for a data pack farm. */
    public int cycleTicks() {
        FarmDefinition definition = definition();
        return definition != null ? definition.cycleTicks() : kind().cycleTicks();
    }

    /**
     * Which of the farm's {@link FarmKind#outputs()} are picked, as a bit mask: what the Generator and the Tree Farm make, what the other farms
     * keep. A farm nobody has picked on has its kind's default.
     */
    public int picked() {
        FarmKind kind = kind();
        return picked < 0 ? kind.defaultPicked() : picked & kind.allPicked();
    }

    /** Whether this output (a place in {@link FarmKind#outputs()}) is picked. */
    public boolean isPicked(int index) {
        return index >= 0 && index < FarmOutputs.MAX_ENTRIES && (picked() >> index & 1) != 0;
    }

    /** Sets the picks (a bit mask); the energy buffer is resized for what they cost. */
    public void setPicked(int mask) {
        FarmKind kind = kind();
        if (!kind.hasOutputs()) return;
        picked = mask & kind.allPicked();
        resizeEnergy();
        setChanged();
    }

    /** Picks an output, or drops it. */
    public void togglePicked(int index) {
        if (index < 0 || index >= kind().outputs().size()) return;
        setPicked(picked() ^ (1 << index));
    }

    /** Whether nothing is picked, so the farm is idle (always false for a farm without an Outputs menu). */
    public boolean isNothingPicked() { return nothingPicked; }

    /** Cycles left on the bone meal in use. */
    public int boostLeft() { return boostLeft; }

    public int progress() { return progress; }
    public boolean isFull() { return full; }
    public boolean isStarved() { return starved; }

    public void setProgress(int ticks) {
        progress = Math.max(0, ticks);
        setChanged();
    }

    /** A redstone signal stops the farm. */
    public boolean isPaused() {
        BlockState state = getBlockState();
        return state.hasProperty(FarmBlock.POWERED) && state.getValue(FarmBlock.POWERED);
    }

    // ---------------------------------------------------------------- container

    @Override
    protected Component getDefaultName() {
        FarmDefinition definition = definition();
        return definition != null ? definition.displayName(farmId) : getBlockState().getBlock().getName();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == INPUT_SLOT && kind().acceptsInput(stack);
    }

    /** Hoppers and pipes take the output from below, and feed the input slot from the top and sides. */
    @Override
    public int[] getSlotsForFace(Direction side) {
        if (side == Direction.DOWN) return OUTPUT;
        return kind().hasInput() ? INPUT : NO_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side != Direction.DOWN && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && slot < OUTPUT_SLOTS;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new FarmMenu(containerId, inventory, this);
    }

    @Override
    public BlockPos getScreenOpeningData(ServerPlayer player) {
        return worldPosition;
    }

    // ---------------------------------------------------------------- saving, and keeping the progress in the item

    @Override
    public void preRemoveSideEffects(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) cell.drop(level, pos);
    }

    /**
     * The picks of a saved farm: what it saved, or, for a Generator or Tree Farm saved when it had one mode (the old mode button), that mode as its
     * one pick; otherwise none (the kind's default).
     */
    private int loadedPicked(java.util.Optional<Integer> outputs, java.util.Optional<Integer> mode) {
        FarmKind kind = kind();
        if (!kind.hasOutputs()) return -1;
        if (outputs.isPresent()) return Math.max(0, outputs.get());
        if (kind.byPick() && mode.isPresent()) return 1 << Math.floorMod(mode.get(), kind.outputs().size());
        return -1;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("off", off);
        ContainerHelper.saveAllItems(output, items);
        output.putInt("progress", progress);
        if (picked >= 0) output.putInt("outputs", picked);
        output.putInt("overclock", overclock);
        if (farmId != null) output.putString("farm", farmId.toString());
        output.putInt("boost", boostLeft);
        output.putLong("energy", energy.stored());
        cell.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        off = input.getBooleanOr("off", false);
        energy.setClosed(off);
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
        progress = Math.max(0, input.getIntOr("progress", 0));
        picked = loadedPicked(input.getInt("outputs"), input.getInt("mode"));
        boostLeft = Math.max(0, input.getIntOr("boost", 0));
        overclock = Overclock.clamp(input.getIntOr("overclock", 0));
        farmId = input.getString("farm").map(Identifier::tryParse).orElse(null);
        resizeEnergy();
        energy.set(input.getLongOr("energy", 0L));
        cell.load(input);
        // 1.19 Bee Farms kept honey in a tank: hand it back as bottles (a quarter bucket each)
        long legacy = input.getLongOr("honey", 0L) / (net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants.BUCKET / 4);
        while (legacy > 0) {
            int n = (int) Math.min(legacy, 16);
            store(new ItemStack(Items.HONEY_BOTTLE, n));
            legacy -= n;
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (off) components.set(net.nexium.essentials.registry.ModComponents.MACHINE_OFF, net.minecraft.util.Unit.INSTANCE);
        if (progress > 0) components.set(ModComponents.FARM_PROGRESS, progress);
        if (picked >= 0 && picked() != kind().defaultPicked()) components.set(ModComponents.FARM_OUTPUTS, picked());
        if (overclock > 0) components.set(ModComponents.OVERCLOCK, overclock);
        if (farmId != null) components.set(ModComponents.FARM_DEFINITION, farmId);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        if (components.get(net.nexium.essentials.registry.ModComponents.MACHINE_OFF) != null) { off = true; energy.setClosed(true); }
        Integer saved = components.get(ModComponents.FARM_PROGRESS);
        if (saved != null) progress = Math.max(0, saved);
        // An item saved with the picks, or with the one mode an older farm was on
        Integer savedOutputs = components.get(ModComponents.FARM_OUTPUTS), savedMode = components.get(ModComponents.FARM_MODE);
        if (savedOutputs != null || savedMode != null) {
            picked = loadedPicked(java.util.Optional.ofNullable(savedOutputs), java.util.Optional.ofNullable(savedMode));
            resizeEnergy();
        }
        Identifier savedFarm = components.get(ModComponents.FARM_DEFINITION);
        if (savedFarm != null) {
            farmId = savedFarm;
            resizeEnergy();
        }
        Integer savedOverclock = components.get(ModComponents.OVERCLOCK);
        if (savedOverclock != null) setOverclock(savedOverclock);
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("off");
        output.discard("progress");
        output.discard("mode");
        output.discard("outputs");
        output.discard("overclock");
        output.discard("farm");
    }
}
