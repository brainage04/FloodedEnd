package io.github.brainage04.floodedend.fabric;

import io.github.brainage04.floodedend.EndCityAtSea;
import io.github.brainage04.floodedend.FloodedEnd;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

public final class FloodedEndFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        FloodedEnd.initialize();
        Registry.register(
                BuiltInRegistries.STRUCTURE_TYPE,
                FloodedEnd.of(EndCityAtSea.NAME),
                EndCityAtSea.TYPE);
        registerPack(FloodedEnd.FLOODED_PACK, FloodedEnd.FLOODED_PACK_TITLE);
        registerPack(FloodedEnd.DROWNED_PACK, FloodedEnd.DROWNED_PACK_TITLE);
    }

    private static void registerPack(final String name, final Component title) {
        ResourceLoader.registerBuiltinPack(
                FloodedEnd.of(name),
                FabricLoader.getInstance().getModContainer(FloodedEnd.MOD_ID).orElseThrow(),
                title,
                PackActivationType.NORMAL);
    }
}
