package io.github.brainage04.floodedend.recording.mixin;

import net.minecraft.world.level.levelgen.WorldOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Fabric's client GameTest world is created without structures (TestWorldBuilderImpl,
// setConsistentSettings), whatever server.properties says, and the film needs an End city.
@Mixin(WorldOptions.class)
abstract class WorldOptionsMixin {
    @Inject(method = "generateStructures", at = @At("HEAD"), cancellable = true)
    private void generateStructures$always(final CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }
}
