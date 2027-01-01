package io.github.brainage04.floodedend.mixin;

import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(TemplateStructurePiece.class)
public interface ITemplateStructurePieceAccessor {
    @Accessor("templateName")
    String floodedend$templateName();
}
