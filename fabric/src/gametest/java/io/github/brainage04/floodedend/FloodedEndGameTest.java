package io.github.brainage04.floodedend;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class FloodedEndGameTest {
    @GameTest
    public void presetInstallsAnOcean(final GameTestHelper helper) {
        FloodedEndAssertions.assertPresetInstallsAnOcean(helper);
    }

    @GameTest
    public void commandsRespectPermissionsAndReportErrors(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertCommandsRespectPermissionsAndReportErrors(helper);
    }

    @GameTest
    public void generatedOceanAndProbe(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertGeneratedOceanAndProbe(helper);
    }

    @GameTest
    public void probeHandlesDryAndCappedColumns(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertProbeHandlesDryAndCappedColumns(helper);
    }

    @GameTest
    public void shipsMoorAtBothWaterlines(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertShipsMoorAtBothWaterlines(helper);
    }

    @GameTest
    public void cityGenerationPreservesDryVanilla(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertCityGenerationPreservesDryVanilla(helper);
    }

    @GameTest
    public void smallEndIslandsKeepOutOfShips(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertSmallEndIslandsKeepOutOfShips(helper);
    }

    @GameTest
    public void islandKeepsOutOfChunkWhoseStartIsBeyondTheScan(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertIslandKeepsOutOfChunkWhoseStartIsBeyondTheScan(helper);
    }

    @GameTest
    public void stalePresetIsUpgradedBeforeLoading(final GameTestHelper helper) {
        FloodedEndAssertions.assertStalePresetIsUpgradedBeforeLoading(helper);
    }

    @GameTest
    public void mainIslandStaysAboveTheWater(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertMainIslandStaysAboveTheWater(helper);
    }

    @GameTest
    public void endCityOutsideTheEndStaysVanilla(final GameTestHelper helper) {
        FloodedEndGenerationAssertions.assertEndCityOutsideTheEndStaysVanilla(helper);
    }

    @GameTest
    public void shippedEndSettingsFollowVanilla(final GameTestHelper helper) {
        FloodedEndGenerationAssertions.assertShippedEndSettingsFollowVanilla(helper);
    }

    @GameTest
    public void offsetIslandSkipsChunksTheRegionCannotServe(final GameTestHelper helper) {
        EndIslandRegionAssertions.offsetIslandSkipsChunksTheRegionCannotServe(helper);
    }
}
