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
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.util.Util;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.levelgen.structure.structures.EndCityStructure;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.storage.ServerLevelData;

public final class FloodedEndAssertions {
    private static final int FLOODED_SURFACE_Y = 57;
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
        final Pack flooded = EndPacks.pick(packs, FloodedEnd.FLOODED_PACK);
        final Pack drowned = EndPacks.pick(packs, FloodedEnd.DROWNED_PACK);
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
                                server, List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK))),
                DROWNED_SURFACE_Y);
        assertSea(
                helper,
                end,
                EndPacks.settings(
                        end,
                        EndPacks.both(
                                server, List.of(FloodedEnd.DROWNED_PACK, FloodedEnd.FLOODED_PACK))),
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
                        EndPacks.withSelection(server, List.of(FloodedEnd.FLOODED_PACK), List.of()),
                        EndPacks.withSelection(server, List.of(FloodedEnd.DROWNED_PACK), List.of()),
                        EndPacks.both(
                                server, List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK)),
                        EndPacks.both(
                                server,
                                List.of(FloodedEnd.DROWNED_PACK, FloodedEnd.FLOODED_PACK)))) {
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
                                .contains(EndPacks.pick(packs, FloodedEnd.FLOODED_PACK).getId())
                        && !packs.getSelectedIds()
                                .contains(EndPacks.pick(packs, FloodedEnd.DROWNED_PACK).getId()),
                "a world that disables both packs keeps both disabled");
        assertDry(helper, end, EndPacks.readSettings(end, packs));
        helper.succeed();
    }

    /**
     * New worlds: the selected packs are in the world's loaded registries, and its End generator
     * has the selected sea, before any chunk generates.
     */
    @ServerGameTest(maxTicks = 100)
    public static void assertNewWorldLoadsSelectedPackBeforeChunks(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final ServerLevel end = server.getLevel(Level.END);
        final List<List<String>> selections =
                List.of(
                        List.of(),
                        List.of(FloodedEnd.FLOODED_PACK),
                        List.of(FloodedEnd.DROWNED_PACK),
                        List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK));
        for (final List<String> enabled : selections) {
            final EndPacks.LoadedEnd loaded = EndPacks.load(server, enabled, List.of(), false);
            final boolean expectedDry = enabled.isEmpty();
            final int expectedSurface =
                    enabled.contains(FloodedEnd.DROWNED_PACK)
                            ? DROWNED_SURFACE_Y
                            : enabled.contains(FloodedEnd.FLOODED_PACK) ? FLOODED_SURFACE_Y : -1;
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
                                List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK),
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
                                List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK)));
                Files.createDirectories(access.getDimensionPath(Level.END).resolve("region"));
            }

            final ChunkCheck dryStart = new ChunkCheck("dry start", 0, 512, -1);
            final ChunkCheck flooded = new ChunkCheck("flooded", 160, 512, FLOODED_SURFACE_Y);
            final ChunkCheck both = new ChunkCheck("both", 320, 512, DROWNED_SURFACE_Y);
            final ChunkCheck drowned = new ChunkCheck("drowned only", 480, 512, DROWNED_SURFACE_Y);
            final ChunkCheck disabled = new ChunkCheck("both disabled", 640, 512, -1);
            runRestartPhase(
                    helper,
                    server,
                    storage,
                    levelId,
                    List.of(),
                    List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK),
                    dryStart,
                    List.of());
            runRestartPhase(
                    helper,
                    server,
                    storage,
                    levelId,
                    List.of(FloodedEnd.FLOODED_PACK),
                    List.of(FloodedEnd.DROWNED_PACK),
                    flooded,
                    List.of(dryStart));
            runRestartPhase(
                    helper,
                    server,
                    storage,
                    levelId,
                    List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK),
                    List.of(),
                    both,
                    List.of(dryStart, flooded));
            runRestartPhase(
                    helper,
                    server,
                    storage,
                    levelId,
                    List.of(FloodedEnd.DROWNED_PACK),
                    List.of(FloodedEnd.FLOODED_PACK),
                    drowned,
                    List.of(dryStart, flooded, both));
            runRestartPhase(
                    helper,
                    server,
                    storage,
                    levelId,
                    List.of(),
                    List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK),
                    disabled,
                    List.of(dryStart, flooded, both, drowned));
        } catch (final IOException error) {
            throw new AssertionError("could not persist the restart test world", error);
        } finally {
            deleteTree(tempRoot);
        }
        helper.succeed();
    }

    private record ChunkCheck(String label, int x, int z, int surfaceY) {}

    private static void runRestartPhase(
            final GameTestHelper helper,
            final MinecraftServer server,
            final LevelStorageSource storage,
            final String levelId,
            final List<String> enabled,
            final List<String> disabled,
            final ChunkCheck fresh,
            final List<ChunkCheck> kept)
            throws IOException {
        final WorldDataConfiguration selection =
                EndPacks.config(EndPacks.repository(server), enabled, disabled);
        try (LevelStorageSource.LevelStorageAccess access = storage.createAccess(levelId)) {
            saveLevelConfig(server, access, selection);
        }

        try (LevelStorageSource.LevelStorageAccess access = storage.createAccess(levelId)) {
            final WorldDataConfiguration stored =
                    LevelStorageSource.readDataConfig(access.getUnfixedDataTagWithFallback());
            final EndPacks.LoadedEnd loaded =
                    EndPacks.load(server, EndPacks.repository(server), stored, false);
            final WorldGenSettings saved =
                    LevelStorageSource.readExistingSavedData(
                                    access, loaded.registries(), WorldGenSettings.TYPE)
                            .getOrThrow(
                                    error ->
                                            new AssertionError(
                                                    "saved world settings decode: " + error));
            final RegistryAccess registryAccess = loaded.registries();
            final Registry<LevelStem> datapackDimensions =
                    registryAccess.lookupOrThrow(Registries.LEVEL_STEM);
            final WorldDimensions.Complete baked = saved.dimensions().bake(datapackDimensions);
            final LevelStem savedEnd =
                    baked.dimensions()
                            .getOptional(LevelStem.END)
                            .orElseThrow(
                                    () ->
                                            new AssertionError(
                                                    "the saved world has no End dimension"));
            final NoiseBasedChunkGenerator liveEnd =
                    (NoiseBasedChunkGenerator)
                            server.getLevel(Level.END).getChunkSource().getGenerator();
            final NoiseBasedChunkGenerator generator =
                    new NoiseBasedChunkGenerator(
                            liveEnd.getBiomeSource(),
                            ((NoiseBasedChunkGenerator) savedEnd.generator()).generatorSettings());
            final LevelStem endStem = new LevelStem(savedEnd.type(), generator);
            final ServerLevelData levelData =
                    new DerivedLevelData(
                            server.getWorldData(),
                            (ServerLevelData) server.overworld().getLevelData());
            final long seed = server.getWorldGenSettings().options().seed();
            final ServerLevel level =
                    new ServerLevel(
                            server,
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
                            ocean.waterSurfaceY(), fresh.surfaceY(), fresh.label() + " End sea");
                }
                helper.assertTrue(
                        loaded.endCity() instanceof EndCityAtSea == !expectedDry,
                        fresh.label() + " End city structure");
                checkChunk(helper, level, fresh.label() + " phase", fresh);
                for (final ChunkCheck old : kept) {
                    checkChunk(helper, level, fresh.label() + " phase", old);
                }
            } finally {
                level.close();
            }
        }
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertLegacyDrownedPackMigrates(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final ServerLevel end = server.getLevel(Level.END);
        final PackRepository packs = EndPacks.repository(server);
        final String legacy = EndPacks.legacyDrownedId(packs);
        final String current = EndPacks.pick(packs, FloodedEnd.DROWNED_PACK).getId();
        final var config =
                new WorldDataConfiguration(
                        new DataPackConfig(List.of("vanilla", legacy), List.of()),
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
        final String flooded = EndPacks.pick(packs, FloodedEnd.FLOODED_PACK).getId();
        final String drowned = EndPacks.pick(packs, FloodedEnd.DROWNED_PACK).getId();
        packs.setSelected(List.of("vanilla"));
        helper.assertTrue(packs.addPack(flooded), "the flooded pack is added");
        helper.assertTrue(packs.addPack(drowned), "the drowned pack is added after it");
        helper.assertValueEqual(
                lastSelected(packs), drowned, "adding drowned after flooded keeps drowned last");
        packs.setSelected(List.of("vanilla"));
        helper.assertTrue(packs.addPack(drowned), "the drowned pack is added first");
        helper.assertTrue(packs.addPack(flooded), "the flooded pack is added after it");
        helper.assertValueEqual(
                lastSelected(packs),
                drowned,
                "adding flooded after drowned still keeps drowned last");
        helper.assertValueEqual(
                EndPackOrder.drownedAfterFloodedIds(List.of(flooded, drowned)).getLast(),
                drowned,
                "the resource reload order puts drowned last from flooded first");
        helper.assertValueEqual(
                EndPackOrder.drownedAfterFloodedIds(List.of(drowned, flooded)).getLast(),
                drowned,
                "the resource reload order puts drowned last from drowned first");
        helper.succeed();
    }

    private static String lastSelected(final PackRepository packs) {
        String last = "";
        for (final Pack pack : packs.getSelectedPacks()) {
            last = pack.getId();
        }
        return last;
    }

    @SuppressWarnings("deprecation") // deprecated-api: PrimaryLevelData.parse needs this field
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
