# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

FloodedEnd is server-side only. Client GameTests are disabled because the mod has no client entrypoint, renderer or client fixtures. CI builds both loader jars and runs the production server GameTests on Fabric and NeoForge, and `runAllGameTests` runs those suites with the individual tasks `:fabric:runProductionServerGameTest` and `:neoforge:runProductionServerGameTest`.
