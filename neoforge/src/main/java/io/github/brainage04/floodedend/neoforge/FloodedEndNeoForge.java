package io.github.brainage04.floodedend.neoforge;

import io.github.brainage04.floodedend.EndCityAtSea;
import io.github.brainage04.floodedend.FloodedEnd;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(FloodedEnd.MOD_ID)
public final class FloodedEndNeoForge {
    public FloodedEndNeoForge(final IEventBus modBus) {
        FloodedEnd.initialize();
        modBus.addListener(
                RegisterEvent.class,
                event ->
                        event.register(
                                Registries.STRUCTURE_TYPE,
                                FloodedEnd.of(EndCityAtSea.NAME),
                                () -> EndCityAtSea.TYPE));
        modBus.addListener(
                AddPackFindersEvent.class,
                event -> {
                    addPack(
                            event,
                            FloodedEnd.FLOODED_PACK,
                            FloodedEnd.FLOODED_PACK_TITLE,
                            Pack.Position.BOTTOM);
                    addPack(
                            event,
                            FloodedEnd.DROWNED_PACK,
                            FloodedEnd.DROWNED_PACK_TITLE,
                            Pack.Position.TOP);
                });
    }

    private static void addPack(
            final AddPackFindersEvent event,
            final String name,
            final Component title,
            final Pack.Position position) {
        event.addPackFinders(
                FloodedEnd.of("resourcepacks/" + name),
                PackType.SERVER_DATA,
                title,
                PackSource.FEATURE,
                false,
                position);
    }
}
