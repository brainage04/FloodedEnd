package io.github.brainage04.floodedend;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.WorldDataConfiguration;

/**
 * The two opt-in End packs and their order. When a world enables both, Drowned End always sits
 * above Flooded End in the loaded pack list, because the last selected pack supplies a resource two
 * packs share.
 */
public final class EndPackOrder {
    private static final String LEGACY_DROWNED_PACK = "drowned";

    private EndPackOrder() {}

    public static boolean isFloodedEnd(final String packId) {
        return isPack(packId, FloodedEnd.FLOODED_PACK);
    }

    public static boolean isDrownedEnd(final String packId) {
        return isPack(packId, FloodedEnd.DROWNED_PACK);
    }

    /**
     * Fabric names a built-in pack {@code floodedend:<name>}. NeoForge prefixes the mod and the
     * resource folder, {@code mod/floodedend:resourcepacks/<name>}.
     */
    private static boolean isPack(final String packId, final String packName) {
        return packId.equals(FloodedEnd.MOD_ID + ":" + packName)
                || packId.equals("mod/" + FloodedEnd.MOD_ID + ":resourcepacks/" + packName);
    }

    private static boolean isLegacyDrowned(final String packId) {
        return isPack(packId, LEGACY_DROWNED_PACK);
    }

    /** A world saved while the drowned pack was named {@code drowned} still finds it. */
    public static WorldDataConfiguration migrateLegacy(final WorldDataConfiguration configuration) {
        final DataPackConfig packs = configuration.dataPacks();
        final List<String> enabled = migrateLegacy(packs.getEnabled());
        final List<String> disabled = migrateLegacy(packs.getDisabled());
        if (enabled.equals(packs.getEnabled()) && disabled.equals(packs.getDisabled())) {
            return configuration;
        }

        return new WorldDataConfiguration(
                new DataPackConfig(enabled, disabled), configuration.enabledFeatures());
    }

    private static List<String> migrateLegacy(final List<String> packIds) {
        final List<String> migrated = new ArrayList<>(packIds.size());
        for (final String packId : packIds) {
            final String current =
                    isLegacyDrowned(packId)
                            ? packId.substring(0, packId.length() - LEGACY_DROWNED_PACK.length())
                                    + FloodedEnd.DROWNED_PACK
                            : packId;
            if (!migrated.contains(current)) {
                migrated.add(current);
            }
        }

        return migrated;
    }

    public static List<String> drownedAfterFloodedIds(final Collection<String> packIds) {
        return drownedAfterFlooded(new ArrayList<>(packIds), Function.identity());
    }

    /**
     * The last selected pack wins a resource both packs replace, so drowned must follow flooded.
     * Only their two places swap; every other pack keeps its place.
     */
    public static <T> List<T> drownedAfterFlooded(
            final List<T> packs, final Function<T, String> idOf) {
        int flooded = -1;
        int drowned = -1;
        for (int index = 0; index < packs.size(); index++) {
            final String id = idOf.apply(packs.get(index));
            if (isFloodedEnd(id)) {
                flooded = index;
            } else if (isDrownedEnd(id)) {
                drowned = index;
            }
        }

        if (flooded < 0 || drowned < 0 || drowned > flooded) {
            return packs;
        }

        final List<T> ordered = new ArrayList<>(packs);
        ordered.set(drowned, packs.get(flooded));
        ordered.set(flooded, packs.get(drowned));
        return ordered;
    }
}
