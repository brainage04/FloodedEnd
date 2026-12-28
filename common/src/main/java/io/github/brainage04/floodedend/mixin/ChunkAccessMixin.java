package io.github.brainage04.floodedend.mixin;

import io.github.brainage04.floodedend.MooredChunkReferences;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Map;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkAccess.class)
public abstract class ChunkAccessMixin implements MooredChunkReferences {
    @Unique private final LongSet floodedend$mooredReferences = new LongOpenHashSet();

    @Shadow
    public abstract void markUnsaved();

    @Override
    public void floodedend$addMooredReference(final long start) {
        this.floodedend$mooredReferences.add(start);
        this.markUnsaved();
    }

    @Override
    public boolean floodedend$isMooredReference(final long start) {
        return this.floodedend$mooredReferences.contains(start);
    }

    @Override
    public long[] floodedend$mooredReferences() {
        return this.floodedend$mooredReferences.toLongArray();
    }

    @Inject(method = "setAllReferences", at = @At("HEAD"))
    private void floodedend$clearMooredReferences(
            final Map<Structure, LongSet> data, final CallbackInfo ci) {
        this.floodedend$mooredReferences.clear();
    }

    @Override
    public void floodedend$setMooredReferences(final long[] starts) {
        this.floodedend$mooredReferences.clear();
        for (final long start : starts) {
            this.floodedend$mooredReferences.add(start);
        }
        this.markUnsaved();
    }
}
