package io.github.brainage04.floodedend;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.brainage04.floodedend.gametest.ServerGameTest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;
import net.minecraft.world.level.levelgen.structure.structures.EndCityStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public final class FloodedEndBehaviorAssertions {
    /** The seed of the world {@code docs/THE_END_UNDER_WATER.md} was measured in. */
    static final long DOCUMENTED_SEED = 1234567890L;

    private FloodedEndBehaviorAssertions() {}

    /**
     * The flooded sea level must leave the main island dry. Measures the generated ground (the top
     * non-fluid block) within 40 blocks of the exit portal for this test world's seed and for the
     * seed {@code THE_END_UNDER_WATER.md} was measured with, straight from the End's noise, and
     * logs the numbers the documentation quotes.
     */
    @ServerGameTest
    public static void assertMainIslandStaysAboveTheWater(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        helper.assertTrue(end != null, "the End is loaded");
        final var generator = EndPacks.generator(end, EndPacks.flooded(end));
        final EndOcean ocean = EndOcean.of(generator);
        helper.assertTrue(ocean.flooded(), "the End generates its ocean");
        for (long seed : new long[] {end.getSeed(), DOCUMENTED_SEED}) {
            final RandomState randomState =
                    RandomState.create(
                            end.registryAccess().lookupOrThrow(Registries.NOISE),
                            seed,
                            generator.generatorSettings().value());
            final List<Integer> ground = new ArrayList<>();
            for (int x = -40; x <= 40; x++) {
                for (int z = -40; z <= 40; z++) {
                    if (x * x + z * z <= 40 * 40) {
                        ground.add(groundY(generator, end, randomState, x, z));
                    }
                }
            }
            ground.sort(null);
            final int min = ground.getFirst();
            final int median = ground.get(ground.size() / 2);
            final int max = ground.getLast();
            final int portal = groundY(generator, end, randomState, 0, 0);
            FloodedEnd.LOGGER.info(
                    "FloodedEnd main island ground within 40 blocks of the exit portal, seed {}:"
                            + " min {}, median {}, max {}; ground at the portal {}; water surface {}",
                    seed,
                    min,
                    median,
                    max,
                    portal,
                    ocean.waterSurfaceY());
            helper.assertTrue(
                    min > ocean.waterSurfaceY(),
                    "the main island stays above the water surface for seed "
                            + seed
                            + " (lowest ground y="
                            + min
                            + ")");
        }
        helper.succeed();
    }

    private static int groundY(
            final NoiseBasedChunkGenerator generator,
            final ServerLevel end,
            final RandomState randomState,
            final int x,
            final int z) {
        // A heightmap height is the first y above the column's top block.
        return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, end, randomState) - 1;
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertShipsMoorAtBothWaterlines(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final var generator = EndPacks.generator(end, EndPacks.flooded(end));
        final EndOcean flooded = EndOcean.of(generator);
        final EndOcean drowned = EndOcean.of(EndPacks.generator(end, EndPacks.drowned(end)));
        final RandomState randomState = end.getChunkSource().randomState();
        final Structure.GenerationContext context =
                new Structure.GenerationContext(
                        end.registryAccess(),
                        generator,
                        generator.getBiomeSource(),
                        randomState.createClimateSampler(
                                SamplerContext.builder().enableCaches().build()),
                        randomState,
                        end.getStructureTemplateManager(),
                        end.getSeed(),
                        new ChunkPos(32, 32),
                        end,
                        biome -> true);
        for (Rotation rotation : Rotation.values()) {
            for (final EndOcean ocean : List.of(flooded, drowned)) {
                final var ship =
                        new EndCityPieces.EndCityPiece(
                                end.getStructureTemplateManager(),
                                "ship",
                                new BlockPos(512, 120, 512),
                                rotation,
                                true);
                final var tower =
                        new EndCityPieces.EndCityPiece(
                                end.getStructureTemplateManager(),
                                "base_floor",
                                new BlockPos(512, 64, 512),
                                rotation,
                                true);
                final BlockPos towerPosition = tower.templatePosition();
                EndShipMooring.moor(context, List.of(ship, tower), ocean);
                helper.assertValueEqual(
                        ship.getBoundingBox().minY(),
                        ocean.seaLevel() - 4,
                        "ship keel follows the waterline");
                helper.assertValueEqual(
                        tower.templatePosition(),
                        towerPosition,
                        "mooring does not move city towers");
            }
        }
        final var outside =
                new EndCityPieces.EndCityPiece(
                        end.getStructureTemplateManager(),
                        "ship",
                        new BlockPos(1024, 120, 1024),
                        Rotation.NONE,
                        true);
        final BlockPos position = outside.templatePosition();
        EndShipMooring.moor(context, List.<StructurePiece>of(outside), flooded);
        helper.assertValueEqual(
                outside.templatePosition(),
                position,
                "a ship with no placeable mooring stays at its original position");
        final var aboveBuildHeight =
                new EndCityPieces.EndCityPiece(
                        end.getStructureTemplateManager(),
                        "ship",
                        new BlockPos(512, 120, 512),
                        Rotation.NONE,
                        true);
        final BlockPos skyPosition = aboveBuildHeight.templatePosition();
        EndShipMooring.moor(
                context,
                List.<StructurePiece>of(aboveBuildHeight),
                EndOcean.of(
                        EndPacks.generator(
                                end, EndPacks.withSeaLevel(EndPacks.flooded(end), 250))));
        helper.assertValueEqual(
                aboveBuildHeight.templatePosition(),
                skyPosition,
                "a ship whose moored hull would reach above the build height stays where it is");
        final var coast =
                new Structure.GenerationContext(
                        end.registryAccess(),
                        generator,
                        generator.getBiomeSource(),
                        randomState.createClimateSampler(
                                SamplerContext.builder().enableCaches().build()),
                        randomState,
                        end.getStructureTemplateManager(),
                        end.getSeed(),
                        new ChunkPos(0, 0),
                        end,
                        biome -> true);
        int moored = 0;
        for (Rotation rotation : Rotation.values()) {
            for (int x : new int[] {64, 96}) {
                final var ship =
                        new EndCityPieces.EndCityPiece(
                                end.getStructureTemplateManager(),
                                "ship",
                                new BlockPos(x, 120, 0),
                                rotation,
                                true);
                EndShipMooring.moor(coast, List.of(ship), flooded);
                final var hull = ship.getBoundingBox();
                if (hull.minY() != 54) {
                    continue;
                }
                moored++;
                for (int hullX = hull.minX(); hullX <= hull.maxX(); hullX++) {
                    for (int hullZ = hull.minZ(); hullZ <= hull.maxZ(); hullZ++) {
                        final int ground =
                                generator.getFirstOccupiedHeight(
                                        hullX,
                                        hullZ,
                                        net.minecraft.world.level.levelgen.Heightmap.Types
                                                .OCEAN_FLOOR_WG,
                                        end,
                                        end.getChunkSource().randomState());
                        helper.assertTrue(
                                ground <= 52,
                                "every hull column clears the real seabed, including between old"
                                        + " grid samples");
                    }
                }
            }
        }
        helper.assertTrue(moored > 0, "the shoreline samples include a moored ship");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertCityGenerationPreservesDryVanilla(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final var city =
                (EndCityAtSea)
                        end.registryAccess()
                                .lookupOrThrow(Registries.STRUCTURE)
                                .getOrThrow(
                                        ResourceKey.create(
                                                Registries.STRUCTURE,
                                                Identifier.withDefaultNamespace("end_city")))
                                .value();
        final var vanilla =
                new EndCityStructure(
                        new Structure.StructureSettings(
                                city.biomes(),
                                city.spawnOverrides(),
                                city.step(),
                                city.terrainAdaptation()));
        final var flooded = (NoiseBasedChunkGenerator) end.getChunkSource().getGenerator();
        final var dry = EndPacks.generator(end, drySettings(end));
        int ships = 0;
        for (int seed = 0; seed < 16; seed++) {
            final var expected =
                    vanilla.findGenerationPoint(cityContext(end, dry, seed))
                            .orElseThrow()
                            .getPiecesBuilder()
                            .build()
                            .pieces();
            final var actual =
                    city.findGenerationPoint(cityContext(end, dry, seed))
                            .orElseThrow()
                            .getPiecesBuilder()
                            .build()
                            .pieces();
            helper.assertValueEqual(
                    actual.size(), expected.size(), "dry End has vanilla's piece count");
            for (int i = 0; i < expected.size(); i++) {
                helper.assertValueEqual(
                        actual.get(i).getBoundingBox().toString(),
                        expected.get(i).getBoundingBox().toString(),
                        "dry End keeps every vanilla piece in place");
            }
            final var wet =
                    city.findGenerationPoint(cityContext(end, flooded, seed))
                            .orElseThrow()
                            .getPiecesBuilder()
                            .build()
                            .pieces();
            helper.assertValueEqual(
                    wet.size(), expected.size(), "flooding preserves the city's pieces");
            for (int i = 0; i < wet.size(); i++) {
                final var piece =
                        (net.minecraft.world.level.levelgen.structure.TemplateStructurePiece)
                                wet.get(i);
                if (piece.template()
                        == end.getStructureTemplateManager()
                                .getOrCreate(Identifier.withDefaultNamespace("end_city/ship"))) {
                    ships++;
                } else {
                    helper.assertValueEqual(
                            piece.getBoundingBox().toString(),
                            expected.get(i).getBoundingBox().toString(),
                            "flooding does not move city buildings");
                }
            }
        }
        helper.assertTrue(ships > 0, "the deterministic city samples include ships");
        helper.succeed();
    }

    /**
     * Vanilla's small End island writes every block of its blob without asking ({@code
     * EndIslandFeature.java:27}), so one that grows across a chunk border after that neighbour
     * placed its structures replaces parts of a moored ship's hull with end stone. FloodedEnd keeps
     * the island out of every structure piece around its chunk. This test puts vanilla's own ship
     * template in the End, registers it as a structure start of that chunk the way a generated
     * city's ship is, grows vanilla's island feature over it and compares every block of the hull's
     * box with the state it had before the island.
     */
    @ServerGameTest(maxTicks = 100)
    public static void assertSmallEndIslandsKeepOutOfShips(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        assertIslandAgainstShip(
                helper,
                end,
                end.getChunkSource().getGenerator(),
                true,
                150,
                false,
                0,
                false,
                false);
        assertIslandAgainstShip(
                helper,
                end,
                end.getServer().overworld().getChunkSource().getGenerator(),
                true,
                150,
                false,
                0,
                false,
                false);
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertDryEndIslandsGrowThroughStructures(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        assertIslandAgainstShip(
                helper,
                end,
                EndPacks.generator(end, EndPacks.dry(end)),
                false,
                80,
                false,
                0,
                false,
                false);
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 600)
    public static void assertDryEndKeepsOutSavedMooredShipsAcrossReload(
            final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final ChunkGenerator dry = EndPacks.generator(end, EndPacks.dry(end));
        assertIslandAgainstShip(helper, end, dry, true, 54, true, 0, false, false);
        assertIslandAgainstShip(helper, end, dry, true, 68, false, 0, false, false);
        // A custom sea level 64 puts an older unmarked ship's keel at y=60, in water.
        assertIslandAgainstShip(helper, end, dry, true, 60, false, 0, true, false);
        // An unmarked ship at y=80 is only legacy if flood water remains at its keel.
        assertIslandAgainstShip(helper, end, dry, true, 80, false, 0, true, true);
        assertIslandAgainstShip(helper, end, dry, false, 80, false, 0, true, false);
        assertIslandAgainstShip(helper, end, dry, true, 0, false, 80, true, false);
        helper.succeed();
    }

    private static void assertIslandAgainstShip(
            final GameTestHelper helper,
            final ServerLevel end,
            final ChunkGenerator generator,
            final boolean keptOut,
            final int shipY,
            final boolean reloadAfterStart,
            final int moorSeaLevel,
            final boolean serializeStart,
            final boolean keelWater) {
        final RegistryAccess access = end.registryAccess();
        final Structure city = cityStructure(access);
        final Feature island = islandFeature(access);
        final StructureTemplateManager templates = end.getStructureTemplateManager();
        final StructureTemplate ship =
                templates.getOrCreate(Identifier.withDefaultNamespace("end_city/ship"));
        final StructurePlaceSettings settings =
                new StructurePlaceSettings().setIgnoreEntities(true);
        var piece =
                new EndCityPieces.EndCityPiece(
                        templates,
                        "ship",
                        new BlockPos(20000, moorSeaLevel > 0 ? 150 : shipY, 20000),
                        Rotation.NONE,
                        true);
        if (moorSeaLevel > 0) {
            final ChunkPos moorChunk =
                    new ChunkPos(
                            SectionPos.blockToSectionCoord(20000),
                            SectionPos.blockToSectionCoord(20000));
            EndShipMooring.moor(
                    cityContext(end, generator, 1, moorChunk),
                    List.of(piece),
                    new EndOcean(moorSeaLevel, Blocks.WATER.defaultBlockState()));
            helper.assertValueEqual(
                    piece.getBoundingBox().minY(),
                    moorSeaLevel - 4,
                    "production mooring uses the custom waterline");
        }
        final ChunkPos chunkPos =
                new ChunkPos(
                        SectionPos.blockToSectionCoord(20000),
                        SectionPos.blockToSectionCoord(20000));
        if (serializeStart) {
            final StructurePieceSerializationContext serialization =
                    StructurePieceSerializationContext.fromLevel(end);
            final CompoundTag saved =
                    new StructureStart(city, chunkPos, 0, new PiecesContainer(List.of(piece)))
                            .createTag(serialization, chunkPos);
            final StructureStart loaded =
                    StructureStart.loadStaticStart(serialization, saved, end.getSeed());
            helper.assertTrue(
                    loaded != null && loaded.isValid(), "the saved moored ship start loads");
            piece = (EndCityPieces.EndCityPiece) loaded.getPieces().getFirst();
        }
        final BlockPos position = piece.templatePosition();
        final ChunkAccess chunk = end.getChunk(chunkPos.x(), chunkPos.z());
        final Map<Structure, StructureStart> previousStarts = new HashMap<>(chunk.getAllStarts());
        final BoundingBox hull = piece.getBoundingBox();
        // At the hull's edge, so part of the island lands outside the ship and part inside it.
        final BlockPos islandOrigin =
                new BlockPos(hull.minX() + 2, hull.minY() + 4, hull.getCenter().getZ());
        final BlockPos waterPos =
                keelWater
                        ? new BlockPos(
                                chunkPos.getMinBlockX(), hull.minY(), chunkPos.getMinBlockZ())
                        : null;
        try {
            ship.placeInWorld(end, position, position, settings, RandomSource.create(1), 2);
            if (waterPos != null) {
                end.setBlock(waterPos, Blocks.WATER.defaultBlockState(), 2);
            }
            chunk.setStartForStructure(
                    city,
                    new StructureStart(city, chunkPos, 0, new PiecesContainer(List.of(piece))));
            if (waterPos != null) {
                EndIslandStructures.recordLegacyFloodWater(chunk);
            }
            if (reloadAfterStart) {
                end.getServer()
                        .reloadResources(
                                List.copyOf(end.getServer().getPackRepository().getSelectedIds()))
                        .join();
            }
            final List<BlockState> hullBefore = hullStates(end, hull);
            int hullBlocks = 0;
            for (BlockState state : hullBefore) {
                if (!state.isAir()) {
                    hullBlocks++;
                }
            }
            helper.assertTrue(
                    hullBlocks > 500, "the ship template is in the world before the island runs");
            final int endStoneBefore = endStoneOutside(end, islandOrigin, hull);

            island.place(end, generator, RandomSource.create(2), islandOrigin);

            final List<BlockState> hullAfter = hullStates(end, hull);
            final List<String> changed = new ArrayList<>();
            for (int i = 0; i < hullBefore.size(); i++) {
                if (!hullBefore.get(i).equals(hullAfter.get(i))) {
                    changed.add(hullBefore.get(i) + " became " + hullAfter.get(i));
                }
            }
            if (keptOut) {
                helper.assertTrue(
                        changed.isEmpty(),
                        "the island places no block inside the ship, but "
                                + changed.size()
                                + " did change: "
                                + changed.stream().limit(5).toList());
            } else {
                helper.assertTrue(
                        !changed.isEmpty(),
                        "a dry End's small island grows through the ship as in vanilla");
            }
            helper.assertTrue(
                    endStoneOutside(end, islandOrigin, hull) > endStoneBefore,
                    "the island still places its end stone outside the ship");
        } finally {
            clear(end, hull.inflatedBy(14));
            if (waterPos != null) {
                end.setBlock(waterPos, Blocks.AIR.defaultBlockState(), 2);
                EndIslandStructures.recordLegacyFloodWater(chunk);
            }
            chunk.setAllStarts(previousStarts);
        }
    }

    /**
     * An island writes one chunk past its own chunk, and a chunk holds a reference to every
     * structure start whose box reaches into it ({@code ChunkGenerator.java:633-650}). A ship
     * moored at the far end of its reach stands in the chunk the island writes into while its
     * city's start is one chunk farther from the island than the scan reaches ({@link
     * EndShipMooring}), so the island must leave that chunk to the structures it holds.
     */
    @ServerGameTest(maxTicks = 100)
    public static void assertIslandKeepsOutOfChunkWhoseStartIsBeyondTheScan(
            final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        assertIslandBeyondScan(helper, end.getChunkSource().getGenerator(), true);
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertDryEndIslandGrowsThroughChunkWhoseStartIsBeyondTheScan(
            final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        assertIslandBeyondScan(helper, EndPacks.generator(end, EndPacks.dry(end)), false);
        helper.succeed();
    }

    private static void assertIslandBeyondScan(
            final GameTestHelper helper, final ChunkGenerator generator, final boolean keptOut) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final RegistryAccess access = end.registryAccess();
        final Structure city = cityStructure(access);
        final Feature island = islandFeature(access);
        final StructureTemplateManager templates = end.getStructureTemplateManager();
        final StructureTemplate ship =
                templates.getOrCreate(Identifier.withDefaultNamespace("end_city/ship"));
        final StructurePlaceSettings settings =
                new StructurePlaceSettings().setIgnoreEntities(true);
        // The chunk one east of the island's own; the island's origin sits on its west border.
        final ChunkPos written = new ChunkPos(1270, 1270);
        final BlockPos position = new BlockPos(written.getMinBlockX(), 150, written.getMinBlockZ());
        final ChunkAccess writtenChunk = end.getChunk(written.x(), written.z());
        final Map<Structure, StructureStart> previousWrittenStarts =
                new HashMap<>(writtenChunk.getAllStarts());
        final var piece =
                new EndCityPieces.EndCityPiece(templates, "ship", position, Rotation.NONE, true);
        final BoundingBox hull = piece.getBoundingBox();
        // A mooring shift of the whole structure distance puts the start nine chunks from the
        // island's own chunk, one past the reach of every scan.
        final ChunkPos startPos =
                new ChunkPos(written.x() + ChunkStatus.MAX_STRUCTURE_DISTANCE, written.z());
        final ChunkAccess startChunk = end.getChunk(startPos.x(), startPos.z());
        final Map<Structure, StructureStart> previousStartChunkStarts =
                new HashMap<>(startChunk.getAllStarts());
        final BlockPos islandOrigin =
                new BlockPos(
                        written.getMinBlockX() - 1, hull.minY() + 4, written.getMinBlockZ() + 8);
        try {
            ship.placeInWorld(end, position, position, settings, RandomSource.create(1), 2);
            startChunk.setStartForStructure(
                    city,
                    new StructureStart(city, startPos, 0, new PiecesContainer(List.of(piece))));
            EndIslandRegionAssertions.createReferences(
                    end,
                    end.getChunkSource().getGenerator(),
                    written,
                    writtenChunk,
                    startPos,
                    startChunk);
            final List<BlockState> hullBefore = hullStates(end, hull);
            int hullBlocks = 0;
            for (BlockState state : hullBefore) {
                if (!state.isAir()) {
                    hullBlocks++;
                }
            }
            helper.assertTrue(
                    hullBlocks > 500, "the ship template is in the world before the island runs");
            final int endStoneBefore = endStoneOutside(end, islandOrigin, hull);

            island.place(end, generator, RandomSource.create(2), islandOrigin);

            final List<BlockState> hullAfter = hullStates(end, hull);
            final List<String> changed = new ArrayList<>();
            for (int i = 0; i < hullBefore.size(); i++) {
                if (!hullBefore.get(i).equals(hullAfter.get(i))) {
                    changed.add(hullBefore.get(i) + " became " + hullAfter.get(i));
                }
            }
            if (keptOut) {
                helper.assertTrue(
                        changed.isEmpty(),
                        "the island leaves the chunk that holds a start beyond the scan alone, but "
                                + changed.size()
                                + " blocks of the ship changed: "
                                + changed.stream().limit(5).toList());
            } else {
                helper.assertTrue(
                        !changed.isEmpty(),
                        "a dry End island grows through a vanilla structure start beyond the scan "
                                + "as in vanilla");
            }
            helper.assertTrue(
                    endStoneOutside(end, islandOrigin, hull) > endStoneBefore,
                    "the island still places its end stone outside the ship");
        } finally {
            clear(end, hull.inflatedBy(14));
            writtenChunk.setAllStarts(previousWrittenStarts);
            startChunk.setAllStarts(previousStartChunkStarts);
        }
    }

    private static Structure cityStructure(final RegistryAccess access) {
        return access.lookupOrThrow(Registries.STRUCTURE)
                .getOrThrow(
                        ResourceKey.create(
                                Registries.STRUCTURE, Identifier.withDefaultNamespace("end_city")))
                .value();
    }

    private static Feature islandFeature(final RegistryAccess access) {
        return access.lookupOrThrow(Registries.FEATURE)
                .getOrThrow(
                        ResourceKey.create(
                                Registries.FEATURE, Identifier.withDefaultNamespace("end_island")))
                .value();
    }

    private static List<BlockState> hullStates(final ServerLevel level, final BoundingBox box) {
        final List<BlockState> states = new ArrayList<>();
        final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    states.add(level.getBlockState(cursor.set(x, y, z)));
                }
            }
        }
        return states;
    }

    /**
     * End stone in the island's blob outside the ship, so the test fails if the island stops
     * placing blocks at all instead of only inside the ship.
     */
    private static int endStoneOutside(
            final ServerLevel level, final BlockPos islandOrigin, final BoundingBox hull) {
        int endStone = 0;
        final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = islandOrigin.getY() - 12; y <= islandOrigin.getY(); y++) {
            for (int z = islandOrigin.getZ() - 8; z <= islandOrigin.getZ() + 8; z++) {
                for (int x = islandOrigin.getX() - 8; x <= islandOrigin.getX() + 8; x++) {
                    final BlockPos pos = cursor.set(x, y, z);
                    if (!hull.isInside(pos) && level.getBlockState(pos).is(Blocks.END_STONE)) {
                        endStone++;
                    }
                }
            }
        }
        return endStone;
    }

    private static void clear(final ServerLevel level, final BoundingBox box) {
        final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    level.setBlock(cursor.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    private static Structure.GenerationContext cityContext(
            final ServerLevel end, final ChunkGenerator generator, final long seed) {
        return cityContext(end, generator, seed, new ChunkPos(0, 0));
    }

    private static Structure.GenerationContext cityContext(
            final ServerLevel end,
            final ChunkGenerator generator,
            final long seed,
            final ChunkPos chunkPos) {
        final RandomState randomState = end.getChunkSource().randomState();
        return new Structure.GenerationContext(
                end.registryAccess(),
                generator,
                generator.getBiomeSource(),
                randomState.createClimateSampler(SamplerContext.builder().enableCaches().build()),
                randomState,
                end.getStructureTemplateManager(),
                seed,
                chunkPos,
                end,
                biome -> true);
    }

    /** The End's settings with vanilla's sea: none. */
    private static NoiseGeneratorSettings drySettings(final ServerLevel end) {
        final var settings =
                ((NoiseBasedChunkGenerator) end.getChunkSource().getGenerator())
                        .generatorSettings()
                        .value();
        // The record's disableMobGeneration accessor is deprecated with no replacement
        // (NoiseGeneratorSettings.java:32 in 26.3), so the dry copy goes through the codec, which
        // still carries that field.
        final RegistryOps<JsonElement> ops =
                RegistryOps.create(JsonOps.INSTANCE, end.registryAccess());
        final JsonObject dryJson =
                NoiseGeneratorSettings.DIRECT_CODEC
                        .encodeStart(ops, settings)
                        .getOrThrow(error -> new AssertionError("encode End settings: " + error))
                        .getAsJsonObject();
        dryJson.add(
                "default_fluid",
                BlockState.CODEC
                        .encodeStart(ops, Blocks.AIR.defaultBlockState())
                        .getOrThrow(error -> new AssertionError("encode air: " + error)));
        dryJson.addProperty("sea_level", 0);
        return NoiseGeneratorSettings.DIRECT_CODEC
                .parse(ops, dryJson)
                .getOrThrow(error -> new AssertionError("decode dry settings: " + error));
    }
}
