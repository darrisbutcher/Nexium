# Settings

> Part of the [Nexium documentation](../README.md#documentation).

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
| `assemblerDisabled` | `[]` | What the Farm Assembler no longer makes, by id (`"gem"`, `"hostile_switch"`, `"diamond_aiot"`, a data-pack farm's `"namespace:name"`), edited in the settings screen: placed farms of that kind and Hostile Mob Switches stop working, and their quests leave the book. See [Farms: turning things off](farms.md#farm-assembler) |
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
