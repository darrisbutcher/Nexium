# Tools and Nexium

> Part of the [Nexium documentation](../README.md#documentation).

## All-in-one tools (AIOT)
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

## Tool menu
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

## AIOT modules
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

## Construction Builder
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

## Diamond Nugget
* Nine **Diamond Nuggets** make a diamond and a diamond makes nine.
* **Smelting diamond gear**: a diamond tool, weapon, armor piece, horse armor or the Diamond AIOT smelts (furnace, blast furnace or
  Nexus Furnace) into nuggets. A whole one gives what its diamonds are worth (pickaxe 27, sword 18, shovel 9, hoe 18, boots 36,
  helmet 45, leggings 63), and wear takes its share off (half worn, about half), never fewer than one. A stack holds 64, so the
  chestplate (72) and the AIOT (99) give 64.

## Autocrafting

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

## Jetpack, battery cells and the Charging Station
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

## Nexium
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

## Nexium armor bonuses
| Bonus | Needs | What it gives |
|---|---|---|
| **Nether-forged** | full set | Fire Resistance: no fire or lava damage |
| **Miner's set** | full set | No mining slowdown underwater or off the ground |
| **No knockback** | full set | Hits and explosions don't push you back |
| **Water breathing** | full set | Water Breathing: you can't drown |
| **Night vision** | helmet | Night Vision |

* **Armor menu**: press **G** with no AIOT or Nexium tool in hand, or click **Armor** in the tool menu. Each bonus has
  an on/off switch, saved on the piece that carries it.

## Nexium weapons and extras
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
