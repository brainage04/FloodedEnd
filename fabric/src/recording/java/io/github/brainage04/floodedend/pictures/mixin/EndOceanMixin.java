package io.github.brainage04.floodedend.pictures.mixin;

import io.github.brainage04.floodedend.EndOcean;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A world has one sea, and the pictures show both side by side in one world. The drowned End is a
// dimension of its own there, whose settings differ from the drowned pack's in their name only.
@Mixin(EndOcean.class)
abstract class EndOceanMixin {
    @Unique
    private static final ResourceKey<NoiseGeneratorSettings> DROWNED =
            ResourceKey.create(
                    Registries.NOISE_SETTINGS,
                    Identifier.fromNamespaceAndPath("floodedend_pictures", "drowned_end"));

    @Inject(method = "generatesFromEndSettings", at = @At("RETURN"), cancellable = true)
    private static void generatesFromEndSettings$drowned(
            final ChunkGenerator generator, final CallbackInfoReturnable<Boolean> cir) {
        if (generator instanceof NoiseBasedChunkGenerator noise && noise.stable(DROWNED)) {
            cir.setReturnValue(true);
        }
    }
}
