package net.nexium.essentials.assembler;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.nexium.essentials.config.NexusConfig;
import net.nexium.essentials.farm.FarmData;
import net.nexium.essentials.farm.FarmKind;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * What the settings turn off at the Farm Assembler ({@code assemblerDisabled} in {@code config/nexium.json}): each entry is the id of
 * something the Assembler makes (see {@link Buildable#id()}). What is turned off is not listed at the Assembler, so no more of it can be
 * made. A farm of that kind that is already placed does nothing and says why on its screen, and a Hostile Mob Switch stops keeping
 * hostile mobs away. The quests that ask for one are left out of the quest book (see {@link net.nexium.quest.QuestBook#inPlay()}). A
 * Master Librarian or an AIOT made before stays as it is.
 * <p>
 * On the server this is the settings' list, read again every second, so a change made in the settings screen counts straight away. A
 * client has what the server sent it with the farm data (see {@link FarmData}), so its screens show what that server has turned off.
 */
public final class TurnedOff {
    private static volatile Set<String> ids = Set.of();
    /** Goes up each time the set changes, so a list worked out from it knows when to work itself out again. */
    private static volatile int version;

    private TurnedOff() {}

    /** The ids turned off right now. */
    public static Set<String> ids() {
        return ids;
    }

    public static int version() {
        return version;
    }

    /** Puts these ids in force (the server's list, or what a server sent). */
    public static synchronized void set(Collection<String> next) {
        Set<String> copy = Set.copyOf(normal(next));
        if (copy.equals(ids)) return;
        ids = copy;
        version++;
    }

    /** The ids as the settings should hold them: trimmed, lower case, no blanks and no repeats. */
    public static Set<String> normal(@Nullable Collection<String> typed) {
        Set<String> out = new LinkedHashSet<>();
        if (typed == null) return out;
        for (String id : typed) {
            if (id == null) continue;
            String trimmed = id.trim().toLowerCase(Locale.ROOT);
            if (!trimmed.isEmpty()) out.add(trimmed);
        }
        return out;
    }

    public static boolean isOff(String id) {
        return ids.contains(id);
    }

    public static boolean isOff(Buildable target) {
        return isOff(target.id());
    }

    /** Whether a placed farm of this kind is turned off: a data pack farm by its own name, one of Nexium's by its Assembler entry. */
    public static boolean farmOff(FarmKind kind, @Nullable Identifier farmId) {
        if (kind == FarmKind.CUSTOM) return farmId != null && isOff(farmId.toString());
        return isOff(AssemblyTarget.of(kind));
    }

    /** Whether the Hostile Mob Switch is turned off, so a switch that is on keeps nothing away. */
    public static boolean hostileSwitchOff() {
        return isOff(AssemblyTarget.HOSTILE_SWITCH);
    }

    /**
     * Whether this item can only be made at the Assembler (a farm or the Hostile Mob Switch) and its entry there is turned off, so a quest
     * that asks for it could never be done. The AIOTs have their own recipes, so their quests stay.
     */
    public static boolean questItemOff(Item item) {
        for (AssemblyTarget target : AssemblyTarget.values()) {
            if (target.onlyMadeHere() == item && isOff(target)) return true;
        }
        return false;
    }

    /** On the server: puts the settings' list in force, and when it changed, sends it to every player. */
    public static void fromConfig(@Nullable MinecraftServer server) {
        Set<String> next = normal(NexusConfig.get().assemblerDisabled);
        if (next.equals(ids)) return;
        set(next);
        if (server != null) for (ServerPlayer player : server.getPlayerList().getPlayers()) FarmData.sendTo(player);
    }
}
