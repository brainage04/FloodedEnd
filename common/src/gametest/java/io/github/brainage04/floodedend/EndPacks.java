package io.github.brainage04.floodedend;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.validation.DirectoryValidator;

/**
 * The End as a player's world loads it, with and without the drowned pack. The GameTest world
 * itself turns every pack on, in an order that differs between the loaders.
 */
final class EndPacks {
    static final Identifier END_SETTINGS =
            Identifier.withDefaultNamespace("worldgen/noise_settings/end.json");

    private EndPacks() {}

    /** The packs of a new world in which nothing was picked. */
    static PackRepository ofNewWorld(final MinecraftServer server) {
        final PackRepository packs =
                ServerPacksSource.createPackRepository(
                        server.getWorldPath(LevelResource.DATAPACK_DIR),
                        new DirectoryValidator(_ -> true));
        MinecraftServer.configurePackRepository(packs, WorldDataConfiguration.DEFAULT, true, false);
        return packs;
    }

    static Pack drownedPack(final PackRepository packs) {
        return packs.getAvailablePacks().stream()
                .filter(pack -> pack.getId().endsWith("drowned"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Minecraft must list the drowned pack"));
    }

    static NoiseGeneratorSettings shipped(final ServerLevel end) {
        return settings(end, ofNewWorld(end.getServer()));
    }

    /** Picks the pack the way {@code /datapack enable} and the world creation screen do. */
    static NoiseGeneratorSettings drowned(final ServerLevel end) {
        final PackRepository packs = ofNewWorld(end.getServer());
        final Pack drowned = drownedPack(packs);
        final List<Pack> selected = new ArrayList<>(packs.getSelectedPacks());
        drowned.getDefaultPosition().insert(selected, drowned, Pack::selectionConfig, false);
        packs.setSelected(selected.stream().map(Pack::getId).toList());
        return settings(end, packs);
    }

    static NoiseGeneratorSettings withSeaLevel(
            final NoiseGeneratorSettings settings, final int seaLevel) {
        return withFluidAndRange(
                settings,
                settings.defaultFluid(),
                settings.noiseSettings().minY(),
                settings.noiseSettings().height(),
                seaLevel);
    }

    @SuppressWarnings("deprecation") // deprecated-api: the constructor needs this field too
    static NoiseGeneratorSettings withFluidAndRange(
            final NoiseGeneratorSettings settings,
            final BlockState fluid,
            final int minY,
            final int height,
            final int seaLevel) {
        return new NoiseGeneratorSettings(
                new NoiseSettings(minY, height),
                settings.defaultBlock(),
                fluid,
                settings.noiseRouter(),
                settings.materialRule(),
                settings.spawnTarget(),
                seaLevel,
                settings.disableMobGeneration(),
                settings.aquifers(),
                settings.useLegacyRandomSource(),
                settings.debugFunctions());
    }

    static NoiseBasedChunkGenerator generator(
            final ServerLevel end, final NoiseGeneratorSettings settings) {
        return new NoiseBasedChunkGenerator(
                end.getChunkSource().getGenerator().getBiomeSource(),
                new MappedRegistry<>(Registries.NOISE_SETTINGS, Lifecycle.stable())
                        .register(NoiseGeneratorSettings.END, settings, RegistrationInfo.BUILT_IN));
    }

    private static NoiseGeneratorSettings settings(
            final ServerLevel end, final PackRepository packs) {
        try (var files =
                        new MultiPackResourceManager(
                                PackType.SERVER_DATA, packs.openAllSelected());
                Reader reader = files.openAsReader(END_SETTINGS)) {
            return NoiseGeneratorSettings.DIRECT_CODEC
                    .parse(
                            RegistryOps.create(JsonOps.INSTANCE, end.registryAccess()),
                            JsonParser.parseReader(reader))
                    .getOrThrow(error -> new AssertionError("the End's settings decode: " + error));
        } catch (final IOException error) {
            throw new AssertionError("could not read " + END_SETTINGS, error);
        }
    }
}
