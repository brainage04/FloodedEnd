package io.github.brainage04.floodedend;

import io.github.brainage04.minecraftmodconventions.ClientGameTestScenes;
import io.github.brainage04.minecraftmodconventions.GalleryKit;
import io.github.brainage04.minecraftmodconventions.GalleryView;
import io.github.brainage04.minecraftmodconventions.NaturalGallery;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

/** Takes the three store pictures of FloodedEnd. */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class FloodedEndGallery implements FabricClientGameTest {
    private static final GalleryView START = new GalleryView(104.5D, 93.0D, 0.5D, 0.0F, 0.0F);
    private static final GalleryView MAIN_ISLAND =
            new GalleryView(-45.5D, 94.0D, 128.5D, -160.5F, 11.0F);

    // End cities start 1008 blocks from the middle, past the outer ring of void.
    private static final int FIRST_CITY_CHUNK = 64;
    private static final int LAST_CITY_CHUNK = 400;
    private static final int VIEW_ANGLES = 24;
    private static final double SHIP_DISTANCE = 40.0D;
    private static final double BOAT_DISTANCE = 30.0D;
    // Turns the sailor away from the ship, so that neither hides the other.
    private static final float SHIP_ASIDE = 17.0F;
    private static final float BOAT_PITCH = 4.0F;
    private static final int BOAT_TICKS = 20;

    private NaturalGallery gallery;

    @Override
    public void runTest(final ClientGameTestContext context) {
        NaturalGallery.run(context, Difficulty.PEACEFUL, _ -> START, this::takePictures);
    }

    private void takePictures(final NaturalGallery session) {
        this.gallery = session;
        if (this.gallery.wants("01-main-island-at-sea")) {
            this.fly("01-main-island-at-sea", MAIN_ISLAND);
        }
        final boolean ship = this.gallery.wants("02-end-ship-afloat");
        final boolean boat = this.gallery.wants("03-sail-to-an-end-ship");
        if (ship || boat) {
            final AABB hull =
                    this.gallery
                            .server()
                            .computeOnServer(server -> findShip(end(server.overworld())));
            if (ship) {
                this.fly("02-end-ship-afloat", this.viewOf(hull, SHIP_DISTANCE, 13.0D));
            }
            if (boat) {
                this.sail("03-sail-to-an-end-ship", beside(this.viewOf(hull, BOAT_DISTANCE, 0.5D)));
            }
        }
    }

    private void fly(final String picture, final GalleryView view) {
        this.gallery.onServer(
                viewer -> {
                    viewer.setGameMode(GameType.SPECTATOR);
                    enter(viewer, view);
                });
        this.gallery.look(view, CameraType.FIRST_PERSON);
        this.gallery.settle();
        this.gallery.hideHud(true);
        this.gallery.context().waitTick();
        this.gallery.capture(picture);
        this.gallery.hideHud(false);
    }

    private void sail(final String picture, final GalleryView view) {
        this.gallery.onServer(
                viewer -> {
                    viewer.setGameMode(GameType.SURVIVAL);
                    sailor().equip(viewer);
                    enter(viewer, view);
                    final Entity boat =
                            EntityTypes.OAK_BOAT.create(viewer.level(), EntitySpawnReason.COMMAND);
                    boat.snapTo(
                            view.position().x,
                            view.position().y,
                            view.position().z,
                            view.yaw(),
                            0.0F);
                    viewer.level().addFreshEntity(boat);
                    ClientGameTestScenes.require(
                            viewer.startRiding(boat, true, false),
                            "The viewer must sit in the boat");
                });
        this.gallery.look(view, CameraType.THIRD_PERSON_BACK);
        this.gallery.settle();
        this.gallery.turnClient(view);
        this.gallery.context().waitTicks(BOAT_TICKS);
        this.gallery.clearHud();
        this.gallery.capture(picture);
        this.gallery.onServer(
                viewer -> {
                    final Entity boat = viewer.getVehicle();
                    viewer.stopRiding();
                    boat.discard();
                });
    }

    private static ServerLevel end(final ServerLevel level) {
        return level.getServer().getLevel(Level.END);
    }

    private static void enter(final ServerPlayer viewer, final GalleryView view) {
        ClientGameTestScenes.teleport(
                viewer, end(viewer.level()), view.position(), view.yaw(), view.pitch());
    }

    /** The nearest ship of an End city that lies on the water. */
    private static AABB findShip(final ServerLevel level) {
        final StructureTemplate ship =
                level.getStructureTemplateManager()
                        .getOrCreate(Identifier.withDefaultNamespace("end_city/ship"));
        final RandomSpreadStructurePlacement cities =
                (RandomSpreadStructurePlacement)
                        level.registryAccess()
                                .lookupOrThrow(Registries.STRUCTURE_SET)
                                .getOrThrow(BuiltinStructureSets.END_CITIES)
                                .value()
                                .placement();
        final int spacing = cities.spacing();
        int ships = 0;
        for (int ring = FIRST_CITY_CHUNK / spacing; ring <= LAST_CITY_CHUNK / spacing; ring++) {
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z += Math.abs(x) == ring ? 1 : 2 * ring) {
                    final ChunkPos city =
                            cities.getPotentialStructureChunk(
                                    level.getSeed(), x * spacing, z * spacing);
                    for (StructureStart start :
                            level.getChunk(city.x(), city.z(), ChunkStatus.STRUCTURE_STARTS)
                                    .getAllStarts()
                                    .values()) {
                        for (StructurePiece piece : start.getPieces()) {
                            if (piece instanceof TemplateStructurePiece template
                                    && template.template() == ship) {
                                ships++;
                                if (piece.getBoundingBox().minY() < level.getSeaLevel()) {
                                    return AABB.of(piece.getBoundingBox());
                                }
                            }
                        }
                    }
                }
            }
        }
        throw new AssertionError(
                "None of " + ships + " End city ships lies below sea level " + level.getSeaLevel());
    }

    /** Looks at the side of the ship, from the angle at which most of its hull is in sight. */
    private GalleryView viewOf(final AABB hull, final double distance, final double height) {
        return this.gallery
                .server()
                .computeOnServer(
                        server -> {
                            final ServerLevel level = end(server.overworld());
                            final Vec3 centre = hull.getCenter();
                            GalleryView best = null;
                            double bestScore = 0.0D;
                            final boolean alongX = hull.getXsize() > hull.getZsize();
                            for (int step = 0; step < VIEW_ANGLES; step++) {
                                final double angle = step * Math.TAU / VIEW_ANGLES;
                                final Vec3 eye =
                                        new Vec3(
                                                centre.x + Math.cos(angle) * distance,
                                                level.getSeaLevel() + height,
                                                centre.z + Math.sin(angle) * distance);
                                final double fromBow =
                                        Math.abs(alongX ? Math.cos(angle) : Math.sin(angle));
                                final double score =
                                        visibleCorners(level, eye, hull) * (1.0D - 0.6D * fromBow);
                                if (score > bestScore) {
                                    bestScore = score;
                                    best =
                                            new GalleryView(
                                                    eye,
                                                    GalleryView.yawTowards(eye, centre),
                                                    GalleryView.pitchTowards(eye, centre));
                                }
                            }
                            ClientGameTestScenes.require(
                                    best != null, "No clear view of the ship at " + centre);
                            return best;
                        });
    }

    private static GalleryView beside(final GalleryView view) {
        return new GalleryView(view.position(), view.yaw() + SHIP_ASIDE, BOAT_PITCH);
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

    private static GalleryKit sailor() {
        return GalleryKit.wearing(
                        Items.DIAMOND_HELMET,
                        Items.DIAMOND_CHESTPLATE,
                        Items.DIAMOND_LEGGINGS,
                        Items.DIAMOND_BOOTS)
                .hotbar(
                        new ItemStack(Items.DIAMOND_SWORD),
                        new ItemStack(Items.BOW),
                        new ItemStack(Items.DIAMOND_PICKAXE),
                        new ItemStack(Items.ENDER_PEARL, 13),
                        new ItemStack(Items.COOKED_BEEF, 37),
                        new ItemStack(Items.GOLDEN_APPLE, 6),
                        new ItemStack(Items.OAK_BOAT),
                        new ItemStack(Items.END_STONE, 52),
                        new ItemStack(Items.WATER_BUCKET))
                .vitals(20.0F, 18, 33, 0.6F, 0.0F);
    }
}
