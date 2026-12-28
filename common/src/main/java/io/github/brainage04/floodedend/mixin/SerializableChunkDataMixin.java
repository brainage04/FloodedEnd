package io.github.brainage04.floodedend.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.floodedend.EndIslandStructures;
import io.github.brainage04.floodedend.EndOcean;
import io.github.brainage04.floodedend.IMooredChunkReferences;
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
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SerializableChunkData.class)
public abstract class SerializableChunkDataMixin {
    @Unique
    private static final String floodedend$mooredReferencesTag = "FloodedEndMooredReferences";

    @Shadow @Final private CompoundTag structureData;

    @ModifyReturnValue(method = "copyOf", at = @At("RETURN"))
    private static SerializableChunkData copyOf$saveMooredReferences(
            final SerializableChunkData data, final ServerLevel level, final ChunkAccess chunk) {
        if (chunk instanceof IMooredChunkReferences marks && marks.floodedend$referencesChecked()) {
            data.structureData()
                    .putLongArray(
                            floodedend$mooredReferencesTag, marks.floodedend$mooredReferences());
        }
        return data;
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void read$loadMooredReferences(
            final ServerLevel level,
            final PoiManager poiManager,
            final RegionStorageInfo regionInfo,
            final ChunkPos pos,
            final CallbackInfoReturnable<ProtoChunk> cir) {
        final ProtoChunk chunk = cir.getReturnValue();
        if (chunk instanceof IMooredChunkReferences marks) {
            final var references = this.structureData.getLongArray(floodedend$mooredReferencesTag);
            if (references.isPresent()) {
                marks.floodedend$setMooredReferences(references.get());
            }
        }
        if (EndOcean.isEndGenerator(level.getChunkSource().getGenerator())
                && (!chunk.getAllStarts().isEmpty() || !chunk.getAllReferences().isEmpty())) {
            EndIslandStructures.recordLegacyFloodWater(chunk);
        }
    }
}
