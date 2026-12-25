package io.github.brainage04.floodedend;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.JsonOps;
import io.github.brainage04.floodedend.gametest.ServerGameTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.storage.WorldData;

public final class FloodedEndAssertions {
    private FloodedEndAssertions() {}

    @ServerGameTest
    public static void assertPresetInstallsAnOcean(final GameTestHelper helper) {
        final MinecraftServer server = helper.getLevel().getServer();
        final var feedback = new FloodedEndBehaviorAssertions.Feedback();
        final var source = server.createCommandSourceStack().withSource(feedback);
        try {
            final RegistryOps<JsonElement> ops =
                    RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
            for (EndOceanPreset preset : EndOceanPreset.PRESETS) {
                helper.assertValueEqual(
                        FloodedEndBehaviorAssertions.command(
                                source, "preset apply " + preset.displayName()),
                        1,
                        "the preset command installs " + preset.id());
                final var location =
                        new PackLocationInfo(
                                "floodedend-test",
                                Component.literal("FloodedEnd test"),
                                PackSource.WORLD,
                                Optional.empty());
                try (var pack = new PathPackResources(location, EndOceanPreset.directory(server))) {
                    helper.assertTrue(
                            pack.getMetadataSection(PackMetadataSection.SERVER_TYPE) != null,
                            "Minecraft must decode the installed pack metadata without missing format fields");
                }
                helper.assertTrue(
                        EndOceanPreset.installed(server), "the preset writes real world data");
                final Path ocean =
                        EndOceanPreset.directory(server)
                                .resolve("data/minecraft/worldgen/noise_settings/end.json");
                final NoiseGeneratorSettings settings =
                        NoiseGeneratorSettings.CODEC
                                .parse(
                                        ops,
                                        JsonParser.parseString(
                                                Files.readString(ocean, StandardCharsets.UTF_8)))
                                .getOrThrow(
                                        error ->
                                                new AssertionError(
                                                        "the installed ocean must decode: "
                                                                + error))
                                .value();
                helper.assertValueEqual(
                        settings.seaLevel(), preset.seaLevel(), "the installed preset's sea level");
                helper.assertTrue(
                        settings.defaultFluid().is(Blocks.WATER),
                        "a preset still floods the End with water");
            }
            helper.assertValueEqual(
                    FloodedEndBehaviorAssertions.command(source, "preset list"),
                    2,
                    "list works before restart");
            helper.assertTrue(
                    feedback.contains(
                                    "Preset: installed\nSea Level: 58   Fluid: Water   Aquifers: Off\n")
                            && !feedback.contains("y="),
                    "list distinguishes files on disk from live generation");
            helper.assertTrue(
                    feedback.contains(
                            "It applies to End chunks generated after the next server start."),
                    "apply explains when world generation changes");
            helper.assertTrue(
                    !feedback.contains("installed but turned off")
                            && !feedback.contains("/datapack enable"),
                    "an enabled preset is not reported disabled");
            final WorldData worldData = server.getWorldData();
            final WorldDataConfiguration original = worldData.getDataConfiguration();
            final List<String> disabled = new ArrayList<>(original.dataPacks().getDisabled());
            disabled.add("file/floodedend-preset");
            worldData.setDataConfiguration(
                    new WorldDataConfiguration(
                            new DataPackConfig(original.dataPacks().getEnabled(), disabled),
                            original.enabledFeatures()));
            try {
                helper.assertValueEqual(
                        FloodedEndBehaviorAssertions.command(source, "preset apply moored"),
                        1,
                        "apply still writes a disabled preset");
                helper.assertTrue(
                        feedback.contains("/datapack enable \"file/floodedend-preset\""),
                        "apply says how to enable a preset that /datapack disable switched off");
                helper.assertTrue(
                        !feedback.contains("[FloodedEnd] The preset is disabled"),
                        "the warning belongs to the answer and does not name the mod again");
                for (final String command : List.of("preset apply moored", "preset list")) {
                    final var failures = new FloodedEndBehaviorAssertions.Feedback(false);
                    FloodedEndBehaviorAssertions.command(source.withSource(failures), command);
                    helper.assertTrue(
                            failures.contains("/datapack enable")
                                    && !failures.contains("Preset: installed"),
                            command + " warns a player who has command feedback off");
                }
                FloodedEndBehaviorAssertions.command(source, "preset list");
                helper.assertTrue(
                        feedback.contains("Preset: installed but turned off\n"),
                        "list reports a disabled preset");
            } finally {
                worldData.setDataConfiguration(original);
            }
            helper.assertValueEqual(
                    FloodedEndBehaviorAssertions.command(source, "preset clear"),
                    1,
                    "clear removes an installed preset");
            helper.assertTrue(
                    !Files.exists(EndOceanPreset.directory(server)),
                    "clear removes the whole data pack");
            helper.assertValueEqual(
                    FloodedEndBehaviorAssertions.command(source, "preset clear"),
                    0,
                    "clear fails when no preset exists");
            helper.assertTrue(
                    feedback.contains("No preset is installed."),
                    "an absent preset gets honest feedback");
        } catch (IOException | CommandSyntaxException error) {
            throw new AssertionError("the preset could not be installed or cleared", error);
        } finally {
            try {
                EndOceanPreset.remove(server);
            } catch (IOException error) {
                throw new AssertionError("could not clean up the test preset", error);
            }
        }
        helper.succeed();
    }

    /**
     * A preset applied under Minecraft 26.2 holds 26.2's noise settings, which 26.3 cannot decode;
     * a world carrying it fails to load ("Failed to load datapacks, can't proceed with server
     * load"). The mod rewrites such a pack before the world's data packs are read and keeps its sea
     * level. Both metadata shapes 26.2 builds wrote are covered: {@code pack_format} only (the
     * first 26.2 build) and with {@code min_format}/{@code max_format}.
     */
    @ServerGameTest
    public static void assertStalePresetIsUpgradedBeforeLoading(final GameTestHelper helper) {
        final RegistryOps<JsonElement> ops =
                RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
        Path datapacks = null;
        try {
            final String stale;
            try (var stream =
                    FloodedEndAssertions.class.getResourceAsStream(
                            "/floodedend-gametest/end-26.2-drowned.json")) {
                helper.assertTrue(
                        stream != null, "the 26.2 preset fixture is on the test classpath");
                stale = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            helper.assertTrue(
                    NoiseGeneratorSettings.CODEC
                            .parse(ops, JsonParser.parseString(stale))
                            .isError(),
                    "26.2's noise settings no longer decode, so an unconverted preset would stop the world loading");

            datapacks = Files.createTempDirectory("floodedend-stale-preset");
            final Path root = datapacks.resolve(EndOceanPreset.DIRECTORY);
            final Path ocean = root.resolve("data/minecraft/worldgen/noise_settings/end.json");
            for (String formats :
                    List.of(
                            "\"pack_format\": 107",
                            "\"pack_format\": 107, \"min_format\": 107, \"max_format\": 107")) {
                Files.createDirectories(ocean.getParent());
                Files.writeString(
                        root.resolve("pack.mcmeta"),
                        "{\"pack\": {"
                                + formats
                                + ", \"description\": \"FloodedEnd preset: drowned (End sea level 72)\"}}",
                        StandardCharsets.UTF_8);
                Files.writeString(ocean, stale, StandardCharsets.UTF_8);

                helper.assertValueEqual(
                        EndOceanPreset.upgradeStale(datapacks),
                        Optional.of(EndOceanPreset.DROWNED),
                        "a stale preset is rewritten as the preset with its sea level");
                final var location =
                        new PackLocationInfo(
                                "floodedend-test",
                                Component.literal("FloodedEnd test"),
                                PackSource.WORLD,
                                Optional.empty());
                try (var pack = new PathPackResources(location, root)) {
                    helper.assertTrue(
                            pack.getMetadataSection(PackMetadataSection.SERVER_TYPE) != null,
                            "the rewritten pack metadata decodes");
                }
                final NoiseGeneratorSettings settings =
                        NoiseGeneratorSettings.CODEC
                                .parse(
                                        ops,
                                        JsonParser.parseString(
                                                Files.readString(ocean, StandardCharsets.UTF_8)))
                                .getOrThrow(
                                        error ->
                                                new AssertionError(
                                                        "the rewritten ocean must decode: "
                                                                + error))
                                .value();
                helper.assertValueEqual(
                        settings.seaLevel(), 72, "the rewritten preset keeps its sea level");
                helper.assertTrue(
                        settings.defaultFluid().is(Blocks.WATER),
                        "the rewritten preset still floods the End");
                helper.assertValueEqual(
                        EndOceanPreset.upgradeStale(datapacks),
                        Optional.empty(),
                        "a preset written by this version is left alone");
            }
            helper.assertValueEqual(
                    EndOceanPreset.upgradeStale(datapacks.resolve("missing")),
                    Optional.empty(),
                    "a world without a preset is left alone");
        } catch (IOException error) {
            throw new AssertionError("the stale preset could not be set up or upgraded", error);
        } finally {
            if (datapacks != null) {
                try (var paths = Files.walk(datapacks)) {
                    for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                        Files.delete(path);
                    }
                } catch (IOException error) {
                    throw new AssertionError("could not clean up the stale preset", error);
                }
            }
        }
        helper.succeed();
    }
}
