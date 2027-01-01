package io.github.brainage04.floodedend;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

/** The sea of an End, read from its live chunk generator, so a data pack can change or drain it. */
public record EndOcean(int seaLevel, BlockState fluid) {
    /**
     * The ocean of a generator that builds its terrain from the {@code minecraft:end} noise
     * settings, the settings FloodedEnd floods. That is vanilla's own test for its End ({@code
     * WorldDimensions.isStableEnd}, {@code WorldDimensions.java:146-151} in 26.3), and it also
     * holds for a datapack dimension that reuses those settings. Any other generator has no End
     * ocean, even one that places End biomes over water, such as the Single Biome world type set to
     * an End biome, which generates from the Overworld's settings ({@code WorldPresets.java:150}).
     */
    public static EndOcean of(final ChunkGenerator generator) {
        if (generatesFromEndSettings(generator)) {
            final NoiseGeneratorSettings settings =
                    ((NoiseBasedChunkGenerator) generator).generatorSettings().value();
            return new EndOcean(settings.seaLevel(), settings.defaultFluid());
        }

        return new EndOcean(0, Blocks.AIR.defaultBlockState());
    }

    public static boolean isEndGenerator(final ChunkGenerator generator) {
        return generatesFromEndSettings(generator);
    }

    private static boolean generatesFromEndSettings(final ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise
                && noise.stable(NoiseGeneratorSettings.END);
    }

    public boolean flooded() {
        return this.seaLevel > 0 && this.fluid.is(Blocks.WATER);
    }

    /** Water fills every y below the sea level, so the topmost water block sits one below it. */
    public int waterSurfaceY() {
        return this.seaLevel - 1;
    }
}
