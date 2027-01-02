package io.github.brainage04.floodedend;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

/**
 * The sea of an End, read from its live chunk generator, so a data pack can change or drain it. The
 * configured level may lie outside the part of the dimension filled by noise generation.
 */
public record EndOcean(int seaLevel, BlockState fluid, int bottomY, int topExclusive) {
    // NoiseBasedChunkGenerator.createFluidPicker uses lava below this height, even for water seas.
    private static final int LAVA_CEILING = -54;

    /**
     * The ocean of a generator that builds its terrain from the {@code minecraft:end} noise
     * settings, the settings FloodedEnd floods. That is vanilla's own test for its End ({@code
     * WorldDimensions.isStableEnd}, {@code WorldDimensions.java:146-151} in 26.3), and it also
     * holds for a datapack dimension that reuses those settings. Any other generator has no End
     * ocean, even one that places End biomes over water, such as the Single Biome world type set to
     * an End biome, which generates from the Overworld's settings ({@code WorldPresets.java:150}).
     */
    public static EndOcean of(final ChunkGenerator generator, final LevelHeightAccessor dimension) {
        if (!(generator instanceof NoiseBasedChunkGenerator noise)
                || !noise.stable(NoiseGeneratorSettings.END)) {
            return new EndOcean(0, Blocks.AIR.defaultBlockState(), 0, 0);
        }
        final NoiseGeneratorSettings settings = noise.generatorSettings().value();
        final var range = settings.noiseSettings().clampToHeightAccessor(dimension);
        return new EndOcean(
                settings.seaLevel(),
                settings.defaultFluid(),
                Math.max(range.minY(), LAVA_CEILING),
                Math.min(settings.seaLevel(), range.minY() + range.height()));
    }

    public boolean flooded() {
        return this.fluid.is(Blocks.WATER) && this.topExclusive > this.bottomY;
    }

    public int waterSurfaceY() {
        return this.topExclusive - 1;
    }
}
