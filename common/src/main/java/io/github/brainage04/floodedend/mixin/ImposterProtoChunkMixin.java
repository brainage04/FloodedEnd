package io.github.brainage04.floodedend.mixin;

import io.github.brainage04.floodedend.MooredChunkReferences;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ImposterProtoChunk.class)
public abstract class ImposterProtoChunkMixin implements MooredChunkReferences {
    @Shadow @Final private LevelChunk wrapped;

    @Override
    public void floodedend$addMooredReference(final long start) {
        ((MooredChunkReferences) this.wrapped).floodedend$addMooredReference(start);
    }

    @Override
    public boolean floodedend$isMooredReference(final long start) {
        return ((MooredChunkReferences) this.wrapped).floodedend$isMooredReference(start);
    }

    @Override
    public boolean floodedend$referencesChecked() {
        return ((MooredChunkReferences) this.wrapped).floodedend$referencesChecked();
    }

    @Override
    public void floodedend$setReferencesChecked() {
        ((MooredChunkReferences) this.wrapped).floodedend$setReferencesChecked();
    }

    @Override
    public long[] floodedend$mooredReferences() {
        return ((MooredChunkReferences) this.wrapped).floodedend$mooredReferences();
    }

    @Override
    public void floodedend$setMooredReferences(final long[] starts) {
        ((MooredChunkReferences) this.wrapped).floodedend$setMooredReferences(starts);
    }

    @Override
    public void floodedend$copyMooredReferences(final MooredChunkReferences source) {
        ((MooredChunkReferences) this.wrapped).floodedend$copyMooredReferences(source);
    }
}
