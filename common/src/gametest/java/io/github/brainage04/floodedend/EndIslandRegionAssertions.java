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
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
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
        final ServerLevel end =
                helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.END);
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
        final Map<Structure, StructureStart> oldWrittenStarts =
                new HashMap<>(writtenChunk.getAllStarts());
        final Map<Structure, LongSet> oldWrittenReferences = copyReferences(writtenChunk);
        final Map<Structure, StructureStart> oldStartStarts =
                new HashMap<>(startChunk.getAllStarts());
        final Map<Structure, LongSet> oldStartReferences = copyReferences(startChunk);
        final BlockPos position =
                new BlockPos(writtenPos.getMinBlockX() + 4, 54, writtenPos.getMinBlockZ() + 8);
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
                        writtenPos.getMinBlockX() - 1, hull.minY() + 4, hull.getCenter().getZ());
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
            final WorldGenRegion referenceRegion =
                    region(end, biome, writtenPos, step, writtenChunk, startPos, startChunk);
            end.getChunkSource()
                    .getGenerator()
                    .createReferences(referenceRegion, end.structureManager(), writtenChunk);
            final List<BlockState> hullBefore = hullStates(writtenChunk, hull);
            int hullBlocks = 0;
            for (final BlockState state : hullBefore) {
                if (!state.isAir()) {
                    hullBlocks++;
                }
            }
            helper.assertTrue(hullBlocks > 500, "the moored hull is in the written chunk");

            final WorldGenRegion islandRegion =
                    region(end, biome, islandPos, step, islandChunk, writtenPos, writtenChunk);
            island.place(islandRegion, dry, RandomSource.create(2), islandOrigin);

            final List<BlockState> hullAfter = hullStates(writtenChunk, hull);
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
        } finally {
            clear(end, hull.inflatedBy(14));
            writtenChunk.setAllStarts(oldWrittenStarts);
            writtenChunk.setAllReferences(oldWrittenReferences);
            startChunk.setAllStarts(oldStartStarts);
            startChunk.setAllReferences(oldStartReferences);
        }
        helper.succeed();
    }

    private static WorldGenRegion region(
            final ServerLevel level,
            final Holder<Biome> biome,
            final ChunkPos center,
            final ChunkStep step,
            final ChunkAccess centerChunk,
            final ChunkPos specialPos,
            final ChunkAccess specialChunk) {
        final StaticCache2D<GenerationChunkHolder> cache =
                StaticCache2D.create(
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
        return new WorldGenRegion(level, cache, step, centerChunk);
    }

    private static Map<Structure, LongSet> copyReferences(final ChunkAccess chunk) {
        final Map<Structure, LongSet> copy = new HashMap<>();
        for (final var entry : chunk.getAllReferences().entrySet()) {
            copy.put(entry.getKey(), new LongOpenHashSet(entry.getValue()));
        }
        return copy;
    }

    private static List<BlockState> hullStates(final ChunkAccess chunk, final BoundingBox box) {
        final List<BlockState> states = new ArrayList<>();
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    states.add(chunk.getBlockState(new BlockPos(x, y, z)));
                }
            }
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
