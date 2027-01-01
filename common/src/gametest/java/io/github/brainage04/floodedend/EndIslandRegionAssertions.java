package io.github.brainage04.floodedend;

import io.github.brainage04.floodedend.gametest.ServerGameTest;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public final class EndIslandRegionAssertions {
    private EndIslandRegionAssertions() {}

    /**
     * Vanilla's in_square placement keeps an island's origin in the decorated chunk, but a datapack
     * that offsets it into the neighbouring chunk moves the structure scan past the chunks the
     * generation region serves, and the region throws for those instead of returning null.
     */
    @ServerGameTest(maxTicks = 100)
    public static void offsetIslandSkipsChunksTheRegionCannotServe(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Holder<Biome> biome =
                level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.THE_END);
        final ChunkPos center = new ChunkPos(0, 0);
        final ChunkAccess centerChunk = new EmptyLevelChunk(level, center, biome);
        final ChunkStep step = ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES);
        final StaticCache2D<GenerationChunkHolder> cache =
                StaticCache2D.create(
                        center.x(),
                        center.z(),
                        ChunkStatus.MAX_STRUCTURE_DISTANCE,
                        (x, z) ->
                                new FixtureHolder(
                                        new ChunkPos(x, z),
                                        new EmptyLevelChunk(level, new ChunkPos(x, z), biome)));
        final WorldGenRegion region = new WorldGenRegion(level, cache, step, centerChunk);

        // The origin of an island placed one chunk east of the decorated one.
        final BlockPos origin = new BlockPos(center.getMinBlockX() + 24, level.getMinY() + 64, 8);
        final EndIslandStructures.KeepOut keepOut;
        try {
            keepOut = EndIslandStructures.keepOut(region, origin);
        } catch (RuntimeException | Error failure) {
            throw new AssertionError(
                    "An island origin one chunk off the region's centre must not ask the region"
                            + " for a chunk it cannot serve",
                    failure);
        }

        helper.assertTrue(
                keepOut.boxes().isEmpty(),
                "The fixture's chunks hold no structure starts, so the scan must find none");
        helper.assertTrue(
                keepOut.beyondTheScan().isEmpty(),
                "The fixture's chunks hold no structure references, so none is left out");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 200)
    public static void dryRegionKeepsOutSavedMooredShipBeyondScan(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final RegistryAccess access = end.registryAccess();
        final Structure city =
                access.lookupOrThrow(Registries.STRUCTURE)
                        .getOrThrow(
                                ResourceKey.create(
                                        Registries.STRUCTURE,
                                        Identifier.withDefaultNamespace("end_city")))
                        .value();
        final Feature island =
                access.lookupOrThrow(Registries.FEATURE)
                        .getOrThrow(
                                ResourceKey.create(
                                        Registries.FEATURE,
                                        Identifier.withDefaultNamespace("end_island")))
                        .value();
        final Holder<Biome> biome =
                access.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.THE_END);
        final ChunkStep step = ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES);
        final ChunkPos islandPos = new ChunkPos(30000, 1270);
        final ChunkPos writtenPos = new ChunkPos(islandPos.x() + 1, islandPos.z());
        final ChunkPos startPos =
                new ChunkPos(writtenPos.x() + ChunkStatus.MAX_STRUCTURE_DISTANCE, writtenPos.z());
        final ChunkAccess islandChunk = end.getChunk(islandPos.x(), islandPos.z());
        final ChunkAccess writtenChunk = end.getChunk(writtenPos.x(), writtenPos.z());
        final ChunkAccess startChunk = end.getChunk(startPos.x(), startPos.z());
        final Map<Structure, StructureStart> oldIslandStarts =
                new HashMap<>(islandChunk.getAllStarts());
        final Map<Structure, LongSet> oldIslandReferences = copyReferences(islandChunk);
        final Map<Structure, StructureStart> oldWrittenStarts =
                new HashMap<>(writtenChunk.getAllStarts());
        final Map<Structure, LongSet> oldWrittenReferences = copyReferences(writtenChunk);
        final Map<Structure, StructureStart> oldStartStarts =
                new HashMap<>(startChunk.getAllStarts());
        final Map<Structure, LongSet> oldStartReferences = copyReferences(startChunk);
        islandChunk.setAllStarts(Map.of());
        islandChunk.setAllReferences(Map.of());
        writtenChunk.setAllStarts(Map.of());
        writtenChunk.setAllReferences(Map.of());
        final BlockPos position =
                new BlockPos(writtenPos.getMinBlockX(), 54, writtenPos.getMinBlockZ());
        final EndCityPieces.EndCityPiece piece =
                new EndCityPieces.EndCityPiece(
                        end.getStructureTemplateManager(), "ship", position, Rotation.NONE, true);
        final BoundingBox hull = piece.getBoundingBox();
        final StructureTemplate ship =
                end.getStructureTemplateManager()
                        .getOrCreate(Identifier.withDefaultNamespace("end_city/ship"));
        final StructurePlaceSettings settings =
                new StructurePlaceSettings().setIgnoreEntities(true);
        final ChunkGenerator dry = EndPacks.generator(end, EndPacks.dry(end));
        final BlockPos islandOrigin =
                new BlockPos(
                        writtenPos.getMinBlockX() - 1,
                        hull.minY() + 4,
                        writtenPos.getMinBlockZ() + 8);
        try {
            ship.placeInWorld(
                    end,
                    piece.templatePosition(),
                    piece.templatePosition(),
                    settings,
                    RandomSource.create(1),
                    2);
            startChunk.setStartForStructure(
                    city,
                    new StructureStart(city, startPos, 0, new PiecesContainer(List.of(piece))));
            createReferences(
                    end,
                    end.getChunkSource().getGenerator(),
                    writtenPos,
                    writtenChunk,
                    startPos,
                    startChunk);
            final CompoundTag saved = SerializableChunkData.copyOf(end, writtenChunk).write();
            helper.assertTrue(
                    saved.getCompoundOrEmpty("structures")
                            .getLongArray("FloodedEndMooredReferences")
                            .map(references -> references.length > 0)
                            .orElse(false),
                    "the saved chunk records its moored reference");
            final ChunkAccess protoRestored = reloadedChunk(end, writtenPos, saved.copy());
            removeWater((LevelChunk) protoRestored, end);
            final ChunkAccess fullRestored = fullChunk(end, writtenPos, saved.copy());
            removeWater((LevelChunk) fullRestored, end);
            final CompoundTag legacyTag = saved.copy();
            legacyTag
                    .getCompound("structures")
                    .ifPresent(structures -> structures.remove("FloodedEndMooredReferences"));
            final ChunkAccess legacy = fullChunk(end, writtenPos, legacyTag);
            final ChunkAccess vanillaDry = fullChunk(end, writtenPos, legacyTag.copy());
            removeWater((LevelChunk) vanillaDry, end);
            helper.assertTrue(!containsWater(vanillaDry), "the vanilla fixture has no water");
            final CompoundTag preTerrainTag = legacyTag.copy();
            preTerrainTag.putString("Status", ChunkStatus.STRUCTURE_REFERENCES.getName());
            final ChunkAccess preTerrain = fullChunk(end, writtenPos, preTerrainTag);
            removeWater(preTerrain, end);
            final List<BlockState> legacyHull = hullStates(preTerrain, hull);
            final ChunkAccess resumed = fullChunk(end, writtenPos, preTerrainTag.copy());
            removeWater(resumed, end);
            final ChunkStep terrainStep =
                    ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.TERRAIN);
            final StaticCache2D<GenerationChunkHolder> terrainChunks =
                    cache(end, biome, writtenPos, resumed, startPos, startChunk);
            final WorldGenContext terrainContext =
                    new WorldGenContext(
                            end,
                            dry,
                            end.getStructureTemplateManager(),
                            end.getChunkSource().getLightEngine(),
                            Runnable::run,
                            pos -> {});
            ChunkStatusTasks.generateBiomes(
                            terrainContext,
                            ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.BIOMES),
                            terrainChunks,
                            resumed)
                    .join();
            ((ProtoChunk) resumed).setPersistedStatus(ChunkStatus.BIOMES);
            ChunkStatusTasks.buildTerrain(terrainContext, terrainStep, terrainChunks, resumed)
                    .join();
            final IMooredChunkReferences resumedMarks = (IMooredChunkReferences) resumed;
            helper.assertTrue(
                    resumedMarks.floodedend$referencesChecked()
                            && resumedMarks.floodedend$isMooredReference(startPos.pack()),
                    "resumed terrain resolves the legacy moored ship reference");
            final List<BlockPos> legacyPositions = hullPositions(preTerrain, hull);
            for (int index = 0; index < legacyPositions.size(); index++) {
                resumed.setBlockState(legacyPositions.get(index), legacyHull.get(index), 0);
            }
            writtenChunk.setAllStarts(Map.of());
            writtenChunk.setAllReferences(Map.of());
            startChunk.setStartForStructure(
                    city,
                    new StructureStart(
                            city,
                            startPos,
                            0,
                            new PiecesContainer(
                                    List.of(
                                            new EndCityPieces.EndCityPiece(
                                                    end.getStructureTemplateManager(),
                                                    "ship",
                                                    new BlockPos(
                                                            writtenPos.getMinBlockX(),
                                                            150,
                                                            writtenPos.getMinBlockZ()),
                                                    Rotation.NONE,
                                                    true)))));
            createReferences(
                    end,
                    end.getChunkSource().getGenerator(),
                    writtenPos,
                    writtenChunk,
                    startPos,
                    startChunk);
            final CompoundTag checkedEmptyTag =
                    SerializableChunkData.copyOf(end, writtenChunk).write();
            helper.assertTrue(
                    checkedEmptyTag
                            .getCompoundOrEmpty("structures")
                            .getLongArray("FloodedEndMooredReferences")
                            .map(references -> references.length == 0)
                            .orElse(false),
                    "the checked chunk records no moored reference");
            final ChunkAccess checkedEmpty = fullChunk(end, writtenPos, checkedEmptyTag);
            for (final ChunkAccess written :
                    List.of(
                            protoRestored,
                            fullRestored,
                            legacy,
                            resumed,
                            new ImposterProtoChunk((LevelChunk) fullRestored, true))) {
                final List<BlockState> hullBefore = hullStates(written, hull);
                int hullBlocks = 0;
                for (final BlockState state : hullBefore) {
                    if (!state.isAir()) {
                        hullBlocks++;
                    }
                }
                helper.assertTrue(
                        hullBlocks > 100,
                        "the moored hull survived chunk reload: hull blocks in chunk="
                                + hullBlocks);

                final WorldGenRegion islandRegion =
                        region(end, biome, islandPos, step, islandChunk, writtenPos, written);
                island.place(islandRegion, dry, RandomSource.create(2), islandOrigin);

                final List<BlockState> hullAfter = hullStates(written, hull);
                final List<String> changed = new ArrayList<>();
                for (int i = 0; i < hullBefore.size(); i++) {
                    if (!hullBefore.get(i).equals(hullAfter.get(i))) {
                        changed.add(hullBefore.get(i) + " became " + hullAfter.get(i));
                    }
                }
                helper.assertTrue(
                        changed.isEmpty(),
                        "the dry region leaves the saved moored hull alone across the ninth chunk, but "
                                + changed.size()
                                + " blocks changed: "
                                + changed.stream().limit(5).toList());
            }
            for (final ChunkAccess grows : List.of(checkedEmpty, vanillaDry)) {
                final List<BlockState> before = hullStates(grows, hull);
                int blocks = 0;
                for (final BlockState state : before) {
                    if (!state.isAir()) {
                        blocks++;
                    }
                }
                helper.assertTrue(
                        blocks > 100,
                        "the reloaded dry chunk holds hull blocks in chunk=" + blocks);
                final WorldGenRegion emptyRegion =
                        region(end, biome, islandPos, step, islandChunk, writtenPos, grows);
                island.place(emptyRegion, dry, RandomSource.create(2), islandOrigin);
                final List<BlockState> after = hullStates(grows, hull);
                int changes = 0;
                for (int i = 0; i < before.size(); i++) {
                    if (!before.get(i).equals(after.get(i))) {
                        changes++;
                    }
                }
                helper.assertTrue(
                        changes > 0,
                        "a dry chunk without a moored reference still lets a dry island grow through it: "
                                + (grows == checkedEmpty ? "checked-empty" : "vanilla-dry")
                                + " changed="
                                + changes);
            }
        } finally {
            clear(end, hull.inflatedBy(14));
            islandChunk.setAllStarts(oldIslandStarts);
            islandChunk.setAllReferences(oldIslandReferences);
            writtenChunk.setAllStarts(oldWrittenStarts);
            writtenChunk.setAllReferences(oldWrittenReferences);
            startChunk.setAllStarts(oldStartStarts);
            startChunk.setAllReferences(oldStartReferences);
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 200)
    public static void customEndCityRegistrationKeepsShipOutOfIsland(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final RegistryAccess access = end.registryAccess();
        final Structure city =
                access.lookupOrThrow(Registries.STRUCTURE)
                        .getOrThrow(
                                ResourceKey.create(
                                        Registries.STRUCTURE,
                                        Identifier.withDefaultNamespace("end_city")))
                        .value();
        final Structure customCity =
                new EndCityAtSea(
                        new Structure.StructureSettings(
                                city.biomes(),
                                city.spawnOverrides(),
                                city.step(),
                                city.terrainAdaptation()));
        final Feature island =
                access.lookupOrThrow(Registries.FEATURE)
                        .getOrThrow(
                                ResourceKey.create(
                                        Registries.FEATURE,
                                        Identifier.withDefaultNamespace("end_island")))
                        .value();
        final Holder<Biome> biome =
                access.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.THE_END);
        final ChunkStep step = ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES);
        final ChunkPos islandPos = new ChunkPos(33000, 1270);
        final ChunkPos writtenPos = new ChunkPos(islandPos.x() + 1, islandPos.z());
        final ChunkPos startPos =
                new ChunkPos(writtenPos.x() + ChunkStatus.MAX_STRUCTURE_DISTANCE, writtenPos.z());
        final ChunkAccess islandChunk = end.getChunk(islandPos.x(), islandPos.z());
        final ChunkAccess writtenChunk = end.getChunk(writtenPos.x(), writtenPos.z());
        final ChunkAccess startChunk = end.getChunk(startPos.x(), startPos.z());
        final Map<Structure, StructureStart> oldIslandStarts =
                new HashMap<>(islandChunk.getAllStarts());
        final Map<Structure, LongSet> oldIslandReferences = copyReferences(islandChunk);
        final Map<Structure, StructureStart> oldWrittenStarts =
                new HashMap<>(writtenChunk.getAllStarts());
        final Map<Structure, LongSet> oldWrittenReferences = copyReferences(writtenChunk);
        final Map<Structure, StructureStart> oldStartStarts =
                new HashMap<>(startChunk.getAllStarts());
        final Map<Structure, LongSet> oldStartReferences = copyReferences(startChunk);
        islandChunk.setAllStarts(Map.of());
        islandChunk.setAllReferences(Map.of());
        writtenChunk.setAllStarts(Map.of());
        writtenChunk.setAllReferences(Map.of());
        final EndCityPieces.EndCityPiece piece =
                new EndCityPieces.EndCityPiece(
                        end.getStructureTemplateManager(),
                        "ship",
                        new BlockPos(writtenPos.getMinBlockX(), 54, writtenPos.getMinBlockZ()),
                        Rotation.NONE,
                        true);
        final BoundingBox hull = piece.getBoundingBox();
        final StructureTemplate ship =
                end.getStructureTemplateManager()
                        .getOrCreate(Identifier.withDefaultNamespace("end_city/ship"));
        final StructurePlaceSettings settings =
                new StructurePlaceSettings().setIgnoreEntities(true);
        final BlockPos islandOrigin =
                new BlockPos(
                        writtenPos.getMinBlockX() - 1,
                        hull.minY() + 4,
                        writtenPos.getMinBlockZ() + 8);
        try {
            ship.placeInWorld(
                    end,
                    piece.templatePosition(),
                    piece.templatePosition(),
                    settings,
                    RandomSource.create(1),
                    2);
            startChunk.setStartForStructure(
                    customCity,
                    new StructureStart(
                            customCity, startPos, 0, new PiecesContainer(List.of(piece))));
            createReferences(
                    end,
                    end.getChunkSource().getGenerator(),
                    writtenPos,
                    writtenChunk,
                    startPos,
                    startChunk);
            final IMooredChunkReferences marks = (IMooredChunkReferences) writtenChunk;
            helper.assertTrue(
                    marks.floodedend$referencesChecked()
                            && marks.floodedend$isMooredReference(startPos.pack()),
                    "a custom End city registration records its moored ship reference");
            final List<BlockState> before = hullStates(writtenChunk, hull);
            final WorldGenRegion region =
                    region(end, biome, islandPos, step, islandChunk, writtenPos, writtenChunk);
            island.place(
                    region,
                    EndPacks.generator(end, EndPacks.dry(end)),
                    RandomSource.create(2),
                    islandOrigin);
            final List<BlockState> after = hullStates(writtenChunk, hull);
            int changes = 0;
            for (int i = 0; i < before.size(); i++) {
                if (!before.get(i).equals(after.get(i))) {
                    changes++;
                }
            }
            helper.assertTrue(
                    changes == 0,
                    "a dry island leaves a custom End city's moored ship alone, but "
                            + changes
                            + " blocks changed");
            writtenChunk.setAllReferences(Map.of());
            island.place(
                    region,
                    EndPacks.generator(end, EndPacks.dry(end)),
                    RandomSource.create(2),
                    islandOrigin);
            final List<BlockState> unprotected = hullStates(writtenChunk, hull);
            int unprotectedChanges = 0;
            for (int i = 0; i < before.size(); i++) {
                if (!before.get(i).equals(unprotected.get(i))) {
                    unprotectedChanges++;
                }
            }
            helper.assertTrue(
                    unprotectedChanges > 0,
                    "without references the dry island changes the custom city ship");
        } finally {
            clear(end, hull.inflatedBy(14));
            islandChunk.setAllStarts(oldIslandStarts);
            islandChunk.setAllReferences(oldIslandReferences);
            writtenChunk.setAllStarts(oldWrittenStarts);
            writtenChunk.setAllReferences(oldWrittenReferences);
            startChunk.setAllStarts(oldStartStarts);
            startChunk.setAllReferences(oldStartReferences);
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 200)
    public static void overworldReferencesGetNoMooredMetadata(final GameTestHelper helper) {
        final ServerLevel overworld = helper.getLevel().getServer().overworld();
        final RegistryAccess access = overworld.registryAccess();
        final Structure city =
                access.lookupOrThrow(Registries.STRUCTURE)
                        .getOrThrow(
                                ResourceKey.create(
                                        Registries.STRUCTURE,
                                        Identifier.withDefaultNamespace("end_city")))
                        .value();
        final ChunkPos centerPos = new ChunkPos(1000, 1000);
        final ChunkPos startPos =
                new ChunkPos(centerPos.x() + ChunkStatus.MAX_STRUCTURE_DISTANCE, centerPos.z());
        final ChunkAccess centerChunk = overworld.getChunk(centerPos.x(), centerPos.z());
        final ChunkAccess startChunk = overworld.getChunk(startPos.x(), startPos.z());
        final Map<Structure, StructureStart> oldCenterStarts =
                new HashMap<>(centerChunk.getAllStarts());
        final Map<Structure, LongSet> oldCenterReferences = copyReferences(centerChunk);
        final Map<Structure, StructureStart> oldStartStarts =
                new HashMap<>(startChunk.getAllStarts());
        final Map<Structure, LongSet> oldStartReferences = copyReferences(startChunk);
        centerChunk.setAllStarts(Map.of());
        centerChunk.setAllReferences(Map.of());
        try {
            final EndCityPieces.EndCityPiece piece =
                    new EndCityPieces.EndCityPiece(
                            overworld.getStructureTemplateManager(),
                            "ship",
                            new BlockPos(centerPos.getMinBlockX(), 54, centerPos.getMinBlockZ()),
                            Rotation.NONE,
                            true);
            startChunk.setStartForStructure(
                    city,
                    new StructureStart(city, startPos, 0, new PiecesContainer(List.of(piece))));
            createReferences(
                    overworld,
                    overworld.getChunkSource().getGenerator(),
                    centerPos,
                    centerChunk,
                    startPos,
                    startChunk);
            final CompoundTag saved = SerializableChunkData.copyOf(overworld, centerChunk).write();
            helper.assertTrue(
                    saved.getCompoundOrEmpty("structures")
                            .getLongArray("FloodedEndMooredReferences")
                            .isEmpty(),
                    "an unrelated dimension receives no moored metadata");
            final BlockPos waterPos =
                    new BlockPos(centerPos.getMinBlockX() + 8, 64, centerPos.getMinBlockZ() + 8);
            final BlockState oldState = overworld.getBlockState(waterPos);
            overworld.setBlock(waterPos, Blocks.WATER.defaultBlockState(), 2);
            final CompoundTag wetTag;
            try {
                wetTag = SerializableChunkData.copyOf(overworld, centerChunk).write();
            } finally {
                overworld.setBlock(waterPos, oldState, 2);
            }
            final SerializableChunkData wetData =
                    SerializableChunkData.parse(
                            overworld, overworld.palettedContainerFactory(), wetTag);
            final ProtoChunk read =
                    wetData.read(
                            overworld,
                            overworld.getPoiManager(),
                            new RegionStorageInfo("floodedend-test", Level.OVERWORLD, "chunk"),
                            centerPos);
            helper.assertTrue(
                    ((IMooredChunkReferences) read).floodedend$legacyFloodWaterLevels().length == 0,
                    "an Overworld chunk keeps no legacy End water evidence");
        } finally {
            centerChunk.setAllStarts(oldCenterStarts);
            centerChunk.setAllReferences(oldCenterReferences);
            startChunk.setAllStarts(oldStartStarts);
            startChunk.setAllReferences(oldStartReferences);
        }
        helper.succeed();
    }

    static void createReferences(
            final ServerLevel end,
            final ChunkGenerator generator,
            final ChunkPos centerPos,
            final ChunkAccess centerChunk,
            final ChunkPos startPos,
            final ChunkAccess startChunk) {
        final Holder<Biome> biome =
                end.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.THE_END);
        final ChunkStep step = ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES);
        generator.createReferences(
                region(end, biome, centerPos, step, centerChunk, startPos, startChunk),
                end.structureManager(),
                centerChunk);
    }

    private static ChunkAccess fullChunk(
            final ServerLevel end, final ChunkPos pos, final CompoundTag tag) {
        final SerializableChunkData data =
                SerializableChunkData.parse(end, end.palettedContainerFactory(), tag);
        final ProtoChunk proto =
                data.read(
                        end,
                        end.getPoiManager(),
                        new RegionStorageInfo("floodedend-test", Level.END, "chunk"),
                        pos);
        return proto instanceof ImposterProtoChunk imposter ? imposter.getWrapped() : proto;
    }

    private static ChunkAccess reloadedChunk(
            final ServerLevel end, final ChunkPos pos, final CompoundTag tag) {
        tag.putString("Status", ChunkStatus.FEATURES.getName());
        final SerializableChunkData data =
                SerializableChunkData.parse(end, end.palettedContainerFactory(), tag);
        final ProtoChunk proto =
                data.read(
                        end,
                        end.getPoiManager(),
                        new RegionStorageInfo("floodedend-test", Level.END, "chunk"),
                        pos);
        return new LevelChunk(end, proto, null);
    }

    private static StaticCache2D<GenerationChunkHolder> cache(
            final ServerLevel level,
            final Holder<Biome> biome,
            final ChunkPos center,
            final ChunkAccess centerChunk,
            final ChunkPos specialPos,
            final ChunkAccess specialChunk) {
        return StaticCache2D.create(
                center.x(),
                center.z(),
                ChunkStatus.MAX_STRUCTURE_DISTANCE,
                (x, z) -> {
                    final ChunkPos pos = new ChunkPos(x, z);
                    final ChunkAccess chunk =
                            pos.equals(center)
                                    ? centerChunk
                                    : pos.equals(specialPos)
                                            ? specialChunk
                                            : new EmptyLevelChunk(level, pos, biome);
                    return new FixtureHolder(pos, chunk);
                });
    }

    private static WorldGenRegion region(
            final ServerLevel level,
            final Holder<Biome> biome,
            final ChunkPos center,
            final ChunkStep step,
            final ChunkAccess centerChunk,
            final ChunkPos specialPos,
            final ChunkAccess specialChunk) {
        return new WorldGenRegion(
                level,
                cache(level, biome, center, centerChunk, specialPos, specialChunk),
                step,
                centerChunk);
    }

    private static boolean containsWater(final ChunkAccess chunk) {
        for (final LevelChunkSection section : chunk.getSections()) {
            if (section != null && section.maybeHas(state -> state.is(Blocks.WATER))) {
                return true;
            }
        }
        return false;
    }

    private static void removeWater(final ChunkAccess chunk, final ServerLevel level) {
        final LevelChunkSection[] sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            final LevelChunkSection old = sections[index];
            if (old == null) {
                continue;
            }
            final LevelChunkSection fresh = new LevelChunkSection(level.palettedContainerFactory());
            fresh.acquire();
            try {
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            final BlockState state = old.getBlockState(x, y, z);
                            if (!state.isAir() && !state.is(Blocks.WATER)) {
                                fresh.setBlockState(x, y, z, state, false);
                            }
                        }
                    }
                }
            } finally {
                fresh.release();
            }
            sections[index] = fresh;
        }
        EndIslandStructures.recordLegacyFloodWater(chunk);
    }

    private static Map<Structure, LongSet> copyReferences(final ChunkAccess chunk) {
        final Map<Structure, LongSet> copy = new HashMap<>();
        for (final var entry : chunk.getAllReferences().entrySet()) {
            copy.put(entry.getKey(), new LongOpenHashSet(entry.getValue()));
        }
        return copy;
    }

    private static List<BlockPos> hullPositions(final ChunkAccess chunk, final BoundingBox box) {
        final ChunkPos pos = chunk.getPos();
        final List<BlockPos> positions = new ArrayList<>();
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int z = Math.max(box.minZ(), pos.getMinBlockZ());
                    z <= Math.min(box.maxZ(), pos.getMaxBlockZ());
                    z++) {
                for (int x = Math.max(box.minX(), pos.getMinBlockX());
                        x <= Math.min(box.maxX(), pos.getMaxBlockX());
                        x++) {
                    positions.add(new BlockPos(x, y, z));
                }
            }
        }
        return positions;
    }

    private static List<BlockState> hullStates(final ChunkAccess chunk, final BoundingBox box) {
        final List<BlockPos> positions = hullPositions(chunk, box);
        final List<BlockState> states = new ArrayList<>(positions.size());
        for (final BlockPos pos : positions) {
            states.add(chunk.getBlockState(pos));
        }
        return states;
    }

    private static void clear(final ServerLevel level, final BoundingBox box) {
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    private static final class FixtureHolder extends GenerationChunkHolder {
        private final ChunkAccess chunk;

        private FixtureHolder(final ChunkPos pos, final ChunkAccess chunk) {
            super(pos);
            this.chunk = chunk;
        }

        @Override
        public ChunkAccess getChunkIfPresentUnchecked(final ChunkStatus status) {
            return this.chunk;
        }

        @Override
        protected void addSaveDependency(final CompletableFuture<?> sync) {
            // The fixture is never generated or saved.
        }

        @Override
        public int getTicketLevel() {
            return 33;
        }

        @Override
        public int getQueueLevel() {
            return 0;
        }
    }
}
