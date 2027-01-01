package io.github.brainage04.floodedend;

import io.github.brainage04.floodedend.mixin.ITemplateStructurePieceAccessor;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;

/**
 * Where vanilla's small End island must not write.
 *
 * <p>A chunk's features may write one chunk around their own ({@code ChunkPyramid.java:23-29},
 * {@code ChunkGenerator.java:360-400}). An island whose own chunk is decorated after a neighbouring
 * chunk already placed its structures therefore writes into that neighbour after those structures
 * are there, and vanilla's island writes every block of its blob without asking ({@code
 * EndIslandFeature.java:27}): it replaces a moored ship's hull with end stone.
 */
public final class EndIslandStructures {
    /**
     * Vanilla End cities start on ground at y=60 or higher ({@code EndCityStructure.java:34}) and
     * their ships sit above the city ground, no lower than y=75 ({@code
     * EndCityPieces.java:308-311}, {@code 109}, {@code 113}, {@code 85}). An older ship below that
     * height was moored by a custom End sea. Ships at a higher custom waterline are recognized by
     * flood water still standing at their keel.
     */
    private static final int VANILLA_MINIMUM_SHIP_Y = 75;

    private EndIslandStructures() {}

    /** The boxes an island must keep out of, and the chunks it must not write into at all. */
    public record KeepOut(List<BoundingBox> boxes, List<ChunkPos> beyondTheScan) {
        public boolean blocks(final BlockPos pos) {
            for (BoundingBox box : this.boxes) {
                if (box.isInside(pos)) {
                    return true;
                }
            }

            if (!this.beyondTheScan.isEmpty()) {
                final int chunkX = SectionPos.blockToSectionCoord(pos.getX());
                final int chunkZ = SectionPos.blockToSectionCoord(pos.getZ());
                for (ChunkPos chunk : this.beyondTheScan) {
                    if (chunk.x() == chunkX && chunk.z() == chunkZ) {
                        return true;
                    }
                }
            }

            return false;
        }
    }

    /**
     * Every structure piece within {@link ChunkStatus#MAX_STRUCTURE_DISTANCE} chunks of the
     * island's own chunk, which is the bound vanilla's structure placement uses and the one {@link
     * EndShipMooring} keeps a moored ship inside, plus the chunks in the island's reach that hold a
     * structure start this scan could not read.
     */
    public static KeepOut keepOut(final LevelReader level, final BlockPos origin) {
        return keepOut(level, origin, true);
    }

    // hasChunk is deprecated with the rest of LevelReader's presence checks
    // (LevelReader.java:33-34), but it is the only way to ask a generation region which chunks it
    // can serve (WorldGenRegion.java:162-165); getChunk throws a ReportedException for the others.
    // deprecated-api: no replacement tells a generation region's served chunks from the rest.
    @SuppressWarnings("deprecation")
    public static KeepOut keepOut(
            final LevelReader level, final BlockPos origin, final boolean flooded) {
        final int chunkX = SectionPos.blockToSectionCoord(origin.getX());
        final int chunkZ = SectionPos.blockToSectionCoord(origin.getZ());
        final int distance = ChunkStatus.MAX_STRUCTURE_DISTANCE;
        final List<BoundingBox> boxes = new ArrayList<>();
        for (int dx = -distance; dx <= distance; dx++) {
            for (int dz = -distance; dz <= distance; dz++) {
                // A datapack that offsets the island into a neighbouring chunk moves the scan past
                // the chunks a generation region serves, and asking for one of those throws. Every
                // other level answers with null for a chunk it does not hold, and the structure
                // references it holds for the others, so the level itself keeps the scan honest.
                if (level instanceof WorldGenRegion region
                        && !region.hasChunk(chunkX + dx, chunkZ + dz)) {
                    continue;
                }

                final ChunkAccess chunk =
                        level.getChunk(
                                chunkX + dx, chunkZ + dz, ChunkStatus.STRUCTURE_STARTS, false);
                if (chunk == null) {
                    continue;
                }

                for (StructureStart start : chunk.getAllStarts().values()) {
                    if (!start.isValid() || !flooded && !hasMooredShip(chunk, start)) {
                        continue;
                    }

                    for (StructurePiece piece : start.getPieces()) {
                        boxes.add(piece.getBoundingBox());
                    }
                }
            }
        }

        return new KeepOut(boxes, beyondTheScan(level, chunkX, chunkZ, flooded));
    }

    /**
     * Resolves an old chunk's references when it resumes dry terrain generation. At this point the
     * referenced start chunks are still inside the generation region, so a legacy moored ship can
     * be recorded before an island reaches the chunk. The result is saved with the chunk.
     */
    @SuppressWarnings("deprecation") // deprecated-api: WorldGenRegion.hasChunk
    public static void resolveLegacyReferences(
            final WorldGenRegion region, final ChunkAccess chunk, final ChunkGenerator generator) {
        if (!EndOcean.isEndGenerator(generator)
                || !(chunk instanceof IMooredChunkReferences marks)
                || marks.floodedend$referencesChecked()) {
            return;
        }
        final ChunkPos pos = chunk.getPos();
        final int distance = ChunkStatus.MAX_STRUCTURE_DISTANCE;
        boolean resolved = true;
        for (final Map.Entry<Structure, LongSet> entry : chunk.getAllReferences().entrySet()) {
            for (final long start : entry.getValue()) {
                final int startX = ChunkPos.getX(start);
                final int startZ = ChunkPos.getZ(start);
                if (Math.abs(startX - pos.x()) > distance
                        || Math.abs(startZ - pos.z()) > distance) {
                    continue;
                }
                if (!region.hasChunk(startX, startZ)) {
                    resolved = false;
                    continue;
                }
                final ChunkAccess startChunk =
                        region.getChunk(startX, startZ, ChunkStatus.STRUCTURE_STARTS, false);
                if (startChunk == null) {
                    resolved = false;
                    continue;
                }
                final StructureStart structureStart =
                        startChunk.getStartForStructure(entry.getKey());
                if (structureStart != null
                        && structureStart.isValid()
                        && hasMooredShip(startChunk, structureStart)) {
                    marks.floodedend$addMooredReference(start);
                }
            }
        }
        if (resolved && !chunk.getAllReferences().isEmpty()) {
            marks.floodedend$setReferencesChecked();
        }
    }

    public static boolean hasMooredShip(final ChunkAccess chunk, final StructureStart start) {
        for (StructurePiece piece : start.getPieces()) {
            if (!isShip(piece)) {
                continue;
            }

            if (piece instanceof IMooredEndShip moored && moored.floodedend$moored()) {
                return true;
            }

            final int minY = piece.getBoundingBox().minY();
            if (minY < VANILLA_MINIMUM_SHIP_Y || hasLegacyFloodWaterAtKeel(chunk, minY)) {
                return true;
            }
        }

        return false;
    }

    private static boolean hasLegacyFloodWaterAtKeel(final ChunkAccess chunk, final int keelY) {
        return chunk instanceof IMooredChunkReferences marks
                && marks.floodedend$hasLegacyFloodWaterAt(keelY, keelY + EndShipMooring.SHIP_DRAFT);
    }

    /** Records water heights from a saved chunk while it is deserialized, before generation. */
    public static void recordLegacyFloodWater(final ChunkAccess chunk) {
        if (!(chunk instanceof IMooredChunkReferences marks)) {
            return;
        }
        final LongArrayList levels = new LongArrayList();
        final int minSectionY = chunk.getMinSectionY();
        for (int index = 0; index < chunk.getSections().length; index++) {
            final LevelChunkSection section = chunk.getSection(index);
            if (section == null || !section.maybeHas(state -> state.is(Blocks.WATER))) {
                continue;
            }
            final int sectionBaseY = SectionPos.sectionToBlockCoord(minSectionY + index);
            for (int localY = 0; localY < SectionPos.SECTION_SIZE; localY++) {
                boolean found = false;
                for (int z = 0; z < SectionPos.SECTION_SIZE && !found; z++) {
                    for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
                        if (section.getBlockState(x, localY, z).is(Blocks.WATER)) {
                            levels.add(sectionBaseY + localY);
                            found = true;
                            break;
                        }
                    }
                }
            }
        }
        marks.floodedend$setLegacyFloodWaterLevels(levels.toLongArray());
    }

    private static boolean isShip(final StructurePiece piece) {
        return piece instanceof TemplateStructurePiece template
                && ((ITemplateStructurePieceAccessor) template)
                        .floodedend$templateName()
                        .equals(EndShipMooring.SHIP_TEMPLATE_NAME);
    }

    /**
     * The chunks within the island's reach that hold a structure start the scan could not read.
     *
     * <p>Vanilla stores in a chunk a reference to every structure start whose box reaches it
     * ({@code ChunkGenerator.java:633-650}), a chunk places the pieces of the starts it references
     * ({@code StructureManager.java:64-78}), and an island writes one chunk around its own. A start
     * one chunk outside the scan can therefore stand in a chunk the island reaches, and {@link
     * EndShipMooring} lets a ship moor the whole structure distance from its city's start. A chunk
     * that has not computed its references yet holds no structure at all, so it keeps the plain box
     * check.
     */
    private static List<ChunkPos> beyondTheScan(
            final LevelReader level, final int chunkX, final int chunkZ, final boolean flooded) {
        final int distance = ChunkStatus.MAX_STRUCTURE_DISTANCE;
        final List<ChunkPos> beyondTheScan = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                final ChunkAccess chunk =
                        level.getChunk(
                                chunkX + dx, chunkZ + dz, ChunkStatus.STRUCTURE_STARTS, false);
                if (chunk == null
                        || !chunk.getPersistedStatus()
                                .isOrAfter(ChunkStatus.STRUCTURE_REFERENCES)) {
                    continue;
                }

                if (referencesAStartBeyond(chunk, chunkX, chunkZ, distance, flooded)) {
                    beyondTheScan.add(chunk.getPos());
                }
            }
        }

        return beyondTheScan;
    }

    private static boolean referencesAStartBeyond(
            final ChunkAccess chunk,
            final int chunkX,
            final int chunkZ,
            final int distance,
            final boolean flooded) {
        final IMooredChunkReferences marks = (IMooredChunkReferences) chunk;
        for (LongSet starts : chunk.getAllReferences().values()) {
            for (long start : starts) {
                if (Math.abs(ChunkPos.getX(start) - chunkX) <= distance
                        && Math.abs(ChunkPos.getZ(start) - chunkZ) <= distance) {
                    continue;
                }

                if (flooded
                        || (marks.floodedend$referencesChecked()
                                ? marks.floodedend$isMooredReference(start)
                                : hasLegacyFloodWater(chunk))) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean hasLegacyFloodWater(final ChunkAccess chunk) {
        return chunk instanceof IMooredChunkReferences marks
                && marks.floodedend$legacyFloodWaterLevels().length > 0;
    }
}
