package io.github.brainage04.floodedend.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.floodedend.MooredChunkReferences;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SerializableChunkData.class)
public abstract class SerializableChunkDataMixin {
    private static final String MOORED_REFERENCES_TAG = "FloodedEndMooredReferences";

    @Shadow @Final private CompoundTag structureData;

    @ModifyReturnValue(method = "copyOf", at = @At("RETURN"))
    private static SerializableChunkData floodedend$saveMooredReferences(
            final SerializableChunkData data, final ServerLevel level, final ChunkAccess chunk) {
        if (chunk instanceof MooredChunkReferences marks) {
            final long[] references = marks.floodedend$mooredReferences();
            if (references.length > 0) {
                data.structureData().putLongArray(MOORED_REFERENCES_TAG, references);
            }
        }
        return data;
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void floodedend$loadMooredReferences(
            final ServerLevel level,
            final PoiManager poiManager,
            final RegionStorageInfo regionInfo,
            final ChunkPos pos,
            final CallbackInfoReturnable<ProtoChunk> cir) {
        final ProtoChunk chunk = cir.getReturnValue();
        if (chunk instanceof MooredChunkReferences marks) {
            final long[] references =
                    this.structureData.getLongArray(MOORED_REFERENCES_TAG).orElse(null);
            if (references != null && references.length > 0) {
                marks.floodedend$setMooredReferences(references);
            }
        }
    }
}
