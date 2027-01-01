package io.github.brainage04.floodedend.mixin;

import io.github.brainage04.floodedend.IMooredEndShip;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EndCityPieces.EndCityPiece.class)
public abstract class EndCityPieceMixin implements IMooredEndShip {
    @Unique private static final String floodedend$mooredTag = "FloodedEndMoored";

    @Unique private boolean floodedend$moored;

    @Override
    public boolean floodedend$moored() {
        return this.floodedend$moored;
    }

    @Override
    public void floodedend$setMoored() {
        this.floodedend$moored = true;
    }

    @Inject(
            method =
                    "addAdditionalSaveData(Lnet/minecraft/world/level/levelgen/structure/pieces/StructurePieceSerializationContext;Lnet/minecraft/nbt/CompoundTag;)V",
            at = @At("TAIL"))
    private void addAdditionalSaveData$saveMoored(
            final StructurePieceSerializationContext context,
            final CompoundTag tag,
            final CallbackInfo ci) {
        if (this.floodedend$moored) {
            tag.putBoolean(floodedend$mooredTag, true);
        }
    }

    @Inject(
            method =
                    "<init>(Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;Lnet/minecraft/nbt/CompoundTag;)V",
            at = @At("RETURN"))
    private void init$loadMoored(
            final StructureTemplateManager manager, final CompoundTag tag, final CallbackInfo ci) {
        this.floodedend$moored = tag.getBooleanOr(floodedend$mooredTag, false);
    }
}
