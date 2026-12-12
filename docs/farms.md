# Farms and the Farm Assembler

> Part of the [Nexium documentation](../README.md#documentation).

## Farm Assembler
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
* What each farm costs is **data**: a file in the mod for every one-block farm (`data/nexium/nexium_farms/<farm>.json`). A data pack can
  change a cost, or **add a farm** of its own, which the list shows after Nexium's own: see [Data packs: farms](datapacks.md).
* **Turning things off**: anything on the list can be turned off in **Nexium Settings**, on the **One-block farms** page: **Turned off
  at the Farm Assembler**, **Edit** opens a list of everything the Assembler makes (every farm, the Master Librarian, the Hostile Mob
  Switch, the AIOTs and the farms data packs add), each with an **On / Off** button, and **Turn all on**. In the settings file it is
  `assemblerDisabled`, a list of ids (`"gem"`, `"iron_farm"`, `"hostile_switch"`, `"diamond_aiot"`, or a data-pack farm's
  `"namespace:name"`; hovering a line on that screen shows its id). A world picks a change up within a second, and on a server the
  server's list is the one that counts.
  * What is turned off **leaves the Assembler's list**. An Assembler that was working on it hands back what it held when you pick
    something else, and builds nothing more of it. With everything off, the Assembler says there is nothing to make.
  * **Farms of that kind that are already placed stop working** and say so on their screen ("Turned off in the settings"); they keep
    what they hold and start again when it is turned back on. A turned-off **Hostile Mob Switch** keeps no mobs away (see below).
    AIOTs and Master Librarians made before are kept: they are not farms.
  * **Their quests leave the quest book**, and count as done for the quests after them, with no reward (see [Quests](quests.md)).

## Iron Farm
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
* **Power only**: the farm needs Nexus Energy and nothing else.
* A **redstone signal** pauses the farm, and so does a completely full output: a farm keeps working until every output slot holds a full stack, and a drop that no longer fits is lost. Breaking it keeps its progress in the item.
* A **comparator** reads how full the output is, and 15 once every slot is a full stack and the farm has stopped.

## More one-block farms
Made at the Farm Assembler like the Iron Farm (mobs can be spawn eggs or Captured Mobs). Every farm needs **power** (see [Power and machines](power.md)). Place it anywhere; hoppers take the output from below (item conduits from any side), a full output or a redstone signal pauses it, and breaking it keeps its progress in the item.
A comparator reads how full the output is, and 15 once the farm has stopped for lack of room.

**Outputs**: a farm that makes more than one thing (all of them except the Piglin Barter Farm and the single-product ones: Villager Breeder, Shulker, Sugar Cane, Bamboo, Nether Wart, Slime) has an **Outputs** button on its screen, which shows how many outputs are picked
(`Outputs 3/8`). Click it for a menu with a slot for every item the farm can make: click a slot to pick it or drop it, **All** and **None** do every one, **Done** (or Escape) goes back. The **Generator** and the **Tree Farm** make
exactly what is picked, every cycle, and **each pick costs the base power again** (50 NE/t at the default multiplier; obsidian counts as two picks); a new one starts on cobblestone or oak, as before. Every other farm makes what it always made and
**keeps only what is picked** (everything, at first), throws the rest away and uses the same power. The Monster and Ocean Farms have a **Worn gear** entry for the armour and weapons their mobs drop. With nothing picked a farm idles: it does no work and uses no power ("Nothing picked").
Picks are saved with the farm and kept in its item.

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

## Farms from data packs
A data pack adds a farm with one file: its name, what it costs (up to seven parts and a filler block), a loot table rolled every cycle, how long
a cycle is and how much power it uses. The Farm Assembler lists it after Nexium's own farms and builds the **Custom Farm** for it, one block for
every farm a data pack adds, which remembers which farm it is: its name is on its item, its screen and in the list. It works like the other
one-block farms (power, the OC button, hoppers and conduits, a comparator), has no Outputs menu, and keeps its farm, progress, overclock and
Off switch when broken. Take the data pack away and the farm waits, with its items, until the pack is back. The same files tell what Nexium's own
farms cost, so a pack can change those too. The format, with an example, is in [Data packs: farms](datapacks.md).
