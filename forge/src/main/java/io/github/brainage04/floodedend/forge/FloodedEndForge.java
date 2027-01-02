package io.github.brainage04.floodedend.forge;

import io.github.brainage04.floodedend.EndCityAtSea;
import io.github.brainage04.floodedend.FloodedEnd;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;

@Mod(FloodedEnd.MOD_ID)
public final class FloodedEndForge {
    public FloodedEndForge(final FMLJavaModLoadingContext context) {
        FloodedEnd.initialize();
        RegisterEvent.getBus(context.getModBusGroup())
                .addListener(
                        event ->
                                event.register(
                                        Registries.STRUCTURE_TYPE,
                                        FloodedEnd.of(EndCityAtSea.NAME),
                                        () -> EndCityAtSea.TYPE));
        AddPackFindersEvent.BUS.addListener(FloodedEndForge::addPackFinders);
    }

    private static void addPackFinders(final AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) {
            return;
        }
        final Path packPath =
                ModList.getModFileById(FloodedEnd.MOD_ID)
                        .getFile()
                        .findResource("resourcepacks", FloodedEnd.DROWNED_PACK);
        final PackLocationInfo info =
                new PackLocationInfo(
                        "mod/" + FloodedEnd.MOD_ID + ":resourcepacks/" + FloodedEnd.DROWNED_PACK,
                        FloodedEnd.DROWNED_PACK_TITLE,
                        PackSource.FEATURE,
                        Optional.empty());
        final Pack pack =
                Pack.readMetaAndCreate(
                        info,
                        new PathPackResources.PathResourcesSupplier(packPath),
                        PackType.SERVER_DATA,
                        new PackSelectionConfig(false, Pack.Position.TOP, false));
        if (pack != null) {
            event.addRepositorySource(consumer -> consumer.accept(pack));
        }
    }
}
