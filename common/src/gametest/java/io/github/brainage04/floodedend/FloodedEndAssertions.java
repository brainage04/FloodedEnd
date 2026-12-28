package io.github.brainage04.floodedend;

import com.mojang.serialization.Dynamic;
import com.mojang.serialization.Lifecycle;
import io.github.brainage04.floodedend.gametest.ServerGameTest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.util.Util;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.structures.EndCityStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.storage.ServerLevelData;

public final class FloodedEndAssertions {
    static final int FLOODED_SURFACE_Y = 57;
    private static final int DROWNED_SURFACE_Y = 71;
    private static final int SURFACE_MARGIN = 8;
    private static final int DRY_SAMPLE_Y = 30;
    private static final int DEEP_WATER_SAMPLE_Y = 60;

    /** Inside the central void ring, away from the island and the arrival platform. */
    private static final int VOID_BLOCK = 512;

    private FloodedEndAssertions() {}

    @ServerGameTest(maxTicks = 100)
    public static void assertPacksWaitToBePicked(final GameTestHelper helper) {
        final PackRepository packs = EndPacks.ofNewWorld(helper.getLevel().getServer());
        final Pack flooded = EndPacks.pick(packs, EndPacks.FLOODED_PACK);
        final Pack drowned = EndPacks.pick(packs, EndPacks.DROWNED_PACK);
        for (final Pack pack : List.of(flooded, drowned)) {
            helper.assertTrue(
                    !packs.getSelectedIds().contains(pack.getId()),
                    "a new world gets "
                            + pack.getTitle().getString()
                            + " only when somebody picks it");
            helper.assertTrue(
                    pack.getCompatibility().isCompatible(),
                    pack.getTitle().getString()
                            + " names this Minecraft version's data pack format");
        }
        helper.assertValueEqual(
                flooded.getTitle().getString(), "Flooded End", "the flooded name in the pack list");
        helper.assertValueEqual(
                drowned.getTitle().getString(), "Drowned End", "the drowned name in the pack list");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertSeaLevelsFollowTheSelectedPacks(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final MinecraftServer server = end.getServer();
        assertDry(helper, end, EndPacks.dry(end));
        assertSea(helper, end, EndPacks.flooded(end), FLOODED_SURFACE_Y);
        assertSea(helper, end, EndPacks.drowned(end), DROWNED_SURFACE_Y);
        assertSea(
                helper,
                end,
                EndPacks.settings(
                        end,
                        EndPacks.both(
                                server, List.of(EndPacks.FLOODED_PACK, EndPacks.DROWNED_PACK))),
                DROWNED_SURFACE_Y);
        assertSea(
                helper,
                end,
                EndPacks.settings(
                        end,
                        EndPacks.both(
                                server, List.of(EndPacks.DROWNED_PACK, EndPacks.FLOODED_PACK))),
                DROWNED_SURFACE_Y);
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertEndCityFollowsTheSelectedPack(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final MinecraftServer server = end.getServer();
        helper.assertTrue(
                EndPacks.endCity(end, EndPacks.ofNewWorld(server)) instanceof EndCityStructure,
                "a world with neither pack keeps vanilla's End city structure");
        for (final PackRepository packs :
                List.of(
                        EndPacks.withSelection(server, List.of(EndPacks.FLOODED_PACK), List.of()),
                        EndPacks.withSelection(server, List.of(EndPacks.DROWNED_PACK), List.of()),
                        EndPacks.both(
                                server, List.of(EndPacks.FLOODED_PACK, EndPacks.DROWNED_PACK)),
                        EndPacks.both(
                                server, List.of(EndPacks.DROWNED_PACK, EndPacks.FLOODED_PACK)))) {
            helper.assertTrue(
                    EndPacks.endCity(end, packs) instanceof EndCityAtSea,
                    "a flooded or drowned world uses the flooded End city structure");
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertDisabledPacksLeaveTheEndDry(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final PackRepository packs = EndPacks.disabled(end.getServer());
        helper.assertTrue(
                !packs.getSelectedIds()
                                .contains(EndPacks.pick(packs, EndPacks.FLOODED_PACK).getId())
                        && !packs.getSelectedIds()
                                .contains(EndPacks.pick(packs, EndPacks.DROWNED_PACK).getId()),
                "a world that disables both packs keeps both disabled");
        assertDry(helper, end, EndPacks.readSettings(end, packs));
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertNewWorldLoadsSelectedPackBeforeChunks(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final ServerLevel end = server.getLevel(Level.END);
        final List<List<String>> selections =
                List.of(
                        List.of(),
                        List.of(EndPacks.FLOODED_PACK),
                        List.of(EndPacks.DROWNED_PACK),
                        List.of(EndPacks.FLOODED_PACK, EndPacks.DROWNED_PACK));
        for (final List<String> enabled : selections) {
            final EndPacks.LoadedEnd loaded = EndPacks.load(server, enabled, List.of(), false);
            final boolean expectedDry = enabled.isEmpty();
            final int expectedSurface =
                    enabled.contains(EndPacks.DROWNED_PACK)
                            ? DROWNED_SURFACE_Y
                            : enabled.contains(EndPacks.FLOODED_PACK) ? FLOODED_SURFACE_Y : -1;
            final EndOcean ocean = EndOcean.of(loaded.endGenerator());
            helper.assertValueEqual(
                    ocean.flooded(),
                    !expectedDry,
                    "the new world's End is flooded (" + enabled + ")");
            if (!expectedDry) {
                helper.assertValueEqual(
                        ocean.waterSurfaceY(),
                        expectedSurface,
                        "the new world's End sea for " + enabled);
            }
            helper.assertTrue(
                    loaded.endCity() instanceof EndCityStructure == expectedDry,
                    "the new world's End city structure follows the selected packs " + enabled);
            final Structure registeredCity =
                    loaded.registries()
                            .lookupOrThrow(Registries.STRUCTURE)
                            .getOrThrow(
                                    ResourceKey.create(
                                            Registries.STRUCTURE,
                                            Identifier.withDefaultNamespace("end_city")))
                            .value();
            helper.assertTrue(
                    registeredCity instanceof EndCityAtSea == !expectedDry,
                    "the new world's End city registry follows the selected packs " + enabled);
            if (!expectedDry) {
                assertLoadedCityMoorsShips(helper, loaded, end, expectedSurface, enabled);
            }
            final NoiseColumn column =
                    ((NoiseBasedChunkGenerator) loaded.endGenerator())
                            .getBaseColumn(
                                    VOID_BLOCK,
                                    VOID_BLOCK,
                                    end,
                                    RandomState.create(
                                            loaded.registries().lookupOrThrow(Registries.NOISE),
                                            end.getSeed(),
                                            loaded.endSettings()));
            if (expectedDry) {
                helper.assertTrue(
                        column.getBlock(end.getMinY()).isAir(),
                        "a new world with neither pack has dry End terrain");
            } else {
                helper.assertTrue(
                        column.getBlock(expectedSurface).is(Blocks.WATER),
                        "the new world's End column holds water at its surface for " + enabled);
                helper.assertTrue(
                        column.getBlock(expectedSurface + 1).isAir(),
                        "the new world's End column is air above the sea for " + enabled);
            }
        }
        helper.succeed();
    }

    private static void assertLoadedCityMoorsShips(
            final GameTestHelper helper,
            final EndPacks.LoadedEnd loaded,
            final ServerLevel end,
            final int seaSurface,
            final List<String> enabled) {
        final EndCityAtSea city =
                (EndCityAtSea)
                        loaded.registries()
                                .lookupOrThrow(Registries.STRUCTURE)
                                .getOrThrow(
                                        ResourceKey.create(
                                                Registries.STRUCTURE,
                                                Identifier.withDefaultNamespace("end_city")))
                                .value();
        final var ship =
                end.getStructureTemplateManager()
                        .getOrCreate(Identifier.withDefaultNamespace("end_city/ship"));
        int moored = 0;
        for (long seed = 0; seed < 16; seed++) {
            final var generation = city.findGenerationPoint(EndPacks.context(loaded, end, seed));
            if (generation.isEmpty()) {
                continue;
            }

            for (final var piece : generation.get().getPiecesBuilder().build().pieces()) {
                if (piece
                                instanceof
                                net.minecraft.world.level.levelgen.structure.TemplateStructurePiece
                                        template
                        && template.template() == ship
                        && template.getBoundingBox().minY() == seaSurface - 3) {
                    moored++;
                }
            }
        }

        helper.assertTrue(moored > 0, "the loaded End city registry moors ships for " + enabled);
    }

    @ServerGameTest(maxTicks = 300)
    public static void assertNewWorldFirstChunkUsesSelectedPack(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final Path tempRoot;
        try {
            tempRoot =
                    Files.createTempDirectory(
                            server.getWorldPath(LevelResource.ROOT).getParent(), "floodedend-new-");
        } catch (final IOException error) {
            throw new AssertionError("could not create a temporary new-world folder", error);
        }
        try {
            final LevelStorageSource storage = LevelStorageSource.createDefault(tempRoot);
            final List<List<String>> selections =
                    List.of(
                            List.of(),
                            List.of(EndPacks.FLOODED_PACK),
                            List.of(EndPacks.DROWNED_PACK),
                            List.of(EndPacks.FLOODED_PACK, EndPacks.DROWNED_PACK));
            int index = 0;
            for (final List<String> enabled : selections) {
                final WorldDataConfiguration selection =
                        EndPacks.config(EndPacks.repository(server), enabled, List.of());
                final String label = "new world " + enabled;
                try (LevelStorageSource.LevelStorageAccess access =
                        storage.createAccess("new-" + index++)) {
                    saveLevelConfig(server, access, selection);
                    try (EndPacks.FixtureStem fixture = EndPacks.newWorldStem(server, selection)) {
                        final RestartFixtureServer fixtureServer =
                                new RestartFixtureServer(
                                        server, access, fixture.packs(), fixture.stem());
                        final RegistryAccess registryAccess = fixture.registryAccess();
                        final LevelStem endStem =
                                registryAccess
                                        .lookupOrThrow(Registries.LEVEL_STEM)
                                        .getOrThrow(LevelStem.END)
                                        .value();
                        final NoiseBasedChunkGenerator generator =
                                (NoiseBasedChunkGenerator) endStem.generator();
                        final ServerLevelData levelData =
                                new DerivedLevelData(
                                        fixtureServer.getWorldData(),
                                        fixtureServer.getWorldData().overworldData());
                        final long seed = server.getWorldGenSettings().options().seed();
                        final ServerLevel level =
                                new ServerLevel(
                                        fixtureServer,
                                        Util.backgroundExecutor(),
                                        access,
                                        levelData,
                                        Level.END,
                                        endStem,
                                        false,
                                        BiomeManager.obfuscateSeed(seed),
                                        List.of(),
                                        false);
                        try {
                            final int surface =
                                    enabled.contains(EndPacks.DROWNED_PACK)
                                            ? DROWNED_SURFACE_Y
                                            : enabled.contains(EndPacks.FLOODED_PACK)
                                                    ? FLOODED_SURFACE_Y
                                                    : -1;
                            checkChunk(
                                    helper,
                                    level,
                                    label + " first chunk",
                                    new ChunkCheck(label, VOID_BLOCK, VOID_BLOCK, surface));
                        } finally {
                            level.close();
                        }
                    }
                }
            }
        } catch (final IOException error) {
            throw new AssertionError("could not persist the new-world fixture", error);
        } finally {
            deleteTree(tempRoot);
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertExistingWorldRestartKeepsOldChunks(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final Path tempRoot;
        try {
            tempRoot =
                    Files.createTempDirectory(
                            server.getWorldPath(LevelResource.ROOT).getParent(),
                            "floodedend-restart-");
        } catch (final IOException error) {
            throw new AssertionError("could not create a temporary world folder", error);
        }

        try {
            final LevelStorageSource storage = LevelStorageSource.createDefault(tempRoot);
            final String levelId = "restart";
            try (LevelStorageSource.LevelStorageAccess access = storage.createAccess(levelId)) {
                final EndPacks.LoadedEnd initial =
                        EndPacks.load(
                                server,
                                List.of(),
                                List.of(EndPacks.FLOODED_PACK, EndPacks.DROWNED_PACK),
                                false);
                LevelStorageSource.writeWorldGenSettings(
                        initial.registries(),
                        access.getLevelPath(LevelResource.ROOT),
                        new WorldGenSettings(
                                server.getWorldGenSettings().options(), initial.dimensions()));
                saveLevelConfig(
                        server,
                        access,
                        EndPacks.config(
                                EndPacks.repository(server),
                                List.of(),
                                List.of(EndPacks.FLOODED_PACK, EndPacks.DROWNED_PACK)));
                Files.createDirectories(access.getDimensionPath(Level.END).resolve("region"));
            }

            final ChunkCheck dryStart = new ChunkCheck("dry start", 0, 512, -1);
            final ChunkCheck flooded = new ChunkCheck("flooded", 160, 512, FLOODED_SURFACE_Y);
            final ChunkCheck both = new ChunkCheck("both", 320, 512, DROWNED_SURFACE_Y);
            final ChunkCheck drowned = new ChunkCheck("drowned only", 480, 512, DROWNED_SURFACE_Y);
            final ChunkCheck disabled = new ChunkCheck("both disabled", 640, 512, -1);
            final CityCheck dryCity =
                    runRestartPhase(
                            helper,
                            server,
                            storage,
                            levelId,
                            List.of(),
                            List.of(EndPacks.FLOODED_PACK, EndPacks.DROWNED_PACK),
                            dryStart,
                            List.of(),
                            List.of());
            final CityCheck floodedCity =
                    runRestartPhase(
                            helper,
                            server,
                            storage,
                            levelId,
                            List.of(EndPacks.FLOODED_PACK),
                            List.of(EndPacks.DROWNED_PACK),
                            flooded,
                            List.of(dryStart),
                            List.of(dryCity));
            final CityCheck bothCity =
                    runRestartPhase(
                            helper,
                            server,
                            storage,
                            levelId,
                            List.of(EndPacks.FLOODED_PACK, EndPacks.DROWNED_PACK),
                            List.of(),
                            both,
                            List.of(dryStart, flooded),
                            List.of(dryCity, floodedCity));
            final CityCheck drownedCity =
                    runRestartPhase(
                            helper,
                            server,
                            storage,
                            levelId,
                            List.of(EndPacks.DROWNED_PACK),
                            List.of(EndPacks.FLOODED_PACK),
                            drowned,
                            List.of(dryStart, flooded, both),
                            List.of(dryCity, floodedCity, bothCity));
            runRestartPhase(
                    helper,
                    server,
                    storage,
                    levelId,
                    List.of(),
                    List.of(EndPacks.FLOODED_PACK, EndPacks.DROWNED_PACK),
                    disabled,
                    List.of(dryStart, flooded, both, drowned),
                    List.of(dryCity, floodedCity, bothCity, drownedCity));
        } catch (final IOException error) {
            throw new AssertionError("could not persist the restart test world", error);
        } finally {
            deleteTree(tempRoot);
        }
        helper.succeed();
    }

    private record ChunkCheck(String label, int x, int z, int surfaceY) {}

    private record CityCheck(
            String label, ChunkPos pos, List<BoundingBox> pieces, List<BoundingBox> ships) {}

    private static CityCheck runRestartPhase(
            final GameTestHelper helper,
            final MinecraftServer server,
            final LevelStorageSource storage,
            final String levelId,
            final List<String> enabled,
            final List<String> disabled,
            final ChunkCheck fresh,
            final List<ChunkCheck> kept,
            final List<CityCheck> keptCities)
            throws IOException {
        final WorldDataConfiguration selection =
                EndPacks.config(EndPacks.repository(server), enabled, disabled);
        try (LevelStorageSource.LevelStorageAccess access = storage.createAccess(levelId)) {
            saveLevelConfig(server, access, selection);
        }

        try (LevelStorageSource.LevelStorageAccess access = storage.createAccess(levelId)) {
            final Dynamic<?> levelDataTag = access.getUnfixedDataTagWithFallback();
            final WorldDataConfiguration stored = LevelStorageSource.readDataConfig(levelDataTag);
            try (EndPacks.FixtureStem fixture =
                    EndPacks.stem(server, stored, access, levelDataTag)) {
                final RestartFixtureServer fixtureServer =
                        new RestartFixtureServer(server, access, fixture.packs(), fixture.stem());
                final RegistryAccess registryAccess = fixture.registryAccess();
                final LevelStem savedEnd =
                        registryAccess
                                .lookupOrThrow(Registries.LEVEL_STEM)
                                .getOptional(LevelStem.END)
                                .orElseThrow(
                                        () ->
                                                new AssertionError(
                                                        "the saved world has no End dimension"));
                final NoiseBasedChunkGenerator generator =
                        (NoiseBasedChunkGenerator) savedEnd.generator();
                final LevelStem endStem = new LevelStem(savedEnd.type(), generator);
                final ServerLevelData levelData =
                        new DerivedLevelData(
                                fixtureServer.getWorldData(),
                                fixtureServer.getWorldData().overworldData());
                final long seed = server.getWorldGenSettings().options().seed();
                final ServerLevel level =
                        new ServerLevel(
                                fixtureServer,
                                Util.backgroundExecutor(),
                                access,
                                levelData,
                                Level.END,
                                endStem,
                                false,
                                BiomeManager.obfuscateSeed(seed),
                                List.of(),
                                false);
                try {
                    final EndOcean ocean = EndOcean.of(generator);
                    final boolean expectedDry = fresh.surfaceY() < 0;
                    helper.assertValueEqual(
                            ocean.flooded(), !expectedDry, fresh.label() + " End is flooded");
                    if (!expectedDry) {
                        helper.assertValueEqual(
                                ocean.waterSurfaceY(),
                                fresh.surfaceY(),
                                fresh.label() + " End sea");
                    }
                    final Structure registeredCity = endCity(registryAccess);
                    helper.assertTrue(
                            registeredCity instanceof EndCityAtSea == !expectedDry,
                            fresh.label() + " End city in the selected registry");
                    checkChunk(helper, level, fresh.label() + " phase", fresh);
                    for (final ChunkCheck old : kept) {
                        checkChunk(helper, level, fresh.label() + " phase", old);
                    }
                    for (final CityCheck oldCity : keptCities) {
                        checkKeptCity(
                                helper, level, registryAccess, oldCity, fresh.label() + " phase");
                    }
                    final CityCheck newCity =
                            generateNewCity(
                                    helper,
                                    level,
                                    registryAccess,
                                    generator,
                                    seed,
                                    fresh,
                                    expectedDry,
                                    4000 + fresh.x() * 4,
                                    4000 + fresh.z() * 4);
                    return newCity;
                } finally {
                    level.close();
                }
            }
        }
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertLegacyDrownedPackMigrates(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final ServerLevel end = server.getLevel(Level.END);
        final PackRepository packs = EndPacks.repository(server);
        final String legacy = EndPacks.legacyDrownedId(packs);
        final String current = EndPacks.pick(packs, EndPacks.DROWNED_PACK).getId();
        final var config =
                new WorldDataConfiguration(
                        new DataPackConfig(
                                List.of(BuiltInPackSource.VANILLA_ID, legacy), List.of()),
                        FeatureFlags.DEFAULT_FLAGS);
        final EndPacks.LoadedEnd loaded = EndPacks.load(server, packs, config, false);
        helper.assertTrue(
                packs.getSelectedIds().contains(current),
                "a world saved with " + legacy + " selects " + current);
        helper.assertTrue(
                !packs.getSelectedIds().contains(legacy), "the old drowned pack id is replaced");
        helper.assertValueEqual(
                EndOcean.of(loaded.endGenerator()).waterSurfaceY(),
                DROWNED_SURFACE_Y,
                "the migrated world keeps its drowned sea");
        helper.assertTrue(
                loaded.endCity() instanceof EndCityAtSea,
                "the migrated world keeps its flooded End city");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertPackOrderPlacesDrownedLast(final GameTestHelper helper) {
        final PackRepository packs = EndPacks.repository(helper.getLevel().getServer());
        final String flooded = EndPacks.pick(packs, EndPacks.FLOODED_PACK).getId();
        final String drowned = EndPacks.pick(packs, EndPacks.DROWNED_PACK).getId();
        packs.setSelected(DataPackConfig.DEFAULT.getEnabled());
        helper.assertTrue(packs.addPack(flooded), "the flooded pack is added");
        helper.assertTrue(packs.addPack(drowned), "the drowned pack is added after it");
        helper.assertValueEqual(
                lastSelected(packs), drowned, "adding drowned after flooded keeps drowned last");
        packs.setSelected(DataPackConfig.DEFAULT.getEnabled());
        helper.assertTrue(packs.addPack(drowned), "the drowned pack is added first");
        helper.assertTrue(packs.addPack(flooded), "the flooded pack is added after it");
        helper.assertValueEqual(
                lastSelected(packs),
                drowned,
                "adding flooded after drowned still keeps drowned last");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 600)
    public static void assertReloadResourcesAppliesEnableDisableAndRestartConfig(
            final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final List<String> original = List.copyOf(server.getPackRepository().getSelectedIds());
        final List<String> base = EndPacks.withoutOceanPacks(original);
        final PackRepository packs = EndPacks.repository(server);
        final String flooded = EndPacks.pick(packs, EndPacks.FLOODED_PACK).getId();
        final String drowned = EndPacks.pick(packs, EndPacks.DROWNED_PACK).getId();
        try {
            server.reloadResources(
                            EndPacks.withOceanPacks(server, base, List.of(EndPacks.DROWNED_PACK)))
                    .join();
            helper.assertTrue(
                    server.getPackRepository().getSelectedIds().contains(drowned)
                            && !server.getPackRepository().getSelectedIds().contains(flooded),
                    "enabling drowned selects only drowned");
            server.reloadResources(
                            EndPacks.withOceanPacks(
                                    server,
                                    base,
                                    List.of(EndPacks.DROWNED_PACK, EndPacks.FLOODED_PACK)))
                    .join();
            final List<String> selected = List.copyOf(server.getPackRepository().getSelectedIds());
            helper.assertTrue(
                    selected.indexOf(flooded) >= 0
                            && selected.indexOf(drowned) > selected.indexOf(flooded),
                    "enabling flooded after drowned still puts drowned last");
            final WorldDataConfiguration produced = server.getWorldData().getDataConfiguration();
            final DataPackConfig saved = produced.dataPacks();
            helper.assertTrue(
                    saved.getEnabled().indexOf(flooded) >= 0
                            && saved.getEnabled().indexOf(drowned)
                                    > saved.getEnabled().indexOf(flooded),
                    "the saved configuration puts drowned after flooded");
            final EndPacks.LoadedEnd restarted = EndPacks.load(server, packs, produced, false);
            helper.assertValueEqual(
                    EndOcean.of(restarted.endGenerator()).waterSurfaceY(),
                    DROWNED_SURFACE_Y,
                    "a restart from the reload configuration uses drowned sea level");
            helper.assertTrue(
                    restarted.endCity() instanceof EndCityAtSea,
                    "a restart from the reload configuration keeps the flooded End city");
            server.reloadResources(
                            EndPacks.withOceanPacks(server, base, List.of(EndPacks.DROWNED_PACK)))
                    .join();
            final DataPackConfig afterDisable =
                    server.getWorldData().getDataConfiguration().dataPacks();
            helper.assertTrue(
                    afterDisable.getEnabled().contains(drowned)
                            && !afterDisable.getEnabled().contains(flooded),
                    "disabling flooded removes it from the saved selection");
            helper.assertTrue(
                    afterDisable.getDisabled().contains(flooded),
                    "disabling flooded marks it disabled in the saved configuration");
        } finally {
            server.reloadResources(original).join();
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertFreshServerPackSelectionFollowsVanilla(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final ServerLevel end = server.getLevel(Level.END);
        final PackRepository available = EndPacks.repository(server);
        final String flooded = EndPacks.pick(available, EndPacks.FLOODED_PACK).getId();
        final String drowned = EndPacks.pick(available, EndPacks.DROWNED_PACK).getId();
        final List<List<String>> selections =
                List.of(
                        List.of(flooded),
                        List.of(drowned),
                        List.of(flooded, drowned),
                        List.of(drowned, flooded));
        for (final List<String> enabled : selections) {
            final PackRepository packs = EndPacks.repository(server);
            final WorldDataConfiguration requested =
                    new WorldDataConfiguration(
                            new DataPackConfig(enabled, List.of()), FeatureFlags.DEFAULT_FLAGS);
            final WorldDataConfiguration normalized =
                    MinecraftServer.configurePackRepository(packs, requested, true, false);
            final List<String> selected =
                    packs.getSelectedPacks().stream().map(Pack::getId).toList();
            final int vanilla = selected.indexOf(BuiltInPackSource.VANILLA_ID);
            helper.assertTrue(
                    vanilla >= 0, "a fresh server selection still includes vanilla for " + enabled);
            for (final String pack : enabled) {
                helper.assertTrue(
                        selected.indexOf(pack) > vanilla,
                        "a selected ocean pack follows vanilla for " + enabled);
            }
            if (enabled.contains(flooded) && enabled.contains(drowned)) {
                helper.assertTrue(
                        selected.indexOf(drowned) > selected.indexOf(flooded),
                        "a fresh server with both ocean packs keeps drowned last for " + enabled);
            }
            final EndPacks.LoadedEnd loaded = EndPacks.load(server, packs, normalized, false);
            final int expectedSurface =
                    enabled.contains(drowned) ? DROWNED_SURFACE_Y : FLOODED_SURFACE_Y;
            helper.assertValueEqual(
                    EndOcean.of(loaded.endGenerator()).waterSurfaceY(),
                    expectedSurface,
                    "the fresh server End sea for " + enabled);
            helper.assertTrue(
                    loaded.endCity() instanceof EndCityAtSea,
                    "the fresh server End city follows the selected packs for " + enabled);
            final NoiseColumn firstColumn =
                    ((NoiseBasedChunkGenerator) loaded.endGenerator())
                            .getBaseColumn(
                                    VOID_BLOCK,
                                    VOID_BLOCK,
                                    end,
                                    RandomState.create(
                                            loaded.registries().lookupOrThrow(Registries.NOISE),
                                            end.getSeed(),
                                            loaded.endSettings()));
            helper.assertTrue(
                    firstColumn.getBlock(expectedSurface).is(Blocks.WATER)
                            && firstColumn.getBlock(expectedSurface + 1).isAir(),
                    "the fresh server first End column has its sea for " + enabled);
        }
        final PackRepository orderRepo = EndPacks.repository(server);
        final String other =
                orderRepo.getAvailableIds().stream()
                        .filter(
                                id ->
                                        !id.equals(BuiltInPackSource.VANILLA_ID)
                                                && !EndPacks.isOceanPack(id))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "another available data pack is needed for the order check"));
        try {
            final var orderClass = Class.forName("io.github.brainage04.floodedend.EndPackOrder");
            final var normalize =
                    orderClass.getMethod("drownedAfterFloodedIds", java.util.Collection.class);
            for (final List<String> order :
                    List.of(
                            List.of(flooded, other, BuiltInPackSource.VANILLA_ID, drowned),
                            List.of(drowned, other, BuiltInPackSource.VANILLA_ID, flooded))) {
                final List<?> normalizedRaw = (List<?>) normalize.invoke(null, order);
                final List<String> normalized =
                        normalizedRaw.stream().map(String.class::cast).toList();
                helper.assertTrue(
                        normalized.indexOf(other) >= 0
                                && normalized.indexOf(BuiltInPackSource.VANILLA_ID)
                                        > normalized.indexOf(other),
                        "an intervening pack stays before vanilla: order="
                                + order
                                + " normalized="
                                + normalized);
                helper.assertTrue(
                        normalized.indexOf(BuiltInPackSource.VANILLA_ID)
                                        < normalized.indexOf(flooded)
                                && normalized.indexOf(flooded) < normalized.indexOf(drowned),
                        "ocean packs follow vanilla with drowned last after an intervening pack");
            }
        } catch (final ReflectiveOperationException error) {
            throw new AssertionError("the pack order normalizer is not callable", error);
        }
        helper.succeed();
    }

    private static String lastSelected(final PackRepository packs) {
        String last = "";
        for (final Pack pack : packs.getSelectedPacks()) {
            last = pack.getId();
        }
        return last;
    }

    private static Structure endCity(final RegistryAccess access) {
        return access.lookupOrThrow(Registries.STRUCTURE)
                .getOrThrow(
                        ResourceKey.create(
                                Registries.STRUCTURE, Identifier.withDefaultNamespace("end_city")))
                .value();
    }

    private static ChunkPos findCityChunk(
            final GameTestHelper helper,
            final RegistryAccess access,
            final NoiseBasedChunkGenerator generator,
            final ServerLevel level,
            final long seed,
            final int baseX,
            final int baseZ) {
        final Structure city = endCity(access);
        final RandomState randomState =
                RandomState.create(
                        access.lookupOrThrow(Registries.NOISE),
                        seed,
                        generator.generatorSettings().value());
        final ChunkGeneratorStructureState state =
                generator.createState(
                        access.lookupOrThrow(Registries.STRUCTURE_SET), randomState, seed);
        final Holder<StructureSet> citySet =
                access.lookupOrThrow(Registries.STRUCTURE_SET)
                        .listElements()
                        .filter(
                                holder ->
                                        holder.value().structures().stream()
                                                .anyMatch(
                                                        entry -> entry.structure().value() == city))
                        .findFirst()
                        .orElseThrow(
                                () -> new AssertionError("the End city structure set is loaded"));
        final StructureTemplate ship =
                level.getStructureTemplateManager()
                        .getOrCreate(Identifier.withDefaultNamespace("end_city/ship"));
        for (int dx = 0; dx < 256; dx++) {
            for (int dz = 0; dz < 256; dz++) {
                final ChunkPos pos = new ChunkPos(baseX + dx, baseZ + dz);
                if (!citySet.value().placement().isStructureChunk(state, pos.x(), pos.z())) {
                    continue;
                }
                final var generation =
                        city.findValidGenerationPoint(
                                EndPacks.context(
                                        access,
                                        generator,
                                        level,
                                        seed,
                                        pos,
                                        city.biomes()::contains));
                if (generation.isEmpty()) {
                    continue;
                }
                for (final var piece : generation.get().getPiecesBuilder().build().pieces()) {
                    if (piece instanceof TemplateStructurePiece template
                            && template.template() == ship) {
                        return pos;
                    }
                }
            }
        }
        throw new AssertionError("no End city with a ship near " + baseX + ", " + baseZ);
    }

    private static CityCheck generateNewCity(
            final GameTestHelper helper,
            final ServerLevel level,
            final RegistryAccess access,
            final NoiseBasedChunkGenerator generator,
            final long seed,
            final ChunkCheck fresh,
            final boolean expectedDry,
            final int baseX,
            final int baseZ) {
        final ChunkPos pos = findCityChunk(helper, access, generator, level, seed, baseX, baseZ);
        final ChunkAccess chunk = level.getChunk(pos.x(), pos.z());
        final Structure city = endCity(access);
        final StructureStart start = chunk.getStartForStructure(city);
        helper.assertTrue(
                start != null && start.isValid(), fresh.label() + " new city generates at " + pos);
        helper.assertTrue(
                city instanceof EndCityAtSea == !expectedDry,
                fresh.label() + " new city uses the selected city type");
        final List<BoundingBox> pieces =
                start.getPieces().stream().map(piece -> piece.getBoundingBox()).toList();
        final List<BoundingBox> ships = shipBoxes(start, level);
        helper.assertTrue(!ships.isEmpty(), fresh.label() + " new city includes a ship");
        for (final BoundingBox ship : ships) {
            if (expectedDry) {
                helper.assertTrue(
                        ship.minY() > start.getBoundingBox().minY(),
                        fresh.label() + " new dry ship stays above its city ground");
            } else {
                helper.assertValueEqual(
                        ship.minY(),
                        fresh.surfaceY() - 3,
                        fresh.label() + " new ship is moored at the selected sea");
            }
        }
        return new CityCheck(fresh.label(), pos, pieces, ships);
    }

    private static void checkKeptCity(
            final GameTestHelper helper,
            final ServerLevel level,
            final RegistryAccess access,
            final CityCheck city,
            final String context) {
        final ChunkAccess chunk = level.getChunk(city.pos().x(), city.pos().z());
        final StructureStart start = chunk.getStartForStructure(endCity(access));
        helper.assertTrue(
                start != null && start.isValid(),
                context + " keeps existing city " + city.label() + " at " + city.pos());
        helper.assertValueEqual(
                start.getPieces().stream().map(piece -> piece.getBoundingBox()).toList(),
                city.pieces(),
                context + " keeps existing city pieces for " + city.label());
        helper.assertValueEqual(
                shipBoxes(start, level),
                city.ships(),
                context + " keeps existing ships for " + city.label());
    }

    private static List<BoundingBox> shipBoxes(
            final StructureStart start, final ServerLevel level) {
        final StructureTemplate ship =
                level.getStructureTemplateManager()
                        .getOrCreate(Identifier.withDefaultNamespace("end_city/ship"));
        return start.getPieces().stream()
                .filter(
                        piece ->
                                piece instanceof TemplateStructurePiece template
                                        && template.template() == ship)
                .map(piece -> piece.getBoundingBox())
                .toList();
    }

    @SuppressWarnings("deprecation") // deprecated-api: PrimaryLevelData.parse needs this field
    // (PrimaryLevelData.java:94-98, 26.3)
    private static void saveLevelConfig(
            final MinecraftServer server,
            final LevelStorageSource.LevelStorageAccess access,
            final WorldDataConfiguration config) {
        final LevelSettings settings =
                server.getWorldData().getLevelSettings().withDataConfiguration(config);
        final Dynamic<Tag> data =
                new Dynamic<>(NbtOps.INSTANCE, server.getWorldData().createTag(null));
        final PrimaryLevelData levelData =
                PrimaryLevelData.parse(
                        data,
                        settings,
                        PrimaryLevelData.SpecialWorldProperty.NONE,
                        Lifecycle.stable());
        access.saveDataTag(levelData);
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertGeneratedChunksHoldTheSea(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final int surfaceY = EndOcean.of(end.getChunkSource().getGenerator()).waterSurfaceY();
        helper.assertValueEqual(
                surfaceY,
                DROWNED_SURFACE_Y,
                "the GameTest world enables both packs, so drowned wins the live End");
        for (int y = end.getMinY(); y <= surfaceY; y++) {
            helper.assertTrue(
                    end.getBlockState(new BlockPos(VOID_BLOCK, y, VOID_BLOCK)).is(Blocks.WATER),
                    "water at y=" + y + " of " + surfaceY);
        }
        helper.assertTrue(
                end.getBlockState(new BlockPos(VOID_BLOCK, surfaceY + 1, VOID_BLOCK)).isAir(),
                "air above the sea");
        helper.succeed();
    }

    private static void checkChunk(
            final GameTestHelper helper,
            final ServerLevel level,
            final String context,
            final ChunkCheck chunk) {
        if (chunk.surfaceY() < 0) {
            helper.assertTrue(
                    !level.getBlockState(new BlockPos(chunk.x(), DRY_SAMPLE_Y, chunk.z()))
                            .is(Blocks.WATER),
                    context
                            + " sees "
                            + chunk.label()
                            + " has water "
                            + level.getBlockState(new BlockPos(chunk.x(), DRY_SAMPLE_Y, chunk.z()))
                            + " at y="
                            + DRY_SAMPLE_Y);
            helper.assertTrue(
                    !level.getBlockState(new BlockPos(chunk.x(), FLOODED_SURFACE_Y, chunk.z()))
                            .is(Blocks.WATER),
                    context + " sees " + chunk.label() + " has no water at y=" + FLOODED_SURFACE_Y);
            return;
        }

        helper.assertTrue(
                level.getBlockState(new BlockPos(chunk.x(), chunk.surfaceY(), chunk.z()))
                        .is(Blocks.WATER),
                context + " sees " + chunk.label() + " has water at y=" + chunk.surfaceY());
        helper.assertTrue(
                level.getBlockState(new BlockPos(chunk.x(), chunk.surfaceY() + 1, chunk.z()))
                        .isAir(),
                context + " sees " + chunk.label() + " has air above y=" + chunk.surfaceY());
        if (chunk.surfaceY() == FLOODED_SURFACE_Y) {
            helper.assertTrue(
                    !level.getBlockState(new BlockPos(chunk.x(), DEEP_WATER_SAMPLE_Y, chunk.z()))
                            .is(Blocks.WATER),
                    context
                            + " sees "
                            + chunk.label()
                            + " has no depth at y="
                            + DEEP_WATER_SAMPLE_Y);
        } else {
            helper.assertTrue(
                    level.getBlockState(new BlockPos(chunk.x(), DEEP_WATER_SAMPLE_Y, chunk.z()))
                            .is(Blocks.WATER),
                    context
                            + " sees "
                            + chunk.label()
                            + " keeps water at y="
                            + DEEP_WATER_SAMPLE_Y);
        }
    }

    private static void assertDry(
            final GameTestHelper helper,
            final ServerLevel end,
            final NoiseGeneratorSettings settings) {
        final NoiseBasedChunkGenerator generator = EndPacks.generator(end, settings);
        helper.assertTrue(
                !EndOcean.of(generator).flooded(),
                "a world with neither pack has a dry End, not an ocean");
        final NoiseColumn column =
                generator.getBaseColumn(
                        VOID_BLOCK,
                        VOID_BLOCK,
                        end,
                        RandomState.create(
                                end.registryAccess().lookupOrThrow(Registries.NOISE),
                                end.getSeed(),
                                settings));
        for (int y = end.getMinY(); y <= DROWNED_SURFACE_Y + SURFACE_MARGIN; y++) {
            helper.assertTrue(
                    column.getBlock(y).isAir(),
                    "a dry End column has no water at y=" + y + ", found " + column.getBlock(y));
        }
    }

    private static void assertSea(
            final GameTestHelper helper,
            final ServerLevel end,
            final NoiseGeneratorSettings settings,
            final int surfaceY) {
        final NoiseBasedChunkGenerator generator = EndPacks.generator(end, settings);
        final EndOcean ocean = EndOcean.of(generator);
        helper.assertTrue(ocean.flooded(), "the End generates an ocean");
        helper.assertValueEqual(ocean.waterSurfaceY(), surfaceY, "the sea's surface");
        final NoiseColumn column =
                generator.getBaseColumn(
                        VOID_BLOCK,
                        VOID_BLOCK,
                        end,
                        RandomState.create(
                                end.registryAccess().lookupOrThrow(Registries.NOISE),
                                end.getSeed(),
                                settings));
        for (int y = end.getMinY(); y <= surfaceY; y++) {
            helper.assertTrue(
                    column.getBlock(y).is(Blocks.WATER), "water at y=" + y + " of " + surfaceY);
        }
        helper.assertTrue(column.getBlock(surfaceY + 1).isAir(), "air above the sea");
    }

    private static void deleteTree(final Path root) {
        try (Stream<Path> paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder())
                    .forEach(
                            path -> {
                                try {
                                    Files.delete(path);
                                } catch (final IOException error) {
                                    throw new AssertionError("could not delete " + path, error);
                                }
                            });
        } catch (final IOException error) {
            throw new AssertionError("could not clean up " + root, error);
        }
    }
}
