# FloodedEnd

FloodedEnd is a server-side Fabric and NeoForge mod for Minecraft 26.3 that puts the ocean back into the End.

## Features

- **The End's ocean**: `minecraft:end` generates with water as its default fluid and a global End sea level of 58, so every basin, hollow and gap between the islands floods while the main island and the outer islands rise out of open water, with terrain unchanged
- **Sea level 58**: the main island's ground around the exit portal sits between y=59 and y=63, so a water surface at y=57 keeps the island, exit portal and obsidian pillars dry while the slopes, hollows and surrounding void flood
- **Vanilla clients**: a vanilla client needs nothing for a server that runs FloodedEnd, because the mod ships world generation data and a command and the client renders plain vanilla water
- **Singleplayer**: install FloodedEnd on the client too, because a singleplayer world runs in an integrated server. End chunks generated with it keep their water after the mod is removed
- **End cities and their ships**: FloodedEnd generates its own `floodedend:end_city` from vanilla's templates and lowers each ship onto the sea, leaving it in the sky if no suitable mooring is found nearby
- **Whole ships**: an End island that reaches a moored ship stops at the ship's bounding box, so the ship stays whole, and an island overlapping an empty corner of that box is cut off straight there too
- **Other presets**: a world using a different preset moors its ships at that world's waterline, and a dry End keeps vanilla's ship placement exactly
- **Which dimensions**: only a dimension that generates from the `minecraft:end` noise settings (the End and data pack dimensions reusing them) is changed, and End cities elsewhere, such as in a Single Biome world set to an End biome, generate as in vanilla
- **Sea-level presets**: `moored` is sea level 58, the shipped ocean, and `drowned` is sea level 72, above the main island and arrival platform. `apply` writes `datapacks/floodedend-preset` in the world for chunks generated after the next server start, and `clear` removes it
- **Preset upgrades**: when a world opens, a preset written for an older Minecraft version (for example one applied on 26.2) is rewritten for the running version with its sea level kept. Without FloodedEnd installed, such a world only loads after `datapacks/floodedend-preset` is deleted
- **Old End chunks**: End chunks generated before the mod was installed stay dry, and where a new flooded chunk meets an old one the water stands as a wall at the chunk border, flowing into the dry chunk when a block next to it is updated
- **Old End cities**: End cities positioned before the mod was installed keep their ships in the sky, which can also appear over newly flooded chunks up to about 300 blocks beyond the End explored before the install
- **Removing the mod**: water stays in chunks generated while it was installed and later chunks are dry, unless a preset was applied, which keeps flooding new chunks with ships in the sky. Run `/floodedend preset clear` or delete `datapacks/floodedend-preset` first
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
