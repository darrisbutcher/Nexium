# Nexium (Fabric, Minecraft 26.3)

Drawers, a storage network with crafting terminals, cross-dimensional tablets and item links, item and fluid
conduits, all-in-one tools (AIOTs), **Nexium** (a tier above netherite) and a set of quality-of-life **Essentials**
(no creeper or ghast block damage, an item and XP magnet, wings, arrow and totem slots, Fortune on ancient debris,
a 1-block iron farm and more).

Every item is in one of three **Nexium** creative tabs (Storage; Tools; Farms & Power), and every tooltip says what its item does. Nexium tooltips wrap to a narrow column (170 pixels), so a long description never runs off the screen. A tooltip taller than the screen (a helmet with every enchantment) joins its enchantments into one paragraph and drops its blank lines, for every item, so its name at the top is never cut off.

The **Nexium Codex** is the in-game manual, a small built-in wiki. Right-click the **Nexium Guide** (given once when you join
a world, or crafted from a book and any drawer) to open it, or press **H** outside a screen. The sidebar lists 11 categories
(Getting Started, Storage, Storage Network, Transport & Links, All-in-one Tools, Nexium & Armor, Equipment Slots, Farms &
Machines, Mobs & Villagers, Enchanting & Effects, World Tweaks) and a search box finds any topic. Each topic is one page
that scrolls: words that name another topic are links, recipes are drawn as crafting grids (click an ingredient to open its
page), and "See also" lists related topics. Back and forward work like a browser. In any inventory, hover over an item and
press **H** to open its page; Escape brings you back. Every item in the mod has a page.

The **inventory key** (E, or whatever you set it to) closes any Nexium window, as Escape does and as it does for vanilla's own windows: the
Codex, the quest book, the settings, the Conduit Scanner, the Power Meter and the rest. While you are typing in a text box, E types.

The **Nexium advancement tab** (press **L**) is a quick map of everything in the mod: 33 nodes with an icon and a short
description each, all unlocked from the start. For a bigger, easier-to-read advancements screen, try the optional
[Better Advancements](https://modrinth.com/mod/Q2OqKxDG) mod: the tab works with it automatically, and Nexium doesn't need it.

## Install and build

Get the jar from the repository's **Releases** page, or build it yourself as below. A release is published automatically
whenever a new `mod_version` (in `gradle.properties`) is merged to `main`: it has that version's jar and its notes from
`CHANGELOG.md`.

Put the jar and **Fabric API** for 26.3 in your `mods` folder. It is needed on both the client and the server.

```
# Windows
.\gradlew.bat build
# macOS / Linux
./gradlew build
```

The jar ends up in `build/libs/nexium-<version>.jar` (not the `-sources` one). Any Java 17+ starts the build; Gradle
fetches JDK 25 itself. `./gradlew runGameTest` runs the in-game tests on a headless server and
`./gradlew runClientGameTest` runs the client tests (they need a window or Xvfb); set `NEXIUM_SHARD=i/n` to run only every n-th
test starting at i (CI runs five shares side by side with `0/5` to `4/5`, on pull requests only). Config lives in
`config/nexium.json`.

## Storage

### Drawers
* 1x1 holds **54 stacks**, 1x2 holds **27 stacks** per slot, 2x2 holds **13.5 stacks** per slot.
* **Recipes** (planks P and slabs S of one wood, in all 13 woods): 1x1 `PSP / S S / PSP` makes 1, 1x2 `PSP / PPP / PSP`
  makes 2, 2x2 `SPS / PPP / SPS` makes 4.
* Right-click the front to insert, double-click to insert everything matching, left-click to take a stack (sneak for
  one item). Break drawers from the side.
* A bar under each count shows how full the section is, counting upgrades: green under 75%, yellow to 90%, red above.
* A **comparator** reads how full a drawer is, like a chest: 0 when empty, 15 when full. A drawer with 2 or 4 sections
  reads their average. Fluid and Compacting Drawers do the same.
* Right-click with an upgrade to install it; right-click the side or top with an empty hand to see or remove
  upgrades. Capacity upgrades add together: Iron x2, Gold x4, Diamond x8, Emerald x16, Netherite x32, Nexium x64. A higher
  capacity upgrade swaps out the weakest one. The **Void Upgrade** destroys overflow and has a slot of its own (the fifth, set apart and
  framed in purple), so it never takes a capacity slot; a Void Upgrade from an older drawer moves into it. The **Drawer Key** (`SGS / GTG / SGS`:
  sticks, gold nuggets, a tripwire hook) locks a drawer: right-click any drawer, compacting drawer or fluid drawer with it to lock it
  and again to unlock it. It is never used up, any key fits any drawer, and a locked drawer keeps each slot reserved for its item
  (padlock on the front). An older Lock Upgrade is a Drawer Key now: a drawer that held one stays locked and drops the key.
* **Fluid Drawers** hold 32 buckets of one fluid. **Compacting Drawers** hold nuggets/ingots/blocks (any reversible
  9:1 or 4:1 recipe), 54 stacks of the largest form.
* Breaking a drawer keeps its contents and upgrades in the item, like a shulker box.
* **Drawer Controller**: drawers touching it or each other within **12 blocks** form a cluster. Right-click to send
  items into the drawer already holding them; double-click dumps your inventory. With an empty hand, right-click shows
  how many drawers it controls; **sneak + right-click** outlines its reach for a minute (again to hide). **Controller
  Slave** extends the reach, and slaves can chain.

### Barrels
**Iron, Gold, Diamond, Emerald, Netherite and Nexium Barrels** hold 45, 66, 84, 102, 120 and 138 slots. Right-click a barrel with
the matching **Barrel Upgrade** to upgrade it in place (Iron upgrades a vanilla barrel, Gold an Iron Barrel, and so
on). What is inside stays inside.

### Simple network
* **Storage Connector** reads every storage inventory touching it; **Filtered Connector** reads only the one it faces,
  through a filter. **They do not connect to machines**: furnaces, blast furnaces, smokers, brewing stands, hoppers, dispensers,
  droppers, crafters and Nexium's own machines (farms, the Farm Assembler, generators, batteries, the Reactor, the Freezer, the
  Nexus Furnace...) are skipped, because a machine has a different slot behind each face and a connector would see only one of them.
  Feed a machine with a **Conduit** side set to **Net** on the face you want instead (see Conduits). What is refused is the `connectorBlacklist` setting
  (block ids and `#tags`; it starts with the machines above and `#nexium:machines`): take an entry off to connect to that block.
  Both have a priority: items go into the highest priority inventory that takes them, even if a lower
  one already holds some, and come out of the lowest first. At the same priority, items join their own kind first. A Drawer
  Controller behind a connector only fills drawers that already hold the item or are locked to it. **Every conduit**
  carries the storage network along, linking connectors, terminals and other conduits. No power.
* **Storage network on a conduit side**: the **Net** button in an Item or Fluid conduit side's settings makes the network one more channel of the side. An
  extracting side also sends what it takes into the network (**Import**); an inserting side also fills the block it faces from the network (**Export**). The side's
  filter, speed upgrades and redstone setting apply. This replaces the **Import/Export Bus**, which can no longer be made: one in a world turns into a Tier 2 Item, Fluid and Energy
  Conduit whose side on its old face is set to Net, with its filter (a filtered bus keeps the filter on the item side and leaves the fluid side off).
* **Level Emitter**: a redstone signal while the network holds at least (or fewer than) an amount of one item or fluid.
* **Crafting Terminal**: items and fluids in one grid with search (words work together; `@mod` filters by mod, `#tag` by item tag, `$text` by tooltip text, a leading `-` leaves matches out, quotes keep a phrase together) and sorting (A to Z to start with; the button cycles name, count and mod), a network
  fill bar, the vanilla recipe book, and a red **X** that empties the crafting grid. Hovering an item lists the drawers, disks and chests that hold it, and the **Inv / Net** button picks whether crafted items go to your inventory or the network (per player; your inventory if the network is full). **Shift-clicking the result** crafts
  until the network's ingredients run out, but at most **2 stacks of the result per click** (click again for more), so one
  click cannot empty the network. JEI / REI "+" fills the grid from
  the network, and JEI's R and U keys over an item in the grid show its recipes and uses; when something is missing, JEI marks the missing slots in red and REI lists them in the button's tooltip.
  **Right-click the search box** (here, on the recipe book's, and in the Codex) to clear it. The terminal's search, the recipe book's and JEI's (or REI's) stay the same: typing in either changes both (`terminalSearchSync`, client,
  turns it off). Neither mod is required.

### Padlocks
* The **Padlock** (`.I. / ITI / III`: iron ingots and a tripwire hook) keeps other players out of a block. **Sneak + right-click** a chest, barrel,
  drawer, Drawer Controller, Terminal or machine (any block with an inventory or settings, and any network block) with it to padlock it, and again
  to take the padlock off. Conduits cannot be padlocked. The player who puts it on owns it.
* Only the owner, the players on the owner's **team** and server operators can open, fill, empty and break a padlocked block (a red message
  and the sound of a locked chest tell anyone else). Teams are vanilla scoreboard teams: `/team add <name>` makes one and
  `/team join <name> <player>` puts a player on it. The padlock follows the owner's team as it is now.
* One Padlock is used up for each block it goes on, and it comes back when the block is unlocked, or broken by a player the padlock lets
  (creative mode neither uses nor gives them). A padlocked block destroyed any other way takes its padlock with it.
* A padlock on a **double chest** covers both halves; on a **Drawer Controller** it covers every drawer the controller gathers, drawers added
  later too.
* Nobody a padlock does not let can build a Terminal, Connector, Conduit, drawer, Drawer Controller or any other network block against a padlocked
  block, or against a storage network that has a padlocked block in it, so no one can plug in beside the storage and take what is inside. A Storage
  Tablet or a Nexus Link pointed at a padlocked Terminal does nothing for them, and they cannot switch a padlocked machine from a Power Meter or use
  a padlocked Elevator.
* A padlock does not stop hoppers, pipes and other mods' machines, pistons or explosions, and anyone who can reach an unlocked block can padlock it
  first: for that, use a claim mod. Nexium asks the mods that guard blocks (claims, protected regions) before it harvests a crop, builds with
  the Construction Builder, places a torch with the Auto Torch module, scoops or pours fluid with a Fluid Tank, picks up a mob or takes an item
  from a drawer for you, and does nothing a claim says no to.
* The `padlockOpsBypass` setting (on) lets server operators (permission level 2 and up) use, break and unlock any padlock.

### Inventory sorting

Press **O** (`Sort Inventory` under Nexium in Controls) with the mouse over a container's slots to sort that container,
or over the main inventory to sort that: only the area under the mouse, never both, and never the hotbar. Chests,
barrels, ender chests, shulker boxes, hoppers, dispensers, droppers, Nexium barrels and the **Backpack's 36 slots** sort (its
module slots never do; stacks merge to 1,024 (2,048 with the Stacking Module); a Backpack opened from an inventory slot stays in
that slot when the inventory sorts). Stacks are merged first;
shulker boxes and bundles go to the bottom-right slots. Everything sorts **A to Z** (there are no other orders). It works with
the mouse over an item or an empty slot, and its key is separate from JEI's, REI's and EMI's (R shows recipes there as usual);
rebind it in Controls if you like.

### Transfer tweaks
With an empty cursor, in any chest-like screen (chests, barrels, hoppers, shulker boxes, Nexium barrels and drawers, farms, and
so on):

* **Hold Space and left click** an item and **every stack of that same item** in that inventory goes to the other one (the
  player's main inventory and hotbar count as one inventory), not just the stack you clicked.
* **Hold Shift, left click and drag** across slots and **every item the cursor passes over** goes to the other inventory. The
  first slot you press is the ordinary shift-click. In your own inventory screen this works between the **hotbar and the
  main inventory**, in both directions.
* **Scroll the wheel over a stack** to move **one item** at a time: **scroll down** sends one item of that stack to the
  other inventory, **scroll up** pulls one matching item in from it (the player's main inventory and hotbar are one
  side, the chest or machine the other). It works in chests, barrels and machines, not in your own inventory screen, the
  creative menu or the terminals, and each slot's own rules decide what fits. A **bundle** is never touched: over one the
  wheel keeps its vanilla job (choosing which item in it is shown).

Each stack moves with the ordinary shift-click, so where it lands is the screen's own rule. Plain shift + click keeps vanilla's
single stack. In the survival inventory screen only the shift + click and drag is added (Space + click is not); the creative
menu and crafting results keep vanilla's clicks.

### Disk Drive and storage disks
Digital storage for the network, counted like Refined Storage: a disk holds a number of items, of any kinds.

* **Disk Drive** (`IGI / R R / IRI`: iron, glass, redstone): a network block that holds **8 disks**. Place it against a
  conduit, connector or terminal. Right-click it for its screen, or right-click it holding a disk to put the disk in. Each
  bay's light is green (room), yellow (over 75% full) or red (full).
* **Item disks**: 16k (16,000 items), 64k, 256k, 1M and Nexium (4,000,000). **Fluid disks**: 64, 256, 1,024, 4,096 and
  16,384 buckets. What a disk holds is saved with the world under the disk's id, so it stays with the disk when it is
  moved, dropped or put in another drive; the tooltip shows how full it is.
* **Making disks**: a **Disk Casing** (`GRG / G G / III`, makes 2) and a **Storage Part**. A 16k part is
  `RCR / CLC / RCR` (redstone, **copper nuggets**, lapis; a bucket in the middle for a fluid part). Three parts plus a **gold nugget**,
  a **diamond nugget**, an emerald or a Nexium ingot make the next size. Sneak + right-click an empty disk to take it apart again.
* **Priority**: drives start at **10**, above chests (0), so new items go to disks first. The screen has a priority
  (shift-click for steps of 10) and a filter slot for a Basic or Advanced Filter.
* **Move to disks** (in the drive's screen) moves everything the network's chests and barrels hold onto the disks, as
  far as they have room. Drawers keep their items.
* **Move up** (beside it) moves what the **lower tier disks in that drive** hold onto its **higher tier disks**: item disks onto
  higher item disks and fluid disks onto higher fluid disks, never one kind onto the other. Each disk's contents go to the biggest
  disk first and then the next biggest, as far as there is room, so swapping a 16k disk for a 64k one is one click; disks of the same
  tier are left alone, and what does not fit stays where it was.
* **Move to drawers** (the wide button under them) pushes what **that drive's disks** hold, items and fluids, into the drawers of a
  Drawer Controller on the drive's network. Only what a drawer already holds or is locked to goes in (locks are respected), and
  whatever no drawer takes stays on the disks.
* No power and no channels, like the rest of the network.

### Tablets
Sneak + right-click a Crafting Terminal with a **Crafting Storage Tablet** to link it, with no range limit and in any
dimension, as long as the terminal's chunk is loaded. A **Dimensional Anchor** keeps the 3x3 chunks around it loaded;
place it or right-click it to outline those chunks for a minute.

### Fluid Tanks
* **Iron** (16 buckets), **Gold** (64), **Diamond** (256) and **Nexium** (1,024) **Fluid Tank**: a glass cube with a tier-coloured frame that holds one
  fluid and shows it inside, filled to its level (lava glows). Iron: `IGI / GCG / IGI` (iron nuggets, glass, a cauldron); Gold: gold nuggets and glass
  around an Iron tank; Diamond: diamonds and glass around a Gold tank; Nexium: Nexium ingots and glass around a Diamond tank.
* Every side is open to conduits, Fluid Intakes and machines (thermal generators, the Dimensional Input/Output). Right-click with a bucket, or
  another tank in your hand, to fill or empty it; a comparator reads how full it is. Broken, it keeps its fluid in the item, which shows a
  **fill bar** in the fluid's colour.
* **As a bucket in recipes**: a tank holding at least a bucket of a fluid counts as that fluid's bucket in any crafting recipe that asks for one
  (water, lava, ...), in the crafting grid and the Backpack's crafting module; it comes back one bucket lighter. The recipe book and JEI / REI "+" use it too
  (Crafting Terminal, Backpack, crafting table): such a recipe shows as craftable and the tank is put in the grid. (A tank a recipe asks for
  itself, as in the Gold and Diamond tank recipes, is used up as usual.)
* **In the hand it is a big bucket**: right-click a fluid source to scoop a bucket in (an empty tank takes any fluid, a filled one only the
  same), right-click a block to pour a bucket out. Sneak + right-click places the tank, fluid and all; an empty tank places on a plain right-click.

### Dimensional Input / Output
* Click an Input with a **Dimensional Link Card**, then click Outputs. Each link has a name (rename the card in an
  anvil first, or rename later in the block's screen).
* Inputs take items and fluids. Outputs push into everything around them on the sides you turn on, and can have a
  filter so one Input splits items by type. A Transfer Speed Upgrade moves 16 items (1) or full stacks (2).

### Conduits
* **One Conduit** carries items, fluids and Nexus Energy together (`N C N / R H B / N G N`: iron nuggets, a copper ingot,
  redstone, a hopper, a bucket and glass make 8). Every side has its own mode, colours, filter and redstone setting for each of
  the three. Tier 1: 4 items every half second, 100 mB/tick, 2,500 NE/tick. An **Advanced Conduit Upgrade** (`R I R / I P I / R I R`:
  redstone, iron nuggets, an ender pearl; makes 4) makes a conduit Tier 2 (16 items every half second, 2000 mB/tick, 50,000 NE/tick) two
  ways: right-click it on a placed conduit, or put it in the middle of a crafting grid with **8 Conduits** around it (`C C C / C U C / C C C`) to
  make 8 separate **Advanced Conduits**, which place as Tier 2 (and are what a Tier 2 conduit drops when broken). **Tier 3, the Nexium Conduit** moves
  64 items every half second, 40,000 mB/tick and 1,000,000 NE/tick: a **Nexium Conduit Upgrade** (`N U N / U E U / N U N`: Nexium ingots, Advanced
  Conduit Upgrades, an Eye of Ender; makes 2) raises a placed Tier 2 conduit (it says so if the conduit is still Tier 1), or sits in the middle of a
  crafting grid with **8 Advanced Conduits** around it (`A A A / A U A / A A A`) to make 8 **Nexium Conduits**, which place as Tier 3 (gold hub and plates).
  Conduits placed before the Conduit became one item keep working; carrying an old one swaps it for
  a Conduit (and an Advanced Conduit Upgrade for a Tier 2 one), and a Conduit used on one that lacks a type adds it.
* Every side has one or more **insert** colours and one or more **extract** colours; what a side extracts goes to insert sides
  of any of its extract colours. In the side's settings the **In** and **Out** rows are grids of the 16 colours: click one to switch
  it on or off (at least one stays on in each). A side has one filter, shared by all its colours. The **Net** button adds the storage network as one more channel (see Simple network).
* Where a conduit meets a machine it has a **plate** that spells what each strand does there in the strand's own colour: **INSERT**,
  **EXTRACT**, **BOTH**, or a dim **OFF** (three rows on a 12/16-block plate: energy red and item green above the bar, fluid blue below it). Channel colours are
  not drawn on the plate; see them in the side's settings. The three rows keep the same order on every arm, up and down included.
* **Empty hand**: right-click a conduit with nothing in your hand to open the full settings of the side you clicked.
* **Wrench**: right-click a side to cycle its mode, sneak + right-click for the full settings (colours, redstone
  control, priority, round-robin, filter, speed upgrades). Right-click a conduit with a full block to give it a
  facade.
* **Fluid Intake** pulls from the source blocks touching it, up to **8 buckets a second**, and holds **32 buckets**. An **Infinite Lava Source** (obsidian, lava buckets and an
  eye of ender) next to it gives endless lava.
* **Basic Filter** (whitelist/blacklist) and **Advanced Filter** (by item tag). The Advanced Filter's **Tags** button opens
  a tag picker: search every item tag by name and tick any of them (up to 32), and its **Match** button adds
  **Smeltable** (anything a furnace, blast furnace or smoker takes) or **Furnace fuel**. Whitelist/blacklist applies to all of
  it. On a furnace, a Smeltable filter on the conduit's top side and a Fuel filter on another side let one extractor fill
  both the input and the fuel slot without clogging either. A filter sitting in a conduit side, a Connector or
  the Disk Drive is edited in place with the **Edit** button beside its slot (it never leaves the slot, and closing the editor returns
  to that screen).
* **Conduit Scanner** (spyglass, comparator, 2 iron nuggets, redstone): right-click any conduit with it to see everything on
  that conduit network. For each block touching a conduit it shows the side, whether that side takes **Out**, puts **In** or
  both, its channel colours, and its priority and filter. There is a tab for each conduit type the network carries (Item,
  Fluid, Energy), and a button switches between a list grouped by channel colour and a flat list. A red `!` marks a dead end
  (taking out on a channel nothing inserts on, or the other way round); paused and redstone-disabled sides are flagged in the
  tooltip. Click a row to outline that block and its conduit in the world for about 10 seconds, and click again to remove it.

## Tools and Nexium

### All-in-one tools (AIOT)
* A pickaxe, axe, shovel, hoe and sword in one item: **Stone, Copper, Iron, Golden, Diamond, Netherite and Nexium AIOT**.
* **Crafting**: all five tools of one material anywhere in the crafting grid. Enchantments carry over at their highest
  level, Silk Touch and Fortune both stay (one active, one inactive), the best of Sharpness / Smite / Bane of
  Arthropods stays, curses stay, and the AIOT lasts 1.5 times as long as the five tools together (five fresh tools
  make a full AIOT; worn ones a worn one).
* **Netherite**: at a smithing table, a Diamond AIOT and a netherite block (leave the template slot empty).
  **Nexium**: a Netherite AIOT and a Block of Nexium.

  | | Stone | Copper | Iron | Golden | Diamond | Netherite | Nexium |
  |---|---|---|---|---|---|---|---|
  | Durability | 983 | 1,425 | 1,875 | 240 | 11,708 | 15,233 | 18,750 |
  | Attack damage | 9 | 9 | 9 | 7 | 9 | 10 | 11 |

* **Combat**: as hard as that material's axe at a sword's speed, with the sword's sweeping attack, and it disables
  shields.
* **Mining**: everything that material's pickaxe, axe, shovel, hoe and sword mine, as fast as the best of them, with
  the same material limits. It takes every tool and sword enchantment.
* **Right-click** strips logs, scrapes or unwaxes copper and makes paths; **sneak + right-click** tills farmland.
* At an **anvil**, an AIOT holding one of Silk Touch and Fortune takes the other from a book, added inactive.

### Tool menu
* Hold an AIOT or Nexium tool and press **G** (rebind under Controls > Key Binds > Nexium).
* **Mining**: on an AIOT with both Silk Touch and Fortune, switches which is active. The gem shows it: **green for
  Fortune, blue for Silk Touch**.
* **Haste II**: turns a Nexium tool's Haste II on or off. The setting is saved on the tool.
* **Vein size**: steps how many blocks one vein mining swing mines with this AIOT (4, 9, 18, 32 ... up to `aiotVeinMaxBlocks`).
  Vein mining needs no module.
* **Tunnel**: how many 3x3 layers deep one 3x3 swing digs, away from you: off, 2, 3, 8, 16, 24, 32 (up to
  `aiotTunnelMaxLength`). Click it in the menu to step on (round to off after the deepest), or without opening the menu
  **hold Z** (rebindable) and **scroll the wheel**: up for a deeper tunnel, down for a shallower one. It stops at off and at
  the deepest, and while Z is held with an AIOT in your hand the wheel does not change the hotbar slot. A plain press of Z
  shows the readout.
* **3x3 mining** (AIOTs only): switches it on or off. It is built into every AIOT, off until you switch it on (the **X** key does the
  same without opening the menu).
* **Modules** (AIOTs only): one slot, for the Nexus Link. Put it in like any item; the button beside the slot turns it on or off.
* The **Armor** button goes to the armor menu, and its **Tools** button comes back.

### AIOT modules
| Module | Recipe | What it does |
|---|---|---|
| **Nexus Link** | Dimensional Link Card in the middle, ender pearls on the sides, iron ingots in the corners | What the AIOT mines goes straight into a storage network |

* **Nexus Link**: sneak + right-click a Crafting Terminal with the module (or an AIOT that has one) to link it. Drops
  go into that terminal's network in any dimension; what the network can't take drops as usual. **Shulker boxes (any colour) and
  ender chests are never taken**: they drop where they were, in a single swing and in a vein or 3x3 alike.
* **3x3 mining** (no module: built into every AIOT, off until switched on; the old **3x3 Mining Module** is retired, and one still
  in an AIOT keeps its setting for that AIOT and comes back as its materials, 4 iron ingots, 4 redstone and a diamond, when the tool menu
  is opened): mines the 3x3 around the block, facing you. Press **X** (rebind under Controls > Key Binds >
  Nexium), or use the tool menu button, to switch it on or off for the AIOT in your hand. With a **tunnel length** set in the tool menu it digs that
  many 3x3 layers going away from you, one swing, with the same rules for every block. Only blocks the AIOT is made for, at most about twice as
  hard as the block you mined, and never blocks with contents such as chests.
* **Vein mining** (no module, **any tool or an empty hand**): mining any block, stone included, mines every block of the same
  kind touching it, up to the size set in an AIOT's tool menu (any other tool or a bare hand takes up to `aiotVeinMaxBlocks`).
  Grasses, ferns, bushes, dead bushes, azaleas and leaf litter (the `#nexium:vein_plants` tag) count as one kind, so a mixed
  patch clears in one swing, and cost no durability. Blocks with contents (chests, hoppers, furnaces, conduits, drawers, machines) are vein
  mined too and drop what they hold as usual (the 3x3 module still leaves them alone), and the tool
  must be right for the block (obsidian needs a diamond-grade pickaxe or AIOT; a bare hand takes only what it can break, such as
  dirt, sand or logs). Other tools and AIOTs pay 1 durability per block, and a tool that breaks stops the vein.
  **Hold the Vein Mine key** (**Left Control** by default; change it under Key Binds) while mining; without it, you mine one
  block. **Blacklist**: the `veinBlacklist` setting (Nexium Settings > All-in-one Tools > Vein mining blacklist, or `config/nexium.json`)
  lists blocks vein mining never takes, with any tool: block ids such as `minecraft:diamond_ore` or tags such as `#minecraft:logs`.
  The screen can add the block you last looked at. A data pack can also list blocks in `#nexium:vein_excluded` (empty by default).
* **The old Vein Mining Module** is retired. It stays in the game only so that AIOTs and chests that hold one still load:
  it can't be crafted, right-clicking it gives back its materials (4 iron ingots, 4 lapis lazuli and a diamond), and so
  does opening the tool menu of an AIOT that still has one installed.
* With an AIOT in hand, a **faint pale green outline** shows the blocks your next swing would take along with the one you
  look at (the rest of a vein while the key is held, the 3x3 or the tunnel). Sneaking mines one block, so nothing is
  outlined. It uses the same rules as the mining, and shows for 20 seconds after you switch to an AIOT or press the 3x3
  (X), tunnel (Z) or vein key, and while the vein key is held, like the readout below. `aiotMiningPreview` (client) turns it off.
* A small readout in the bottom right corner, by the hotbar, shows what the AIOT in your hand is set to: Silk Touch or
  Fortune (when it holds both) the vein size and each module's state (3x3 on, tunnel depth, Nexus Link). It shows for 20
  seconds after you switch to an AIOT or press the 3x3 (X), tunnel (Z) or vein key, stays up while the vein key is held, then fades
  out. `aiotHudSeconds` (client) changes the time, 0 keeps it up; `aiotHud` turns it off.
* Each block costs 1 durability, Fortune, Silk Touch and the Nexus Link apply, and spawn protection is respected.
  **Sneak** to mine just one block.
* If an AIOT breaks, the modules in it drop at your feet (on/off setting and Nexus Link terminal kept).

### Construction Builder
Builds out from the block you right-click: every connected block of that kind gets a new block on the face you clicked.
With a block in your offhand it spreads across **any** solid block on that face, whatever its kind (stone, bricks, deepslate...).
It places the block in your **offhand**, or else a copy of the one you clicked (facing the same way). Each one is a
freshly placed block: a crop is planted, not grown, and candles or snow layers are placed one at a time. A double slab
is placed as one and uses two slabs.

* **Tiers**: Iron places up to **9** blocks a click, Diamond **27**, Netherite **64**, Nexium **128** (and never breaks).
  Each block costs 1 durability. Iron: `PLP / IGI / I I` (paper, lapis lazuli, iron nuggets, a gold nugget). Add a
  **diamond** in a crafting grid for Diamond; at a smithing table (template slot empty), a **netherite ingot**
  makes Netherite and a **Nexium ingot** makes Nexium. Upgrades keep its settings and module.
* **Modes**: **Extend** (the whole connected face), **Line** (one row, along the way you look) and **Exchange** (swaps
  the clicked surface for your offhand block and gives you what the old blocks drop when broken, so stone comes back
  as cobblestone and glass as nothing; never containers or unbreakable blocks).
* A **pale blue outline** shows where the blocks will go before you click; `builderPreview` (client) turns it off. The **Ghost fill** button in the
  tool menu (G) sets how solid the ghost blocks look: 0% (just the outline), 10% (the default faint fill), 25%, 50%, 75% or 100% (nearly solid). The
  readout by the hotbar shows its mode, plane and size.
* **Tool menu (G)**: Mode; **Plane** (any, flat or upright: which way it may spread); **Size** (steps down from the tier's
  limit); **Undo**, which takes back your last build and returns its blocks (the last 2 builds, until you log out; blocks
  changed since are left alone); and a slot for a **Nexus Link Module** with its on/off switch.
* Blocks come from your inventory first, then from the storage network of its Nexus Link: sneak + right-click a
  Crafting Terminal with the builder to link it. Creative players need no blocks. Doors, beds and other two-part blocks
  are left alone.
* If a builder breaks, the module in it drops at your feet.

### Diamond Nugget
* Nine **Diamond Nuggets** make a diamond and a diamond makes nine.
* **Smelting diamond gear**: a diamond tool, weapon, armor piece, horse armor or the Diamond AIOT smelts (furnace, blast furnace or
  Nexus Furnace) into nuggets. A whole one gives what its diamonds are worth (pickaxe 27, sword 18, shovel 9, hoe 18, boots 36,
  helmet 45, leggings 63), and wear takes its share off (half worn, about half), never fewer than one. A stack holds 64, so the
  chestplate (72) and the AIOT (99) give 64.

### Autocrafting

* **Pattern Encoder** writes a recipe onto a **Blank Pattern** (paper, redstone, iron nugget). *Crafting* patterns hold a 3x3 recipe; *Processing* patterns hold the
  items to send to a machine and the items that come back.
* **Item tags in patterns**: a small square in the corner of each input that holds an item opens a picker of the item tags that item is in
  (planks, logs, wool...) and "Just this item"; a tagged input (green square) stands for any item of the tag, in both kinds of pattern. The
  Autocrafter and the planner use the member the network has most of; every slot of the same tag takes the same member in one craft, and a crafting
  pattern tries members until the recipe makes what it says (planks into oak stairs needs oak). JEI's "+" still fills the encoder with specific items.
* **Clearing a Pattern**: sneak and right-click with an encoded Pattern to turn it back into a Blank Pattern.
* **Autocrafter**: 27 pattern slots, on the storage network, powered by Nexus Energy (100,000 NE buffer, 500 NE per crafting step, 250 NE per push).
* **Crafting Terminal > Craft**: pick an item and an amount; the plan shows what is crafted, taken from storage and missing, and Start runs it. Ingredients are crafted
  first from other patterns, and requests run side by side. Processing patterns push into machines next to the Autocrafter.
* **Autocrafting Monitor**: lists every request with progress and status, and cancels them.

### Jetpack, battery cells and the Charging Station
* **Battery cells** (Iron Cell 250,000 NE, Gold Cell 1,000,000, Diamond Cell 10,000,000, Nexium Cell 100,000,000; the Batteries are the same up to Diamond, and the Nexium Battery holds 1,000,000,000) keep their charge in the
  item; a bar under the item shows it. The **Charging Station** holds four of them (or a Jetpack or Tablet with a cell in it) and
  charges them from what it takes in from touching Energy Conduits and Batteries, 40,000 NE a tick in all, shared by the cells that are
  charging (one cell gets 40,000, two get 20,000 each, all four 10,000 each). It holds 10,000,000 NE itself. A **cell is crafted around the
  Battery of its own tier** (`_N_ / NBN / NRN`: nuggets, diamonds or Nexium ingots round it, redstone below: iron nuggets and a redstone, gold nuggets
  and a redstone block, diamonds and a redstone block, Nexium ingots and a redstone block), and takes the charge the battery held, as far as the cell
  can hold it; crafting a Battery up a tier **keeps its charge** too.
* **Jetpacks**, three of them: right-click one to wear it in the **wings slot** (or the chest slot), so a chestplate can be worn too. Sneak and
  right-click it (or press **J**, Controls > Key Binds > Open Jetpack, while it is worn) to put a battery cell in. They use 8 NE a tick thrusting
  and 4 hovering, and when the cell runs out the flight ends. They take the armor enchantments an elytra does (all four Protections at once) plus
  Thorns and the curses, and do not glide.
  * The **Iron Jetpack** (`IRI / IBI / FHF`: iron nuggets, a redstone block, a blast furnace, two firework rockets and a hopper) makes **short
    hops**: hold jump in the air to rise, let go to drop. It has **no hover**, and only 30 ticks of thrust (a second and a half; setting
    *Iron Jetpack hop*) between one landing and the next. It stays ready while you fall, so the end of a hop does not hurt.
  * The **Diamond Jetpack** is the full flight: jump in the air to take off; then jump rises, letting go **hovers** and sneaking sinks. It is an
    Iron Jetpack and a Diamond Block at a smithing table. Jetpacks made before there were tiers (`nexium:jetpack`) are Diamond Jetpacks and fly as they did.
  * The **Nexium Jetpack** flies like the Diamond one, twice as fast (setting *Nexium Jetpack speed*, 200%): a Diamond Jetpack and a Nexium Block at a
    smithing table. Like every Nexium item it survives fire and lava.
  * A smithing upgrade keeps the cell inside (and its charge), the enchantments and the settings.
* **Jetpack keys** (unbound until you set them under Controls > Key Binds): **Jetpack Engine On/Off** (off: no flight and no power use)
  and **Jetpack Hover On/Off** (Diamond and Nexium; an Iron Jetpack never hovers). With hover off, hold jump to thrust and rise, and let go to drop;
  jumping in the air takes off again.
* **Crafting Storage Tablet**: now needs a battery cell (sneak and right-click it): opening the linked terminal costs 100 NE (1,000 from
  another dimension) and the open screen 2 NE a tick; without enough charge it will not open.

### Nexium
* **Nexium Ingot**: a diamond, an emerald and a netherite ingot in a crafting table make
  **3 ingots**. Nine make a **Block of Nexium** (a beacon base).
* **Nexium Nugget**: nine make a Nexium Ingot and an ingot makes nine. A nugget is the centre of a Redstone Fuel Rod.
* **Gear**: at a smithing table, the netherite piece and a Nexium ingot (leave the template slot empty). There is a
  Nexium **sword, pickaxe, axe, shovel, hoe, spear, helmet, chestplate, leggings and boots**, and the Nexium AIOT.
  Everything Nexium survives fire and lava. The bow, crossbow, trident, mace, shield, shears and the horse and nautilus
  armor are in [Nexium weapons and extras](#nexium-weapons-and-extras) below.
* **Tools**: netherite's mining speed and level, 2,500 uses, one more attack damage than netherite.
* **Haste II**: Nexium mining tools give the real **Haste II** effect while held, so with Efficiency V they mine as
  fast as netherite with Efficiency V under a Haste II beacon. It goes as soon as the tool is put away.
* **Armor**: 24 armor and 20 toughness in all, 0.15 knockback resistance per piece. It takes armor trims and keeps
  piglins calm.

### Nexium armor bonuses
| Bonus | Needs | What it gives |
|---|---|---|
| **Nether-forged** | full set | Fire Resistance: no fire or lava damage |
| **Miner's set** | full set | No mining slowdown underwater or off the ground |
| **No knockback** | full set | Hits and explosions don't push you back |
| **Water breathing** | full set | Water Breathing: you can't drown |
| **Night vision** | helmet | Night Vision |

* **Armor menu**: press **G** with no AIOT or Nexium tool in hand, or click **Armor** in the tool menu. Each bonus has
  an on/off switch, saved on the piece that carries it.

### Nexium weapons and extras
A bow, a crossbow, a trident, a mace, a shield, shears, and armor for a horse and a nautilus. Like the tools, each is the
vanilla item one step up: **2,500 uses**, enchantability 18, repaired with Nexium ingots, and proof against fire and lava.
At a smithing table, the vanilla item and a Nexium ingot (leave the template slot empty); its enchantments and wear stay.
The horse and nautilus armor are made from the netherite ones. Each also has one edge over its vanilla self:

| Item | Made from | What it has over the vanilla one |
|---|---|---|
| **Nexium Bow** | Bow | Arrows fly 25% faster, so they hit 25% harder and reach further; full draw in 15 ticks instead of 20 |
| **Nexium Crossbow** | Crossbow | Arrows fly 25% faster; rockets and loading are as in vanilla |
| **Nexium Trident** | Trident | 10 attack damage in the hand (vanilla 9) and 9 thrown (vanilla 8); Loyalty, Riptide and Channeling as usual |
| **Nexium Mace** | Mace | 1 more attack damage, and the smash bonus is 25% bigger |
| **Nexium Shield** | Shield | An axe disables it for half as long; it takes no banner |
| **Nexium Shears** | Shears | 2,500 uses (vanilla 238); counts as shears everywhere in the game |
| **Nexium Horse Armor** | Netherite Horse Armor | Armor 20 (netherite 19), toughness 5 (3), knockback resistance 0.15 (0.1) |
| **Nexium Nautilus Armor** | Netherite Nautilus Armor | The same numbers as the horse armor |

* **Enchantments** are the vanilla item's: Power, Punch, Flame and Infinity on the bow; Quick Charge, Multishot and
  Piercing on the crossbow; Loyalty, Riptide, Channeling and Impaling on the trident; Density, Breach, Wind Burst and
  Fire Aspect on the mace; Efficiency on the shears; Unbreaking and Mending on all of them (not on the armor).
* **Shield**: it is a flat icon in the inventory and a shield with a design of its own in the hand and on the arm
  (vanilla's shield picture can't be given another texture, so Nexium draws this one itself).
* **Trident**: in the hand it has its own texture; a thrown one is drawn like a vanilla trident while it flies.
* **Shears**: they pass for the vanilla shears wherever the game asks "is this the shears?": sheep, mooshrooms, snow
  golems, bees' nests, pumpkins, leaves, cobwebs, vines, tripwire and leashes, loot tables, and a dispenser. Another mod
  that asks the same question gets the same answer (the Nexium Shears are in no `#shears` tag: vanilla has none).

## Essentials

### Explosions and endermen
Creeper and ghast explosions break no blocks and light no fires (they still hurt), and spare item frames, paintings,
armor stands, dropped items, minecarts and boats. TNT, beds, respawn anchors, withers and end crystals work as in
vanilla. Endermen never pick up blocks.

### Backpack, trinket, wings, arrow and totem slots
* Five slots that use no inventory space. Above the offhand slot: the **backpack slot** (a Backpack), the **trinket
  slot** (the magnet) and the **wings slot** (an elytra, or any item that glides like one). Under the crafting grid:
  the **arrow slot** (up to 64 arrows of any kind) and the **totem slot** (a Totem of Undying or any item with death
  protection).
* Shift-click an item to send it to its slot.
* **Arrows**: bows and crossbows shoot from the arrow slot after anything held in a hand and before arrows in your
  inventory. Arrows you pick up fill the slot first.
* **Totem**: if you would die with no totem in either hand, the one in the totem slot saves you.
* An elytra in the wings slot glides like one in the chest slot, so you can wear a chestplate too. Unbreaking and
  Mending work on it, and its protection enchantments add to your armor's.
* The slots are saved with your player and drop on death like the rest of your inventory (unless keepInventory).

### Magnet
* Crafted from 5 iron nuggets, 1 redstone and 1 lapis lazuli:
  ```
  R . L
  I . I
  I I I
  ```
* Works while it is in your **trinket slot**. It picks up every item and experience orb in range, through walls.
  **Sneak + right-click** it to change the range (4, 8, 12, 16, up to `magnetMaxRange`). Press **M** to switch it on
  or off.

### Backpack
* Crafted from 8 leather around a chest:
  ```
  L L L
  L C L
  L L L
  ```
* Wear it in the **backpack slot** (shift-click it, or **sneak + right-click** it in your hand). It holds **36 stacks**,
  as much as your whole inventory including the hotbar, and uses no inventory space. Press **B** to open the worn one
  (change the key under Controls > Key Binds), or **right-click** a Backpack in your hand to open that one. A Backpack
  can't hold another Backpack. Its contents are saved in the item: it drops with everything in it when you die (unless
  keepInventory is on), and can be kept in a chest.
* It has **6 module slots** at the right of its screen. Each module fits once, and the button beside it switches it
  on or off. Modules only work while the Backpack is worn. There are more kinds of module than slots (Auto Torch, Feeding,
  Compacting, Stacking, Restocking, Crafting, Magnet, Sort and Void), so choose which six to fit. The Magnet and the Void
  also have a small **funnel button** beside their switch: it opens the module's **filter** (see below).
* **Auto Torch Module** (4 torches around a redstone lamp, with copper nuggets in the corners): places torches taken
  straight from the Backpack wherever a hostile mob could still spawn within **32 blocks** of you in every direction:
  in the open, in caves behind walls, even in caves nobody has seen. It reads the real block light and only lights
  ground that is dark, and the torches are spaced as far apart as they can be and still leave no dark block (a torch
  stops spawns 13 blocks away, so on open ground they sit in a staggered grid about 19 blocks apart). It places up
  to 8 per sweep, takes no more than the Backpack holds, and does nothing in the Nether (light can't stop spawns
  there) or in adventure or spectator mode. It works while the Backpack's screen is open too: the torches on the screen are the
  ones placed.
* **Torch Stack Module** (retired): every stackable item stacks to **1,024** in the Backpack's slots now, with no module. The item
  stays in the game so a Backpack that holds one still loads, but it does nothing, has no recipe and no longer fits a slot.
* **Feeding Module** (4 bread around a golden carrot, with copper nuggets in the corners): eats for you. Once a second it
  checks how much of your hunger bar is missing and eats the food in the Backpack that restores the most without any of it
  being wasted. It never eats foods with side effects (rotten flesh, pufferfish, golden apples, chorus fruit and the like),
  and does nothing in creative mode. It works while the Backpack's screen is open too. A **Feeding** panel under the module
  slots in the Backpack's screen sets when it eats, for that module: **Eats at N** is the hunger level (of 20) it eats at or
  below, 19 at first (as soon as any hunger is missing); a click steps it lower (18, 16, 14 ... 2, then back to 19) and a
  shift-click steps it higher. **No waste** (the default) eats only food that restores no more than is missing; **May waste**
  eats at that level whatever is missing: the best-fitting food, or the smallest if every food is bigger than what is missing.
* **Compacting Module** (4 pistons around a crafting table, with copper nuggets in the corners): packs what the Backpack
  holds into storage blocks once a second: 9 iron ingots into an iron block, 9 nuggets into an ingot, 9 wheat into a hay
  bale. It finds what packs into what from the crafting recipes, the way the Compacting Drawer does, and only uses packs that
  craft straight back, so nothing is lost or changed (sand never becomes sandstone) and modded blocks work too. The blocks
  go in the Backpack's own free slots, and renamed or enchanted items are left alone. It packs while the Backpack's screen is
  open too: the blocks appear on the screen a moment after the last ingot goes in. **Dried kelp is never packed** into dried kelp blocks.
* **Stacking Module** (Nexium ingots in the corners, chests on the sides, an ender chest in the middle: `NCN / CEC / NCN`): doubles the stack
  limit of that Backpack, from 1,024 to **2,048** per slot. It is **always on once fitted**, with no switch. Feeding, Restocking and
  Compacting use the new limit. Stacks already over 1,024 stay if you take it out; they just cannot be added to.
* **Restocking Module** (copper nuggets in the corners, 2 hoppers, 2 chests and a diamond in the middle: `IHI / CDC / IHI`): tops up
  what you are using. A stack in the hotbar or the offhand that is being used up (blocks you place, arrows you shoot) is refilled
  to a full stack from the Backpack when it gets down to 8 (the `restockTopUpAt` setting), or when the last
  one is used. Only use counts: a stack you move or throw away whole is left alone (as is the hotbar for half a second after any click in a menu, such as a shift-click or Space + click), and it does nothing in creative mode. When the
  Backpack has none of the item left but holds a **bigger form** of it, it unpacks just enough: Triple Compressed stone becomes
  Double Compressed, then Compressed, then stone, an iron block becomes ingots, and what was not needed stays in the Backpack.
  Which block unpacks into what comes from the crafting recipes, as for the Compacting Module (only packs that craft straight
  back), and renamed or enchanted items are never unpacked. It works while the Backpack's screen is open too.
* **Crafting Module** (copper nuggets in the corners, any planks on the four sides, a crafting table in the middle: `IPI / PTP / IPI`):
  gives the Backpack's screen a **3x3 crafting grid** with a result slot, in a panel at its right (the screen is centred with it).
  Put items in the grid by hand or open the **recipe book** (its button is under the grid): the book lists what the Backpack's
  slots and your inventory can make, and a recipe you click, or a recipe viewer's JEI or REI "+", fills the grid from the Backpack
  first and your inventory after it. After every craft the emptied grid slots refill from the Backpack, so a shift-click on the
  result crafts all there is. The **x** in the panel's corner **hides the grid** (what is in it goes back in the Backpack, and the screen
  is its plain width) and a small **Craft** button beside the title shows it again; the Backpack remembers which. Take the module out or switch it off, or close the screen, and what is in the grid goes back into the
  Backpack. When the screen is too narrow for the recipe book beside it, the open book covers the screen, as in vanilla. JEI and REI keep their item lists clear of the crafting panel (it sticks out to the right of the screen).
* **Magnet Module** (copper nuggets in the corners, redstone on the four sides, a Magnet in the middle: `IRI / RMR / IRI`): pulls the
  items lying within **6 blocks** of you (the `backpackMagnetRange` setting, 1 to 32) straight into the Backpack's slots, as many as
  fit, and they fly to you as in a normal pickup. Items you walk over go into the Backpack first as well, before your inventory, and
  whatever does not fit is picked up as usual. It leaves alone what you threw yourself, items still in their pickup delay and items the
  game keeps for another player, and it works while the Backpack's screen is open too. It takes **everything** until you set its
  **filter** (the funnel button beside its switch, or right-click the module in your hand): the same screen as the Basic and Advanced
  Filters, with items, tags, matching components, and a whitelist or blacklist. The filter is kept on the module, so it stays with it
  when you take it out. The trinket **Magnet** is a separate item; what it pulls to you goes through the Backpack's Magnet and Void
  modules as well.
* **Sort Module** (copper nuggets in the corners, comparators above and below, books at the sides, a hopper in the middle: `ICI / BHB / ICI`):
  sorts the Backpack's 36 slots **A to Z** (as the **O** key does, stacks merged first) every time you **close its screen**. It does
  nothing to the module slots and nothing while the screen is open; switch it off with its button when you want to keep your own order.
* **Void Module** (copper nuggets in the corners, obsidian on the four sides, a Trash Can in the middle: `IOI / OTO / IOI`): destroys the
  items you would pick up that are **on its list**, by walking over them or pulled in by a magnet, before they reach your inventory or
  the Backpack (a puff of reverse-portal particles and a quiet sound show it). It starts with **nothing on its list, so it destroys
  nothing**: set its filter first (the funnel button, or right-click the module in your hand). Items that are **enchanted, renamed or
  filled** (a shulker box or bundle with things in it, a Backpack with things in it) are never destroyed, even when they are on the list. What you
  throw yourself is not touched, so throwing an item away still works, and the Void wins over the Magnet when an item is on both lists.
* **Trash**: the Backpack's screen always has a trash slot, under the module column (no module needed). Drop an item on it to get
  rid of it. It keeps the last item you put in until you put another in or close the screen, so you can take it back; shift-click
  empties it into your inventory. (The **Void Module** does the same to items you pick up, by itself.)

### Shulker box preview
* A shulker box with something in it shows a **9 x 3 grid of what is inside** under its name, in slots the colour of the box, with
  every item and count. It replaces the normal item list ("Iron Ingot x64 ... and 12 more"), which is hidden; an empty box and
  other containers keep their normal tooltip.

### Diagonal placement
* Hold **Left Alt** (change it under Controls > Key Binds, in the Nexium group) and **right-click a block with a block in your
  hand** to place it **diagonally**: one step out from the face you clicked and one step over toward the **nearest edge of that
  face**, the edge your crosshair is closest to. Aim near the top of a wall and the block lands diagonally up and out; near its
  left edge, diagonally left; on a top face, toward the edge you are nearest.
  ```
  aiming at the top part of the face:        aiming at its left part:

              [ NEW ]                        [ NEW ]
     [BLOCK]                                          [BLOCK]
  ```
* **Aim at the middle of the face instead** (the middle half of it each way) and the block goes **straight across from it with a
  one block gap**: two out from the face, nothing between, with no sideways step. Same key, the area you aim at decides.
  ```
  aiming at the middle of the face:

  [BLOCK]    gap    [ NEW ]
  ```
* The new block touches the one you clicked only along an edge, and it **may float**, so staircases, roofs, diagonal lines and
  pillars need no support block first. It uses up the item like any placement (not in creative), follows the aimed half of a slab or
  stair and the face for logs, never replaces a block (tall grass and water it does, as in vanilla), and refuses where you may not
  build (adventure and spectator mode, spawn protection, out of reach, or where another mod's protection says no).
* With the key held, a **white outline** shows the cell the block would go in before you click, and a **red** one where that cell is
  already taken (so nothing would be placed). On the block you aim at, the face is drawn in **zones** as in Tweakeroo: a **middle square**
  (straight across, with the gap) and a **trapezoid toward each edge** (diagonal). The zone you are aiming at, and so the one used, is
  **filled in gold**; the others are faint lines. `diagonalPreview` (client) turns it all off.
* Without the key, right-click places the normal way. The block must be in your main hand or, failing that, your offhand.

### Free camera
* Press **K** (change it under Controls > Key Binds, in Nexium) to take the camera off your player. You stay where you are while the
  movement keys and the mouse **fly the camera through everything**: forward goes where it looks, jump goes up, sneak goes down,
  sprint is 3 times faster, and **Left Ctrl + the scroll wheel change the speed** (10 blocks a second to start; the speed key is
  `Free Camera Speed` under Controls > Key Binds, in Nexium). The plain scroll wheel does nothing. Press K again to come back.
* **No fog** while the camera is away: the render distance's haze, water, lava, powder snow, blindness and darkness fog are all
  removed, so you see clearly to the edge of the loaded world, underwater or underground. (Setting `freeCameraNoFog`: turn it off to keep the usual fog.)
* **Night vision:** the world is drawn with the Night Vision effect at full strength while the camera is away, so caves, nights and unlit
  rooms are as bright as day. It only changes how things look; your player is not given the effect. (Setting `freeCameraNightVision`.)
* **Nothing is culled:** the game normally draws only what it can reach from the camera through open space, which leaves caves and
  terrain undrawn when the camera is inside rock or under the world. That culling is off while the free camera is away. (Setting `freeCameraNoCaveCulling`: turn it off to let the game cull as usual, if the camera flickers inside rock.)
* While it is away nothing you click reaches the world, and the hand, the experience bar and its level number are not drawn. Your own
  body is drawn once the camera is outside it. It ends by itself if your player is hurt or dies, or you change world. It is all on the
  client: the server is not told.

### Zoom
* **Hold the Zoom key** (none until you pick one: Controls > Key Binds, in Nexium) and the view closes in smoothly; **scroll the wheel
  while it is held** to zoom in more or less, from 1.25x to 20x (4x to start; the level is remembered, and the hotbar does not change
  while you do). Let go and it eases back out. **Mouse turning slows down by the same amount** so aiming stays steady. It also works
  from the free camera. All on the client.

### Villagers
* **Trades never run out, and never get dearer.** Every trade can be made as often as you like and none is ever locked after a few uses,
  and using a trade does not raise its price: prices ignore **demand** (a trade that had gone up goes back to its base price). The
  discounts and surcharges for how the village sees you still apply. It applies to villagers and wandering traders alike.
* **Trade cycling.** In a villager's trading screen press **C** (change it under Controls > Key Binds, in Nexium) to give a villager
  **nobody has traded with** a new set of trades, again and again until you like them, the way breaking and replacing its job site
  block does, without the block. It only works on a Novice with no experience and no trade used: once you trade with a villager, or
  it has experience, its trades stay. The new trades keep your discounts (reputation, Hero of the Village).

### Mending anywhere
* Experience orbs repair **any damaged item with Mending in your inventory**, not only what you hold or wear: the hotbar, the main
  inventory and the extra slots too. Each orb picks one at random, at the usual rate (2 durability for each point). It is the same
  for the XP you collect from the Experience Farm and the Nexus Furnace.

### Combined sponges
* **Nine sponges craft a Large Sponge, nine of those a Huge Sponge, nine of those a Giant Sponge**, and each crafts back into nine of the
  one below.
  | Sponge | Reach | Soaks up |
  | --- | --- | --- |
  | Sponge | 6 blocks | 65 water blocks |
  | **Large Sponge** | 14 blocks | 585 |
  | **Huge Sponge** | 32 blocks | 5,265 |
  | **Giant Sponge** | 64 blocks | 47,385 |
* They work like a sponge: placed next to water (or when water comes next to them) they soak up the water they can reach through the
  water, kelp and seagrass included, and turn **wet**. A wet one **dries in a furnace** (10, 20 or 40 seconds for a Large, Huge or
  Giant one) or at once in the Nether, and can soak again. Each is mined with a hoe, drops itself and shows its reach in its tooltip.
* A Backpack's Compacting Module packs sponges by itself (nine become a Large Sponge). They are in the Nexium Storage creative tab.

### Compressed blocks
* Twenty-nine bulk blocks have compressed versions that hold **9, 81 and 729** of them: **stone, cobblestone, deepslate, cobbled
  deepslate, tuff, granite, diorite, andesite, calcite, dripstone block, smooth basalt, terracotta, sandstone, red sandstone,
  obsidian, netherrack, blackstone, basalt, magma block, end stone, dirt, mud, clay, sand, red sand, gravel, soul sand, soul soil
  and snow block**. That is 87 new blocks: *Compressed*, *Double Compressed* and *Triple Compressed* of each. (Ice has none: 9 ice
  make packed ice and 9 packed ice make blue ice already, each with a way back.)
  ```
  B B B
  B B B      9 of a block make 1 Compressed block, 9 of those a Double Compressed, 9 of those a Triple Compressed;
  B B B      each one crafts back into 9 of the one below
  ```
* Each is mined like the block it stands for (same hardness, blast resistance, sound, light and tool; compressed obsidian takes a
  diamond pickaxe) and drops itself. Its tooltip says how many of the plain block it stands for. They are in the Nexium Storage
  creative tab.
* A Backpack's **Compacting Module** packs them by itself (729 cobblestone become one Triple Compressed Cobblestone), because it finds
  what packs into what from the crafting recipes, and a **Compacting Drawer** holds a block and its compressed versions as tiers.
* **Way back for one-way packs.** The Compacting Module only packs what crafts straight back, so these blocks, which packed but
  could not unpack, now craft back into exactly what made them (one block in the crafting grid): **snow block** into 4 snowballs,
  **clay** into 4 clay balls, **amethyst block** into 4 amethyst shards, **glowstone** into 4 glowstone dust, **honeycomb block**
  into 4 honeycomb, **magma block** into 4 magma cream, **melon** into 9 melon slices, **dripstone block** into 4 pointed
  dripstone and **resin bricks** into 4 resin bricks. Quartz, nether bricks, prismarine bricks and wool are left out (this version
  already crafts those blocks into slabs), and so are planks, coral, bamboo, honey bottles, flint and rabbit hide. Loose glowstone
  dust, honeycomb, magma cream and amethyst shards in a Backpack with the Compacting Module are packed 4 at a time until you
  unpack them.

### Elytra enchanting
At an anvil, elytra take Protection, Fire, Blast and Projectile Protection from books, all four at once (every armor piece does now).

### Anvil: never Too Expensive
An anvil never says **Too Expensive!**: any job can be done, for its **full cost** in levels (the screen shows it, say
"Enchantment Cost: 68"), as long as you have the levels. `anvilNoCostLimit` set to false brings vanilla's 40-level limit back.

### Enchantment levels and exclusions
* **Level V**: Protection, Fire Protection, Blast Protection, Projectile Protection, Unbreaking, Looting, Fortune and Respiration
  go up to V in the enchanting table, at an anvil (two IV books make a V), in loot chests and from villagers.
* **Together**: all four protections on one piece, Mending with Infinity, and Sharpness with Smite. Bane of Arthropods still
  excludes both, and Fortune still excludes Silk Touch.
* This is done with data files (`data/minecraft/enchantment`), so a data pack can change it.

### Enchanted Grindstone
Craft it from a **Grindstone, a Book and Lapis Lazuli** (shapeless: anywhere in the crafting grid). It is a grindstone to look at
(same shape, same ways of being placed, with a violet wheel) but its menu does something else: it **pulls enchantments off an item
one at a time, each onto a book of its own**, for free.

* Right-click it. Put an enchanted tool, armor piece or **enchanted book** in the top slot and plain **Books** in the Book slot. The
  list shows every enchantment on the item (curses in red); **click one** and it comes off onto a new Enchanted Book that holds just
  that enchantment, using up one Book. The item keeps its wear, its name and every other enchantment.
* It costs no experience and gives none back. Curses come off like any other enchantment. A book that already holds a single
  enchantment has nothing to separate. An AIOT's inactive Silk Touch or Fortune is listed and taken off like the rest.
* A list longer than five scrolls with the mouse wheel. If your inventory is full the new book drops at your feet; closing the screen
  gives back what is in the slots. The plain Grindstone is unchanged: it still wipes enchantments for experience.

### Trash Can
Craft it from a **Cauldron and a Hopper** (shapeless: anywhere in the crafting grid). It **destroys every item put in it**, and keeps
nothing, so it never fills up.

* **Pipe items into it**: a hopper, a dropper or an Item Conduit pointing at it, from any side.
* **Right-click it** for a screen with one slot: drop an item on the slot to destroy the whole stack (a right click destroys one).
  Shift-click moves nothing there, so an item is only destroyed by dropping it on the slot on purpose.
* Items only: it takes no fluids or energy. Storage Connectors never connect to it (it is on `#nexium:machines`), so it cannot take
  what is on a storage network. Nothing it destroys can be got back.

### Master Librarian
At a **Farm Assembler**, pick **Master Librarian**, put in **12 villagers** (spawn eggs or Captured Mobs) and press Build. The
villagers are used up and a **Master Librarian** comes out as a Captured Mob: right-click a block to let him out.

* He sells an **enchanted book of every enchantment at its highest level**: Mending and the other treasure enchantments
  too, level V ones included, but no curses. A trade takes emeralds and a book, at the villagers' own prices: 2 emeralds plus
  up to 5 + 3 per level more, doubled for treasure enchantments, never above 64. Each trade has the usual 12 uses.
* He is level 5 with every trade unlocked. A librarian made this way doesn't count as a villager for any recipe, so it can't
  be fed back in.
* `librarianVillagers` changes how many villagers he takes.

### Hostile Mob Switch
A block that **turns hostile mob spawning off for the whole world**. Make it at a **Farm Assembler**: pick **Hostile Switch** and put in
**140 hostile mobs of any kind** (zombies, creepers, endermen, blazes and so on, as spawn eggs or Captured Mobs), then press Build.

* Right-click it. **Stop hostile spawning** turns the setting on, **Allow hostile spawning** turns it off. It is **one setting for the whole
  world**, saved with the world: every switch shows and changes the same state, wherever it stands and whether or not its chunk is
  loaded. While it is on, no hostile mob spawns near any player, in any dimension.
* It does what **Peaceful** does to spawning, without removing mobs that are already there: the usual spawn cycle, phantoms and
  patrols are off, and so are the spawns the `spawn_monsters` game rule governs (zombified piglins from a nether portal,
  reinforcement zombies, endermites from an ender pearl, creakings). **Mob spawners and spawn eggs still work.**
* A **redstone signal** on a switch follows too: power turns hostile spawning off, and losing the power turns it back on.
* Breaking a switch leaves the setting as it was, so keep one to turn it back. It drops with any tool.

### Temppad

A time door like the TVA's in *Loki*. **Craft:** Nexium ingots in the corners, ender pearls on the sides and a clock in the middle (`NPN / PKP / NPN`).

* **Right-click** it for the list of saved places. Type a name and press **Save here** to keep where you stand (position, dimension and
  facing); an empty name becomes "Place 1, 2, 3". It holds **32** places by default (`temppadMaxSpots`); press the red **X** to forget one.
* It needs a **battery cell**: **sneak + right-click** to fit one. Opening the doorways and every tick they stay open cost
  **2,000 NE** (`temppadEnergyPerTick`).
* Press a place to open a **pair of doorways**: a **green** one two blocks in front of you and a **blue** return doorway at the saved
  place. Walk into either to come out of the other, on its far side (so you can walk back through the same way). Only **players**
  go through. If the way out is blocked, you stay where you are. A new pair replaces the one you had open.
* **Doorways keep out of walls.** The one in front of you moves closer when a wall is two blocks ahead, and nothing opens (and nothing is
  charged) if there is no room at all. The one at the saved place moves round the spot when a wall is behind it; if a player could not
  stand at the place any more, nothing opens and nothing is charged.
* **Back**, at the top of the list, opens a pair to where you stood just before the last doorway you went through, so you can get back
  after the doorways have closed. Going through again sets it to where you left from, so Back takes you to and fro.
* **Hover a place** to see its dimension, coordinates, how far away it is and whether there is room there now (a place whose chunk is not
  loaded is checked when it opens).
* The doorways are see-through glowing panels, drawn with no particles; they open from a line of light with a flash and fade out when they
  close. They **close by themselves after 5 seconds** (`temppadGateSeconds`), or at once when the cell can no longer pay, or when you
  leave. The far doorway keeps its chunks loaded while it is open, in any dimension. A restart closes every doorway.

### Elevator

A flat Nexium platform, a quarter of a block tall. **Craft:** chiseled deepslate across the top, iron nuggets at the
sides and bottom corners, a block of redstone in the middle (makes 2).

* Put elevators at different heights **in the same column** (same X and Z), anywhere from the bottom of the world to the top.
* **Right-click** one for the list of floors, highest first (scroll with the mouse wheel), and click a floor to go there.
  You land on the platform, with no fall damage and no leftover speed.
* **Name a floor** in the box at the top of the screen and press Name; an empty name goes back to "Floor 1, 2, 3", counted
  from the bottom. Anyone can rename. Breaking an elevator forgets its name.
* A floor with **no room to stand** (the two blocks above it are blocked) is greyed out and cannot be used.
* The column is always inside one chunk, so every floor is loaded whenever the one you stand on is. Same dimension only.

### Piglins
Any piece of netherite armor counts as gold armor: piglins stay neutral.

### Elixir of Bedrock Breaking
* Crafted from 2 diamonds, 2 obsidian and a glass bottle:
  ```
  . O .
  D B D
  . O .
  ```
* Gives **Bedrock Breaker** for 5 minutes: bedrock mines like obsidian with a diamond or netherite pickaxe, and drops
  nothing. Any bedrock can be broken, including the bottom layer above the void.

### Picking up mobs
* **Sneak + right-click a mob with an empty hand** to pick it up. You get a Captured Mob item (a glinting spawn egg)
  that keeps everything about the mob. **Right-click a block** with it to let the mob out.
* Its tooltip tells you what is in it. Always: the name, health, and what it looks like (a frog, cat, wolf, cow, pig or
  chicken variant, a horse's coat, a sheep's wool colour, a villager's job, level and village type, and so on). **Hold
  Shift** for the rest: how long a baby has to grow up or an adult to wait before breeding, whether it is in love, who
  tamed it and its collar, what it wears and holds, its potion effects, and traits such as a slime's size, a charged
  creeper or a sheared sheep.
* The Ender Dragon and the Wither can't be picked up, and only a pet's owner can pick it up. The **Warden** and the
  **Elder Guardian** cost **10 experience levels** (`bossPickUpLevels`; other mods' bosses in `#c:bosses` too, and a
  data pack can add mobs to `#nexium:pick_up_costs_levels`).

### Reinforced Glass
Tinted glass that nothing but you can break. It **blocks light** like tinted glass and **drops itself with any tool**, but the
**Wither**, the **Ender Dragon** and **every explosion** (creepers, TNT, ghast fireballs, Wither skulls, end crystals) leave it
standing. Craft **8** from **8 glass around 1 obsidian** (glass on the top and bottom rows, glass, obsidian, glass in the middle
row). It is in the Tools tab.

### Zoe, the dog
A follower that behaves like a tamed wolf, with her own model and skin (a black and white speckled cattle dog with a green
collar).
* **Dog Egg**: craft it from **5 bones and 4 leather** (bones in the corners and the middle, leather between). It is a Captured
  Mob called *Zoe's Egg*. **Right-click a block** to let her out, tame and with a green collar. **Sneak + right-click her with an
  empty hand** to put her back in the egg.
* She **follows you**, **comes to you** when you get far away, **attacks** what attacks you or what you attack, and **lies down**
  when you right-click her to sit. Dye her collar as you would a wolf's.
* **She bites 1.5 times as hard as a wolf** (6 damage instead of 4).
* **Nothing can kill her**: mobs, falls, fire, lava, drowning and explosions do nothing. Your own hits hurt her but never kill
  her; only the kill command and the void take her away.
* **Creepers run from her** (like from cats) and **cannot blow up** while she is within 8 blocks.
* **Armor**: she can wear **Wolf Armor** or the **Nexium Dog Armor** (6 Nexium Ingots, shaped like Wolf Armor; the same
  protection value of 20 for the body slot): right-click her with it, and shear it off. Both are in the Tools tab with the egg.

### Right-click harvest
**Right-click a fully grown crop** (wheat, carrots, potatoes, beetroot, nether wart, cocoa) to harvest it: it drops as if
broken, less the one seed it is replanted with. **Hold the vein mining key** (Left Control) to harvest the
whole connected field at once, up to `harvestVeinMax` crops. Sneak to use an item on the crop instead. `rightClickHarvest`
turns it off.

### Ancient debris
Ancient debris drops **netherite scrap** instead of itself: 2 per block, multiplied by Fortune like diamond ore. Silk
Touch still drops the block.

### Recipe tweaks
Crafting and loot changes that need no setup. They add recipes (to the vanilla ones, never taking one away) under the
`nexium:tweaks/` ids, and a few vanilla ids make more; each new recipe unlocks in the recipe book when you hold what it uses.

* **Bigger batches**: stairs make 8 (not 4), trapdoors 12 (not 2), wood and hyphae 4 (not 3), and 4 bricks make 4 brick blocks.
  Chiseled and cracked stone bricks count for stone brick stairs.
* **Slabs and stairs back to blocks**: 2 slabs make their block, 4 stairs make 3 blocks (4 smooth stone slabs make 2 smooth stone);
  and in the crafting grid 1 block makes 2 slabs. No recipe makes a profit.
* **Universal dyeing**: 8 of any colour of candle, concrete powder, glazed terracotta, stained glass, stained glass pane or
  terracotta around one dye (ink sac, lapis, cocoa beans and bone meal count as dyes) make 8 of that colour. Ice in the middle
  washes them back to plain candle, terracotta, glass or glass panes.
* **Small ones**: 9 coral or coral fans of one kind make that coral block; basalt and coal or charcoal make blackstone (polished
  basalt makes polished blackstone); a dropper and a bow make a dispenser, and a dropper, 3 sticks and 3 string do too; blackstone
  versions of the brewing stand, dispenser, dropper, lever, observer and piston; iron, gold and diamond horse armor from a saddle
  and 6 of the metal; 8 gold blocks and an apple make an enchanted golden apple; 6 powered rails from copper ingots; 4 flint
  make gravel; sand and a red dye make red sand, and sandstone and red dye make red sandstone and smooth red sandstone; packed
  ice makes 9 ice and blue ice 9 packed ice; a nether wart block makes 9 nether wart; coal or charcoal makes black dye; 3 wheat
  make bread and 3 sugar cane make paper without a row; 2 shulker shells and a chest make a shulker box; a furnace turns rotten
  flesh into leather and wool into 4 string.
* **Stonecutter**: a block of quartz cuts back into 4 quartz.
* **Armadillo Crate**: 8 armadillo scutes around a chest make a shulker box named Armadillo Crate (shulker boxes already keep
  their contents).
* **Loot**: a shulker drops 2 shells (not 1) when it drops one, at the same chance, and budding amethyst drops itself with
  Silk Touch (the AIOT's Silk Touch too).

### Farm Assembler
Makes the one-block farms below, the Master Librarian, the Hostile Mob Switch and the **Stone, Copper, Iron, Golden and Diamond AIOTs from raw materials**. **Recipe**: 4 crafting tables (shapeless: anywhere in the
crafting grid).

* The **Stone, Copper, Iron, Golden and Diamond AIOTs** are targets too: **11 of the tier's material** (cobblestone, blackstone or cobbled
  deepslate for Stone; copper, iron or gold ingots; diamonds) and **9 sticks**, exactly what their five tools cost, but with no tools to
  make first. They come out as plain AIOTs; the merge recipe (five tools, which keeps their enchantments) still works, and the Netherite
  and Nexium AIOTs still come from upgrading a Diamond one.
* Right-click it, pick what to make from the list on the left, and put in what it needs. The right side shows how much of
  each material is in, with a bar and a tick for each line that is done.
* **Add from inventory** moves everything it still needs out of your inventory. Shift-clicking items, or hoppers and pipes
  above or beside it, add them too. It only takes what is still needed, in any mix of kinds and in any order.
* **From network**, the button under it, takes what the target still needs out of a **storage network**. Link the Assembler by
  touching it: put a **Storage Connector, a conduit** or any other network block against it (the connectors never take
  the Assembler for storage, they just link it). The button is greyed out until a network touches it. It pulls only what the target
  still needs (spawn eggs or Captured Mobs, blocks, everything on its list), only when you press it, and the finished item stays in
  the output slot as before.
  * **Water and lava buckets** (the Sugar Cane, Bamboo, Nether Wart and other farms ask for them) can come from **fluid** in the
    network (a Fluid Drawer, a Fluid Tank, a fluid disk): real buckets in the network are used first, then it makes up the rest from the
    network's water or lava, a bucket's worth (1,000 mB) for each bucket, whole buckets only. The Assembler **holds that as fluid**, not
    as buckets, and the line counts it (4 / 4). Picking another target **gives it back to the network** as fluid, and what the network
    has no room for (or all of it, if no network touches it any more) comes back as filled buckets. Building uses it up; breaking the
    Assembler drops it as filled buckets. **Fluid Tank items** stored in the network count too, after the real buckets and the loose fluid:
    each bucket comes out of the tank, which stays in the network one bucket lighter.
* **Build** makes it once everything is in; take it from the slot next to the button. Picking something else hands back
  what was in, and breaking the Assembler drops it.
* The farms cost what their old renamed double chests did: the materials plus the filler block the chest's other slots
  held, as listed below.

### Iron Farm
* **Making one**: at a Farm Assembler, pick **Iron Farm** and put in:

  | Material | Amount | Counts |
  |---|---|---|
  | Zombies | 4 | Zombie, husk, drowned or zombie villager: spawn eggs or Captured Mobs |
  | Villagers | 12 | Villager spawn eggs or Captured Mob villagers |
  | Torches | 33 | Torch, soul torch or copper torch |
  | Slabs | 20 | Any slab |
  | Signs | 16 | Any sign or hanging sign |
  | Trapdoors | 12 | Any trapdoor |
  | Beds | 12 | Any colour |
  | Smooth Stone | 576 | Smooth stone |

  Then press Build.
* **Place it anywhere.** Every 7.5 seconds it makes a golem's drops: 3-5 iron, about **1,900 iron an
  hour**. Hoppers take the output from below; item conduits take it from any side.
* **Power only**: the farm needs Nexus Energy and nothing else (no bread or other boost).
* A **redstone signal** pauses the farm, and so does a completely full output: a farm keeps working until every output slot holds a full stack, and a drop that no longer fits is lost. Breaking it keeps its progress in the item.
* A **comparator** reads how full the output is, and 15 once every slot is a full stack and the farm has stopped.

### More one-block farms
Made at the Farm Assembler like the Iron Farm (mobs can be spawn eggs or Captured Mobs). Every farm needs **power** (see Power below). Place it anywhere; hoppers take the output from below (item conduits from any side), a full output or a redstone signal pauses it, and breaking it keeps its progress in the item.
A comparator reads how full the output is, and 15 once the farm has stopped for lack of room.

**Outputs**: a farm that makes more than one thing (all of them except the Piglin Barter Farm and the single-product ones: Villager Breeder, Shulker, Sugar Cane, Bamboo, Nether Wart, Slime) has an **Outputs** button on its screen, which shows how many outputs are picked
(`Outputs 3/8`). Click it for a menu with a slot for every item the farm can make: click a slot to pick it or drop it, **All** and **None** do every one, **Done** (or Escape) goes back. The **Generator** and the **Tree Farm** make
exactly what is picked, every cycle, and **each pick costs the base power again** (50 NE/t at the default multiplier; obsidian counts as two picks); a new one starts on cobblestone or oak, as before. Every other farm makes what it always made and
**keeps only what is picked** (everything, at first), throws the rest away and uses the same power. The Monster and Ocean Farms have a **Worn gear** entry for the armour and weapons their mobs drop. With nothing picked a farm idles: it does no work and uses no power ("Nothing picked").
Picks are saved with the farm and kept in its item; a Generator or Tree Farm from before the menu is on the one mode it was on.

| Farm | Recipe | Makes |
|---|---|---|
| **Villager Breeder** | 2 villagers, 4 beds, 2 composters, 8 hay bales, 256 planks | A grown villager with no job (a Captured Mob) every 10 minutes, ready to take a job at a profession block when released. |
| **Piglin Barter Farm** | 2 piglins, 9 gold ingots, 16 planks, 256 netherrack | Every 6 seconds: the vanilla piglin barter loot, and about once in 250 barters an Ancient Debris |
| **Zombified Piglin Farm** | 4 zombified piglins, 8 magma blocks, 9 gold ingots, 256 netherrack | Every 4 seconds: gold nuggets (0-6, about 3) and a 7.5% gold ingot, like Looting V with no player needed. No rotten flesh |
| **Wither Skeleton Farm** | 4 wither skeletons, 8 soul sand, 4 coal blocks, 4 magma blocks, 256 netherrack | Every 6 seconds: 0-1 coal, 0-2 bones and a 7.5% wither skeleton skull |
| **Shulker Farm** | 4 shulkers, 8 ender pearls, 256 end stone bricks | Every 30 seconds: a shulker shell about 4 times in 5 (81%) |
| **Witch Farm** | 2 witches, 256 mossy cobblestone | Every 10 seconds: a witch's own drops, as if a player killed her (no Looting): glowstone dust, redstone, gunpowder, sugar, spider eyes, sticks and glass bottles |
| **Sugar Cane Farm** | 32 sugar cane, 4 water buckets, 256 sand | 3 sugar cane every 20 seconds |
| **Bamboo Farm** | 32 bamboo, 4 water buckets, 256 dirt | 4 bamboo every 20 seconds |
| **Nether Wart Farm** | 32 nether wart, 16 soul sand, 4 lava buckets, 8 magma blocks, 256 netherrack | 4 nether wart every 30 seconds |

The Farm Assembler's list scrolls (mouse wheel) now that it has more than seven targets. Each farm asks for one filler block in its own amount (256 for most of them, 288 for the Crop, Gourd, Bee and Moss Farms, 576 for the Generator, Froglight, Tree, Gem and Iron Farms); the Experience Farm asks only a stack of Bottles o' Enchanting.

**More farms** (mobs are spawn eggs or Captured Mobs):

| Farm | Recipe | Makes |
|---|---|---|
| **Monster Farm** | 2 hostile mobs of any kind, 256 cobblestone | Every 10 s: the real loot of a zombie, skeleton, spider, creeper, pillager, vindicator and evoker, as if a player killed each (no Looting, rare player-kill drops included), all mixed. The evoker's Totem of Undying is a 2% find each cycle instead of every time. The mobs also get their natural random gear, and each worn piece or weapon drops at the vanilla 8.5% chance, already worn and with every enchantment it can take (this goes for every farm that rolls mob loot: Monster, Nether Mob, Ocean, Livestock, Witch) |
| **Nether Mob Farm** | 2 blazes, 1 magma cube, 4 lava buckets, 8 magma blocks, 256 netherrack | Every 10 s: blaze rods, ghast tears, gunpowder, magma cream |
| **Ocean Farm** | 1 guardian, 1 drowned, 1 cod, 4 water buckets, 256 sand | Every 10 s: prismarine shards and crystals, fish, rotten flesh, copper |
| **Slime Farm** | 2 slimes, 256 mud | Every 10 s: slime balls |
| **Livestock Farm** | 1 each of cow, pig, sheep and chicken, 16 hay bales, 256 dirt | Every 20 s: the drops of a cow, a sheep (wool of any of the 16 colours, equally often), a chicken (and an egg), a pig and a rabbit |
| **Crop Farm** | 16 each of wheat, carrots, potatoes, beetroot, 2 water buckets, 288 dirt | Every 20 s: 3 of each crop and seeds. |
| **Gourd and Cactus Farm** | 8 each of melons, pumpkins, cactus, kelp, 2 water buckets, 288 sand | Every 20 s, all at once: 12 melon slices, 3 pumpkins, 4 cactus and 6 kelp |
| **Generator** | 4 lava buckets, 4 water buckets, 8 hoppers, 576 cobblestone | Every 10 s, **everything picked in its Outputs menu**: 8 cobblestone, stone, gravel, sand or dirt, 4 clay, 2 basalt, 1 obsidian (each pick 50 NE/t, obsidian two picks); a new one makes cobblestone |
| **Bee Farm** | 2 bees, 2 beehives, 2 campfires, 8 flowers, 4 glass bottles, 288 planks (any kind) | Every 20 s: 1 to 3 honeycomb, and 2 bottles of honey, both into its output slots |
| **Froglight Farm** | 9 frogs of any variant and 9 slimes (Captured Mobs), 576 glass of any colour | Every 20 s: 5 ochre, 5 verdant and 5 pearlescent froglights |
| **Tree Farm** | 9 stacks of logs (576, any kinds); no other parts | Every 20 s, 8 logs of **each tree picked in its Outputs menu** (oak, spruce, birch, jungle, acacia, dark oak, mangrove, cherry, pale oak, poplar, crimson or warped stems); chorus: 4 chorus fruit and a 5% chorus flower. Each pick uses 50 NE/t; a new one makes oak |
| **Experience Farm** | 64 Bottles o' Enchanting; no other parts | Makes **40 XP a second** (2 a tick) on **50 NE/t** and banks it up to **200 levels' worth** (149,720 points). Right-click it: **Collect all** gives you everything banked, **+1 level** and **+10 levels** give just enough to rise that many levels (or all that is banked if less). Every point taken **mends first**, as an experience orb does: a random damaged Mending item you carry or wear (the wings slot included) is repaired before the rest becomes levels, so a press can leave you short of a level when something needed mending. It stops when full and starts again once you collect; a redstone signal pauses it, a comparator reads how full the bank is, and broken it gives the bank back as experience orbs. XP is only collected by hand: it cannot be moved by conduits |
| **Gem Farm** | 9 diamond blocks, 9 emerald blocks, 8 Nexium Ingots, 576 deepslate | Every 5 minutes: **1 diamond and 1 emerald** (pick which it keeps in its Outputs menu). Slow and hungry: **1,500 NE/t** the whole time, as much as a Redstone Reactor with all nine rods makes (1,800); overclocked it draws that many times more (x32 is 48,000 NE/t) for the same energy per gem |
| **Moss Farm** | 16 moss blocks, 4 azaleas, 2 water buckets, 4 bone blocks, 288 clay | Every 20 s: 3 moss blocks, 2 moss carpet, 3 pale moss blocks, 2 pale moss carpet, 2 pale hanging moss, 6 resin clumps, a 10% azalea. |

### Power (Nexus Energy)
Every one-block farm and the Freezer runs on **Nexus Energy (NE)**; the Disk Drive and the rest of the network need none.
A farm uses 50 NE a tick (Sugar Cane, Bamboo, Nether Wart, Crop, Gourd and Cactus, Generator, Moss, Tree), 100 (every other
farm and the Freezer), 200 (Iron Farm) or **1,500 (Gem Farm)**; the Experience Farm uses 50 and the Nexus Furnace 150 for each working slot. The Generator and the Tree Farm use 50 for **each output picked** (obsidian counts as two). A machine keeps
10 seconds' worth in a buffer. Without power it waits and its screen says so. These are five times the base costs: the
**Machine energy multiplier** setting (5 by default, 1 to 100) scales every machine, and generators, the Jetpack and the Temppad are
not affected.

* **On/Off**: every one-block farm, the Iron Farm, the Experience Farm, the Freezer, the Nexus Furnace and the Charging Station has an **On/Off** button beside the
  Inventory label of its screen. Off, the machine does no work and uses no power. The setting is saved with the machine and kept in the
  dropped item.
* **Overclock**: every one-block farm, the Iron Farm, the Experience Farm and the Freezer has an **OC** button at the top right of its screen.
  Click it to step through **off, x2, x4, x8, x16 and x32** (Shift-click goes back). At x4 the farm does 4 ticks of work a tick, so it cycles four
  times as fast, and draws 4 times the NE/t, so **a cycle costs the same energy at any speed**. The buffer grows with the setting to
  keep holding ten seconds' worth. Short of energy it does not stop: it runs as fast as the energy it holds can pay for. The setting is
  saved with the farm and kept in the dropped item.

Generators give energy to the machines touching them; **Energy Conduits** carry it further.

| Block | Makes | Notes |
|---|---|---|
| **Combustion Generator** | 40 NE/t (Nexium 320) | Burns anything a furnace burns, for as long as the furnace would (a piece of coal: 80 s); stores 20,000 NE. The **Nexium Combustion Generator** (`NBN / RCR / NBN`: Nexium ingots, blaze rods, redstone blocks, a Combustion Generator in the middle) is eight in one: 320 NE/t, 160,000 NE, and each piece burns eight times as fast (coal: 10 s), so a piece still gives the same 64,000 NE |
| **Solar Panel** | 30 NE/t (Nexium 240) | Daylight with open sky above; 8 NE/t in rain (Nexium 60); nothing at night or under a roof; stores 5,000 NE. The **Nexium Solar Panel** (`NGN / QSQ / NDN`: Nexium ingots, glass, quartz blocks, a Solar Panel, a diamond block) does the work of eight and stores 40,000 NE |
| **Thermal Generator** | 80 NE/t (Advanced 320, Nexium 1,280) | Burns lava from a bucket, a Fluid Intake or a fluid conduit; a bucket lasts about 8 minutes (Advanced 100 s, Nexium 25 s); see below |
| **Redstone Reactor** | up to 2,700 NE/t | Stores 1,000,000 NE; see below |

* **Thermal Generator tiers**: the Thermal Generator (`III / NLN / ICI`: iron ingots, nether bricks, a lava bucket, a copper block) is
  Tier 1: 80 NE/t, a bucket lasts about 8 minutes (800,000 NE), 4-bucket tank, 80,000 NE buffer. The **Advanced Thermal Generator**
  (`GCG / RTR / GCG`: gold ingots, copper blocks, redstone blocks, a Thermal Generator in the middle) makes 320 NE/t, burns a bucket in
  100 seconds (640,000 NE), holds 8 buckets and 320,000 NE. The **Nexium Thermal Generator** (`NDN / RAR / NDN`: Nexium ingots, diamond
  blocks, redstone blocks, an Advanced one in the middle) makes 1,280 NE/t, burns a bucket in 25 seconds (640,000 NE), holds 16 buckets and
  1,280,000 NE. The button beside the Inventory label sets the output: Off, 25%, 50%, 75% or 100% (shift-click goes back); lava burns
  exactly as slowly as the output is turned down, and Off uses no lava.
* **Conduit**: Tier 1 moves 2,500 NE/t a side, Tier 2 (an Advanced Conduit Upgrade on it) 50,000 NE/t, Tier 3 (the Nexium Conduit) 1,000,000 NE/t. Touching conduits
  form one network with a **shared pool**: each segment holds 10,000 NE (Tier 1), 200,000 (Tier 2) or 4,000,000 (Tier 3), added together, so a
  long run keeps a reserve. Generators on its sides fill the pool and machines draw from it, highest priority first
  and equal priorities evenly. **Batteries are the backup**: they give only what the generators leave short of what the machines
  want, and they take whatever is left over, so a Battery neither starves a farm nor drains itself into the conduits. Sides can be set to extract or insert as with the other conduits; energy ignores colour
  channels. A broken conduit loses its share of the pool.
* **Jade** (optional): with Jade installed, looking at any of these blocks, or an Energy Conduit (its whole network), shows
  the energy it holds.
* **Team Reborn Energy** (optional): with the [Team Reborn Energy](https://github.com/TechReborn/Energy) mod installed (the energy API
  Tech Reborn and many other mods use), Nexus Energy and their energy (E) trade **one for one** in both directions. Our machines, generators and Batteries are
  Team Reborn Energy storages, so their cables and machines can fill and drain them; their storages are Nexus Energy, so an Energy Conduit side set to
  Extract (or Both) draws from their generators and batteries, one set to Insert feeds their machines, and our generators hand energy
  straight to their machines that touch them. They show up on the Power Meter like any machine. It covers blocks only (not the energy in items). The
  **Team Reborn Energy bridge** setting (on by default) turns it off; without the mod nothing changes.
* **Batteries** (iron, gold, diamond, Nexium) hold 250,000, 1,000,000, 10,000,000 and 1,000,000,000 NE. Six cells on the side show the charge and a
  comparator reads it. A broken Battery keeps its charge in the item.
* **Battery cell slot**: every farm, the Iron and Experience Farms, the Freezer, the Nexus Furnace, the Charging Station and the Autocrafter has a slot for a battery cell in its screen
  (a faded cell shows in it while it is empty). It is backup power: the machine runs on its conduits and generators, and only when its own buffer runs low does it take Nexus Energy from the cell.
  The machine never charges the cell, and only its screen (or shift-click) puts a cell in or takes it out. A broken machine drops the cell.
* **Power Meter** (`IGI / RCR / III`: iron ingots, glass, redstone, a comparator): put it against an Energy Conduit and right-click it
  for a dashboard of that conduit's whole network (the list has three tabs: **Generation**, **Batteries** and **Using power**): what it makes and uses, what is stored and how long it lasts, a minute of history,
  and every generator, machine and battery on it with its rate (a machine that only a Battery touches is listed too, marked "fed by a Battery", without the priority and switch; so is whatever touches the other sides of a farm or machine that a conduit feeds: a generator next to it, or a Battery). Each machine has a **priority** (High, Normal, Low: Low goes without
  first when power runs short) and an **On/Off** switch, which set the conduit sides that feed it.
  Used as a conduit **facade**, it works the same: right-click the conduit with an empty hand for the dashboard (its own network when it
  carries Energy, else an Energy Conduit beside it); sneak + right-click or the wrench opens the conduit's side menu.
  A generator's row shows everything it makes, including what it hands straight to a Battery or machine touching it (not only what the
  conduit takes from it), and a machine's row everything it takes in, however it arrives.
* **Redstone Reactor**: nine Redstone Fuel Rod slots, three coolant slots (ice, packed ice, blue ice). Each rod makes 200 NE/t at
  the default depth (1,800 with nine); it runs on any one to nine rods. The **In** and **Out** buttons set one depth for all
  the rods: -2, -1, 0 (the default), +1 and +2 make 100, 150, 200, 250 and 300 NE/t a rod, with
  0.25x, 0.5x, 1x, 1.6x and 2.25x the heat and 0.5x to 1.5x the rod wear. Ice takes the heat away once it passes 25% (blue
  ice best; three slots of blue ice hold nine default rods). A piece of ice lasts 30 seconds while cooling, packed ice a minute and
  blue ice two minutes. The **water tank** (16 buckets: fill it with a bucket, a Fluid Intake or a fluid conduit) cools only above
  59.9% heat, taking off just what is needed to hold the core there, and at most uses a bucket every 30 seconds: with three slots of
  blue ice and water, nine rods at +2 settle at 59.9% heat and make the full 2,700 NE/t. Output is full to 60% heat, falls steadily to 10% at 90%, and
  at 90% the reactor shuts off until it is under 50%. It never explodes. A rod lasts 96 hours at the default depth and
  leaves a **Spent Fuel Rod**.
* **Recipes**: Redstone Fuel Rod: 8 redstone blocks around a Nexium Nugget; a Spent Fuel Rod with 8 redstone blocks around it
  gives a fresh one. Reactor: nexium ingots in the corners, iron blocks above and below the middle, redstone blocks
  beside it and a diamond block in the centre.

### Nexus Furnace
A furnace for Nexus Energy with **eight smelting slots that run at once**. **Recipe**: 3 iron nuggets on top, then a furnace,
a blast furnace and a smoker, then a redstone block, an iron nugget and a copper block (`III / FBS / RIC`).

* **Eight inputs, eight outputs**: each input slot has an output slot of its own. It cooks anything a furnace, a blast
  furnace or a smoker does, each item in **2.5 seconds**.
* **150 NE/t for every working slot** (1,200 NE/t for all eight), with a buffer of ten seconds' worth. With less energy than the
  working slots need, it runs as many slots as it can pay for and they take turns, so all of them cook the same amount over
  time. Its screen shows how many are cooking.
* **A stack you put in is shared out evenly** over the input slots, by hand, shift-click, hopper or pipe: 64 iron ore become
  8 in each slot, topping up the slots that already hold iron ore. It also **keeps sharing as room opens up**, a few times a second: an
  empty input slot takes half of the biggest stack, slots holding the same item level out, and a slot that cannot cook because its
  output is full hands its items to slots that can.
* **Hoppers go in from the top and sides and out from the bottom; conduits and pipes work through any face** (in and out). A full output only stops its own slot, and that slot hands its items to the others.
* **Experience** is **ten times** what the recipes give (raw iron 7, a steak 3.5) and is kept in the furnace; the **Collect XP** button
  on its screen shows the whole points banked and gives you exactly that many (the fraction stays). Like an experience orb, it
  **mends first**: a random damaged item you carry or wear with Mending (the elytra in the wings slot too) is repaired, 2 durability
  a point, and what it does not use is yours.
* No redstone control and no comparator output. It shows up in Jade with its energy.

### Freezer
* **Recipe**: 3 packed ice, 5 iron nuggets and a cauldron (`PPP / ICI / III`).
* **Fill it with water** with a water bucket or a pipe (fluid conduit, Dimensional Output). The tank holds 8 buckets and
  only takes water. It freezes **ice** (1 bucket, 5 seconds), and its button switches it to **packed ice** (9 buckets,
  22.5 seconds) or **blue ice** (81 buckets, 45 seconds). The water is used up steadily while it works, so a tank that runs
  dry waits for more. Hoppers take the ice from below and item conduits from any side; a full output or a redstone signal pauses it.
* **Dyeable like leather armor**: put it in the crafting grid with dyes (several mix). The body and frame take the colour;
  the frost, glow and water don't. A cauldron of water washes it. It keeps its colour, water and mode when broken.
* **Ice recipes**: 9 ice make packed ice and 9 packed ice make blue ice (vanilla); packed ice also crafts into 9 ice and
  blue ice into 9 packed ice.
* **Soul sand to sand**: a Blast Furnace smelts soul sand into sand, with no experience, at an ore's speed (5 seconds).

## Quests

A quest book with thirteen chapters and 120 quests, in order (Storage, Backpack, Disks, Power, Batteries, Fluids, Farms, More Farms, Mobs & Brews, Autocrafting, Tools, World Tweaks, Nexium), opened with the **Quests** button at the top of the
Codex or the *Open Quests* key (no key until you pick one). Each quest asks you to make or have an item and counts what you have
already done (crafting statistics, or what you hold). Every chapter is open from the start, but inside a chapter the quests go in order: a quest opens when every quest before it in its chapter is done (the first of a chapter is always open), and each chapter goes from the simplest things to the biggest. A quest finished before the quests were put in order stays finished. A quest finishes by itself when its goal is met, but its reward is collected by hand: the quest shows a **Claim** button in the book. Every quest gives
1 random item from the mod, picked by weight (basic things come up often, the top ones rarely, and only the quests of the last two chapters, World Tweaks and Nexium, can give the top ones; the weights are in `data/nexium/quest_reward_weights.json`), never a Compressed block or a drawer, a disk or disk part, a barrel, an upgrade, a builder, a filter, a connector, the Level Emitter, the Import/Export Bus, the Conduit Scanner, a Fuel Rod or a Diamond Nugget. A player never gets the same reward item twice until the pool runs out (then the ordinary items start over); the farms are given only once ever. A tool or piece of armor is given with every enchantment it can take, at its top level (of enchantments that exclude each other, a random one; no curses). A quest can take a whole item tag instead of one item (the Drawer
quest takes a drawer of any wood or size). No recipe is ever locked, and **every Nexium recipe is put in your recipe book when you join
a world** (and after a `/reload`). Progress is saved on the player. The quests are in `data/nexium/quests.json` in the mod.

## Settings

`config/nexium.json` is created on first launch. Every setting can also be changed in the game, on **Nexium Settings**:
the **Settings** button in the Codex or the armor menu, **Mod Menu**'s Configure button, or the *Open Nexium Settings* key (unbound
by default). They are grouped by feature, each has a Reset, and hovering one says what it does and its limits. Changes are saved as
you make them and apply at once in a world you host. On a server, the server's file is the one that counts. If the file can't be
read (a typo, say), the game starts with the defaults and keeps what you had as `nexium.json.broken-<date>-<time>` beside it, so
nothing you typed is lost; fix it there and copy it back.

| Setting | Default | What it does |
|---|---|---|
| `creepersBreakBlocks` | `false` | Creeper explosions break blocks (vanilla) |
| `ghastFireballsBreakBlocks` | `false` | Ghast fireballs break blocks and start fires (vanilla) |
| `explosionsSpareDecorations` | `true` | Explosions spare item frames, paintings, armor stands, dropped items, minecarts and boats |
| `endermenPickUpBlocks` | `false` | Endermen pick up blocks (vanilla) |
| `magnetMaxRange` | `16` | Largest magnet range, 4 to 64 blocks |
| `magnetPullsXp` | `true` | Magnets pull experience orbs too |
| `librarianVillagers` | `12` | How many villagers the Master Librarian takes at the Farm Assembler, 1 to 54 |
| `elytraProtectionEnchantments` | `true` | Elytra accept all four protection enchantments |
| `netheriteArmorCalmsPiglins` | `true` | Netherite armor keeps piglins calm |
| `bedrockBreakerSeconds` | `300` | How long the elixir lasts |
| `mobPickUp` | `true` | Sneak + right-click picks up mobs |
| `onlyOwnersPickUpPets` | `true` | Only a pet's owner can pick it up |
| `bossPickUpLevels` | `10` | Experience levels it costs to pick up a boss (the Warden, the Elder Guardian); 0 makes them free |
| `ancientDebrisDropsScrap` | `true` | Ancient debris drops Fortune-multiplied netherite scrap |
| `rightClickHarvest` | `true` | Right-click a grown crop to harvest and replant it |
| `harvestVeinMax` | `128` | Most crops one harvest takes with the vein key held, 1 to 1024 |
| `anvilNoCostLimit` | `true` | An anvil is never Too Expensive: any job, for its full cost in levels; false keeps vanilla's limit |
| `ironFarmGolemTicks` | `150` | Ticks between golems (150 = 7.5 s) |
| `villagerBreederTicks`, `piglinBarterTicks`, `zombifiedPiglinTicks`, `witherSkeletonTicks`, `shulkerFarmTicks`, `witchFarmTicks`, `sugarCaneFarmTicks`, `bambooFarmTicks`, `netherWartFarmTicks`, `monsterFarmTicks`, `netherMobFarmTicks`, `oceanFarmTicks`, `slimeFarmTicks`, `livestockFarmTicks`, `cropFarmTicks`, `gourdFarmTicks`, `generatorFarmTicks`, `beeFarmTicks`, `mossFarmTicks`, `froglightFarmTicks` | `12000`, `120`, `80`, `120`, `600`, `200`, `400`, `400`, `600`, `200`, `200`, `200`, `200`, `400`, `400`, `400`, `200`, `400`, `400`, `400` | Ticks per cycle of each farm (20 ticks a second), 1 to 1,000,000 |
| `freezerIceTicks`, `freezerPackedIceTicks`, `freezerBlueIceTicks` | `100`, `900`, `1800` | Ticks the Freezer takes for 1 ice, 1 packed ice and 1 blue ice |
| `aiotVeinMining` | `true` | Vein mining works (with any tool or an empty hand) |
| `veinBlacklist` | `[]` | Blocks vein mining never takes: block ids and `#tags`, edited in the settings screen |
| `connectorBlacklist` | the vanilla machines and `#nexium:machines` | Blocks the Storage Connector and the Filtered Connector never connect to: block ids and `#tags`, edited in the settings screen |
| `aiotVeinMaxBlocks` | `256` | Most blocks one vein mining swing takes (with any tool), 1 to 512 |
| `aiotAreaMining` | `true` | 3x3 mining works |
| `aiotTunnelMaxLength` | `32` | Longest tunnel the 3x3 module can dig, in layers, 1 to 64 |
| `aiotMiningPreview` | `true` | Client: outline the blocks an AIOT swing would mine |
| `builderPreview` | `true` | Client: outline where the Construction Builder in your hand would put blocks |
| `diagonalPreview` | `true` | Client: outline the cell a diagonal or straight-across placement would put the block in, and mark the edge or face used, while the Diagonal Placement key is held |
| `aiotHud` | `true` | Client: show the held AIOT's mode and module states in the bottom right corner |
| `terminalSearchSync` | `true` | Client: the terminals' search, the recipe book's and JEI's or REI's stay the same |
| `temppadMaxSpots` | `32` | Most places one Temppad saves, 1 to 256 |
| `temppadGateSeconds` | `5` | How long a Temppad's doorways stay open, 1 to 60 seconds |
| `temppadEnergyPerTick` | `2000` | NE the Temppad's cell pays every tick its doorways are open, 0 to 100,000 |
| `freeCameraNoFog` | `true` | Client: the free camera draws no fog while it is away from you |
| `freeCameraNightVision` | `true` | Client: the free camera sees with full night vision while it is away from you |
| `freeCameraNoCaveCulling` | `true` | Client: the free camera turns the game's cave culling off while it is away from you |
| `aiotHudSeconds` | `20` | Client: seconds that readout and the mining outline stay up after switching to an AIOT or pressing X, Z or the vein key; 0 keeps them up |
| `aiotDropsAtFirstBlock` | `true` | The extra blocks of a vein, 3x3 or tunnel swing drop their items where you broke the first block, not each where it was |
| `aiotNexusLink` | `true` | The Nexus Link module works |
| `restockTopUpAt` | `8` | A hotbar stack being used up is topped up from the Backpack's Restocking module when it gets down to this many |
| `backpackMagnetRange` | `6` | How many blocks around you the Backpack's Magnet module pulls dropped items in from (1 to 32) |
| `padlockOpsBypass` | `true` | Server operators (permission level 2 and up) can use, break and take off any padlock |
