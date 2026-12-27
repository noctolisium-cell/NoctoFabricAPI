package com.noctolisium.noctofabricapi.mixin.net;

import com.noctolisium.noctofabricapi.networking.NoctoNetworking;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Перехватывает входящие C2S-пакеты CustomPacketPayload на сервере и направляет их в NoctoNetworking.
 */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerCommonPacketListenerMixin {

    @Inject(method = "handleCustomPayload", at = @At("HEAD"), cancellable = true, require = 0)
    private void noctoApi$onServerCustomPayload(ServerboundCustomPayloadPacket packet, CallbackInfo ci) {
        if ((Object) this instanceof ServerGamePacketListenerImpl sgpl && packet != null) {
            if (NoctoNetworking.dispatchServerReceive(packet.payload(), sgpl.player)) {
                ci.cancel();
            }
        }
    }
}
