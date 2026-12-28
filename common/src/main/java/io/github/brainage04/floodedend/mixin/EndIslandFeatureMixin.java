package io.github.brainage04.floodedend.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import io.github.brainage04.floodedend.EndIslandStructures;
import io.github.brainage04.floodedend.EndOcean;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelWriter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.EndIslandFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps a small End island out of the structures already placed around its chunk, the moored ships
 * included. A flooded End and any dimension using another generator keep out of every structure; a
 * dry End keeps out of moored ships and of unchecked chunks that still hold flood water from an
 * earlier save, so a fresh dry End keeps vanilla's free island growth. See {@link
 * EndIslandStructures} for why the island can reach the structures at all.
 */
@Mixin(EndIslandFeature.class)
public class EndIslandFeatureMixin {
    @Inject(method = "place", at = @At("HEAD"))
    private void place$readStructures(
            final WorldGenLevel level,
            final ChunkGenerator generator,
            final RandomSource random,
            final BlockPos origin,
            final CallbackInfoReturnable<Boolean> cir,
            @Share("keepOut") final LocalRef<EndIslandStructures.KeepOut> keepOut) {
        final boolean protectAll =
                !EndOcean.isEndGenerator(generator) || EndOcean.of(generator).flooded();
        keepOut.set(EndIslandStructures.keepOut(level, origin, protectAll));
    }

    @WrapOperation(
            method = "place",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/levelgen/feature/EndIslandFeature;setBlock(Lnet/minecraft/world/level/LevelWriter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void place$keepStructures(
            final EndIslandFeature feature,
            final LevelWriter writer,
            final BlockPos pos,
            final BlockState state,
            final Operation<Void> original,
            @Share("keepOut") final LocalRef<EndIslandStructures.KeepOut> keepOut) {
        if (!keepOut.get().blocks(pos)) {
            original.call(feature, writer, pos, state);
        }
    }
}
