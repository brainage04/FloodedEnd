package io.github.brainage04.floodedend.mixin;

import io.github.brainage04.floodedend.EndIslandStructures;
import io.github.brainage04.floodedend.EndOcean;
import io.github.brainage04.floodedend.IMooredChunkReferences;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Map;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
    @Inject(method = "createReferences", at = @At("TAIL"))
    private void createReferences$markMoored(
            final WorldGenLevel level,
            final StructureManager structureManager,
            final ChunkAccess centerChunk,
            final CallbackInfo ci) {
        if (!EndOcean.isEndGenerator((ChunkGenerator) (Object) this)) {
            return;
        }

        final IMooredChunkReferences marks = (IMooredChunkReferences) centerChunk;
        final ChunkPos center = centerChunk.getPos();
        final int maxX = center.getMaxBlockX();
        final int maxZ = center.getMaxBlockZ();
        for (final Map.Entry<Structure, LongSet> entry :
                centerChunk.getAllReferences().entrySet()) {
            final Structure structure = entry.getKey();
            for (final long reference : entry.getValue()) {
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

                final StructureStart start = startChunk.getStartForStructure(structure);
                if (start != null
                        && start.isValid()
                        && start.getBoundingBox()
                                .intersects(
                                        center.getMinBlockX(), center.getMinBlockZ(), maxX, maxZ)
                        && EndIslandStructures.hasMooredShip(startChunk, start)) {
                    marks.floodedend$addMooredReference(reference);
                }
            }
        }
        if (!centerChunk.getAllReferences().isEmpty()) {
            marks.floodedend$setReferencesChecked();
        }
    }
}
