package io.github.brainage04.floodedend;

import net.minecraft.gametest.framework.GameTestHelper;

public final class FloodedEndNeoForgeGameTests {
    public void presetInstallsAnOcean(final GameTestHelper helper) {
        FloodedEndAssertions.assertPresetInstallsAnOcean(helper);
    }

    public void commandsRespectPermissionsAndReportErrors(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertCommandsRespectPermissionsAndReportErrors(helper);
    }

    public void generatedOceanAndProbe(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertGeneratedOceanAndProbe(helper);
    }

    public void probeHandlesDryAndCappedColumns(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertProbeHandlesDryAndCappedColumns(helper);
    }

    public void shipsMoorAtBothWaterlines(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertShipsMoorAtBothWaterlines(helper);
    }

    public void cityGenerationPreservesDryVanilla(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertCityGenerationPreservesDryVanilla(helper);
    }

    public void smallEndIslandsKeepOutOfShips(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertSmallEndIslandsKeepOutOfShips(helper);
    }

    public void islandKeepsOutOfChunkWhoseStartIsBeyondTheScan(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertIslandKeepsOutOfChunkWhoseStartIsBeyondTheScan(helper);
    }

    public void stalePresetIsUpgradedBeforeLoading(final GameTestHelper helper) {
        FloodedEndAssertions.assertStalePresetIsUpgradedBeforeLoading(helper);
    }

    public void mainIslandStaysAboveTheWater(final GameTestHelper helper) {
        FloodedEndBehaviorAssertions.assertMainIslandStaysAboveTheWater(helper);
    }

    public void endCityOutsideTheEndStaysVanilla(final GameTestHelper helper) {
        FloodedEndGenerationAssertions.assertEndCityOutsideTheEndStaysVanilla(helper);
    }

    public void shippedEndSettingsFollowVanilla(final GameTestHelper helper) {
        FloodedEndGenerationAssertions.assertShippedEndSettingsFollowVanilla(helper);
    }

    public void offsetIslandSkipsChunksTheRegionCannotServe(final GameTestHelper helper) {
        EndIslandRegionAssertions.offsetIslandSkipsChunksTheRegionCannotServe(helper);
    }
}
