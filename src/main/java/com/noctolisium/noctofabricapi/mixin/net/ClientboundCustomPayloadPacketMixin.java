package com.noctolisium.noctofabricapi.mixin.net;

import com.noctolisium.noctofabricapi.networking.NoctoNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Подключает динамический реестр S2C-кодеков NoctoNetworking в ClientboundCustomPayloadPacket
 * на TAIL {@code <clinit>}, не затрагивая {@code CustomPacketPayload.codec(...)} (полная совместимость с Fabric API).
 */
@Mixin(ClientboundCustomPayloadPacket.class)
public abstract class ClientboundCustomPayloadPacketMixin {

    @Shadow
    @Final
    @Mutable
    public static StreamCodec<RegistryFriendlyByteBuf, ClientboundCustomPayloadPacket> GAMEPLAY_STREAM_CODEC;

    @Shadow
    @Final
    @Mutable
    public static StreamCodec<FriendlyByteBuf, ClientboundCustomPayloadPacket> CONFIG_STREAM_CODEC;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void noctoApi$wrapClientboundCodecs(CallbackInfo ci) {
        if (GAMEPLAY_STREAM_CODEC != null) {
            GAMEPLAY_STREAM_CODEC = NoctoNetworking.wrapPacketCodec(
                    GAMEPLAY_STREAM_CODEC,
                    true,
                    ClientboundCustomPayloadPacket::payload,
                    ClientboundCustomPayloadPacket::new
            );
        }
        if (CONFIG_STREAM_CODEC != null) {
            CONFIG_STREAM_CODEC = NoctoNetworking.wrapPacketCodec(
                    CONFIG_STREAM_CODEC,
                    true,
                    ClientboundCustomPayloadPacket::payload,
                    ClientboundCustomPayloadPacket::new
            );
        }
    }
}
