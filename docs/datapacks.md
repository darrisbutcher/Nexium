# Data packs: farms

What every farm costs at the **Farm Assembler** is data, and a data pack can add farms of its own. Nexium reads one file for each farm from the
`nexium_farms` folder of every data pack:

```
data/<namespace>/nexium_farms/<name>.json        the farm is <namespace>:<name>
```

A file does one of two things:

* **It changes what one of Nexium's own farms costs.** Name it after the farm, in the `nexium` namespace (for example
  `data/nexium/nexium_farms/shulker_farm.json`). The file replaces the one the mod ships with, all of it (files are not merged).
* **It adds a farm.** Any other name that has a `loot_table`. The farm is built at the Farm Assembler like the others and makes whatever
  its loot table gives.

The mod's own files are in its jar, under `data/nexium/nexium_farms`, and are the best examples of what a file looks like.

## The file

```json
{
  "name": { "text": "Ruby Farm" },
  "description": { "text": "A ruby or two every 30 seconds" },
  "loot_table": "mypack:farms/ruby",
  "cycle_ticks": 600,
  "energy_per_tick": 40,
  "parts": [
    { "count": 4, "item": "minecraft:redstone_block" },
    { "count": 2, "mob": "minecraft:villager" },
    { "count": 8, "tag": "minecraft:logs", "name": { "text": "Logs of any kind" }, "icon": "minecraft:oak_log" }
  ],
  "filler": { "count": 256, "item": "minecraft:stone_bricks" }
}
```

| Field | Needed | What it is |
|---|---|---|
| `filler` | yes | The block the farm is mostly made of: the last line of the Assembler's list. A part (see below). |
| `parts` | no | The other lines of what it costs, up to **7**, listed above the filler in this order. |
| `loot_table` | for a new farm | The loot table rolled once every cycle. A file without one adds no farm (and, named after a Nexium farm, only changes its cost). |
| `cycle_ticks` | no | Ticks between two rolls, 1 to 1,000,000. Default 600 (30 seconds). |
| `energy_per_tick` | no | Nexus Energy used each tick, 1 to 1,000,000, **before** the *Machine energy multiplier* setting (5 by default). Default 20. It stays the same whatever the farm makes. |
| `name` | no | Text component: the farm's name in the Assembler, on its item and on its screen. By default the file's name made readable (`ruby_farm` is Ruby Farm). |
| `description` | no | Text component: one line on what it makes, shown in the Assembler and in the item's tooltip. |

`name` and `description` are ordinary text components, so a `{"translate": "mypack.farm.ruby"}` works with a resource pack's language file.

### Parts

Every part has a `count` (1 to 32,767) and says what counts with **exactly one** of these:

| Key | What counts | Name and icon |
|---|---|---|
| `item` | That item. | Named after it and shown as it, unless `name` or `icon` say otherwise. |
| `tag` | Any item of this item tag. | Needs a `name` and an `icon`. |
| `mob` | A spawn egg or a Captured Mob of this entity type. | Named after the mob and shown as its spawn egg, unless `name` or `icon` say otherwise. |
| `mob_tag` | The same, for any entity type of this entity type tag. | Needs a `name` and an `icon`. |
| `mob_category` | The same, for any mob of this category: `monster` (the hostile mobs), `creature`, `ambient`, `axolotls`, `water_creature`, `underground_water_creature`, `water_ambient` or `misc`. | Needs a `name` and an `icon`. |

* `name` is a text component and `icon` an item id (the item the line is drawn with).
* A made **Master Librarian** never counts as a mob here: she is not material for another recipe.
* There is room for **7 parts and the filler**: the Assembler's list has eight lines at most.

## A farm a data pack adds

Every farm a data pack adds is built as the same block, the **Custom Farm**, which remembers which farm it is. All of them look the same (the
farm's name is on its item, its screen and in the Assembler's list), and in the creative inventory there is one for each farm.

It works like the mod's other one-block farms:

* It needs Nexus Energy, and a battery cell in its slot works as backup; the **OC** button runs it x2 to x32 for that many times the power.
* Hoppers below and item conduits on any side take the output; the 27 output slots keep what the farm makes; a full output or a redstone
  signal pauses it; a comparator reads how full it is.
* **Breaking it keeps its farm, its progress, its overclock and its Off switch in the item.**
* It has **no Outputs menu**: it makes whatever the loot table gives.
* To get one without building it (to try a file): `/give @s nexium:custom_farm[nexium:farm_definition="mypack:ruby_farm"]`.

### The loot table

It is rolled **once each cycle**, with the farm's position as the `origin`, and what it gives goes into the output slots. Any table that needs
only a position will do: type `minecraft:chest` (the usual one for a table of this kind) or `minecraft:generic`. A table that needs
something a farm cannot give (an entity and a damage source, a tool, a block state) makes nothing; the log says so once for that farm, and the
server carries on.

```json
{
  "type": "minecraft:chest",
  "pools": [
    {
      "rolls": 1,
      "entries": [
        {
          "type": "minecraft:item",
          "name": "mypack:ruby",
          "modifier": [
            { "type": "minecraft:set_count", "count": { "type": "minecraft:uniform", "min": 1, "max": 2 } }
          ]
        }
      ]
    }
  ]
}
```

### When the data pack goes away

A Custom Farm whose data pack has gone (or whose file no longer works) **waits**: it makes nothing, uses no power and keeps what it holds, and
its screen says *Its data pack is gone*. Put the pack back and it carries on where it was. A Farm Assembler that was set to such a farm shows
the Iron Farm meanwhile, and goes back to the farm when the pack returns; anything it holds for it is handed back when you pick another
target, or dropped when it is broken.

## Changing what one of Nexium's farms costs

A file named after one of the mod's farms replaces its cost. The farms, by file name:

`villager_breeder`, `piglin_barter`, `zombified_piglin_farm`, `wither_skeleton_farm`, `shulker_farm`, `witch_farm`, `sugar_cane_farm`,
`bamboo_farm`, `nether_wart_farm`, `monster_farm`, `nether_mob_farm`, `ocean_farm`, `slime_farm`, `livestock_farm`, `crop_farm`, `gourd_farm`,
`generator_farm`, `bee_farm`, `moss_farm`, `froglight_farm`, `tree_farm` and `gem_farm`.

For these only `parts` and `filler` are used: what the farm makes, how often and for how much power stay as the mod has them (`loot_table` is
ignored, with a line in the log). The Iron Farm, the Experience Farm, the Master Librarian, the Hostile Mob Switch and the AIOTs are still
made as before; their cost is not data.

## What happens when a file does not work

A file with a typo is **left out**, and the log says why. Nothing else is affected: a Nexium farm whose file does not work costs what the mod
says, and a farm a data pack adds just isn't offered. A file is left out when:

* it is not valid JSON or does not fit the table above (a part with two of `item` and `tag`, a `count` of 0, no `filler`, more than 7 parts, a
  tag or category part with no `name` or `icon`, a number out of range);
* an item, an icon or a mob in it is not in this game (the data pack is for another mod, or has a typo);
* it has no `loot_table` and is not named after one of Nexium's farms.

A farm whose **loot table** is missing is still offered, and makes nothing.

## Trying it

1. Put the data pack in the world's `datapacks` folder, `/datapack enable` it if it is not on, and run `/reload`.
2. The log says `Nexium farm data: N files, M added by data packs`, and gives a warning for each file it left out.
3. Open a **Farm Assembler**: the farms data packs add are at the end of its list, after Nexium's own. Build one, or `/give` yourself a
   Custom Farm as above.

Everyone on a server sees the server's data: it is sent when a player joins and again after each `/reload`, so the Assembler's list and costs
on a client are always what the server charges.
