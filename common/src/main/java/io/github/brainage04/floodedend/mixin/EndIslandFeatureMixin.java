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
 * included. A flooded End keeps out of every structure; a dry End keeps out only of moored ships
 * left in saved chunks after its pack was disabled, so an untouched dry End keeps vanilla's free
 * island growth. See {@link EndIslandStructures} for why the island can reach the structures at
 * all.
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
        keepOut.set(EndIslandStructures.keepOut(level, origin, EndOcean.of(generator).flooded()));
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
        final EndIslandStructures.KeepOut structures = keepOut.get();
        if (structures == null || !structures.blocks(pos)) {
            original.call(feature, writer, pos, state);
        }
    }
}
