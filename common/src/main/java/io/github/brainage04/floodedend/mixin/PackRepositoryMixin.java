package io.github.brainage04.floodedend.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.brainage04.floodedend.EndPackOrder;
import java.util.List;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PackRepository.class)
public abstract class PackRepositoryMixin {
    @Shadow private List<Pack> selected;

    @ModifyReturnValue(method = "rebuildSelected", at = @At("RETURN"))
    private List<Pack> rebuildSelected$drownedAfterFlooded(final List<Pack> rebuilt) {
        final List<Pack> ordered = EndPackOrder.drownedAfterFlooded(rebuilt, Pack::getId);
        return ordered == rebuilt ? rebuilt : List.copyOf(ordered);
    }

    @Inject(method = "addPack", at = @At("RETURN"))
    private void addPack$drownedAfterFlooded(
            final String packId, final CallbackInfoReturnable<Boolean> cir) {
        if (Boolean.TRUE.equals(cir.getReturnValue())) {
            this.selected = EndPackOrder.drownedAfterFlooded(this.selected, Pack::getId);
        }
    }
}
