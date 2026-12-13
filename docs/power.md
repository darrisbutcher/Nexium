# Power and machines

> Part of the [Nexium documentation](../README.md#documentation).

## Power (Nexus Energy)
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
  times as fast, and **each step up makes a tick of work cost a quarter more**: it draws **2.5, 6, 14, 32 or 72 times** the NE/t at x2, x4,
  x8, x16 and x32, so a cycle at x32 costs 2.25 times what it does with overclock off. The buffer grows with the setting to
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
  exactly as slowly as the output is turned down, and Off uses no lava. An **Infinite Lava Source** beside a Fluid Intake gives a bucket every
  10 seconds, so each one keeps two Nexium Thermal Generators (or ten Advanced, or fifty Tier 1) running for good, with lava to spare.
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
  conduit takes from it), and a machine's row everything it takes in, however it arrives. Changing a conduit anywhere does not
  reset it: when a run is cut in two each half keeps the history, and the blocks cut off leave the list within a second.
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

## Nexus Furnace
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

## Freezer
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
