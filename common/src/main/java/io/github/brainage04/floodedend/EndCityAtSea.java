package io.github.brainage04.floodedend;

import com.google.common.collect.Lists;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;

/**
 * Vanilla asks the world surface heightmap where the ground is. A higher ocean can raise that
 * answer above the real terrain and admit cities without suitable ground, so placement asks the
 * ocean floor heightmap once the End is flooded.
 */
public final class EndCityAtSea extends Structure {
    public static final String NAME = "end_city";
    public static final MapCodec<EndCityAtSea> CODEC = simpleCodec(EndCityAtSea::new);
    public static final StructureType<EndCityAtSea> TYPE = () -> CODEC;

    /**
     * Vanilla's placement gate: an End city only generates where the ground reaches this height.
     */
    private static final int MINIMUM_GROUND_Y = 60;

    /**
     * The block offset inside the chunk that vanilla places a city at (EndCityStructure.java:27-28,
     * 26.3 sources). The data-driven API does not apply, because the value is hard-coded in
     * vanilla's own placement and this class must reproduce it exactly.
     */
    private static final int CHUNK_PLACEMENT_OFFSET = 7;

    /**
     * How far each corner of the placement box lies from the placement block, as in vanilla's
     * {@code Structure#getLowestYIn5by5Box} (Structure.java:180-190, 26.3 sources).
     */
    private static final int PLACEMENT_BOX_REACH = 5;

    public EndCityAtSea(final StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(final GenerationContext context) {
        // Vanilla 26.3's cheap biome check, before any heightmap is sampled.
        if (!context.couldValidBiomeExistInTerrainColumn(
                context.chunkPos().getBlockX(CHUNK_PLACEMENT_OFFSET),
                context.chunkPos().getBlockZ(CHUNK_PLACEMENT_OFFSET))) {
            return Optional.empty();
        }

        final EndOcean ocean = EndOcean.of(context.chunkGenerator());
        final Rotation rotation = Rotation.getRandom(context.random());
        final int groundY = lowestGroundY(context, rotation, ocean);
        if (groundY < MINIMUM_GROUND_Y) {
            return Optional.empty();
        }

        final BlockPos origin =
                new BlockPos(
                        context.chunkPos().getBlockX(CHUNK_PLACEMENT_OFFSET),
                        groundY,
                        context.chunkPos().getBlockZ(CHUNK_PLACEMENT_OFFSET));
        return Optional.of(
                new GenerationStub(
                        origin,
                        builder -> this.generatePieces(builder, origin, rotation, context, ocean)));
    }

    /**
     * The lowest of the four corners of the chunk's five-by-five placement box, offset seven
     * blocks, measured exactly as {@code Structure#getLowestYIn5by5Box} measures it. The only
     * difference is which heightmap is asked: the ocean floor once the End is flooded, the world
     * surface (vanilla's choice) when it is dry.
     */
    private static int lowestGroundY(
            final GenerationContext context, final Rotation rotation, final EndOcean ocean) {
        int dx = PLACEMENT_BOX_REACH;
        int dz = PLACEMENT_BOX_REACH;
        if (rotation == Rotation.CLOCKWISE_90) {
            dx = -PLACEMENT_BOX_REACH;
        } else if (rotation == Rotation.CLOCKWISE_180) {
            dx = -PLACEMENT_BOX_REACH;
            dz = -PLACEMENT_BOX_REACH;
        } else if (rotation == Rotation.COUNTERCLOCKWISE_90) {
            dz = -PLACEMENT_BOX_REACH;
        }

        final Heightmap.Types heightmap =
                ocean.flooded() ? Heightmap.Types.OCEAN_FLOOR_WG : Heightmap.Types.WORLD_SURFACE_WG;
        final int x = context.chunkPos().getBlockX(CHUNK_PLACEMENT_OFFSET);
        final int z = context.chunkPos().getBlockZ(CHUNK_PLACEMENT_OFFSET);
        return Math.min(
                Math.min(height(context, heightmap, x, z), height(context, heightmap, x, z + dz)),
                Math.min(
                        height(context, heightmap, x + dx, z),
                        height(context, heightmap, x + dx, z + dz)));
    }

    private static int height(
            final GenerationContext context,
            final Heightmap.Types heightmap,
            final int x,
            final int z) {
        return context.chunkGenerator()
                .getFirstOccupiedHeight(
                        x, z, heightmap, context.heightAccessor(), context.randomState());
    }

    private void generatePieces(
            final StructurePiecesBuilder builder,
            final BlockPos origin,
            final Rotation rotation,
            final GenerationContext context,
            final EndOcean ocean) {
        final List<StructurePiece> pieces = Lists.newArrayList();
        EndCityPieces.startHouseTower(
                context.structureTemplateManager(), origin, rotation, pieces, context.random());
        if (ocean.flooded()) {
            EndShipMooring.moor(context, pieces, ocean);
        }

        pieces.forEach(builder::addPiece);
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }
}
