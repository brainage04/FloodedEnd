package io.github.brainage04.floodedend.mixin;

import io.github.brainage04.floodedend.MooredChunkReferences;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
    @Inject(
            method =
                    "<init>(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ProtoChunk;Lnet/minecraft/world/level/chunk/LevelChunk$PostLoadProcessor;)V",
            at = @At("TAIL"))
    private void floodedend$copyMooredReferences(
            final ServerLevel level,
            final ProtoChunk protoChunk,
            final LevelChunk.PostLoadProcessor postLoad,
            final CallbackInfo ci) {
        if (this instanceof MooredChunkReferences target
                && protoChunk instanceof MooredChunkReferences source) {
            target.floodedend$copyMooredReferences(source);
        }
    }
}
