# FloodedEnd

FloodedEnd is a server-side Fabric, NeoForge, and Forge mod for Minecraft 26.4.1 that puts the ocean back into the End.

## Features

- **The End's ocean**: `minecraft:end` generates with water as its default fluid and a global End sea level of 58, so every basin, hollow and gap between the islands floods while the main island and the outer islands rise out of open water, with terrain unchanged
- **Sea level 58**: the main island's ground around the exit portal sits between y=59 and y=63, so a water surface at y=57 keeps the island, exit portal and obsidian pillars dry while the slopes, hollows and surrounding void flood
- **Vanilla clients**: a vanilla client needs nothing for a server that runs FloodedEnd, because the mod ships world generation data and the client renders plain vanilla water
- **Singleplayer**: install FloodedEnd on the client too, because a singleplayer world runs in an integrated server. End chunks generated with it keep their water after the mod is removed
- **End cities and their ships**: FloodedEnd generates its own `floodedend:end_city` from vanilla's templates and lowers each ship onto the sea, leaving it in the sky if no suitable mooring is found nearby
- **Whole ships**: an End island that reaches a moored ship stops at the ship's bounding box, so the ship stays whole, and an island overlapping an empty corner of that box is cut off straight there too
- **Drowned End**: an optional data pack in the mod raises the sea to level 72, above the main island and arrival platform. It is off by default. Pick **Drowned End** under **More > Data Packs** when you create a world, or see [An existing world or a server](#an-existing-world-or-a-server)
- **Other sea levels**: a data pack that changes the End's sea level moors its ships at that waterline, and a dry End keeps vanilla's ship placement exactly
- **Which dimensions**: only a dimension that generates from the `minecraft:end` noise settings (the End and data pack dimensions reusing them) is changed, and End cities elsewhere, such as in a Single Biome world set to an End biome, generate as in vanilla
- **Old End chunks**: End chunks generated before the mod was installed stay dry, and where a new flooded chunk meets an old one the water stands as a wall at the chunk border, flowing into the dry chunk when a block next to it is updated
- **Old End cities**: End cities positioned before the mod was installed keep their ships in the sky, which can also appear over newly flooded chunks up to about 300 blocks beyond the End explored before the install
- **Removing the mod**: water stays in chunks generated while it was installed and later chunks are dry
- **New worlds**: for a fully flooded End, install the mod in a new world or in a world whose End has not been explored

## Requirements

- Minecraft 26.4.1
- Java 25+
- Fabric Loader 0.20.0+ w/ [Fabric API](https://modrinth.com/mod/fabric-api), NeoForge 26.4.1.0-beta+, or Forge 68.0.0+

## An existing world or a server

The drowned sea fills only End chunks that are generated while the pack is on.

1. Run `/datapack list available` and find **Drowned End**: `floodedend:drowned` on Fabric, `mod/floodedend:resourcepacks/drowned` on NeoForge and Forge.
2. Run `/datapack enable "<name>"`.
3. Restart the server, or leave the world and open it again.

`/datapack disable "<name>"` and a restart bring sea level 58 back for new chunks.

## Compatibility

Other data packs that replace `minecraft:end` noise settings or `minecraft:end_city` can override FloodedEnd's generation. Ships use the waterline within the generated terrain and dimension height limits, not a sea level above them. A layer too shallow for the keel leaves the ship in the sky.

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
