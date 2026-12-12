# Essentials

> Part of the [Nexium documentation](../README.md#documentation).

## Explosions and endermen
Creeper and ghast explosions break no blocks and light no fires (they still hurt), and spare item frames, paintings,
armor stands, dropped items, minecarts and boats. TNT, beds, respawn anchors, withers and end crystals work as in
vanilla. Endermen never pick up blocks.

## Backpack, trinket, wings, arrow and totem slots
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

## Magnet
* Crafted from 5 iron nuggets, 1 redstone and 1 lapis lazuli:
  ```
  R . L
  I . I
  I I I
  ```
* Works while it is in your **trinket slot**. It picks up every item and experience orb in range, through walls.
  **Sneak + right-click** it to change the range (4, 8, 12, 16, up to `magnetMaxRange`). Press **M** to switch it on
  or off.

## Backpack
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

## Shulker box preview
* A shulker box with something in it shows a **9 x 3 grid of what is inside** under its name, in slots the colour of the box, with
  every item and count. It replaces the normal item list ("Iron Ingot x64 ... and 12 more"), which is hidden; an empty box and
  other containers keep their normal tooltip.

## Diagonal placement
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

## Free camera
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

## Zoom
* **Hold the Zoom key** (none until you pick one: Controls > Key Binds, in Nexium) and the view closes in smoothly; **scroll the wheel
  while it is held** to zoom in more or less, from 1.25x to 20x (4x to start; the level is remembered, and the hotbar does not change
  while you do). Let go and it eases back out. **Mouse turning slows down by the same amount** so aiming stays steady. It also works
  from the free camera. All on the client.

## Villagers
* **Trades never run out, and never get dearer.** Every trade can be made as often as you like and none is ever locked after a few uses,
  and using a trade does not raise its price: prices ignore **demand** (a trade that had gone up goes back to its base price). The
  discounts and surcharges for how the village sees you still apply. It applies to villagers and wandering traders alike.
* **Trade cycling.** In a villager's trading screen press **C** (change it under Controls > Key Binds, in Nexium) to give a villager
  **nobody has traded with** a new set of trades, again and again until you like them, the way breaking and replacing its job site
  block does, without the block. It only works on a Novice with no experience and no trade used: once you trade with a villager, or
  it has experience, its trades stay. The new trades keep your discounts (reputation, Hero of the Village).

## Mending anywhere
* Experience orbs repair **any damaged item with Mending in your inventory**, not only what you hold or wear: the hotbar, the main
  inventory and the extra slots too. Each orb picks one at random, at the usual rate (2 durability for each point). It is the same
  for the XP you collect from the Experience Farm and the Nexus Furnace.

## Combined sponges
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

## Compressed blocks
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

## Elytra enchanting
At an anvil, elytra take Protection, Fire, Blast and Projectile Protection from books, all four at once (every armor piece does now).

## Anvil: never Too Expensive
An anvil never says **Too Expensive!**: any job can be done, for its **full cost** in levels (the screen shows it, say
"Enchantment Cost: 68"), as long as you have the levels. `anvilNoCostLimit` set to false brings vanilla's 40-level limit back.

## Enchantment levels and exclusions
* **Level V**: Protection, Fire Protection, Blast Protection, Projectile Protection, Unbreaking, Looting, Fortune and Respiration
  go up to V in the enchanting table, at an anvil (two IV books make a V), in loot chests and from villagers.
* **Together**: all four protections on one piece, Mending with Infinity, and Sharpness with Smite. Bane of Arthropods still
  excludes both, and Fortune still excludes Silk Touch.
* This is done with data files (`data/minecraft/enchantment`), so a data pack can change it.

## Enchanted Grindstone
Craft it from a **Grindstone, a Book and Lapis Lazuli** (shapeless: anywhere in the crafting grid). It is a grindstone to look at
(same shape, same ways of being placed, with a violet wheel) but its menu does something else: it **pulls enchantments off an item
one at a time, each onto a book of its own**, for experience levels.

* Right-click it. Put an enchanted tool, armor piece or **enchanted book** in the top slot and plain **Books** in the Book slot. The
  list shows every enchantment on the item (curses in red); **click one** and it comes off onto a new Enchanted Book that holds just
  that enchantment, using up one Book. The item keeps its wear, its name and every other enchantment.
* Each pull costs **as many experience levels as the enchantment's level** (Sharpness V: 5 levels, Mending: 1); a row you cannot pay for
  is dim, and its tip says what it costs. Creative mode pulls for free. Curses come off like any other enchantment. A book that already holds a single
  enchantment has nothing to separate. An AIOT's inactive Silk Touch or Fortune is listed and taken off like the rest.
* A list longer than five scrolls with the mouse wheel. If your inventory is full the new book drops at your feet; closing the screen
  gives back what is in the slots. The plain Grindstone is unchanged: it still wipes enchantments for experience.

## Trash Can
Craft it from a **Cauldron and a Hopper** (shapeless: anywhere in the crafting grid). It **destroys every item put in it**, and keeps
nothing, so it never fills up.

* **Pipe items into it**: a hopper, a dropper or an Item Conduit pointing at it, from any side.
* **Right-click it** for a screen with one slot: drop an item on the slot to destroy the whole stack (a right click destroys one).
  Shift-click moves nothing there, so an item is only destroyed by dropping it on the slot on purpose.
* Items only: it takes no fluids or energy. Storage Connectors never connect to it (it is on `#nexium:machines`), so it cannot take
  what is on a storage network. Nothing it destroys can be got back.

## Master Librarian
At a **Farm Assembler**, pick **Master Librarian**, put in **12 villagers** (spawn eggs or Captured Mobs) and press Build. The
villagers are used up and a **Master Librarian** comes out as a Captured Mob: right-click a block to let him out.

* He sells an **enchanted book of every enchantment at its highest level**: Mending and the other treasure enchantments
  too, level V ones included, but no curses. A trade takes emeralds and a book, at the villagers' own prices: 2 emeralds plus
  up to 5 + 3 per level more, doubled for treasure enchantments, never above 64. Each trade has the usual 12 uses.
* He is level 5 with every trade unlocked. A librarian made this way doesn't count as a villager for any recipe, so it can't
  be fed back in.
* `librarianVillagers` changes how many villagers he takes.

## Hostile Mob Switch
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
* If the settings turn the **Hostile Mob Switch off** at the Farm Assembler (`assemblerDisabled`, see
  [Farms: turning things off](farms.md#farm-assembler)), no switch keeps mobs away: they spawn as usual, the screen says
  "Turned off in the settings: mobs spawn" and its button can't be pressed. What the switches were set to is kept, so turning it back on
  in the settings brings it back as it was.

## Temppad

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

## Elevator

A flat Nexium platform, a quarter of a block tall. **Craft:** chiseled deepslate across the top, iron nuggets at the
sides and bottom corners, a block of redstone in the middle (makes 2).

* Put elevators at different heights **in the same column** (same X and Z), anywhere from the bottom of the world to the top.
* **Right-click** one for the list of floors, highest first (scroll with the mouse wheel), and click a floor to go there.
  You land on the platform, with no fall damage and no leftover speed.
* **Name a floor** in the box at the top of the screen and press Name; an empty name goes back to "Floor 1, 2, 3", counted
  from the bottom. Anyone can rename. Breaking an elevator forgets its name.
* A floor with **no room to stand** (the two blocks above it are blocked) is greyed out and cannot be used.
* The column is always inside one chunk, so every floor is loaded whenever the one you stand on is. Same dimension only.

## Piglins
Any piece of netherite armor counts as gold armor: piglins stay neutral.

## Elixir of Bedrock Breaking
* Crafted from 2 diamonds, 2 obsidian and a glass bottle:
  ```
  . O .
  D B D
  . O .
  ```
* Gives **Bedrock Breaker** for 5 minutes: bedrock mines like obsidian with a diamond or netherite pickaxe, and drops
  nothing. Any bedrock can be broken, including the bottom layer above the void.
* An AIOT's **3x3 mining** (and tunnel) takes bedrock too while it lasts: bedrock counts as obsidian, so mining bedrock with a Diamond AIOT
  or better clears the bedrock around it. Vein mining leaves bedrock alone.

## Picking up mobs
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

## Reinforced Glass
Tinted glass that nothing but you can break. It **blocks light** like tinted glass and **drops itself with any tool**, but the
**Wither**, the **Ender Dragon** and **every explosion** (creepers, TNT, ghast fireballs, Wither skulls, end crystals) leave it
standing. Craft **8** from **8 glass around 1 obsidian** (glass on the top and bottom rows, glass, obsidian, glass in the middle
row). It is in the Tools tab.

## Zoe, the dog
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

## Right-click harvest
**Right-click a fully grown crop** (wheat, carrots, potatoes, beetroot, nether wart, cocoa) to harvest it: it drops as if
broken, less the one seed it is replanted with. **Hold the vein mining key** (Left Control) to harvest the
whole connected field at once, up to `harvestVeinMax` crops. Sneak to use an item on the crop instead. `rightClickHarvest`
turns it off.

## Ancient debris
Ancient debris drops **netherite scrap** instead of itself: 2 per block, multiplied by Fortune like diamond ore. Silk
Touch still drops the block.

## Recipe tweaks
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
