package io.github.brainage04.floodedend;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FloodedEnd {
    public static final String MOD_ID = "floodedend";
    public static final String MOD_NAME = "FloodedEnd";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    /** The data pack in {@code resourcepacks/flooded_end}: the sea at level 58. */
    public static final String FLOODED_PACK = "flooded_end";

    /** The data pack in {@code resourcepacks/drowned_end}: the sea at level 72. */
    public static final String DROWNED_PACK = "drowned_end";

    public static final Component FLOODED_PACK_TITLE = Component.literal("Flooded End");
    public static final Component DROWNED_PACK_TITLE = Component.literal("Drowned End");

    private FloodedEnd() {}

    public static void initialize() {
        LOGGER.info(
                "{} initialized: enable the Flooded End or Drowned End data pack for an ocean.",
                MOD_NAME);
    }

    public static Identifier of(final String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
