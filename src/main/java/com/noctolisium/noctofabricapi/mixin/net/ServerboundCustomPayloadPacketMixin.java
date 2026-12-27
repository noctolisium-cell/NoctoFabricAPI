package com.noctolisium.noctofabricapi.mixin.net;

import com.noctolisium.noctofabricapi.networking.NoctoNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Подключает динамический реестр C2S-кодеков NoctoNetworking в ServerboundCustomPayloadPacket
 * на TAIL {@code <clinit>}, не затрагивая {@code CustomPacketPayload.codec(...)} (полная совместимость с Fabric API).
 */
@Mixin(ServerboundCustomPayloadPacket.class)
public abstract class ServerboundCustomPayloadPacketMixin {

    @Shadow
    @Final
    @Mutable
    public static StreamCodec<FriendlyByteBuf, ServerboundCustomPayloadPacket> STREAM_CODEC;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void noctoApi$wrapServerboundCodec(CallbackInfo ci) {
        if (STREAM_CODEC != null) {
            STREAM_CODEC = NoctoNetworking.wrapPacketCodec(
                    STREAM_CODEC,
                    false,
                    ServerboundCustomPayloadPacket::payload,
                    ServerboundCustomPayloadPacket::new
            );
        }
    }
}
