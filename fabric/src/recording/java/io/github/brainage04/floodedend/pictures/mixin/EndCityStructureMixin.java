package io.github.brainage04.floodedend.pictures.mixin;

import io.github.brainage04.floodedend.EndOcean;
import io.github.brainage04.floodedend.EndShipMooring;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.EndCityStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EndCityStructure.class)
public abstract class EndCityStructureMixin {
    @Inject(method = "generatePieces", at = @At("TAIL"))
    private void generatePieces$moorRecordingShips(
            final StructurePiecesBuilder builder,
            final BlockPos startPos,
            final Rotation rotation,
            final Structure.GenerationContext context,
            final CallbackInfo ci) {
        final EndOcean ocean = EndOcean.of(context.chunkGenerator());
        if (ocean.flooded()) {
            EndShipMooring.moor(context, builder.build().pieces(), ocean);
        }
    }
}
