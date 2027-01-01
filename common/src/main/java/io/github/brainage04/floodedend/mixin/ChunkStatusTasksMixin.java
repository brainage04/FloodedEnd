package io.github.brainage04.floodedend.mixin;

import io.github.brainage04.floodedend.EndIslandStructures;
import io.github.brainage04.floodedend.EndOcean;
import io.github.brainage04.floodedend.IMooredChunkReferences;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkStatusTasks.class)
public abstract class ChunkStatusTasksMixin {
    @Inject(method = "buildTerrain", at = @At("HEAD"))
    private static void buildTerrain$resolveLegacyReferences(
            final WorldGenContext context,
            final ChunkStep step,
            final StaticCache2D<GenerationChunkHolder> chunks,
            final ChunkAccess chunk,
            final CallbackInfoReturnable<CompletableFuture<ChunkAccess>> ci) {
        if (!EndOcean.isEndGenerator(context.generator())
                || !(chunk instanceof IMooredChunkReferences marks)
                || marks.floodedend$referencesChecked()
                || chunk.getAllReferences().isEmpty()) {
            return;
        }
        EndIslandStructures.resolveLegacyReferences(
                new WorldGenRegion(context.level(), chunks, step, chunk),
                chunk,
                context.generator());
    }
}
