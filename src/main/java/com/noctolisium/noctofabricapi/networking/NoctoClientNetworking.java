package com.noctolisium.noctofabricapi.networking;

import com.noctolisium.noctofabricapi.NoctoFabricApiMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Клиентский сетевой слой NoctoFabricAPI (замена Fabric ClientPlayNetworking).
 * Изолирован в отдельном классе, чтобы выделенный сервер не загружал клиентские классы.
 */
public final class NoctoClientNetworking {
    private static final Map<Identifier, BiConsumer<CustomPacketPayload, Minecraft>> CLIENT_RECEIVERS = new ConcurrentHashMap<>();

    private NoctoClientNetworking() {}

    @SuppressWarnings("unchecked")
    public static <T extends CustomPacketPayload> void registerReceiver(
            CustomPacketPayload.Type<T> type,
            BiConsumer<T, Minecraft> handler
    ) {
        if (type == null || handler == null) return;
        CLIENT_RECEIVERS.put(type.id(), (payload, mc) -> handler.accept((T) payload, mc));
    }

    public static boolean canSend(CustomPacketPayload.Type<?> type) {
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.getConnection() != null && type != null && NoctoNetworking.isC2SRegistered(type.id());
    }

    public static <T extends CustomPacketPayload> void send(T payload) {
        if (payload == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) return;
        if (!NoctoNetworking.isC2SRegistered(payload.type().id())) return;
        conn.send(new ServerboundCustomPayloadPacket(payload));
    }

    /**
     * Внутренняя диспетчеризация входящего S2C-пакета из ClientCommonPacketListenerMixin.
     */
    public static boolean dispatchClientReceive(CustomPacketPayload payload) {
        if (payload == null) return false;
        BiConsumer<CustomPacketPayload, Minecraft> handler = CLIENT_RECEIVERS.get(payload.type().id());
        if (handler == null) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            mc.execute(() -> {
                try {
                    handler.accept(payload, mc);
                } catch (Throwable t) {
                    NoctoFabricApiMod.LOGGER.error("[NoctoClientNetworking] S2C handler failed for {}: {}", payload.type().id(), t.getMessage(), t);
                }
            });
        }
        return true;
    }
}
