package io.github.brainage04.floodedend;

import io.github.brainage04.floodedend.gametest.ServerGameTest;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.structures.EndCityStructure;

public final class FloodedEndAssertions {
    private static final int FLOODED_SURFACE_Y = 57;
    private static final int DROWNED_SURFACE_Y = 71;
    private static final int SURFACE_MARGIN = 8;

    /** Inside the central void ring, away from the island and the arrival platform. */
    private static final int VOID_BLOCK = 512;

    private FloodedEndAssertions() {}

    @ServerGameTest(maxTicks = 100)
    public static void assertPacksWaitToBePicked(final GameTestHelper helper) {
        final PackRepository packs = EndPacks.ofNewWorld(helper.getLevel().getServer());
        final Pack flooded = EndPacks.pick(packs, FloodedEnd.FLOODED_PACK);
        final Pack drowned = EndPacks.pick(packs, FloodedEnd.DROWNED_PACK);
        for (final Pack pack : List.of(flooded, drowned)) {
            helper.assertTrue(
                    !packs.getSelectedIds().contains(pack.getId()),
                    "a new world gets "
                            + pack.getTitle().getString()
                            + " only when somebody picks it");
            helper.assertTrue(
                    pack.getCompatibility().isCompatible(),
                    pack.getTitle().getString()
                            + " names this Minecraft version's data pack format");
        }
        helper.assertValueEqual(
                flooded.getTitle().getString(), "Flooded End", "the flooded name in the pack list");
        helper.assertValueEqual(
                drowned.getTitle().getString(), "Drowned End", "the drowned name in the pack list");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertSeaLevelsFollowTheSelectedPacks(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final MinecraftServer server = end.getServer();
        assertDry(helper, end, EndPacks.dry(end));
        assertSea(helper, end, EndPacks.flooded(end), FLOODED_SURFACE_Y);
        assertSea(helper, end, EndPacks.drowned(end), DROWNED_SURFACE_Y);
        assertSea(
                helper,
                end,
                EndPacks.settings(
                        end,
                        EndPacks.both(
                                server, List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK))),
                DROWNED_SURFACE_Y);
        assertSea(
                helper,
                end,
                EndPacks.settings(
                        end,
                        EndPacks.both(
                                server, List.of(FloodedEnd.DROWNED_PACK, FloodedEnd.FLOODED_PACK))),
                DROWNED_SURFACE_Y);
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertEndCityFollowsTheSelectedPack(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final MinecraftServer server = end.getServer();
        helper.assertTrue(
                EndPacks.endCity(end, EndPacks.ofNewWorld(server)) instanceof EndCityStructure,
                "a world with neither pack keeps vanilla's End city structure");
        for (final PackRepository packs :
                List.of(
                        EndPacks.withSelection(server, List.of(FloodedEnd.FLOODED_PACK), List.of()),
                        EndPacks.withSelection(server, List.of(FloodedEnd.DROWNED_PACK), List.of()),
                        EndPacks.both(
                                server, List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK)),
                        EndPacks.both(
                                server,
                                List.of(FloodedEnd.DROWNED_PACK, FloodedEnd.FLOODED_PACK)))) {
            helper.assertTrue(
                    EndPacks.endCity(end, packs) instanceof EndCityAtSea,
                    "a flooded or drowned world uses the flooded End city structure");
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertDisabledPacksLeaveTheEndDry(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final PackRepository packs = EndPacks.disabled(end.getServer());
        helper.assertTrue(
                !packs.getSelectedIds()
                                .contains(EndPacks.pick(packs, FloodedEnd.FLOODED_PACK).getId())
                        && !packs.getSelectedIds()
                                .contains(EndPacks.pick(packs, FloodedEnd.DROWNED_PACK).getId()),
                "a world that disables both packs keeps both disabled");
        assertDry(helper, end, EndPacks.readSettings(end, packs));
        helper.succeed();
    }

    /**
     * New worlds: the selected packs are in the world's loaded registries, and its End generator
     * has the selected sea, before any chunk generates.
     */
    @ServerGameTest(maxTicks = 100)
    public static void assertNewWorldLoadsSelectedPackBeforeChunks(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final ServerLevel end = server.getLevel(Level.END);
        final List<List<String>> selections =
                List.of(
                        List.of(),
                        List.of(FloodedEnd.FLOODED_PACK),
                        List.of(FloodedEnd.DROWNED_PACK),
                        List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK));
        for (final List<String> enabled : selections) {
            final EndPacks.LoadedEnd loaded = EndPacks.load(server, enabled, List.of(), false);
            final boolean expectedDry = enabled.isEmpty();
            final int expectedSurface =
                    enabled.contains(FloodedEnd.DROWNED_PACK)
                            ? DROWNED_SURFACE_Y
                            : enabled.contains(FloodedEnd.FLOODED_PACK) ? FLOODED_SURFACE_Y : -1;
            final EndOcean ocean = EndOcean.of(loaded.endGenerator());
            helper.assertValueEqual(
                    ocean.flooded(),
                    !expectedDry,
                    "the new world's End is flooded (" + enabled + ")");
            if (!expectedDry) {
                helper.assertValueEqual(
                        ocean.waterSurfaceY(),
                        expectedSurface,
                        "the new world's End sea for " + enabled);
            }
            helper.assertTrue(
                    loaded.endCity() instanceof EndCityStructure == expectedDry,
                    "the new world's End city structure follows the selected packs " + enabled);
            final NoiseColumn column =
                    ((NoiseBasedChunkGenerator) loaded.endGenerator())
                            .getBaseColumn(
                                    VOID_BLOCK,
                                    VOID_BLOCK,
                                    end,
                                    RandomState.create(
                                            loaded.worldgen().lookupOrThrow(Registries.NOISE),
                                            end.getSeed(),
                                            loaded.endSettings()));
            if (expectedDry) {
                helper.assertTrue(
                        column.getBlock(end.getMinY()).isAir(),
                        "a new world with neither pack has dry End terrain");
            } else {
                helper.assertTrue(
                        column.getBlock(expectedSurface).is(Blocks.WATER),
                        "the new world's End column holds water at its surface for " + enabled);
                helper.assertTrue(
                        column.getBlock(expectedSurface + 1).isAir(),
                        "the new world's End column is air above the sea for " + enabled);
            }
        }
        helper.succeed();
    }

    /**
     * Existing worlds: saving a world with a pack on and loading it again gives the saved sea, and
     * disabling the finished pack returns new chunks to the surviving sea.
     */
    @ServerGameTest(maxTicks = 100)
    public static void assertExistingWorldPackChangesApplyOnRestart(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final ServerLevel end = server.getLevel(Level.END);
        final BlockPos shore = new BlockPos(VOID_BLOCK, 60, VOID_BLOCK);
        helper.assertTrue(
                end.getBlockState(shore).is(Blocks.WATER),
                "the live drowned End chunk holds water at y=60 before the restarts");
        final List<EndPacks.LoadedEnd> restarts =
                List.of(
                        EndPacks.load(
                                server,
                                List.of(),
                                List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK),
                                true),
                        EndPacks.load(
                                server,
                                List.of(FloodedEnd.FLOODED_PACK),
                                List.of(FloodedEnd.DROWNED_PACK),
                                true),
                        EndPacks.load(
                                server,
                                List.of(FloodedEnd.FLOODED_PACK, FloodedEnd.DROWNED_PACK),
                                List.of(),
                                true));
        final List<Integer> expectedSurfaces = List.of(-1, FLOODED_SURFACE_Y, DROWNED_SURFACE_Y);
        for (int index = 0; index < restarts.size(); index++) {
            final EndPacks.LoadedEnd loaded = restarts.get(index);
            final EndOcean ocean = EndOcean.of(loaded.endGenerator());
            final int expected = expectedSurfaces.get(index);
            helper.assertValueEqual(
                    ocean.flooded(), expected >= 0, "restart " + index + " floods the End");
            if (expected >= 0) {
                helper.assertValueEqual(
                        ocean.waterSurfaceY(), expected, "restart " + index + " End sea");
            }
            helper.assertTrue(
                    loaded.endCity() instanceof EndCityAtSea == expected >= 0,
                    "restart " + index + " End city structure");
        }
        helper.assertTrue(
                end.getBlockState(shore).is(Blocks.WATER),
                "enabling or disabling a pack leaves existing End chunks unchanged");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertLegacyDrownedPackMigrates(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final ServerLevel end = server.getLevel(Level.END);
        final PackRepository packs = EndPacks.repository(server);
        final String legacy = EndPacks.legacyDrownedId(packs);
        final String current = EndPacks.pick(packs, FloodedEnd.DROWNED_PACK).getId();
        final var config =
                new WorldDataConfiguration(
                        new DataPackConfig(List.of("vanilla", legacy), List.of()),
                        FeatureFlags.DEFAULT_FLAGS);
        final EndPacks.LoadedEnd loaded = EndPacks.load(server, packs, config, false);
        helper.assertTrue(
                packs.getSelectedIds().contains(current),
                "a world saved with " + legacy + " selects " + current);
        helper.assertTrue(
                !packs.getSelectedIds().contains(legacy), "the old drowned pack id is replaced");
        helper.assertValueEqual(
                EndOcean.of(loaded.endGenerator()).waterSurfaceY(),
                DROWNED_SURFACE_Y,
                "the migrated world keeps its drowned sea");
        helper.assertTrue(
                loaded.endCity() instanceof EndCityAtSea,
                "the migrated world keeps its flooded End city");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertPackOrderPlacesDrownedLast(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final PackRepository packs = EndPacks.repository(server);
        final String flooded = EndPacks.pick(packs, FloodedEnd.FLOODED_PACK).getId();
        final String drowned = EndPacks.pick(packs, FloodedEnd.DROWNED_PACK).getId();
        packs.setSelected(List.of("vanilla"));
        packs.addPack(flooded);
        packs.addPack(drowned);
        helper.assertValueEqual(
                lastSelected(packs), drowned, "adding drowned after flooded keeps drowned last");
        packs.setSelected(List.of("vanilla"));
        packs.addPack(drowned);
        packs.addPack(flooded);
        helper.assertValueEqual(
                lastSelected(packs),
                drowned,
                "adding flooded after drowned still keeps drowned last");
        helper.assertValueEqual(
                EndPackOrder.drownedAfterFloodedIds(List.of(flooded, drowned)).getLast(),
                drowned,
                "the resource reload order puts drowned last from flooded first");
        helper.assertValueEqual(
                EndPackOrder.drownedAfterFloodedIds(List.of(drowned, flooded)).getLast(),
                drowned,
                "the resource reload order puts drowned last from drowned first");
        helper.succeed();
    }

    private static String lastSelected(final PackRepository packs) {
        String last = "";
        for (final Pack pack : packs.getSelectedPacks()) {
            last = pack.getId();
        }
        return last;
    }

    @ServerGameTest(maxTicks = 100)
    public static void assertGeneratedChunksHoldTheSea(final GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final int surfaceY = EndOcean.of(end.getChunkSource().getGenerator()).waterSurfaceY();
        helper.assertValueEqual(
                surfaceY,
                DROWNED_SURFACE_Y,
                "the GameTest world enables both packs, so drowned wins the live End");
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

    private static void assertDry(
            final GameTestHelper helper,
            final ServerLevel end,
            final NoiseGeneratorSettings settings) {
        final NoiseBasedChunkGenerator generator = EndPacks.generator(end, settings);
        helper.assertTrue(
                !EndOcean.of(generator).flooded(),
                "a world with neither pack has a dry End, not an ocean");
        final NoiseColumn column =
                generator.getBaseColumn(
                        VOID_BLOCK,
                        VOID_BLOCK,
                        end,
                        RandomState.create(
                                end.registryAccess().lookupOrThrow(Registries.NOISE),
                                end.getSeed(),
                                settings));
        for (int y = 0; y <= DROWNED_SURFACE_Y + SURFACE_MARGIN; y++) {
            helper.assertTrue(
                    column.getBlock(y).isAir(),
                    "a dry End column has no water at y=" + y + ", found " + column.getBlock(y));
        }
    }

    private static void assertSea(
            final GameTestHelper helper,
            final ServerLevel end,
            final NoiseGeneratorSettings settings,
            final int surfaceY) {
        final NoiseBasedChunkGenerator generator = EndPacks.generator(end, settings);
        final EndOcean ocean = EndOcean.of(generator);
        helper.assertTrue(ocean.flooded(), "the End generates an ocean");
        helper.assertValueEqual(ocean.waterSurfaceY(), surfaceY, "the sea's surface");
        final NoiseColumn column =
                generator.getBaseColumn(
                        VOID_BLOCK,
                        VOID_BLOCK,
                        end,
                        RandomState.create(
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
