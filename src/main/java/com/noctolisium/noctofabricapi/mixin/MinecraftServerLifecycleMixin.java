package com.noctolisium.noctofabricapi.mixin;

import com.noctolisium.noctofabricapi.lifecycle.NoctoServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

/**
 * Базовый миксин жизненного цикла MinecraftServer для NoctoFabricAPI.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerLifecycleMixin {

    @Unique
    private boolean noctoApi$startedFired = false;

    @Inject(method = "runServer", at = @At("HEAD"), require = 0)
    private void noctoApi$onServerStarting(CallbackInfo ci) {
        noctoApi$startedFired = false;
        NoctoServerLifecycleEvents.SERVER_STARTING.invoker().onServer((MinecraftServer) (Object) this);
    }

    @Inject(method = "tickServer", at = @At("HEAD"), require = 0)
    private void noctoApi$onServerTickStart(BooleanSupplier haveTime, CallbackInfo ci) {
        MinecraftServer self = (MinecraftServer) (Object) this;
        if (!noctoApi$startedFired) {
            noctoApi$startedFired = true;
            NoctoServerLifecycleEvents.SERVER_STARTED.invoker().onServer(self);
        }
        NoctoServerLifecycleEvents.SERVER_TICK_START.invoker().onServer(self);
    }

    @Inject(method = "tickServer", at = @At("RETURN"), require = 0)
    private void noctoApi$onServerTickEnd(BooleanSupplier haveTime, CallbackInfo ci) {
        NoctoServerLifecycleEvents.SERVER_TICK_END.invoker().onServer((MinecraftServer) (Object) this);
    }

    @Inject(method = "stopServer", at = @At("HEAD"), require = 0)
    private void noctoApi$onServerStopping(CallbackInfo ci) {
        NoctoServerLifecycleEvents.SERVER_STOPPING.invoker().onServer((MinecraftServer) (Object) this);
    }

    @Inject(method = "stopServer", at = @At("RETURN"), require = 0)
    private void noctoApi$onServerStopped(CallbackInfo ci) {
        NoctoServerLifecycleEvents.SERVER_STOPPED.invoker().onServer((MinecraftServer) (Object) this);
    }

    @Inject(method = "reloadResources", at = @At("RETURN"), require = 0)
    private void noctoApi$onReloadResources(Collection<String> selectedIds, CallbackInfoReturnable<CompletableFuture<Void>> cir) {
        CompletableFuture<Void> future = cir.getReturnValue();
        MinecraftServer self = (MinecraftServer) (Object) this;
        if (future != null) {
            future.whenComplete((v, err) -> {
                boolean success = (err == null);
                if (self.getResourceManager() instanceof CloseableResourceManager crm) {
                    NoctoServerLifecycleEvents.END_DATA_PACK_RELOAD.invoker().onEndDataPackReload(self, crm, success);
                }
            });
        }
    }
}
