package io.github.brainage04.floodedend;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FloodedEnd {
    public static final String MOD_ID = "floodedend";
    public static final String MOD_NAME = "FloodedEnd";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    /** The optional data pack in {@code resourcepacks/drowned}, off unless a player picks it. */
    public static final String DROWNED_PACK = "drowned";

    public static final Component DROWNED_PACK_TITLE = Component.literal("Drowned End");

    private FloodedEnd() {}

    public static void initialize() {
        LOGGER.info("{} initialized: the End generates with its ocean restored.", MOD_NAME);
    }

    public static Identifier of(final String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
