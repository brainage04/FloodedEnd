package io.github.brainage04.floodedend.mixin;

import io.github.brainage04.floodedend.EndPackOrder;
import java.util.Collection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.WorldDataConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @ModifyVariable(method = "configurePackRepository", at = @At("HEAD"), argsOnly = true)
    private static WorldDataConfiguration configurePackRepository$migrateLegacy(
            final WorldDataConfiguration configuration) {
        return EndPackOrder.migrateLegacy(configuration);
    }

    @ModifyVariable(method = "reloadResources", at = @At("HEAD"), argsOnly = true)
    private Collection<String> reloadResources$drownedAfterFlooded(
            final Collection<String> packsToEnable) {
        return EndPackOrder.drownedAfterFloodedIds(packsToEnable);
    }
}
