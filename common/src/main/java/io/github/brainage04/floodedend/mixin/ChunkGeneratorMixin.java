package io.github.brainage04.floodedend.mixin;

import io.github.brainage04.floodedend.EndIslandStructures;
import io.github.brainage04.floodedend.MooredChunkReferences;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
    @Inject(method = "createReferences", at = @At("TAIL"))
    private void floodedend$markMooredReferences(
            final WorldGenLevel level,
            final StructureManager structureManager,
            final ChunkAccess centerChunk,
            final CallbackInfo ci) {
        if (!(centerChunk instanceof MooredChunkReferences marks)) {
            return;
        }

        final ChunkPos center = centerChunk.getPos();
        final int minX = center.getMinBlockX();
        final int minZ = center.getMinBlockZ();
        for (final LongSet references : centerChunk.getAllReferences().values()) {
            for (final long reference : references) {
                final int startX = ChunkPos.getX(reference);
                final int startZ = ChunkPos.getZ(reference);
                if (level instanceof WorldGenRegion region && !region.hasChunk(startX, startZ)) {
                    continue;
                }

                final ChunkAccess startChunk =
                        level.getChunk(startX, startZ, ChunkStatus.STRUCTURE_STARTS, false);
                if (startChunk == null) {
                    continue;
                }

                for (final StructureStart start : startChunk.getAllStarts().values()) {
                    if (start.isValid()
                            && start.getBoundingBox().intersects(minX, minZ, minX + 15, minZ + 15)
                            && EndIslandStructures.hasMooredShip(start)) {
                        marks.floodedend$addMooredReference(reference);
                    }
                }
            }
        }
    }
}
