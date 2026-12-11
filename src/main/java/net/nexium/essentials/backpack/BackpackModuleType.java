package net.nexium.essentials.backpack;

/**
 * The Backpack's modules. Each fits a Backpack once, in one of its {@value BackpackModules#SLOTS} module slots (there are more kinds than slots, so
 * you choose which to fit), and is switched on or off in the Backpack's screen.
 */
public enum BackpackModuleType {
    /** Places torches from the Backpack on dark spawnable ground around the player, spaced so nothing hostile can spawn. */
    AUTO_TORCH("auto_torch", false),
    /**
     * Retired: every stackable item stacks to {@value BackpackContents#STACK_MAX} in a Backpack now. The item stays registered so a
     * Backpack or chest that still holds one loads, but it does nothing, has no recipe and can no longer be put in a slot.
     */
    TORCH_STACK("torch_stack", true),
    /** Eats food from the Backpack when you are hungry enough that none of it is wasted. */
    FEEDING("feeding", false),
    /** Packs what the Backpack holds into storage blocks (9 iron ingots into an iron block). */
    COMPACTING("compacting", false),
    /** Tops up the stacks you are using (hotbar and offhand) from the Backpack, unpacking storage blocks when it has to. */
    RESTOCKING("restocking", false),
    /** Gives the Backpack's screen a 3x3 crafting grid that crafts from the grid and from what the Backpack holds. */
    CRAFTING("crafting", false),
    /** Doubles how many of a stackable item fit in a slot of the Backpack: {@value BackpackContents#STACK_MAX_STACKING} instead of {@value BackpackContents#STACK_MAX}. Always on once fitted. */
    STACKING("stacking", false, true),
    /**
     * Pulls the dropped items around you (within the {@code backpackMagnetRange} setting) straight into the Backpack, and puts what you
     * walk over there first, as long as the module's filter lets it through and there is room. Everything passes until a filter is set.
     */
    MAGNET("magnet", false, false, true),
    /** Sorts the Backpack's slots A to Z each time its screen is closed. */
    SORT("sort", false),
    /**
     * Destroys the items on its filter list when you would pick them up (walking over them, or pulled in by a Magnet): they never reach your
     * inventory or the Backpack. Nothing is destroyed until something is listed. Enchanted, renamed and filled items are never destroyed.
     */
    VOID("void", false, false, true);

    private final String id;
    private final boolean retired;
    private final boolean alwaysOn;
    private final boolean filtered;

    BackpackModuleType(String id, boolean retired) {
        this(id, retired, false, false);
    }

    BackpackModuleType(String id, boolean retired, boolean alwaysOn) {
        this(id, retired, alwaysOn, false);
    }

    BackpackModuleType(String id, boolean retired, boolean alwaysOn, boolean filtered) {
        this.id = id;
        this.retired = retired;
        this.alwaysOn = alwaysOn;
        this.filtered = filtered;
    }

    /** A module with a filter (a list of items and tags) of its own, set in the Backpack's screen or with the module in hand. */
    public boolean filtered() {
        return filtered;
    }

    /** A module with no on/off switch: it works for as long as it is fitted. */
    public boolean alwaysOn() {
        return alwaysOn;
    }

    /** Item id prefix, as in {@code nexium:<id>_module}, and lang key part. */
    public String id() {
        return id;
    }

    /** A module that no longer does anything: not in the creative tab, no recipe, and refused by the module slots. */
    public boolean retired() {
        return retired;
    }
}
