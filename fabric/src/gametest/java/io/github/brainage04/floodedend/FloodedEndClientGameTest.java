package io.github.brainage04.floodedend;

import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class FloodedEndClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                FloodedEndShowcase.serverProperties(ClientGameTestServers.flatServerProperties()),
                "FloodedEnd showcase",
                server -> server.runOnServer(FloodedEndShowcase::findPlaces),
                server -> FloodedEndShowcase.film(context, server));
    }
}
