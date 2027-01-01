package io.github.brainage04.floodedend;

import com.google.gson.JsonParser;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.WorldStem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.util.Util;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.LevelDataAndDimensions;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.validation.DirectoryValidator;

/**
 * The End as a player's world loads it, with the packs they picked. The GameTest world itself turns
 * every available pack on ({@code GameTestServer.java:103-107}), so these helpers build the same
 * fresh pack repo a new world or a restart builds.
 */
final class EndPacks {
    static final String FLOODED_PACK = "flooded_end";
    static final String DROWNED_PACK = "drowned_end";
    static final Identifier END_SETTINGS =
            Identifier.withDefaultNamespace("worldgen/noise_settings/end.json");
    static final Identifier END_CITY =
            Identifier.withDefaultNamespace("worldgen/structure/end_city.json");

    private EndPacks() {}

    /** The packs of a new world in which nothing was picked. */
    static PackRepository ofNewWorld(final MinecraftServer server) {
        final PackRepository packs = repository(server);
        MinecraftServer.configurePackRepository(packs, WorldDataConfiguration.DEFAULT, true, false);
        return packs;
    }

    static PackRepository repository(final MinecraftServer server) {
        final PackRepository packs =
                ServerPacksSource.createPackRepository(
                        server.getWorldPath(LevelResource.DATAPACK_DIR),
                        new DirectoryValidator(_ -> true));
        packs.reload();
        return packs;
    }

    private static boolean matches(final String id, final String name) {
        return id.equals(FloodedEnd.MOD_ID + ":" + name)
                || id.equals("mod/" + FloodedEnd.MOD_ID + ":resourcepacks/" + name);
    }

    static boolean isOceanPack(final String id) {
        return matches(id, FLOODED_PACK) || matches(id, DROWNED_PACK);
    }

    static List<String> withoutOceanPacks(final List<String> ids) {
        return ids.stream().filter(id -> !isOceanPack(id)).toList();
    }

    static List<String> withOceanPacks(
            final MinecraftServer server, final List<String> base, final List<String> names) {
        final PackRepository packs = repository(server);
        final List<String> selected = new ArrayList<>(base);
        for (final String name : names) {
            selected.add(pick(packs, name).getId());
        }
        return selected;
    }

    static Pack pick(final PackRepository packs, final String name) {
        return packs.getAvailablePacks().stream()
                .filter(pack -> matches(pack.getId(), name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Minecraft must list the " + name + " pack"));
    }

    static WorldDataConfiguration config(
            final PackRepository packs, final List<String> enabled, final List<String> disabled) {
        final List<Pack> selected = new ArrayList<>();
        selected.add(Objects.requireNonNull(packs.getPack(BuiltInPackSource.VANILLA_ID)));
        for (final String name : enabled) {
            final Pack pack = pick(packs, name);
            pack.getDefaultPosition().insert(selected, pack, Pack::selectionConfig, false);
        }

        final List<String> disabledIds = new ArrayList<>();
        for (final String name : disabled) {
            disabledIds.add(pick(packs, name).getId());
        }

        return new WorldDataConfiguration(
                new DataPackConfig(selected.stream().map(Pack::getId).toList(), disabledIds),
                FeatureFlags.DEFAULT_FLAGS);
    }

    static PackRepository chosen(
            final MinecraftServer server,
            final boolean existingWorld,
            final List<String> enabled,
            final List<String> disabled) {
        final PackRepository packs = repository(server);
        return chosen(packs, config(packs, enabled, disabled), !existingWorld);
    }

    static PackRepository chosen(
            final PackRepository packs,
            final WorldDataConfiguration config,
            final boolean initMode) {
        MinecraftServer.configurePackRepository(packs, config, initMode, false);
        return packs;
    }

    static PackRepository withSelection(
            final MinecraftServer server, final List<String> enabled, final List<String> disabled) {
        return chosen(server, false, enabled, disabled);
    }

    static PackRepository both(final MinecraftServer server, final List<String> order) {
        return withSelection(server, order, List.of());
    }

    static PackRepository disabled(final MinecraftServer server) {
        return withSelection(server, List.of(), List.of(FLOODED_PACK, DROWNED_PACK));
    }

    static String legacyDrownedId(final PackRepository packs) {
        final String current = pick(packs, DROWNED_PACK).getId();
        return current.substring(0, current.length() - DROWNED_PACK.length()) + "drowned";
    }

    static Structure.GenerationContext context(
            final LoadedEnd loaded, final ServerLevel end, final long seed) {
        return context(loaded.registries(), loaded.endGenerator(), end, seed, new ChunkPos(0, 0));
    }

    static Structure.GenerationContext context(
            final RegistryAccess registries,
            final ChunkGenerator generator,
            final ServerLevel end,
            final long seed,
            final ChunkPos chunkPos) {
        return context(registries, generator, end, seed, chunkPos, biome -> true);
    }

    static Structure.GenerationContext context(
            final RegistryAccess registries,
            final ChunkGenerator generator,
            final ServerLevel end,
            final long seed,
            final ChunkPos chunkPos,
            final Predicate<Holder<Biome>> validBiome) {
        final NoiseBasedChunkGenerator noise = (NoiseBasedChunkGenerator) generator;
        final RandomState randomState =
                RandomState.create(
                        registries.lookupOrThrow(Registries.NOISE),
                        end.getSeed(),
                        noise.generatorSettings().value());
        return new Structure.GenerationContext(
                registries,
                noise,
                noise.getBiomeSource(),
                randomState.createClimateSampler(SamplerContext.builder().enableCaches().build()),
                randomState,
                end.getStructureTemplateManager(),
                seed,
                chunkPos,
                end,
                validBiome);
    }

    static NoiseGeneratorSettings flooded(final ServerLevel end) {
        return settings(end, withSelection(end.getServer(), List.of(FLOODED_PACK), List.of()));
    }

    static NoiseGeneratorSettings drowned(final ServerLevel end) {
        return settings(end, withSelection(end.getServer(), List.of(DROWNED_PACK), List.of()));
    }

    static NoiseGeneratorSettings dry(final ServerLevel end) {
        return settings(end, ofNewWorld(end.getServer()));
    }

    static NoiseGeneratorSettings settings(final ServerLevel end, final PackRepository packs) {
        return readSettings(end, packs);
    }

    static Structure endCity(final ServerLevel end, final PackRepository packs) {
        try (var files =
                        new MultiPackResourceManager(
                                PackType.SERVER_DATA, packs.openAllSelected());
                Reader reader = files.openAsReader(END_CITY)) {
            return Structure.DIRECT_CODEC
                    .parse(
                            RegistryOps.create(JsonOps.INSTANCE, end.registryAccess()),
                            JsonParser.parseReader(reader))
                    .getOrThrow(error -> new AssertionError("the End city decodes: " + error));
        } catch (final IOException error) {
            throw new AssertionError("could not read " + END_CITY, error);
        }
    }

    static NoiseGeneratorSettings readSettings(final ServerLevel end, final PackRepository packs) {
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

    /**
     * Loads a world's registries through the same {@link WorldLoader} path a new world or an
     * existing world's restart takes, before any chunk of it generates.
     */
    static LoadedEnd load(
            final MinecraftServer server,
            final List<String> enabled,
            final List<String> disabled,
            final boolean existingWorld) {
        final PackRepository packs = repository(server);
        final WorldDataConfiguration config = config(packs, enabled, disabled);
        return load(server, packs, config, !existingWorld);
    }

    static LoadedEnd load(
            final MinecraftServer server,
            final PackRepository packs,
            final WorldDataConfiguration config,
            final boolean initMode) {
        final WorldLoader.PackConfig packConfig =
                new WorldLoader.PackConfig(packs, config, false, initMode);
        final WorldLoader.InitConfig initConfig =
                new WorldLoader.InitConfig(
                        packConfig,
                        Commands.CommandSelection.DEDICATED,
                        LevelBasedPermissionSet.OWNER);
        final CompletableFuture<LoadedEnd> future =
                Util.blockUntilDone(
                        mainExecutor ->
                                WorldLoader.load(
                                        initConfig,
                                        context -> {
                                            final WorldDimensions dimensions =
                                                    context.datapackWorldRegistries()
                                                            .lookupOrThrow(Registries.WORLD_PRESET)
                                                            .getOrThrow(WorldPresets.NORMAL)
                                                            .value()
                                                            .createWorldDimensions();
                                            final WorldDimensions.Complete finalDimensions =
                                                    dimensions.bake(
                                                            context.datapackDimensions()
                                                                    .lookupOrThrow(
                                                                            Registries.LEVEL_STEM));
                                            return new WorldLoader.DataLoadOutput<>(
                                                    dimensions,
                                                    finalDimensions.dimensionsRegistryAccess());
                                        },
                                        (resources, managers, registries, cookie) -> {
                                            resources.close();
                                            return new LoadedEnd(
                                                    cookie, registries.compositeAccess());
                                        },
                                        Util.backgroundExecutor(),
                                        mainExecutor));
        return future.join();
    }

    /** A fresh new-world fixture using the selected packs and baked final dimensions. */
    static FixtureStem newWorldStem(
            final MinecraftServer host, final WorldDataConfiguration config) {
        final PackRepository packs = repository(host);
        final long seed = host.getWorldGenSettings().options().seed();
        final CompletableFuture<WorldStem> future =
                Util.blockUntilDone(
                        mainExecutor ->
                                WorldLoader.load(
                                        new WorldLoader.InitConfig(
                                                new WorldLoader.PackConfig(
                                                        packs, config, false, true),
                                                Commands.CommandSelection.DEDICATED,
                                                LevelBasedPermissionSet.OWNER),
                                        context -> {
                                            final Registry<LevelStem> datapackDimensions =
                                                    context.datapackDimensions()
                                                            .lookupOrThrow(Registries.LEVEL_STEM);
                                            final WorldDimensions dimensions =
                                                    context.datapackWorldRegistries()
                                                            .lookupOrThrow(Registries.WORLD_PRESET)
                                                            .getOrThrow(WorldPresets.NORMAL)
                                                            .value()
                                                            .createWorldDimensions();
                                            final WorldDimensions.Complete complete =
                                                    dimensions.bake(datapackDimensions);
                                            final Lifecycle lifecycle =
                                                    complete.lifecycle()
                                                            .add(
                                                                    context.datapackWorldRegistries()
                                                                            .allRegistriesLifecycle());
                                            final LevelSettings settings =
                                                    host.getWorldData()
                                                            .getLevelSettings()
                                                            .withDataConfiguration(
                                                                    context.dataConfiguration());
                                            final PrimaryLevelData levelData =
                                                    new PrimaryLevelData(
                                                            settings,
                                                            complete.specialWorldProperty(),
                                                            lifecycle);
                                            return new WorldLoader.DataLoadOutput<>(
                                                    new LevelDataAndDimensions
                                                            .WorldDataAndGenSettings(
                                                            levelData,
                                                            new WorldGenSettings(
                                                                    new WorldOptions(
                                                                            seed, true, false),
                                                                    dimensions)),
                                                    complete.dimensionsRegistryAccess());
                                        },
                                        WorldStem::new,
                                        Util.backgroundExecutor(),
                                        mainExecutor));
        return new FixtureStem(packs, future.join());
    }

    static FixtureStem stem(
            final MinecraftServer host,
            final WorldDataConfiguration config,
            final LevelStorageSource.LevelStorageAccess access,
            final Dynamic<?> levelDataTag) {
        final PackRepository packs = repository(host);
        final CompletableFuture<WorldStem> future =
                Util.blockUntilDone(
                        mainExecutor ->
                                WorldLoader.load(
                                        new WorldLoader.InitConfig(
                                                new WorldLoader.PackConfig(
                                                        packs, config, false, false),
                                                Commands.CommandSelection.DEDICATED,
                                                LevelBasedPermissionSet.OWNER),
                                        context -> {
                                            final Registry<LevelStem> datapackDimensions =
                                                    context.datapackDimensions()
                                                            .lookupOrThrow(Registries.LEVEL_STEM);
                                            final LevelDataAndDimensions worldData =
                                                    LevelStorageSource.getLevelDataAndDimensions(
                                                            access,
                                                            levelDataTag,
                                                            context.dataConfiguration(),
                                                            datapackDimensions,
                                                            context.datapackWorldRegistries());
                                            final LevelDataAndDimensions.WorldDataAndGenSettings
                                                    saved = worldData.worldDataAndGenSettings();
                                            final WorldGenSettings genSettings =
                                                    new WorldGenSettings(
                                                            new WorldOptions(
                                                                    saved.genSettings()
                                                                            .options()
                                                                            .seed(),
                                                                    true,
                                                                    false),
                                                            saved.genSettings().dimensions());
                                            return new WorldLoader.DataLoadOutput<>(
                                                    new LevelDataAndDimensions
                                                            .WorldDataAndGenSettings(
                                                            saved.data(), genSettings),
                                                    worldData
                                                            .dimensions()
                                                            .dimensionsRegistryAccess());
                                        },
                                        WorldStem::new,
                                        Util.backgroundExecutor(),
                                        mainExecutor));
        return new FixtureStem(packs, future.join());
    }

    record FixtureStem(PackRepository packs, WorldStem stem) implements AutoCloseable {
        RegistryAccess registryAccess() {
            return this.stem.registries().compositeAccess();
        }

        @Override
        public void close() {
            this.stem.close();
        }
    }

    record LoadedEnd(WorldDimensions dimensions, RegistryAccess registries) {
        ChunkGenerator endGenerator() {
            return this.registries
                    .lookupOrThrow(Registries.LEVEL_STEM)
                    .getOrThrow(LevelStem.END)
                    .value()
                    .generator();
        }

        Structure endCity() {
            return this.registries
                    .lookupOrThrow(Registries.STRUCTURE)
                    .getOrThrow(
                            ResourceKey.create(
                                    Registries.STRUCTURE,
                                    Identifier.withDefaultNamespace("end_city")))
                    .value();
        }

        NoiseGeneratorSettings endSettings() {
            return ((NoiseBasedChunkGenerator) this.endGenerator()).generatorSettings().value();
        }
    }

    static NoiseBasedChunkGenerator generator(
            final ServerLevel end, final NoiseGeneratorSettings settings) {
        return new NoiseBasedChunkGenerator(
                end.getChunkSource().getGenerator().getBiomeSource(),
                new MappedRegistry<>(Registries.NOISE_SETTINGS, Lifecycle.stable())
                        .register(NoiseGeneratorSettings.END, settings, RegistrationInfo.BUILT_IN));
    }

    @SuppressWarnings("deprecation") // deprecated-api: the constructor needs this field too
    static NoiseGeneratorSettings withSeaLevel(
            final NoiseGeneratorSettings settings, final int seaLevel) {
        return new NoiseGeneratorSettings(
                settings.noiseSettings(),
                settings.defaultBlock(),
                settings.defaultFluid(),
                settings.noiseRouter(),
                settings.materialRule(),
                settings.spawnTarget(),
                seaLevel,
                settings.disableMobGeneration(),
                settings.aquifers(),
                settings.useLegacyRandomSource(),
                settings.debugFunctions());
    }
}
