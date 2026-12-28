package io.github.brainage04.floodedend.mixin;

import io.github.brainage04.floodedend.MooredChunkReferences;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Map;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkAccess.class)
public abstract class ChunkAccessMixin implements MooredChunkReferences {
    @Unique private @Nullable LongSet floodedend$mooredReferences;

    @Unique private boolean floodedend$referencesChecked;

    @Unique private long[] floodedend$legacyFloodWaterLevels = new long[0];

    @Shadow
    public abstract void markUnsaved();

    @Override
    public void floodedend$addMooredReference(final long start) {
        if (this.floodedend$mooredReferences == null) {
            this.floodedend$mooredReferences = new LongOpenHashSet();
        }
        this.floodedend$mooredReferences.add(start);
        this.markUnsaved();
    }

    @Override
    public boolean floodedend$isMooredReference(final long start) {
        return this.floodedend$mooredReferences != null
                && this.floodedend$mooredReferences.contains(start);
    }

    @Override
    public boolean floodedend$referencesChecked() {
        return this.floodedend$referencesChecked;
    }

    @Override
    public void floodedend$setReferencesChecked() {
        this.floodedend$referencesChecked = true;
        this.markUnsaved();
    }

    @Override
    public long[] floodedend$mooredReferences() {
        return this.floodedend$mooredReferences == null
                ? new long[0]
                : this.floodedend$mooredReferences.toLongArray();
    }

    @Inject(method = "setAllReferences", at = @At("HEAD"))
    private void setAllReferences$clearMoored(
            final Map<Structure, LongSet> data, final CallbackInfo ci) {
        this.floodedend$mooredReferences = null;
        this.floodedend$referencesChecked = false;
    }

    @Override
    public void floodedend$setMooredReferences(final long[] starts) {
        this.floodedend$mooredReferences = null;
        for (final long start : starts) {
            this.floodedend$addMooredReference(start);
        }
        this.floodedend$referencesChecked = true;
        this.markUnsaved();
    }

    @Override
    public void floodedend$copyMooredReferences(final MooredChunkReferences source) {
        this.floodedend$mooredReferences = null;
        for (final long start : source.floodedend$mooredReferences()) {
            this.floodedend$addMooredReference(start);
        }
        this.floodedend$referencesChecked = source.floodedend$referencesChecked();
        this.floodedend$legacyFloodWaterLevels = source.floodedend$legacyFloodWaterLevels();
    }

    @Override
    public boolean floodedend$hasLegacyFloodWaterAt(final int minY, final int maxY) {
        for (final long level : this.floodedend$legacyFloodWaterLevels) {
            if (level >= minY && level <= maxY) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void floodedend$setLegacyFloodWaterLevels(final long[] levels) {
        this.floodedend$legacyFloodWaterLevels = levels;
    }

    @Override
    public long[] floodedend$legacyFloodWaterLevels() {
        return this.floodedend$legacyFloodWaterLevels;
    }
}
