package io.github.brainage04.floodedend;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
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
        return generationPoint(context, false);
    }

    public static Optional<GenerationStub> floodedGenerationPoint(final GenerationContext context) {
        return generationPoint(context, true);
    }

    private static Optional<GenerationStub> generationPoint(
            final GenerationContext context, final boolean requireFlooded) {
        final int x = context.chunkPos().getBlockX(CHUNK_PLACEMENT_OFFSET);
        final int z = context.chunkPos().getBlockZ(CHUNK_PLACEMENT_OFFSET);
        // Vanilla 26.3's cheap biome check, before any heightmap is sampled.
        if (!context.couldValidBiomeExistInTerrainColumn(x, z)) {
            return Optional.empty();
        }

        final EndOcean ocean = EndOcean.of(context.chunkGenerator());
        if (requireFlooded && !ocean.flooded()) {
            return Optional.empty();
        }
        final Rotation rotation = Rotation.getRandom(context.random());
        final int groundY = lowestGroundY(context, x, z, rotation, ocean);
        if (groundY < MINIMUM_GROUND_Y) {
            return Optional.empty();
        }

        final BlockPos origin = new BlockPos(x, groundY, z);
        return Optional.of(
                new GenerationStub(
                        origin,
                        builder -> generatePieces(builder, origin, rotation, context, ocean)));
    }

    /**
     * The lowest of the four corners of the chunk's five-by-five placement box, offset seven
     * blocks, measured exactly as {@code Structure#getLowestYIn5by5Box} measures it. The only
     * difference is which heightmap is asked: the ocean floor once the End is flooded, the world
     * surface (vanilla's choice) when it is dry.
     */
    private static int lowestGroundY(
            final GenerationContext context,
            final int x,
            final int z,
            final Rotation rotation,
            final EndOcean ocean) {
        final BlockPos corner =
                new BlockPos(PLACEMENT_BOX_REACH, 0, PLACEMENT_BOX_REACH).rotate(rotation);
        final int dx = corner.getX();
        final int dz = corner.getZ();
        final Heightmap.Types heightmap =
                ocean.flooded() ? Heightmap.Types.OCEAN_FLOOR_WG : Heightmap.Types.WORLD_SURFACE_WG;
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

    private static void generatePieces(
            final StructurePiecesBuilder builder,
            final BlockPos origin,
            final Rotation rotation,
            final GenerationContext context,
            final EndOcean ocean) {
        final List<StructurePiece> pieces = new ArrayList<>();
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
