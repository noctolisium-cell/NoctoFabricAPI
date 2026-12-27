package com.noctolisium.noctofabricapi.lifecycle;

import com.noctolisium.noctofabricapi.NoctoFabricApiMod;
import com.noctolisium.noctofabricapi.event.NoctoEvent;
import com.noctolisium.noctofabricapi.event.NoctoEventFactory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.world.entity.Entity;

/**
 * Серверные и общие события жизненного цикла NoctoFabricAPI.
 * Полная замена Fabric ServerLifecycleEvents, ServerTickEvents, ServerEntityEvents и ServerPlayConnectionEvents.
 */
public final class NoctoServerLifecycleEvents {
    private NoctoServerLifecycleEvents() {}

    @FunctionalInterface
    public interface ServerCallback {
        void onServer(MinecraftServer server);
    }

    @FunctionalInterface
    public interface LevelCallback {
        void onLevel(ServerLevel level);
    }

    @FunctionalInterface
    public interface PlayerCallback {
        void onPlayer(ServerPlayer player);
    }

    @FunctionalInterface
    public interface EntityUnloadCallback {
        void onEntityUnload(Entity entity, ServerLevel level);
    }

    @FunctionalInterface
    public interface DataPackReloadCallback {
        void onEndDataPackReload(MinecraftServer server, CloseableResourceManager resourceManager, boolean success);
    }

    public static final NoctoEvent<ServerCallback> SERVER_STARTING = createServerEvent("SERVER_STARTING");
    public static final NoctoEvent<ServerCallback> SERVER_STARTED = createServerEvent("SERVER_STARTED");
    public static final NoctoEvent<ServerCallback> SERVER_STOPPING = createServerEvent("SERVER_STOPPING");
    public static final NoctoEvent<ServerCallback> SERVER_STOPPED = createServerEvent("SERVER_STOPPED");
    public static final NoctoEvent<ServerCallback> SERVER_TICK_START = createServerEvent("SERVER_TICK_START");
    public static final NoctoEvent<ServerCallback> SERVER_TICK_END = createServerEvent("SERVER_TICK_END");

    public static final NoctoEvent<LevelCallback> LEVEL_TICK_START = createLevelEvent("LEVEL_TICK_START");
    public static final NoctoEvent<LevelCallback> LEVEL_TICK_END = createLevelEvent("LEVEL_TICK_END");

    public static final NoctoEvent<PlayerCallback> PLAYER_JOIN = createPlayerEvent("PLAYER_JOIN");
    public static final NoctoEvent<PlayerCallback> PLAYER_DISCONNECT = createPlayerEvent("PLAYER_DISCONNECT");

    public static final NoctoEvent<EntityUnloadCallback> ENTITY_UNLOAD =
            NoctoEventFactory.createArrayBacked(EntityUnloadCallback.class, listeners -> (entity, level) -> {
                for (EntityUnloadCallback l : listeners) {
                    try {
                        l.onEntityUnload(entity, level);
                    } catch (Throwable t) {
                        NoctoFabricApiMod.LOGGER.error("[NoctoFabricAPI] Error in ENTITY_UNLOAD: {}", t.getMessage(), t);
                    }
                }
            });

    public static final NoctoEvent<DataPackReloadCallback> END_DATA_PACK_RELOAD =
            NoctoEventFactory.createArrayBacked(DataPackReloadCallback.class, listeners -> (server, rm, ok) -> {
                for (DataPackReloadCallback l : listeners) {
                    try {
                        l.onEndDataPackReload(server, rm, ok);
                    } catch (Throwable t) {
                        NoctoFabricApiMod.LOGGER.error("[NoctoFabricAPI] Error in END_DATA_PACK_RELOAD: {}", t.getMessage(), t);
                    }
                }
            });

    private static NoctoEvent<ServerCallback> createServerEvent(String name) {
        return NoctoEventFactory.createArrayBacked(ServerCallback.class, listeners -> server -> {
            for (ServerCallback l : listeners) {
                try {
                    l.onServer(server);
                } catch (Throwable t) {
                    NoctoFabricApiMod.LOGGER.error("[NoctoFabricAPI] Error in {}: {}", name, t.getMessage(), t);
                }
            }
        });
    }

    private static NoctoEvent<LevelCallback> createLevelEvent(String name) {
        return NoctoEventFactory.createArrayBacked(LevelCallback.class, listeners -> level -> {
            for (LevelCallback l : listeners) {
                try {
                    l.onLevel(level);
                } catch (Throwable t) {
                    NoctoFabricApiMod.LOGGER.error("[NoctoFabricAPI] Error in {}: {}", name, t.getMessage(), t);
                }
            }
        });
    }

    private static NoctoEvent<PlayerCallback> createPlayerEvent(String name) {
        return NoctoEventFactory.createArrayBacked(PlayerCallback.class, listeners -> player -> {
            for (PlayerCallback l : listeners) {
                try {
                    l.onPlayer(player);
                } catch (Throwable t) {
                    NoctoFabricApiMod.LOGGER.error("[NoctoFabricAPI] Error in {}: {}", name, t.getMessage(), t);
                }
            }
        });
    }
}
