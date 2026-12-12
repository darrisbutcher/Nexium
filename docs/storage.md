# Storage

> Part of the [Nexium documentation](../README.md#documentation).

## Drawers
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

## Barrels
**Iron, Gold, Diamond, Emerald, Netherite and Nexium Barrels** hold 45, 66, 84, 102, 120 and 138 slots. Right-click a barrel with
the matching **Barrel Upgrade** to upgrade it in place (Iron upgrades a vanilla barrel, Gold an Iron Barrel, and so
on). What is inside stays inside.

## Simple network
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

## Padlocks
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
* Nobody a padlock does not let can put a **hopper** or a **rail** (for a hopper minecart) against a padlocked block either. A padlock does not stop
  hoppers and rails that were there before it, other mods' pipes and machines, pistons or explosions, and anyone who can reach an unlocked block
  can padlock it first: for that, use a claim mod. Nexium asks the mods that guard blocks (claims, protected regions) before it harvests a crop, builds with
  the Construction Builder, places a torch with the Auto Torch module, scoops or pours fluid with a Fluid Tank, picks up a mob or takes an item
  from a drawer for you, and does nothing a claim says no to.
* The `padlockOpsBypass` setting (on) lets server operators (permission level 2 and up) use, break and unlock any padlock.

## Inventory sorting

Press **O** (`Sort Inventory` under Nexium in Controls) with the mouse over a container's slots to sort that container,
or over the main inventory to sort that: only the area under the mouse, never both, and never the hotbar. Chests,
barrels, ender chests, shulker boxes, hoppers, dispensers, droppers, Nexium barrels and the **Backpack's 36 slots** sort (its
module slots never do; stacks merge to 1,024 (2,048 with the Stacking Module); a Backpack opened from an inventory slot stays in
that slot when the inventory sorts). Stacks are merged first;
shulker boxes and bundles go to the bottom-right slots. Everything sorts **A to Z** (there are no other orders). It works with
the mouse over an item or an empty slot, and its key is separate from JEI's, REI's and EMI's (R shows recipes there as usual);
rebind it in Controls if you like.

## Transfer tweaks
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

## Disk Drive and storage disks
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

## Tablets
Sneak + right-click a Crafting Terminal with a **Crafting Storage Tablet** to link it, with no range limit and in any
dimension, as long as the terminal's chunk is loaded. A **Dimensional Anchor** keeps the 3x3 chunks around it loaded;
place it or right-click it to outline those chunks for a minute.

## Fluid Tanks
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

## Dimensional Input / Output
* Click an Input with a **Dimensional Link Card**, then click Outputs. Each link has a name (rename the card in an
  anvil first, or rename later in the block's screen).
* Inputs take items and fluids. Outputs push into everything around them on the sides you turn on, and can have a
  filter so one Input splits items by type. A Transfer Speed Upgrade moves 16 items (1) or full stacks (2).

## Conduits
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
  eye of ender) next to it gives a bucket of lava every **25 seconds**, forever: enough for one Nexium Thermal Generator. Intakes around one
  source share its buckets.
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
