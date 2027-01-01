# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

FloodedEnd is server-side only. Client GameTests are disabled because the mod has no client entrypoint, renderer or client fixtures. CI builds both loader jars with `ci_build_task` in `gradle.properties` (`build -x :fabric:runGameTest`, so the Fabric dev GameTest does not run twice) and runs the production server GameTests on Fabric and NeoForge. `runAllGameTests` runs the dev and production server suites, which are `:fabric:runGameTest`, `:neoforge:runGameTest`, `:fabric:runProductionServerGameTest` and `:neoforge:runProductionServerGameTest`.

The GameTest world enables every available data pack. The pack tests build fresh pack repos and load the End through the same `WorldLoader` path a new world and an existing world's restart take, so the live test world proves the both-packs ordering while the other cases read the packs a world with that selection loads.
