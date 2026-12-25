package io.github.brainage04.floodedend;

import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

/**
 * The showcase film. {@code floodedend_film:dry_end} is an End with vanilla's own sea settings and
 * the same seed, so each pair shows one place without and with the mod's ocean.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class FloodedEndShowcase {
    private static final ResourceKey<Level> DRY_END =
            ResourceKey.create(
                    Registries.DIMENSION,
                    Identifier.fromNamespaceAndPath("floodedend_film", "dry_end"));
    private static final Identifier SHIP = Identifier.withDefaultNamespace("end_city/ship");
    private static final int RENDER_DISTANCE = 16;
    private static final int LOAD_TIMEOUT_TICKS = 6000;
    private static final int IDLE_TICKS = 5;

    /** The player lets go half a block past the edge and drifts about two blocks further. */
    private static final int WALK_PAST_EDGE = 3;

    private static final double LET_GO_PAST_EDGE = 0.5D;

    private static final double FALL_STEP = 12.0D;
    private static final double HORIZON = 100.0D;

    private static final int COMMAND_TICKS = 14;

    private static final int CITY_SEARCHES = 16;
    private static final int CITY_SEARCH_DISTANCE = 2000;
    private static final int CITY_SEARCH_RADIUS = 60;

    private static final int SHORE_REACH = 200;
    private static final int SHORE_LINES = 48;
    private static final int SHORE_LINE_STEP = 4;

    /** Blocks of solid shore the player walks over before the edge. */
    private static final int SHORE_LAND = 3;

    /** The whole walk fits into one chunk: a step into the next one loads new terrain far away. */
    private static final int SHORE_MAX_SLOPE =
            SectionPos.SECTION_SIZE - 1 - SHORE_LAND - WALK_PAST_EDGE;

    private static final int SHORE_OPEN = 24;

    private static final int WALK_TIMEOUT_TICKS = 200;

    /** A good second of falling, with the island still in view. */
    private static final double FALLEN_Y = 42.0D;

    private static final int TURN_BACK_TICKS = 24;
    private static final double EYE_HEIGHT = 1.62D;
    private static final int GLIDE_START_TICKS = 10;
    private static final int GLIDE_TICKS = 40;

    /** Slow enough that no new chunks come into view during a stage. */
    private static final float GLIDE_SPEED = 0.01F;

    /** A little more than the glide covers at that speed, its start included. */
    private static final double GLIDE_BLOCKS = 12.0D;

    private static final long SETTLED_TICK_NANOS = 10_000_000L;
    private static final double VIEW_DISTANCE = 1.55D;
    private static final double VIEW_HEIGHT = 0.3D;
    private static final Vec3 ISLAND_VIEW = new Vec3(95.5D, 105.0D, 95.5D);
    private static final Vec3 ISLAND_CENTRE = new Vec3(0.5D, 62.0D, 0.5D);

    private static final List<String> FAULTS = new ArrayList<>();

    private static City city;
    private static Shore shore;

    private FloodedEndShowcase() {}

    /** One End city's extent with its ship in both dimensions. */
    private record City(BlockPos origin, BoundingBox extent, Vec3 dryShip, Vec3 mooredShip) {
        double radius() {
            return Math.max(
                            Math.max(this.extent.getXSpan(), this.extent.getZSpan()),
                            this.extent.getYSpan())
                    / 2.0D;
        }

        Vec3 centre() {
            return Vec3.atCenterOf(this.extent.getCenter());
        }
    }

    private record Shore(BlockPos stand, Direction outward, int slope) {
        Vec3 feet() {
            return Vec3.atBottomCenterOf(this.stand);
        }

        /** The first column without land under it, counted from the stand. */
        int edge() {
            return SHORE_LAND + this.slope;
        }

        BlockPos walkEnd() {
            return this.stand.relative(this.outward, this.edge() + WALK_PAST_EDGE);
        }

        boolean isInOneChunk() {
            return SectionPos.blockToSectionCoord(this.stand.getX())
                            == SectionPos.blockToSectionCoord(this.walkEnd().getX())
                    && SectionPos.blockToSectionCoord(this.stand.getZ())
                            == SectionPos.blockToSectionCoord(this.walkEnd().getZ());
        }

        BlockPos sea() {
            return this.stand.relative(this.outward, this.edge() + SHORE_OPEN / 2);
        }
    }

    public static Properties serverProperties(final Properties properties) {
        properties.setProperty("view-distance", Integer.toString(RENDER_DISTANCE));
        properties.setProperty("max-tick-time", "-1");
        return properties;
    }

    /** Finds the city and the shore the film visits, before the client joins. */
    public static void findPlaces(final MinecraftServer server) {
        final ServerLevel wet = server.getLevel(Level.END);
        final ServerLevel dry = server.getLevel(DRY_END);
        check(dry != null, "The dry End must exist");
        for (int search = 0; search < CITY_SEARCHES; search++) {
            final double angle = 2.0D * Math.PI * search / CITY_SEARCHES;
            final City found =
                    findCity(
                            wet,
                            dry,
                            BlockPos.containing(
                                    Math.cos(angle) * CITY_SEARCH_DISTANCE,
                                    0.0D,
                                    Math.sin(angle) * CITY_SEARCH_DISTANCE));
            if (found != null && (city == null || found.radius() < city.radius())) {
                city = found;
            }
        }
        check(city != null, "No End city with a moored ship was found");
        shore = findShore(wet, dry, city.origin());
    }

    private static City findCity(
            final ServerLevel wet, final ServerLevel dry, final BlockPos around) {
        final Holder<Structure> structure =
                wet.registryAccess()
                        .lookupOrThrow(Registries.STRUCTURE)
                        .getOrThrow(BuiltinStructures.END_CITY);
        final var found =
                wet.getChunkSource()
                        .getGenerator()
                        .findNearestMapStructure(
                                wet,
                                HolderSet.direct(structure),
                                around,
                                CITY_SEARCH_RADIUS,
                                false);
        if (found == null) {
            return null;
        }
        final BlockPos origin = found.getFirst();
        final StructureStart moored = start(wet, structure.value(), origin);
        final StructureStart vanilla = start(dry, structure.value(), origin);
        final BoundingBox mooredShip = ship(wet, moored);
        final BoundingBox dryShip = ship(dry, vanilla);
        if (mooredShip == null
                || dryShip == null
                || mooredShip.minY() > EndOceanPreset.MOORED.seaLevel()) {
            return null;
        }
        return new City(
                origin,
                BoundingBox.encapsulating(moored.getBoundingBox(), vanilla.getBoundingBox()),
                Vec3.atCenterOf(dryShip.getCenter()),
                Vec3.atCenterOf(mooredShip.getCenter()));
    }

    private static StructureStart start(
            final ServerLevel level, final Structure structure, final BlockPos origin) {
        return level.getChunk(origin.getX() >> 4, origin.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS)
                .getStartForStructure(structure);
    }

    private static BoundingBox ship(final ServerLevel level, final StructureStart start) {
        if (start == null) {
            return null;
        }
        final StructureTemplate template = level.getStructureTemplateManager().getOrCreate(SHIP);
        for (final StructurePiece piece : start.getPieces()) {
            if (piece instanceof TemplateStructurePiece part && part.template() == template) {
                return piece.getBoundingBox();
            }
        }
        return null;
    }

    /** The island edge near the city with the shortest slope down to open water. */
    private static Shore findShore(
            final ServerLevel wet, final ServerLevel dry, final BlockPos origin) {
        Shore best = null;
        for (int line = 0; line < SHORE_LINES; line++) {
            final int offset = (line % 2 == 0 ? 1 : -1) * ((line + 1) / 2) * SHORE_LINE_STEP;
            for (final Direction outward : Direction.Plane.HORIZONTAL) {
                final BlockPos from = origin.relative(outward.getClockWise(), offset);
                for (int distance = 0; distance < SHORE_REACH; distance++) {
                    final BlockPos edge = from.relative(outward, distance);
                    final int most = best == null ? SHORE_MAX_SLOPE : best.slope() - 1;
                    final int slope = slope(dry, edge, outward, true);
                    if (slope > most) {
                        continue;
                    }
                    final int built = slope(dry, edge, outward, false);
                    if (built > most || slope(wet, edge, outward, false) > most) {
                        continue;
                    }
                    final Shore found =
                            new Shore(edge.atY(height(dry, edge, false)), outward, built);
                    if (found.isInOneChunk()) {
                        best = found;
                    }
                }
            }
        }
        check(
                best != null,
                "No island edge near " + origin + " drops into open water within one chunk");
        return best;
    }

    /**
     * How many blocks the ground falls away after a few blocks of dry land, until there is only sea
     * or void. {@link Integer#MAX_VALUE} when the ground rises, the land is too short or the open
     * part is too narrow.
     */
    private static int slope(
            final ServerLevel level,
            final BlockPos from,
            final Direction outward,
            final boolean noiseOnly) {
        int previous = Integer.MAX_VALUE;
        int slope = 0;
        for (int step = 0; step < SHORE_LAND + slope + SHORE_OPEN; step++) {
            final int height = height(level, from.relative(outward, step), noiseOnly);
            if (height > previous
                    || step < SHORE_LAND && height <= EndOceanPreset.MOORED.seaLevel()
                    || slope > SHORE_MAX_SLOPE) {
                return Integer.MAX_VALUE;
            }
            if (step >= SHORE_LAND && height > level.getMinY()) {
                slope++;
            }
            previous = height;
        }
        return slope;
    }

    private static int height(
            final ServerLevel level, final BlockPos column, final boolean noiseOnly) {
        if (noiseOnly) {
            return level.getChunkSource()
                    .getGenerator()
                    .getFirstFreeHeight(
                            column.getX(),
                            column.getZ(),
                            Heightmap.Types.OCEAN_FLOOR_WG,
                            level,
                            level.getChunkSource().randomState());
        }
        level.getChunk(column.getX() >> 4, column.getZ() >> 4);
        return level.getHeight(Heightmap.Types.OCEAN_FLOOR, column.getX(), column.getZ());
    }

    public static void film(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        ClientGameTestStages.allowSettingForTake(
                context, "renderDistance", "an End city and its ship need this distance to fit");
        context.runOnClient(
                client -> {
                    client.options.renderDistance().set(RENDER_DISTANCE);
                    // The server sends chunks only out to the distance the client last told it.
                    client.options.broadcastOptions();
                });
        server.runOnServer(
                s ->
                        s.getCommands()
                                .performPrefixedCommand(
                                        s.createCommandSourceStack().withSuppressedOutput(),
                                        "op " + player(s).getScoreboardName()));

        final Vec3 walkEnd = Vec3.atBottomCenterOf(shore.walkEnd());
        arrive(context, server, DRY_END, shore.feet(), shoreView(), false, fallFrom(walkEnd));
        String id = "floodedend.shore_dry";
        startStage(context, id, "The End without FloodedEnd", "Off the island is only the void");
        walkOffTheEdge(context, client -> client.player.getY() < FALLEN_Y);
        endStage(context, id);

        final Vec3 surface =
                walkEnd.with(Direction.Axis.Y, EndOceanPreset.MOORED.seaLevel() + 1.0D);
        arrive(
                context,
                server,
                Level.END,
                shore.feet(),
                shoreView(),
                false,
                List.of(walkEnd, surface));
        id = "floodedend.shore_flooded";
        startStage(context, id, "The End with FloodedEnd", "Off the same island is the sea");
        walkOffTheEdge(context, client -> client.player.isInWater());
        context.getInput().holdKey(options -> options.keyJump);
        ClientGameTestPlayerActions.turnTowards(
                context, shore.feet().add(0.0D, EYE_HEIGHT, 0.0D), TURN_BACK_TICKS);
        server.runOnServer(
                s ->
                        check(
                                player(s)
                                        .level()
                                        .getFluidState(player(s).blockPosition().below())
                                        .is(FluidTags.WATER),
                                "The player must swim in the sea"));
        climbTheShore(context);
        endStage(context, id);

        final Vec3 viewpoint = cityView();
        arrive(context, server, DRY_END, viewpoint, city.centre(), true, List.of());
        id = "floodedend.ship_dry";
        glide(context, id, "An End ship without FloodedEnd", "It hangs in the sky by its city");

        arrive(context, server, Level.END, viewpoint, city.centre(), true, List.of());
        id = "floodedend.ship_moored";
        glide(context, id, "The same ship with FloodedEnd", "It floats on the sea");

        arrive(context, server, Level.END, ISLAND_VIEW, ISLAND_CENTRE, true, List.of());
        id = "floodedend.main_island";
        glide(context, id, "The main island", "The ground, pillars and exit portal stay dry");

        arrive(context, server, Level.END, shore.feet(), shoreView(), false, List.of());
        final BlockPos sea = shore.sea();
        command(
                context,
                "floodedend.status",
                "/floodedend status",
                "Shows the End's sea level and fluid",
                "floodedend status",
                "The End: sea level 58");
        command(
                context,
                "floodedend.probe",
                "/floodedend probe",
                "Measures the water at any column",
                "floodedend probe " + sea.getX() + " " + sea.getZ(),
                "blocks of Water");
        command(
                context,
                "floodedend.preset_apply",
                "/floodedend preset apply drowned",
                "New chunks get a higher sea after a restart",
                "floodedend preset apply drowned",
                "Installed the drowned preset");
        command(
                context,
                "floodedend.preset_clear",
                "/floodedend preset clear",
                "Goes back to the normal sea level",
                "floodedend preset clear",
                "Cleared the preset");
        check(FAULTS.isEmpty(), String.join("\n", FAULTS));
    }

    /**
     * Flies towards the view, already moving when the stage starts and still moving when it ends.
     */
    private static void glide(
            final ClientGameTestContext context,
            final String id,
            final String title,
            final String subtitle) {
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(GLIDE_START_TICKS);
        final ChunkPos start = context.computeOnClient(client -> client.player.chunkPosition());
        startStage(context, id, title, subtitle);
        context.waitTicks(GLIDE_TICKS);
        endStage(context, id);
        if (!context.computeOnClient(client -> client.player.chunkPosition()).equals(start)) {
            FAULTS.add(id + ": the glide leaves its chunk, so GLIDE_BLOCKS is too small");
        }
        context.getInput().releaseKey(options -> options.keyUp);
    }

    private static void command(
            final ClientGameTestContext context,
            final String id,
            final String title,
            final String subtitle,
            final String command,
            final String answer) {
        ClientGameTestCommands.clearChat(context);
        startStage(context, id, title, subtitle);
        ClientGameTestStages.hold(
                () -> ClientGameTestCommands.typeCommand(context, command, COMMAND_TICKS));
        ClientGameTestCommands.awaitChat(context, answer);
        endStage(context, id);
    }

    private static void walkOffTheEdge(
            final ClientGameTestContext context, final Predicate<Minecraft> arrived) {
        final double letGo = shore.edge() + LET_GO_PAST_EDGE;
        context.getInput().holdKey(options -> options.keyUp);
        context.waitFor(client -> walked(client) >= letGo, WALK_TIMEOUT_TICKS);
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitFor(arrived::test, WALK_TIMEOUT_TICKS);
    }

    /** Almost level, so that the next island stays in the picture through the fall. */
    /** Ends the scene on land, because a swimmer bobs up and down on the spot. */
    private static void climbTheShore(final ClientGameTestContext context) {
        context.getInput().holdKey(options -> options.keyUp);
        context.waitFor(
                client -> client.player.onGround() && !client.player.isInWater(),
                WALK_TIMEOUT_TICKS);
        context.waitFor(client -> walked(client) <= SHORE_LAND / 2.0D, WALK_TIMEOUT_TICKS);
        context.getInput().releaseKey(options -> options.keyJump);
        context.getInput().releaseKey(options -> options.keyUp);
    }

    /** Blocks from the stand towards the sea. */
    private static double walked(final Minecraft client) {
        return client.player.position().subtract(shore.feet()).get(shore.outward().getAxis())
                * shore.outward().getAxisDirection().getStep();
    }

    private static Vec3 shoreView() {
        return Vec3.atCenterOf(shore.sea()).with(Direction.Axis.Y, shore.stand().getY());
    }

    /** Beside the city, far enough away that it and both places of its ship fit in the frame. */
    private static Vec3 cityView() {
        final Vec3 across = city.mooredShip().subtract(city.centre()).multiply(1.0D, 0.0D, 1.0D);
        final Vec3 side = new Vec3(-across.z, 0.0D, across.x).normalize();
        final double distance = city.radius() * VIEW_DISTANCE;
        return city.centre().add(side.scale(distance)).add(0.0D, distance * VIEW_HEIGHT, 0.0D);
    }

    private static void arrive(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final ResourceKey<Level> dimension,
            final Vec3 stand,
            final Vec3 view,
            final boolean flying,
            final List<Vec3> path) {
        // A film may load terrain between two scenes only when it changes dimension (rule R13).
        if (context.computeOnClient(client -> client.level.dimension() == dimension)) {
            server.runOnServer(
                    s -> {
                        final BlockPos spawn = s.overworld().getRespawnData().pos();
                        player(s)
                                .teleportTo(
                                        s.overworld(),
                                        spawn.getX(),
                                        spawn.getY(),
                                        spawn.getZ(),
                                        Set.of(),
                                        0.0F,
                                        0.0F,
                                        true);
                    });
            context.waitFor(
                    client -> client.level != null && client.level.dimension() == Level.OVERWORLD,
                    LOAD_TIMEOUT_TICKS);
        }
        // A chunk is first drawn when the camera can see it, so it looks round along the path
        // first.
        final Vec3 begin = flying ? glideStart(stand, view) : stand;
        final List<Vec3> points = new ArrayList<>(path);
        points.add(begin);
        for (final Vec3 point : points) {
            place(context, server, dimension, point, true);
            for (final Direction side : Direction.values()) {
                if (side != Direction.UP) {
                    ClientGameTestPlayerActions.lookAt(context, point.relative(side, HORIZON));
                    ClientGameTestWaits.waitForWholeView(context, IDLE_TICKS, LOAD_TIMEOUT_TICKS);
                }
            }
        }
        place(context, server, dimension, begin, flying);
        ClientGameTestPlayerActions.lookAt(context, view);
        ClientGameTestWaits.waitForWholeView(context, IDLE_TICKS, LOAD_TIMEOUT_TICKS);
        ClientGameTestWaits.waitForServer(
                context,
                server,
                s -> s.getAverageTickTimeNanos() < SETTLED_TICK_NANOS,
                LOAD_TIMEOUT_TICKS,
                "the server to finish generating the view");
        ClientGameTestCommands.clearChat(context);
        context.waitTicks(2);
    }

    /** Points down the fall, from the height of the shore. */
    private static List<Vec3> fallFrom(final Vec3 edge) {
        final List<Vec3> points = new ArrayList<>();
        for (double y = edge.y; y > FALLEN_Y; y -= FALL_STEP) {
            points.add(edge.with(Direction.Axis.Y, y));
        }
        points.add(edge.with(Direction.Axis.Y, FALLEN_Y));
        return points;
    }

    /** Beside {@code stand}, so that the glide stays in one chunk and no terrain loads in it. */
    private static Vec3 glideStart(final Vec3 stand, final Vec3 view) {
        final Vec3 way =
                view.subtract(stand).multiply(1.0D, 0.0D, 1.0D).normalize().scale(GLIDE_BLOCKS);
        return new Vec3(glideStart(stand.x, way.x), stand.y, glideStart(stand.z, way.z));
    }

    private static double glideStart(final double from, final double way) {
        final double chunk = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(from));
        return Math.clamp(
                from,
                chunk + Math.max(0.0D, -way) + 0.5D,
                chunk + SectionPos.SECTION_SIZE - Math.max(0.0D, way) - 0.5D);
    }

    private static void place(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final ResourceKey<Level> dimension,
            final Vec3 stand,
            final boolean flying) {
        server.runOnServer(
                s -> {
                    final ServerPlayer player = player(s);
                    final ServerLevel level = s.getLevel(dimension);
                    player.setGameMode(flying ? GameType.CREATIVE : GameType.SURVIVAL);
                    player.setHealth(player.getMaxHealth());
                    player.resetFallDistance();
                    player.setDeltaMovement(Vec3.ZERO);
                    player.teleportTo(level, stand.x, stand.y, stand.z, Set.of(), 0.0F, 0.0F, true);
                    player.getAbilities().flying = flying;
                    player.getAbilities().setFlyingSpeed(GLIDE_SPEED);
                    player.onUpdateAbilities();
                });
        context.waitFor(
                client ->
                        client.level != null
                                && client.level.dimension() == dimension
                                && client.gui.screen() == null
                                && client.player.position().distanceTo(stand) < 0.5D
                                // A teleport to the same place still turns the player, so it must
                                // have arrived before the camera is aimed.
                                && client.player.getYRot() == 0.0F
                                && client.player.getXRot() == 0.0F,
                LOAD_TIMEOUT_TICKS);
    }

    /** A run takes long, so it reports the faults of every scene together. */
    private static void endStage(final ClientGameTestContext context, final String id) {
        try {
            ClientGameTestStages.endStage(context, id);
        } catch (final AssertionError fault) {
            FAULTS.add(id + ": " + fault.getMessage());
        }
    }

    private static void startStage(
            final ClientGameTestContext context,
            final String id,
            final String title,
            final String subtitle) {
        ClientGameTestStages.markStage(id);
        ClientGameTestRecorder.showStep(context, id, title, subtitle);
    }

    private static ServerPlayer player(final MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
