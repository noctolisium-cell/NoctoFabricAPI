package com.noctolisium.noctofabricapi.networking;

import com.noctolisium.noctofabricapi.NoctoFabricApiMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Собственный сетевой транспорт NoctoFabricAPI поверх ванильного CustomPacketPayload + StreamCodec.
 * Полная замена Fabric PayloadTypeRegistry и ServerPlayNetworking без привязки к Fabric API.
 */
public final class NoctoNetworking {
    private static final Map<Identifier, StreamCodec<?, ? extends CustomPacketPayload>> S2C_CODECS = new ConcurrentHashMap<>();
    private static final Map<Identifier, StreamCodec<?, ? extends CustomPacketPayload>> C2S_CODECS = new ConcurrentHashMap<>();
    private static final Map<Identifier, BiConsumer<CustomPacketPayload, ServerPlayer>> SERVER_RECEIVERS = new ConcurrentHashMap<>();

    private NoctoNetworking() {}

    public static <T extends CustomPacketPayload> void registerS2C(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec
    ) {
        if (type == null || codec == null) return;
        S2C_CODECS.put(type.id(), codec);
    }

    public static <T extends CustomPacketPayload> void registerC2S(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec
    ) {
        if (type == null || codec == null) return;
        C2S_CODECS.put(type.id(), codec);
    }

    @SuppressWarnings("unchecked")
    public static <T extends CustomPacketPayload> void registerC2S(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            BiConsumer<T, ServerPlayer> handler
    ) {
        registerC2S(type, codec);
        if (handler != null) {
            SERVER_RECEIVERS.put(type.id(), (payload, player) -> handler.accept((T) payload, player));
        }
    }

    @SuppressWarnings("unchecked")
    public static <T extends CustomPacketPayload> void registerServerReceiver(
            CustomPacketPayload.Type<T> type,
            BiConsumer<T, ServerPlayer> handler
    ) {
        if (type == null || handler == null) return;
        SERVER_RECEIVERS.put(type.id(), (payload, player) -> handler.accept((T) payload, player));
    }

    public static boolean isS2CRegistered(Identifier id) {
        return id != null && S2C_CODECS.containsKey(id);
    }

    public static boolean isC2SRegistered(Identifier id) {
        return id != null && C2S_CODECS.containsKey(id);
    }

    public static boolean canSendToPlayer(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return player != null && player.connection != null && type != null && S2C_CODECS.containsKey(type.id());
    }

    public static <T extends CustomPacketPayload> void sendToPlayer(ServerPlayer player, T payload) {
        if (player == null || player.connection == null || payload == null) return;
        if (!S2C_CODECS.containsKey(payload.type().id())) return;
        player.connection.send(new ClientboundCustomPayloadPacket(payload));
    }

    public static <T extends CustomPacketPayload> void broadcast(MinecraftServer server, T payload) {
        if (server == null || payload == null) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendToPlayer(player, payload);
        }
    }

    /**
     * Внутренняя диспетчеризация входящего C2S-пакета из ServerCommonPacketListenerMixin.
     * Возвращает true, если пакет обработан NoctoNetworking.
     */
    public static boolean dispatchServerReceive(CustomPacketPayload payload, ServerPlayer player) {
        if (payload == null || player == null) return false;
        BiConsumer<CustomPacketPayload, ServerPlayer> handler = SERVER_RECEIVERS.get(payload.type().id());
        if (handler == null) return false;
        MinecraftServer server = player.level().getServer();
        if (server != null) {
            server.execute(() -> {
                try {
                    handler.accept(payload, player);
                } catch (Throwable t) {
                    NoctoFabricApiMod.LOGGER.error("[NoctoNetworking] C2S handler failed for {}: {}", payload.type().id(), t.getMessage(), t);
                }
            });
        } else {
            handler.accept(payload, player);
        }
        return true;
    }

    /**
     * Оборачивает ванильный StreamCodec пакетов CustomPacketPayload, добавляя динамический lookup
     * зарегистрированных кодеков NoctoNetworking без конфликтов с ваниллой и сторонними модами.
     */
    public static <B extends FriendlyByteBuf> StreamCodec<B, CustomPacketPayload> wrapCodec(
            StreamCodec<B, CustomPacketPayload> vanilla,
            boolean clientbound
    ) {
        Map<Identifier, StreamCodec<?, ? extends CustomPacketPayload>> registry = clientbound ? S2C_CODECS : C2S_CODECS;
        return new StreamCodec<>() {
            @Override
            @SuppressWarnings("unchecked")
            public CustomPacketPayload decode(B buf) {
                int startIdx = buf.readerIndex();
                Identifier id = Identifier.STREAM_CODEC.decode(buf);
                StreamCodec<B, CustomPacketPayload> custom = (StreamCodec<B, CustomPacketPayload>) registry.get(id);
                if (custom != null) {
                    return custom.decode(buf);
                }
                buf.readerIndex(startIdx);
                return vanilla.decode(buf);
            }

            @Override
            @SuppressWarnings("unchecked")
            public void encode(B buf, CustomPacketPayload value) {
                Identifier id = value.type().id();
                StreamCodec<B, CustomPacketPayload> custom = (StreamCodec<B, CustomPacketPayload>) registry.get(id);
                if (custom != null) {
                    Identifier.STREAM_CODEC.encode(buf, id);
                    custom.encode(buf, value);
                    return;
                }
                vanilla.encode(buf, value);
            }
        };
    }

    /**
     * Оборачивает уже готовый StreamCodec пакета (после завершения {@code <clinit>}),
     * что полностью исключает конфликты с {@code fabric-networking-api-v1} ({@code FabricCustomPayloadStreamCodec})
     * при совместной работе и сохраняет полную автономность без Fabric API.
     */
    public static <B extends FriendlyByteBuf, P> StreamCodec<B, P> wrapPacketCodec(
            StreamCodec<B, P> original,
            boolean clientbound,
            java.util.function.Function<P, CustomPacketPayload> payloadExtractor,
            java.util.function.Function<CustomPacketPayload, P> packetFactory
    ) {
        Map<Identifier, StreamCodec<?, ? extends CustomPacketPayload>> registry = clientbound ? S2C_CODECS : C2S_CODECS;
        return new StreamCodec<>() {
            @Override
            @SuppressWarnings("unchecked")
            public P decode(B buf) {
                int startIdx = buf.readerIndex();
                Identifier id = Identifier.STREAM_CODEC.decode(buf);
                StreamCodec<B, CustomPacketPayload> custom = (StreamCodec<B, CustomPacketPayload>) registry.get(id);
                if (custom != null) {
                    return packetFactory.apply(custom.decode(buf));
                }
                buf.readerIndex(startIdx);
                return original.decode(buf);
            }

            @Override
            @SuppressWarnings("unchecked")
            public void encode(B buf, P packet) {
                CustomPacketPayload payload = payloadExtractor.apply(packet);
                Identifier id = payload.type().id();
                StreamCodec<B, CustomPacketPayload> custom = (StreamCodec<B, CustomPacketPayload>) registry.get(id);
                if (custom != null) {
                    Identifier.STREAM_CODEC.encode(buf, id);
                    custom.encode(buf, payload);
                    return;
                }
                original.encode(buf, packet);
            }
        };
    }
}
