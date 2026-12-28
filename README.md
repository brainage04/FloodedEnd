# FloodedEnd

FloodedEnd is a server-side Fabric and NeoForge mod for Minecraft 26.3 that can put an ocean back into the End.

## Features

- **Off by default**: a world that enables neither data pack keeps vanilla's dry End, End cities and ship placement
- **Flooded End**: the `flooded_end` data pack raises the End's sea level to 58, flooding the basins, hollows and gaps between the islands while the main island, exit portal and obsidian pillars stay dry
- **Drowned End**: the `drowned_end` data pack raises the sea to level 72, covering the main island and arrival platform
- **End cities and ships**: either pack gives End cities their moored ships on the water, leaving a ship in the sky if no suitable mooring is near. An island that reaches a moored ship stops at the ship's bounding box so the ship stays whole
- **Other sea levels**: a data pack that changes the End's sea level and uses `floodedend:end_city` moors its ships at that waterline, and a dry End keeps vanilla's ship placement
- **Which dimensions**: only a dimension that generates from the `minecraft:end` noise settings (the End and data pack dimensions reusing them) is changed
- **Existing chunks**: a pack fills only End chunks generated while it is on, so chunks from before the pack stay dry or keep their water, and where a flooded chunk meets a dry one the water stands as a wall until a block beside it is updated
- **Existing End cities**: cities generated without a pack keep their ships in the sky, which can stand over newly flooded chunks near End chunks explored before a pack was enabled
- **Removing the last ocean pack or the mod**: water stays in chunks generated while it was on and later chunks are dry
- **Vanilla clients**: a vanilla client needs nothing for a server that runs FloodedEnd, because the mod ships world generation data and the client renders plain vanilla water
- **Singleplayer**: install FloodedEnd on the client too, because a singleplayer world runs in an integrated server

## Requirements

- Minecraft 26.3
- Java 25+
- Fabric Loader 0.19.5+ w/ [Fabric API](https://modrinth.com/mod/fabric-api) or NeoForge 26.3.0.99+

## Commands

- Pick **Flooded End** or **Drowned End** under **More > Data Packs** when you create a world
- `/datapack enable "<name>"` - enable a pack in an existing world or server, then restart it or reopen the world. **Flooded End** is `floodedend:flooded_end` on Fabric or `mod/floodedend:resourcepacks/flooded_end` on NeoForge, and **Drowned End** is `floodedend:drowned_end` or `mod/floodedend:resourcepacks/drowned_end`
- `/datapack disable "<name>"` - disable a pack, then restart the server or reopen the world to bring new chunks back to the remaining pack, or to a dry End when neither pack is on

A world that enabled the old `drowned` pack (`floodedend:drowned` or `mod/floodedend:resourcepacks/drowned`) switches to `drowned_end` automatically. Update any commands or scripts that name the old id. A world that relied on the earlier always-on sea enables **Flooded End** and restarts to keep flooding new chunks.

Selecting both packs gives Drowned End. Chunks already generated keep their blocks.

## Compatibility

Other data packs that replace `minecraft:end` noise settings or `minecraft:end_city` can override FloodedEnd's generation. One world generated on Minecraft 26.2 has a lone bow of an End ship standing in the sea at (-1728, 54, 45); its cause is unknown (details in `docs/THE_END_UNDER_WATER.md`).

When either ocean pack is enabled, FloodedEnd gives `minecraft:end_city` its own structure type, `floodedend:end_city`, so mods that change End cities through a mixin into vanilla's `EndCityStructure` no longer affect them. When two mods or data packs replace the same file, the one loaded last wins.

## Credits

The design follows the concepts in [*The End Used to Be Full of Water*](https://www.youtube.com/watch?v=uFRwAIN5jAo).

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Underwater End notes](docs/THE_END_UNDER_WATER.md) - terrain measurements, ship placement and dragon fight observations
- [Development](docs/DEVELOPMENT.md) - how the GameTests run
