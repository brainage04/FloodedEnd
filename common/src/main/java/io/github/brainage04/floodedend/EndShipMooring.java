package io.github.brainage04.floodedend;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public final class EndShipMooring {
    private static final Identifier SHIP_TEMPLATE =
            Identifier.withDefaultNamespace("end_city/ship");
    private static final int SHIP_DRAFT = 3;

    /**
     * Measured moorings need 1 to 14 blocks; keeping the reach small also keeps a moored ship
     * inside the neighbourhood its city's structure was saved with.
     */
    private static final int MOORING_REACH = 48;

    private static final int MOORING_STEP = 8;
    private static final int MOORING_CLEARANCE = 2;

    private EndShipMooring() {}

    public static void moor(
            final Structure.GenerationContext context,
            final List<StructurePiece> pieces,
            final EndOcean ocean) {
        if (!ocean.flooded()) {
            return;
        }

        final StructureTemplate ship =
                context.structureTemplateManager().getOrCreate(SHIP_TEMPLATE);
        final int keelY = ocean.waterSurfaceY() - SHIP_DRAFT;
        final BoundingBox area = placeableArea(context);
        for (StructurePiece piece : pieces) {
            if (!(piece instanceof TemplateStructurePiece template)
                    || template.template() != ship) {
                continue;
            }

            final BlockPos current = template.templatePosition();
            if (keelY < ocean.bottomY()) {
                warnNoMooring(current, ocean);
                continue;
            }

            final Optional<BlockPos> mooring = findMooring(context, template, keelY, area);
            if (mooring.isEmpty()) {
                warnNoMooring(current, ocean);
                continue;
            }

            final BlockPos target = mooring.get();
            piece.move(
                    target.getX() - current.getX(),
                    target.getY() - current.getY(),
                    target.getZ() - current.getZ());
        }
    }

    private static void warnNoMooring(final BlockPos current, final EndOcean ocean) {
        FloodedEnd.LOGGER.warn(
                "FloodedEnd: no water deep enough for the End ship at {}, {} within {} blocks; it stays at "
                        + "y={} above the End sea, whose surface is y={}.",
                current.getX(),
                current.getZ(),
                MOORING_REACH,
                current.getY(),
                ocean.waterSurfaceY());
    }

    /**
     * Where a moved ship may end up. A chunk only places the pieces of a structure start within
     * {@link ChunkStatus#MAX_STRUCTURE_DISTANCE} chunks of it, so a ship pushed further than that
     * would be placed only as far as the radius reaches and would stand in the world half built. A
     * hull above the build height would be cut off the same way.
     */
    private static BoundingBox placeableArea(final Structure.GenerationContext context) {
        final ChunkPos chunk = context.chunkPos();
        final int x = chunk.getMinBlockX();
        final int z = chunk.getMinBlockZ();
        final int distance = ChunkStatus.MAX_STRUCTURE_DISTANCE * SectionPos.SECTION_SIZE;
        return new BoundingBox(
                x - distance,
                context.heightAccessor().getMinY(),
                z - distance,
                x + SectionPos.SECTION_SIZE - 1 + distance,
                context.heightAccessor().getMaxY(),
                z + SectionPos.SECTION_SIZE - 1 + distance);
    }

    private static boolean inside(final BoundingBox area, final BoundingBox box) {
        return box.minX() >= area.minX()
                && box.maxX() <= area.maxX()
                && box.minY() >= area.minY()
                && box.maxY() <= area.maxY()
                && box.minZ() >= area.minZ()
                && box.maxZ() <= area.maxZ();
    }

    private static Optional<BlockPos> findMooring(
            final Structure.GenerationContext context,
            final TemplateStructurePiece ship,
            final int keelY,
            final BoundingBox area) {
        final BlockPos origin = ship.templatePosition();
        final BoundingBox hull = ship.getBoundingBox();
        final Long2IntOpenHashMap seabed = new Long2IntOpenHashMap();
        seabed.defaultReturnValue(Integer.MIN_VALUE);
        for (int reach = 0; reach <= MOORING_REACH; reach += MOORING_STEP) {
            for (int dz = -reach; dz <= reach; dz += MOORING_STEP) {
                for (int dx = -reach; dx <= reach; dx += MOORING_STEP) {
                    if (reach > 0 && Math.abs(dx) != reach && Math.abs(dz) != reach) {
                        continue;
                    }

                    final BoundingBox moved = hull.moved(dx, keelY - origin.getY(), dz);
                    if (inside(area, moved) && floats(context, seabed, moved, keelY)) {
                        return Optional.of(origin.offset(dx, keelY - origin.getY(), dz));
                    }
                }
            }
        }

        return Optional.empty();
    }

    private static boolean floats(
            final Structure.GenerationContext context,
            final Long2IntOpenHashMap seabed,
            final BoundingBox hull,
            final int keelY) {
        for (int x = hull.minX(); x <= hull.maxX(); x++) {
            for (int z = hull.minZ(); z <= hull.maxZ(); z++) {
                if (seabed(context, seabed, x, z) > keelY - MOORING_CLEARANCE) {
                    return false;
                }
            }
        }

        return true;
    }

    private static int seabed(
            final Structure.GenerationContext context,
            final Long2IntOpenHashMap seabed,
            final int x,
            final int z) {
        final long key = BlockPos.asLong(x, 0, z);
        int height = seabed.get(key);
        if (height == Integer.MIN_VALUE) {
            height =
                    context.chunkGenerator()
                            .getFirstOccupiedHeight(
                                    x,
                                    z,
                                    Heightmap.Types.OCEAN_FLOOR_WG,
                                    context.heightAccessor(),
                                    context.randomState());
            seabed.put(key, height);
        }
        return height;
    }
}
