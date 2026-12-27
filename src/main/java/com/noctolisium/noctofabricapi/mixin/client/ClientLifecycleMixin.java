package com.noctolisium.noctofabricapi.mixin.client;

import com.noctolisium.noctofabricapi.lifecycle.NoctoClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Клиентские тики и события отключения от мира/сервера для NoctoClientLifecycleEvents.
 */
@Mixin(Minecraft.class)
public abstract class ClientLifecycleMixin {

    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void noctoApi$onClientTickStart(CallbackInfo ci) {
        NoctoClientLifecycleEvents.CLIENT_TICK_START.invoker().onClient((Minecraft) (Object) this);
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private void noctoApi$onClientTickEnd(CallbackInfo ci) {
        NoctoClientLifecycleEvents.CLIENT_TICK_END.invoker().onClient((Minecraft) (Object) this);
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At("HEAD"), require = 0)
    private void noctoApi$onClientDisconnect(Screen nextScreen, boolean keepResourcePacks, CallbackInfo ci) {
        NoctoClientLifecycleEvents.CLIENT_DISCONNECT.invoker().onClient((Minecraft) (Object) this);
    }
}
