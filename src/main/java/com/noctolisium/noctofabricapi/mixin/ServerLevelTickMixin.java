package com.noctolisium.noctofabricapi.mixin;

import com.noctolisium.noctofabricapi.lifecycle.NoctoServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/**
 * Миксин тиков измерений ServerLevel для NoctoFabricAPI.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelTickMixin {

    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void noctoApi$onLevelTickStart(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        NoctoServerLifecycleEvents.LEVEL_TICK_START.invoker().onLevel((ServerLevel) (Object) this);
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private void noctoApi$onLevelTickEnd(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        NoctoServerLifecycleEvents.LEVEL_TICK_END.invoker().onLevel((ServerLevel) (Object) this);
    }
}
