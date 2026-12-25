package io.github.brainage04.floodedend;

import java.util.OptionalInt;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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

    /** Water fills every y below the sea level, so the topmost water block sits one below it. */
    public int waterSurfaceY() {
        return this.seaLevel - 1;
    }

    public Component describe() {
        return Component.empty()
                .append(row("Sea Level", Component.literal(Integer.toString(this.seaLevel))))
                .append("   ")
                .append(row("Fluid", this.fluid.getBlock().getName()))
                .append("   ")
                .append(
                        row(
                                "Aquifers",
                                this.aquifersEnabled
                                        ? Component.literal("On").withStyle(ChatFormatting.GREEN)
                                        : Component.literal("Off").withStyle(ChatFormatting.RED)));
    }

    /** A grey name with its value, which is white unless it has a colour of its own. */
    public static MutableComponent row(final String name, final Component value) {
        return Component.empty()
                .append(Component.literal(name + ": ").withStyle(ChatFormatting.GRAY))
                .append(Component.empty().append(value).withStyle(ChatFormatting.WHITE));
    }

    public static Column probe(final ServerLevel level, final int x, final int z) {
        final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, 0, z);
        OptionalInt waterSurfaceY = OptionalInt.empty();
        OptionalInt deepestWaterY = OptionalInt.empty();
        int waterBlocks = 0;
        OptionalInt landY = OptionalInt.empty();
        BlockState land = Blocks.AIR.defaultBlockState();

        for (int y = level.getMinY(); y <= level.getMaxY(); y++) {
            final BlockState state = level.getBlockState(cursor.set(x, y, z));
            if (state.isAir()) {
                continue;
            }

            if (state.is(Blocks.WATER)) {
                if (waterBlocks == 0) {
                    deepestWaterY = OptionalInt.of(y);
                }
                waterBlocks++;
                waterSurfaceY = OptionalInt.of(y);
            } else {
                landY = OptionalInt.of(y);
                land = state;
            }
        }

        return new Column(x, z, waterSurfaceY, deepestWaterY, waterBlocks, landY, land);
    }

    public record Column(
            int x,
            int z,
            OptionalInt waterSurfaceY,
            OptionalInt deepestWaterY,
            int waterBlocks,
            OptionalInt landY,
            BlockState land) {
        public boolean isFlooded() {
            return this.waterBlocks > 0;
        }

        public Component describe() {
            final MutableComponent water =
                    this.isFlooded()
                            ? Component.literal(
                                    this.waterBlocks
                                            + (this.waterBlocks == 1 ? " block" : " blocks")
                                            + " from y="
                                            + this.deepestWaterY.getAsInt()
                                            + " to y="
                                            + this.waterSurfaceY.getAsInt())
                            : Component.literal("none");
            final MutableComponent ground =
                    this.landY.isPresent()
                            ? this.land
                                    .getBlock()
                                    .getName()
                                    .append(" at y=" + this.landY.getAsInt())
                            : Component.literal("none");
            return row("Position", Component.literal(this.x + ", " + this.z))
                    .append("\n")
                    .append(row("Water", water))
                    .append("\n")
                    .append(row("Top of the Ground", ground));
        }
    }
}
