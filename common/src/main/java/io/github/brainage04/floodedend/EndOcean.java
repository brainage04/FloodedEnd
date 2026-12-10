package io.github.brainage04.floodedend;

import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

/**
 * Every value is read back out of the live dimension's chunk generator rather than duplicated in
 * code, so a server that did not load the shipped world generation data is reported as dry instead
 * of silently assumed flooded.
 */
public record EndOcean(int seaLevel, BlockState fluid, boolean aquifersEnabled) {
    /** Water fills every y below the sea level, so the topmost water block sits one below it. */
    public static final int SURFACE_BELOW_SEA_LEVEL = 1;

    public static EndOcean of(final ServerLevel level) {
        return of(level.getChunkSource().getGenerator());
    }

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
            return new EndOcean(
                    settings.seaLevel(), settings.defaultFluid(), settings.aquifers().isPresent());
        }

        return new EndOcean(0, Blocks.AIR.defaultBlockState(), false);
    }

    public static boolean generatesFromEndSettings(final ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise
                && noise.stable(NoiseGeneratorSettings.END);
    }

    public boolean flooded() {
        return this.seaLevel > 0 && this.fluid.is(Blocks.WATER);
    }

    public int waterSurfaceY() {
        return this.seaLevel - SURFACE_BELOW_SEA_LEVEL;
    }

    public String fluidName() {
        return BuiltInRegistries.BLOCK.getKey(this.fluid.getBlock()).toString();
    }

    public String describe() {
        return "End sea level "
                + this.seaLevel
                + ", default fluid "
                + this.fluidName()
                + ", aquifers "
                + (this.aquifersEnabled ? "enabled" : "disabled")
                + ", water surface y="
                + this.waterSurfaceY();
    }

    public static Column probe(final ServerLevel level, final int x, final int z) {
        final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, 0, z);
        final int none = level.getMinY() - 1;
        int surfaceY = none;
        int waterSurfaceY = none;
        int deepestWaterY = none;
        int waterBlocks = 0;
        int landY = none;
        BlockState surface = Blocks.AIR.defaultBlockState();
        BlockState land = Blocks.AIR.defaultBlockState();

        for (int y = level.getMinY(); y <= level.getMaxY(); y++) {
            final BlockState state = level.getBlockState(cursor.set(x, y, z));
            if (state.isAir()) {
                continue;
            }

            surfaceY = y;
            surface = state;

            if (state.is(Blocks.WATER)) {
                if (waterBlocks == 0) {
                    deepestWaterY = y;
                }
                waterBlocks++;
                waterSurfaceY = y;
            } else {
                landY = y;
                land = state;
            }
        }

        return new Column(
                x,
                z,
                found(surfaceY, none),
                name(surface),
                found(waterSurfaceY, none),
                found(deepestWaterY, none),
                waterBlocks,
                found(landY, none),
                name(land));
    }

    private static OptionalInt found(final int y, final int none) {
        return y == none ? OptionalInt.empty() : OptionalInt.of(y);
    }

    private static String name(final BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    public record Column(
            int x,
            int z,
            OptionalInt surfaceY,
            String surface,
            OptionalInt waterSurfaceY,
            OptionalInt deepestWaterY,
            int waterBlocks,
            OptionalInt landY,
            String land) {
        public boolean isFlooded() {
            return this.waterBlocks > 0;
        }

        public String describe() {
            final String column =
                    "column ("
                            + this.x
                            + ", "
                            + this.z
                            + "): "
                            + (this.surfaceY.isPresent()
                                    ? "surface "
                                            + this.surface
                                            + " at y="
                                            + this.surfaceY.getAsInt()
                                    : "only air");
            if (!this.isFlooded()) {
                return column + "; no water";
            }

            return column
                    + "; water "
                    + this.waterBlocks
                    + " blocks from y="
                    + this.deepestWaterY.getAsInt()
                    + " to y="
                    + this.waterSurfaceY.getAsInt()
                    + "; "
                    + (this.landY.isPresent()
                            ? "highest non-water block "
                                    + this.land
                                    + " at y="
                                    + this.landY.getAsInt()
                            : "no non-water block");
        }
    }
}
