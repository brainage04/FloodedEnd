# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

FloodedEnd is server-side only. The one client GameTest plays the showcase film from `fabric/src/recording`. Its dry End is a second dimension with vanilla's sea settings and the same seed. CI builds both loader jars with `ci_build_task` in `gradle.properties` (`build -x :fabric:runGameTest`, so the Fabric dev GameTest does not run twice) and runs the production server GameTests on Fabric and NeoForge. `runAllGameTests` runs the dev and production server suites on both loaders and the client GameTest on Fabric.
