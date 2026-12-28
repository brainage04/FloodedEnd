package io.github.brainage04.floodedend.pictures.mixin;

import io.github.brainage04.floodedend.EndCityAtSea;
import io.github.brainage04.floodedend.EndOcean;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.EndCityStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EndCityStructure.class)
public abstract class EndCityStructureMixin {
    @Inject(method = "findGenerationPoint", at = @At("HEAD"), cancellable = true)
    private void findGenerationPoint$useFloodedCity(
            final Structure.GenerationContext context,
            final CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        if (EndOcean.of(context.chunkGenerator()).flooded()) {
            cir.setReturnValue(EndCityAtSea.floodedGenerationPoint(context));
        }
    }
}
