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

## Documentation

Everything the mod does is written up in the [`docs`](docs) folder, one page for each part of it (the same things the in-game Codex tells):

| Page | What is in it |
|---|---|
| [Storage](docs/storage.md) | Drawers, barrels, the storage network, Padlocks, sorting and transfer tweaks, the Disk Drive and disks, tablets, Fluid Tanks, Dimensional Input / Output, conduits |
| [Tools and Nexium](docs/tools.md) | AIOTs and their modules, the Construction Builder, autocrafting, the Jetpack, battery cells and the Charging Station, Nexium and its armor, weapons and extras |
| [Essentials](docs/essentials.md) | The Backpack and its modules, the Magnet, the extra slots, diagonal placement, the free camera, zoom, villagers, sponges, Compressed blocks, enchanting tweaks, the Trash Can, the Master Librarian, the Hostile Mob Switch, the Temppad, the Elevator, Zoe the dog and the other quality-of-life tweaks |
| [Farms and the Farm Assembler](docs/farms.md) | The Farm Assembler, the Iron Farm and every other one-block farm, and the Outputs menu |
| [Power and machines](docs/power.md) | Nexus Energy, generators, batteries, the Redstone Reactor, overclocking, the Nexus Furnace and the Freezer |
| [Quests](docs/quests.md) | The quest book and its rewards |
| [Settings](docs/settings.md) | `config/nexium.json` and every setting in it |
| [Data packs: farms](docs/datapacks.md) | Changing what a farm costs at the Farm Assembler, and adding farms of your own with a data pack |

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
