package net.nexium.essentials.assembler;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.nexium.essentials.farm.FarmData;

import java.util.List;

/**
 * One thing the Farm Assembler can make, in the order its screen lists them: a built-in {@link AssemblyTarget}, then the farms data
 * packs add (see {@link FarmData}), sorted by name. The list is the same on the server and on a client that has been sent the data, so
 * a place in it (what the screen's list and the menu send each other) means the same on both.
 */
public interface Buildable {
    /** What it is saved as: the built-in targets' lower case names, a data pack farm's {@code namespace:name}. */
    String id();

    /** What it needs, in the order the screen lists them; the filler block, if any, comes last. */
    List<Requirement> requirements();

    /** What it makes, as shown in the list and the header. */
    ItemStack icon();

    Component displayName();

    /** The shorter name the screen's list shows. */
    Component shortName();

    /** One line on what it does. */
    Component makes();

    /** Makes the finished thing; empty if it can't be made right now (a Master Librarian needs a villager to spawn). */
    ItemStack build(ServerLevel level);

    /** Everything the Assembler can make. */
    static List<Buildable> all() {
        return FarmData.buildables();
    }

    /** The one with this saved id; the Iron Farm for an id nothing has any more (a data pack farm whose pack is gone). */
    static Buildable byId(String id) {
        Buildable found = FarmData.buildable(id);
        return found != null ? found : AssemblyTarget.IRON_FARM;
    }

    /** The one in this place of {@link #all()} (counted round, so a stale place from before a reload is still something). */
    static Buildable byIndex(int index) {
        List<Buildable> all = all();
        return all.get(Math.floorMod(index, all.size()));
    }

    /** Where this one is in {@link #all()}: its built-in place, or 0 if it is no longer there. */
    static int indexOf(Buildable buildable) {
        int index = all().indexOf(buildable);
        return Math.max(0, index);
    }
}
