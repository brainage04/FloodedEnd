package io.github.brainage04.floodedend.neoforge;

import io.github.brainage04.floodedend.EndCityAtSea;
import io.github.brainage04.floodedend.FloodedEnd;
import io.github.brainage04.floodedend.command.FloodedEndCommand;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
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
        NeoForge.EVENT_BUS.addListener(
                RegisterCommandsEvent.class,
                event -> FloodedEndCommand.register(event.getDispatcher()));
    }
}
