package io.github.brainage04.floodedend;

import io.github.brainage04.minecraftmodconventions.ClientGameTestScenes;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.GalleryView;
import io.github.brainage04.minecraftmodconventions.NaturalGallery;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Takes the store pictures: the main island and an End city, dry and with each preset. */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class FloodedEndGallery implements FabricClientGameTest {
    /** The same End without the mod's sea, with the sea of the moored preset, and drowned. */
    private static final List<End> ENDS =
            List.of(
                    new End("vanilla", dimension("dry_end"), Integer.MAX_VALUE),
                    new End("flooded", Level.END, EndOceanPreset.MOORED.seaLevel()),
                    new End(
                            "drowned",
                            dimension("drowned_end"),
                            EndOceanPreset.DROWNED.seaLevel()));

    private static final GalleryView START = new GalleryView(104.5D, 93.0D, 0.5D, 0.0F, 0.0F);
    private static final GalleryView MAIN_ISLAND =
            new GalleryView(-45.5D, 94.0D, 128.5D, -160.5F, 11.0F);

    private static final int DRAGON_TIMEOUT_TICKS = 1200;

    /**
     * Complementary fades between its light with and without a dragon by 2/255 every 0.067 seconds
     * (deferred1.glsl:505-517), which takes 8.5 seconds.
     */
    private static final long LIGHT_FADE_MILLIS = 10_000L;

    // End cities start 1008 blocks from the middle, past the outer ring of void.
    private static final int FIRST_CITY_CHUNK = 64;
    private static final int LAST_CITY_CHUNK = 400;
    private static final int VIEW_ANGLES = 24;
    private static final double SHIP_DISTANCE = 45.0D;
    private static final double EYE_ABOVE_SHIP = 6.0D;

    /** Of the eight corners of a ship's hull, how many have to be in sight. */
    private static final int CLEAR_CORNERS = 7;

    private NaturalGallery gallery;

    /** Its ship lies on the sea when it is lower than {@code shipBelow}. */
    private record End(String name, ResourceKey<Level> dimension, int shipBelow) {}

    private record Ship(AABB hull, Vec3 city) {}

    private record Shot(GalleryView view, int corners) {}

    @Override
    public void runTest(final ClientGameTestContext context) {
        NaturalGallery.run(context, Difficulty.PEACEFUL, _ -> START, this::takePictures);
    }

    private void takePictures(final NaturalGallery session) {
        this.gallery = session;
        int number = 1;
        for (final End end : ENDS) {
            final String picture = "%02d-main-island-%s".formatted(number++, end.name());
            if (this.gallery.wants(picture)) {
                this.arrive(end, MAIN_ISLAND);
                this.endDragonFight(end);
                this.take(picture);
            }
        }
        List<GalleryView> ships = null;
        for (int index = 0; index < ENDS.size(); index++) {
            final End end = ENDS.get(index);
            final String picture = "%02d-end-city-%s".formatted(number++, end.name());
            if (this.gallery.wants(picture)) {
                if (ships == null) {
                    ships = this.gallery.server().computeOnServer(FloodedEndGallery::findShips);
                }
                this.arrive(end, ships.get(index));
                this.take(picture);
            }
        }
    }

    private void arrive(final End end, final GalleryView view) {
        this.gallery.onServer(
                viewer -> {
                    viewer.setGameMode(GameType.SPECTATOR);
                    ClientGameTestScenes.teleport(
                            viewer,
                            viewer.level().getServer().getLevel(end.dimension()),
                            view.position(),
                            view.yaw(),
                            view.pitch());
                });
        this.gallery.look(view, CameraType.FIRST_PERSON);
        this.gallery.settle();
    }

    /** The shader dims the light and hides the water while the dragon lives. */
    private void endDragonFight(final End end) {
        ClientGameTestWaits.waitForServer(
                this.gallery.context(),
                this.gallery.server(),
                server -> !server.getLevel(end.dimension()).getDragons().isEmpty(),
                DRAGON_TIMEOUT_TICKS,
                "the dragon of the " + end.name() + " End to appear");
        this.gallery.onServer(
                viewer -> {
                    final ServerLevel level = viewer.level();
                    for (final EnderDragon dragon : List.copyOf(level.getDragons())) {
                        level.getDragonFight().setDragonKilled(dragon);
                        dragon.discard();
                    }
                });
        this.gallery.settle();
    }

    private void take(final String picture) {
        final long arrived = Util.getMillis();
        this.gallery
                .context()
                .waitFor(
                        _ -> Util.getMillis() - arrived >= LIGHT_FADE_MILLIS,
                        ClientGameTestContext.NO_TIMEOUT);
        this.gallery.hideHud(true);
        this.gallery.context().waitTick();
        this.gallery.capture(picture);
        this.gallery.hideHud(false);
    }

    private static ResourceKey<Level> dimension(final String name) {
        return ResourceKey.create(
                Registries.DIMENSION, Identifier.fromNamespaceAndPath("floodedend_pictures", name));
    }

    /** The nearest End city whose ship is in clear view in every End, with a view for each. */
    private static List<GalleryView> findShips(final MinecraftServer server) {
        final RandomSpreadStructurePlacement cities =
                (RandomSpreadStructurePlacement)
                        server.registryAccess()
                                .lookupOrThrow(Registries.STRUCTURE_SET)
                                .getOrThrow(BuiltinStructureSets.END_CITIES)
                                .value()
                                .placement();
        final long seed = server.getLevel(Level.END).getSeed();
        final int spacing = cities.spacing();
        int ships = 0;
        for (int ring = FIRST_CITY_CHUNK / spacing; ring <= LAST_CITY_CHUNK / spacing; ring++) {
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z += Math.abs(x) == ring ? 1 : 2 * ring) {
                    final ChunkPos chunk =
                            cities.getPotentialStructureChunk(seed, x * spacing, z * spacing);
                    final List<Ship> found = shipsAt(server, chunk);
                    if (found.size() < ENDS.size()) {
                        continue;
                    }
                    ships++;
                    final List<GalleryView> views = clearViews(server, found);
                    if (views.size() == ENDS.size()) {
                        return views;
                    }
                }
            }
        }
        throw new AssertionError("None of " + ships + " End cities shows its ship in every End");
    }

    private static List<Ship> shipsAt(final MinecraftServer server, final ChunkPos chunk) {
        final List<Ship> found = new ArrayList<>();
        for (final End end : ENDS) {
            final Ship ship = shipAt(server.getLevel(end.dimension()), chunk);
            if (ship == null || ship.hull().minY >= end.shipBelow()) {
                break;
            }
            found.add(ship);
        }
        return found;
    }

    private static Ship shipAt(final ServerLevel level, final ChunkPos chunk) {
        final StructureTemplate template =
                level.getStructureTemplateManager()
                        .getOrCreate(Identifier.withDefaultNamespace("end_city/ship"));
        for (final StructureStart start :
                level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS)
                        .getAllStarts()
                        .values()) {
            for (final StructurePiece piece : start.getPieces()) {
                if (piece instanceof TemplateStructurePiece part && part.template() == template) {
                    return new Ship(
                            AABB.of(piece.getBoundingBox()),
                            Vec3.atCenterOf(
                                    start.getPieces().getFirst().getBoundingBox().getCenter()));
                }
            }
        }
        return null;
    }

    private static List<GalleryView> clearViews(
            final MinecraftServer server, final List<Ship> ships) {
        final List<GalleryView> views = new ArrayList<>();
        for (int index = 0; index < ENDS.size(); index++) {
            final Shot shot =
                    bestShot(server.getLevel(ENDS.get(index).dimension()), ships.get(index));
            if (shot.corners() < CLEAR_CORNERS) {
                break;
            }
            views.add(shot.view());
        }
        return views;
    }

    /** Looks at the side of the ship, with as much of its hull and its city in sight as it can. */
    private static Shot bestShot(final ServerLevel level, final Ship ship) {
        final AABB hull = ship.hull();
        final Vec3 middle = hull.getCenter();
        final boolean alongX = hull.getXsize() > hull.getZsize();
        final Vec3 toCity = ship.city().subtract(middle).horizontal().normalize();
        Shot best = null;
        double bestScore = -1.0D;
        for (int step = 0; step < VIEW_ANGLES; step++) {
            final double angle = step * Math.TAU / VIEW_ANGLES;
            final Vec3 aside = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            final Vec3 eye = middle.add(aside.scale(SHIP_DISTANCE)).add(0.0D, EYE_ABOVE_SHIP, 0.0D);
            final int corners = visibleCorners(level, eye, hull);
            final double fromBow = Math.abs(alongX ? aside.x : aside.z);
            final double cityBehind = Math.max(0.0D, -aside.dot(toCity));
            final double score = corners * (1.0D - 0.6D * fromBow) * (0.4D + 0.6D * cityBehind);
            if (score > bestScore) {
                bestScore = score;
                best =
                        new Shot(
                                new GalleryView(
                                        eye,
                                        GalleryView.yawTowards(eye, middle),
                                        GalleryView.pitchTowards(eye, middle)),
                                corners);
            }
        }
        return best;
    }

    private static int visibleCorners(final ServerLevel level, final Vec3 eye, final AABB hull) {
        int seen = 0;
        for (double x : new double[] {hull.minX + 2.0D, hull.maxX - 2.0D}) {
            for (double y : new double[] {hull.minY + 6.0D, hull.maxY - 3.0D}) {
                for (double z : new double[] {hull.minZ + 2.0D, hull.maxZ - 2.0D}) {
                    final Vec3 corner = new Vec3(x, y, z);
                    final Vec3 hit =
                            level.clip(
                                            new ClipContext(
                                                    eye,
                                                    corner,
                                                    ClipContext.Block.COLLIDER,
                                                    ClipContext.Fluid.NONE,
                                                    CollisionContext.empty()))
                                    .getLocation();
                    if (hull.inflate(1.0D).contains(hit)) {
                        seen++;
                    }
                }
            }
        }
        return seen;
    }
}
