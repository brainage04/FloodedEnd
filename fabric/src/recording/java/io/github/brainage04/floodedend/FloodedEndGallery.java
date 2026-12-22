package io.github.brainage04.floodedend;

import io.github.brainage04.minecraftmodconventions.ClientGameTestScenes;
import io.github.brainage04.minecraftmodconventions.GalleryKit;
import io.github.brainage04.minecraftmodconventions.GalleryView;
import io.github.brainage04.minecraftmodconventions.NaturalGallery;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Takes the three store pictures of FloodedEnd. */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class FloodedEndGallery implements FabricClientGameTest {
    private static final GalleryView START = new GalleryView(104.5D, 93.0D, 0.5D, 0.0F, 0.0F);
    private static final GalleryView MAIN_ISLAND =
            new GalleryView(-60.5D, 104.0D, 175.5D, -161.0F, 13.0F);

    // End cities start 1008 blocks from the middle, past the outer ring of void.
    private static final int FIRST_CITY_CHUNK = 64;
    private static final int LAST_CITY_CHUNK = 200;
    private static final int CITY_CHUNK_WIDTH = 60;
    private static final int VIEW_ANGLES = 24;
    private static final double SHIP_DISTANCE = 46.0D;
    private static final double BOAT_DISTANCE = 26.0D;
    private static final int BOAT_TICKS = 20;

    private NaturalGallery gallery;

    @Override
    public void runTest(final ClientGameTestContext context) {
        NaturalGallery.run(context, Difficulty.PEACEFUL, _ -> START, this::takePictures);
    }

    private void takePictures(final NaturalGallery session) {
        gallery = session;
        if (gallery.wants("01-main-island-at-sea")) {
            fly("01-main-island-at-sea", MAIN_ISLAND);
        }
        final boolean ship = gallery.wants("02-end-ship-afloat");
        final boolean boat = gallery.wants("03-sail-to-an-end-ship");
        if (ship || boat) {
            final AABB hull = gallery.server().computeOnServer(server -> findShip(end(server.overworld())));
            if (ship) {
                fly("02-end-ship-afloat", viewOf(hull, SHIP_DISTANCE, 15.0D));
            }
            if (boat) {
                sail("03-sail-to-an-end-ship", viewOf(hull, BOAT_DISTANCE, 1.0D));
            }
        }
    }

    private void fly(final String picture, final GalleryView view) {
        gallery.onServer(
                viewer -> {
                    viewer.setGameMode(GameType.SPECTATOR);
                    enter(viewer, view);
                });
        gallery.look(view, CameraType.FIRST_PERSON);
        gallery.settle();
        gallery.hideHud(true);
        gallery.context().waitTick();
        gallery.capture(picture);
        gallery.hideHud(false);
    }

    private void sail(final String picture, final GalleryView view) {
        gallery.onServer(
                viewer -> {
                    viewer.setGameMode(GameType.SURVIVAL);
                    sailor().equip(viewer);
                    enter(viewer, view);
                    final Entity boat =
                            EntityTypes.OAK_BOAT.create(viewer.level(), EntitySpawnReason.COMMAND);
                    boat.snapTo(view.position().x, view.position().y, view.position().z, view.yaw(), 0.0F);
                    viewer.level().addFreshEntity(boat);
                    ClientGameTestScenes.require(
                            viewer.startRiding(boat, true, false), "The viewer must sit in the boat");
                });
        gallery.look(view, CameraType.THIRD_PERSON_BACK);
        gallery.settle();
        gallery.turnClient(view);
        gallery.context().waitTicks(BOAT_TICKS);
        gallery.clearHud();
        gallery.capture(picture);
        gallery.onServer(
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

    /** The first ship of an End city that lies on the water. */
    private static AABB findShip(final ServerLevel level) {
        final Vec3i size =
                level.getStructureTemplateManager()
                        .getOrCreate(Identifier.withDefaultNamespace("end_city/ship"))
                        .getSize();
        for (int x = FIRST_CITY_CHUNK; x <= LAST_CITY_CHUNK; x++) {
            for (int z = -CITY_CHUNK_WIDTH; z <= CITY_CHUNK_WIDTH; z++) {
                for (StructureStart start :
                        level.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS).getAllStarts().values()) {
                    for (StructurePiece piece : start.getPieces()) {
                        if (piece instanceof TemplateStructurePiece template
                                && template.template().getSize().equals(size)
                                && piece.getBoundingBox().minY() < level.getSeaLevel()) {
                            return AABB.of(piece.getBoundingBox());
                        }
                    }
                }
            }
        }
        throw new AssertionError("No End city ship on the water");
    }

    /** Looks at the ship from the water side: the angle from which most of its hull is in sight. */
    private GalleryView viewOf(final AABB hull, final double distance, final double height) {
        return gallery.server()
                .computeOnServer(
                        server -> {
                            final ServerLevel level = end(server.overworld());
                            final Vec3 centre = hull.getCenter();
                            GalleryView best = null;
                            int bestSeen = 0;
                            for (int step = 0; step < VIEW_ANGLES; step++) {
                                final double angle = step * Math.TAU / VIEW_ANGLES;
                                final Vec3 eye =
                                        new Vec3(
                                                centre.x + Math.cos(angle) * distance,
                                                level.getSeaLevel() + height,
                                                centre.z + Math.sin(angle) * distance);
                                final int seen = visibleCorners(level, eye, hull);
                                if (seen > bestSeen) {
                                    bestSeen = seen;
                                    best =
                                            new GalleryView(
                                                    eye,
                                                    GalleryView.yawTowards(eye, centre),
                                                    GalleryView.pitchTowards(eye, centre));
                                }
                            }
                            ClientGameTestScenes.require(best != null, "No clear view of the ship at " + centre);
                            return best;
                        });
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
