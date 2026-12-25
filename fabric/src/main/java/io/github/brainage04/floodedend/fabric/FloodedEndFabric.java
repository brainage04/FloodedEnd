package io.github.brainage04.floodedend.fabric;

import io.github.brainage04.floodedend.EndCityAtSea;
import io.github.brainage04.floodedend.FloodedEnd;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class FloodedEndFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        FloodedEnd.initialize();
        Registry.register(
                BuiltInRegistries.STRUCTURE_TYPE,
                FloodedEnd.of(EndCityAtSea.NAME),
                EndCityAtSea.TYPE);
        ResourceLoader.registerBuiltinPack(
                FloodedEnd.of(FloodedEnd.DROWNED_PACK),
                FabricLoader.getInstance().getModContainer(FloodedEnd.MOD_ID).orElseThrow(),
                FloodedEnd.DROWNED_PACK_TITLE,
                PackActivationType.NORMAL);
    }
}
