package io.github.brainage04.floodedend.mixin;

import io.github.brainage04.floodedend.IMooredChunkReferences;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ImposterProtoChunk.class)
public abstract class ImposterProtoChunkMixin implements IMooredChunkReferences {
    @Shadow @Final private LevelChunk wrapped;

    @Override
    public void floodedend$addMooredReference(final long start) {
        ((IMooredChunkReferences) this.wrapped).floodedend$addMooredReference(start);
    }

    @Override
    public boolean floodedend$isMooredReference(final long start) {
        return ((IMooredChunkReferences) this.wrapped).floodedend$isMooredReference(start);
    }

    @Override
    public boolean floodedend$referencesChecked() {
        return ((IMooredChunkReferences) this.wrapped).floodedend$referencesChecked();
    }

    @Override
    public void floodedend$setReferencesChecked() {
        ((IMooredChunkReferences) this.wrapped).floodedend$setReferencesChecked();
    }

    @Override
    public long[] floodedend$mooredReferences() {
        return ((IMooredChunkReferences) this.wrapped).floodedend$mooredReferences();
    }

    @Override
    public void floodedend$setMooredReferences(final long[] starts) {
        ((IMooredChunkReferences) this.wrapped).floodedend$setMooredReferences(starts);
    }

    @Override
    public void floodedend$copyMooredReferences(final IMooredChunkReferences source) {
        ((IMooredChunkReferences) this.wrapped).floodedend$copyMooredReferences(source);
    }

    @Override
    public boolean floodedend$hasLegacyFloodWaterAt(final int minY, final int maxY) {
        return ((IMooredChunkReferences) this.wrapped).floodedend$hasLegacyFloodWaterAt(minY, maxY);
    }

    @Override
    public void floodedend$setLegacyFloodWaterLevels(final long[] levels) {
        ((IMooredChunkReferences) this.wrapped).floodedend$setLegacyFloodWaterLevels(levels);
    }

    @Override
    public long[] floodedend$legacyFloodWaterLevels() {
        return ((IMooredChunkReferences) this.wrapped).floodedend$legacyFloodWaterLevels();
    }
}
