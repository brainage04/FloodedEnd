# FloodedEnd

FloodedEnd is a server-side Fabric and NeoForge mod for Minecraft 26.3 that puts the ocean back into the End.

## Features

- **The End's ocean**: the End normally generates as scattered islands over an endless void, and FloodedEnd restores the sea the dimension is described as having had, so `minecraft:end` now generates with **water** as its default fluid and a global **End sea level of 58**, and every basin, hollow and gap between the islands floods while the main island and the outer islands rise out of open water. No terrain is reshaped, the islands are the vanilla islands now drowned up to y=57
- **Sea level 58**: chosen from the measured terrain, since the main island's ground around the exit portal sits between y=59 and y=63 (seed 1234567890, measured again on Minecraft 26.3 by the GameTest `main_island_stays_above_the_water`, which also checks that no ground within 40 blocks of the portal is under water), so a water surface at y=57 keeps the island, the exit portal and the obsidian pillars dry while the island's slopes, every hollow and the whole surrounding void flood
- **Vanilla clients**: a vanilla client needs nothing for a server that runs FloodedEnd, because the mod ships world generation data and a command and the client renders plain vanilla water
- **Singleplayer**: a singleplayer world runs in an integrated server, so install FloodedEnd on the client there too. Installed in a client, it floods the End chunks that every singleplayer world opened with it generates, and those chunks keep their water after the mod is removed
- **End cities and their ships**: FloodedEnd generates `minecraft:end_city` itself (`floodedend:end_city`) and asks the **ocean floor** heightmap for the ground beneath the water. The city uses vanilla's templates, and FloodedEnd tries to lower each ship onto the sea, leaving it in the sky if no suitable mooring is found nearby
- **Whole ships**: vanilla's small End islands would grow through a moored ship, because an island is a feature that writes after the chunks generated before it had their structures placed and replaces every block of its blob. FloodedEnd keeps an island out of every structure piece within `ChunkStatus.MAX_STRUCTURE_DISTANCE` chunks of its own chunk, so an island that reaches a moored ship stops at the piece's bounding box and the ship stays whole. The skip follows that box, air included, not the hull alone, so an island that overlaps an empty corner of a ship's box is cut straight off there too. An island may write one chunk around its own, and a chunk holds a reference to every start whose box reaches into it, so a chunk reaching for a start farther away than that neighbourhood gets no island blocks at all, and a ship moored at the far end of its reach stays whole even though its city's start is out of the scan
- **Other presets**: the sea level, the fluid and the heightmaps are all read back out of the running chunk generator, so a world using a different preset moors its ships at that world's waterline, and a dry End keeps vanilla's ship placement exactly
- **Which dimensions**: only a dimension that generates from the `minecraft:end` noise settings gets these changes, which means the End and data pack dimensions that reuse those settings, and End cities in any other dimension, such as a Single Biome world set to an End biome, generate as in vanilla
- **Sea-level presets**: Minecraft decides the End's sea level from data packs when a world is loaded, so a preset is a data pack the mod writes into the world. `moored` is sea level 58, the shipped ocean, and `drowned` is sea level 72, above the main island and arrival platform. `apply` writes `datapacks/floodedend-preset` in the world and says so, the new waterline applies to chunks generated after the next server start, and `clear` removes it again
- **Preset upgrades**: the preset holds the End's noise settings in the format of the Minecraft version that wrote it, and a world whose data packs do not decode refuses to load. When a world is opened, FloodedEnd therefore rewrites a preset written for an older Minecraft version (for example one applied on 26.2) for the running version and keeps its sea level, and the log says `FloodedEnd: rewrote the drowned preset (End sea level 72) ...`. Without FloodedEnd installed, such a world only loads after `datapacks/floodedend-preset` is deleted
- **Old End chunks**: End chunks generated before the mod was installed stay dry. Where a new, flooded chunk meets an old one, the water stands as a wall at the chunk border, because the End generates without aquifers and its water gets no fluid updates, and the wall flows into the dry chunk when a block next to it is updated
- **Old End cities**: End cities whose position was decided before the mod was installed keep their ships in the sky. Minecraft lays out structures, ships included, about 11 chunks ahead of the chunks players have visited, and a city reaches up to 8 chunks from its centre, so ships in the sky can also appear over newly flooded chunks up to about 300 blocks beyond the End explored before the install
- **Removing the mod**: it leaves the water in every chunk generated while it was installed, and chunks generated afterwards are dry again, unless a preset was applied with `/floodedend preset apply`. The preset data pack works without the mod, so it keeps flooding new End chunks, and the End cities there get vanilla placement with their ships in the sky. Run `/floodedend preset clear`, or delete `datapacks/floodedend-preset` from the world, before removing the mod
- **New worlds**: for a fully flooded End, install the mod in a new world or in a world whose End has not been explored

## Requirements

- Minecraft 26.3
- Java 25+
- Fabric Loader 0.19.5+ w/ [Fabric API](https://modrinth.com/mod/fabric-api) or NeoForge 26.3.0.99+

## Commands

All commands require gamemaster permission (level 2).

- `/floodedend status [dimension]` - reports a dimension's live sea level and default fluid (the End by default), and fails if it has no active ocean
- `/floodedend probe [x z [dimension]]` - reads a loaded column, with its surface block, water depth and highest non-water block, where you stand without coordinates, and in the End unless a dimension is given with them
- `/floodedend preset list` - lists the presets and the live ocean settings, and says whether the preset data pack is installed, and whether `/datapack disable` turned it off
- `/floodedend preset apply <moored|drowned>` - installs a sea-level preset for the next server start
- `/floodedend preset clear` - removes the installed preset for the next server start

## Compatibility

Other data packs that replace `minecraft:end` noise settings or `minecraft:end_city` can override FloodedEnd's generation.

FloodedEnd gives `minecraft:end_city` its own structure type, `floodedend:end_city`, so mods that change End cities through a mixin into vanilla's `EndCityStructure` no longer affect them. When two mods or data packs replace the same file, the one loaded last wins.

One world generated on Minecraft 26.2 has a lone bow of an End ship standing in the sea at (-1728, 54, 45). Its cause is unknown, and the [Underwater End notes](docs/THE_END_UNDER_WATER.md#a-lone-bow-in-a-262-world) describe it.

## Credits

The design follows the concepts in [*The End Used to Be Full of Water*](https://www.youtube.com/watch?v=uFRwAIN5jAo).

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Underwater End notes](docs/THE_END_UNDER_WATER.md) - terrain measurements, ship placement and dragon fight observations
- [Development](docs/DEVELOPMENT.md) - how the GameTests run
