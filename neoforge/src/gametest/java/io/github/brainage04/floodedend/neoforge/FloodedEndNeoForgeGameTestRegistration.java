package io.github.brainage04.floodedend.neoforge;

import io.github.brainage04.floodedend.EndIslandRegionAssertions;
import io.github.brainage04.floodedend.FloodedEnd;
import io.github.brainage04.floodedend.FloodedEndAssertions;
import io.github.brainage04.floodedend.FloodedEndBehaviorAssertions;
import io.github.brainage04.floodedend.FloodedEndGenerationAssertions;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Each function needs a matching {@code data/floodedend/test_instance/<name>.json} in this source
 * set's resources.
 */
@EventBusSubscriber(modid = FloodedEnd.MOD_ID)
public final class FloodedEndNeoForgeGameTestRegistration {
    private FloodedEndNeoForgeGameTestRegistration() {}

    @SubscribeEvent
    public static void registerTestFunctions(final RegisterEvent event) {
        register(
                event,
                "preset_installs_an_ocean",
                FloodedEndAssertions::assertPresetInstallsAnOcean);
        register(
                event,
                "stale_preset_is_upgraded_before_loading",
                FloodedEndAssertions::assertStalePresetIsUpgradedBeforeLoading);
        register(
                event,
                "commands_respect_permissions_and_report_errors",
                FloodedEndBehaviorAssertions::assertCommandsRespectPermissionsAndReportErrors);
        register(
                event,
                "generated_ocean_and_probe",
                FloodedEndBehaviorAssertions::assertGeneratedOceanAndProbe);
        register(
                event,
                "main_island_stays_above_the_water",
                FloodedEndBehaviorAssertions::assertMainIslandStaysAboveTheWater);
        register(
                event,
                "probe_handles_dry_and_capped_columns",
                FloodedEndBehaviorAssertions::assertProbeHandlesDryAndCappedColumns);
        register(
                event,
                "ships_moor_at_both_waterlines",
                FloodedEndBehaviorAssertions::assertShipsMoorAtBothWaterlines);
        register(
                event,
                "city_generation_preserves_dry_vanilla",
                FloodedEndBehaviorAssertions::assertCityGenerationPreservesDryVanilla);
        register(
                event,
                "small_end_islands_keep_out_of_ships",
                FloodedEndBehaviorAssertions::assertSmallEndIslandsKeepOutOfShips);
        register(
                event,
                "island_keeps_out_of_chunk_whose_start_is_beyond_the_scan",
                FloodedEndBehaviorAssertions::assertIslandKeepsOutOfChunkWhoseStartIsBeyondTheScan);
        register(
                event,
                "end_city_outside_the_end_stays_vanilla",
                FloodedEndGenerationAssertions::assertEndCityOutsideTheEndStaysVanilla);
        register(
                event,
                "shipped_end_settings_follow_vanilla",
                FloodedEndGenerationAssertions::assertShippedEndSettingsFollowVanilla);
        register(
                event,
                "offset_island_skips_chunks_the_region_cannot_serve",
                EndIslandRegionAssertions::offsetIslandSkipsChunksTheRegionCannotServe);
    }

    private static void register(
            final RegisterEvent event, final String name, final Consumer<GameTestHelper> test) {
        event.register(Registries.TEST_FUNCTION, FloodedEnd.of(name), () -> test);
    }
}
