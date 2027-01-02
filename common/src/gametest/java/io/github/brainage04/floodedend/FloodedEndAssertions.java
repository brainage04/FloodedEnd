package io.github.brainage04.floodedend;

import io.github.brainage04.floodedend.gametest.ServerGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

public final class FloodedEndAssertions {
    private static final int SHIPPED_SURFACE_Y = 57;
    private static final int DROWNED_SURFACE_Y = 71;

    /** Inside the central void ring, away from the island and the arrival platform. */
    private static final int VOID_BLOCK = 512;

    private FloodedEndAssertions() {}

    @ServerGameTest
    public static void assertDrownedPackWaitsToBePicked(final GameTestHelper helper) {
        final PackRepository packs = EndPacks.ofNewWorld(helper.getLevel().getServer());
        final Pack drowned = EndPacks.drownedPack(packs);
        helper.assertTrue(
                !packs.getSelectedIds().contains(drowned.getId()),
                "a world gets the drowned pack only when somebody picks it");
        helper.assertTrue(
                drowned.getCompatibility().isCompatible(),
                "the pack names the data pack format of this Minecraft version");
        helper.assertValueEqual(
                drowned.getTitle().getString(), "Drowned End", "the name in the pack list");
        helper.succeed();
    }

    @ServerGameTest
    public static void assertBothSeasFillTheVoid(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        assertSea(helper, end, EndPacks.shipped(end), SHIPPED_SURFACE_Y);
        assertSea(helper, end, EndPacks.drowned(end), DROWNED_SURFACE_Y);
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertGeneratedChunksHoldTheSea(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final int surfaceY = EndOcean.of(end.getChunkSource().getGenerator(), end).waterSurfaceY();
        helper.assertTrue(
                surfaceY == SHIPPED_SURFACE_Y || surfaceY == DROWNED_SURFACE_Y,
                "the live End has one of the mod's two seas, not a surface at y=" + surfaceY);
        for (int y = end.getMinY(); y <= surfaceY; y++) {
            helper.assertTrue(
                    end.getBlockState(new BlockPos(VOID_BLOCK, y, VOID_BLOCK)).is(Blocks.WATER),
                    "water at y=" + y + " of " + surfaceY);
        }
        helper.assertTrue(
                end.getBlockState(new BlockPos(VOID_BLOCK, surfaceY + 1, VOID_BLOCK)).isAir(),
                "air above the sea");
        helper.succeed();
    }

    private static void assertSea(
            final GameTestHelper helper,
            final ServerLevel end,
            final NoiseGeneratorSettings settings,
            final int surfaceY) {
        final NoiseBasedChunkGenerator generator = EndPacks.generator(end, settings);
        helper.assertValueEqual(
                EndOcean.of(generator, end).waterSurfaceY(), surfaceY, "the sea's surface");
        final NoiseColumn column =
                generator.getBaseColumn(
                        VOID_BLOCK,
                        VOID_BLOCK,
                        end,
                        RandomState.createForTesting(
                                end.registryAccess().lookupOrThrow(Registries.NOISE),
                                end.getSeed(),
                                settings));
        for (int y = end.getMinY(); y <= surfaceY; y++) {
            helper.assertTrue(
                    column.getBlock(y).is(Blocks.WATER), "water at y=" + y + " of " + surfaceY);
        }
        helper.assertTrue(column.getBlock(surfaceY + 1).isAir(), "air above the sea");
    }
}
