package com.noctolisium.noctofabricapi.mixin.client;

import com.noctolisium.noctofabricapi.networking.NoctoClientNetworking;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Перехватывает входящие S2C-пакеты CustomPacketPayload на клиенте и направляет их в NoctoClientNetworking.
 */
@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerMixin {

    @Inject(method = "handleCustomPayload(Lnet/minecraft/network/protocol/common/ClientboundCustomPayloadPacket;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void noctoApi$onClientCustomPayload(ClientboundCustomPayloadPacket packet, CallbackInfo ci) {
        if (packet != null && NoctoClientNetworking.dispatchClientReceive(packet.payload())) {
            ci.cancel();
        }
    }
}
