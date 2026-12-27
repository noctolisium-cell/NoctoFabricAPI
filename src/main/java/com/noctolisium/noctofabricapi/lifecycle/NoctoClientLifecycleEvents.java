package com.noctolisium.noctofabricapi.lifecycle;

import com.noctolisium.noctofabricapi.NoctoFabricApiMod;
import com.noctolisium.noctofabricapi.event.NoctoEvent;
import com.noctolisium.noctofabricapi.event.NoctoEventFactory;
import net.minecraft.client.Minecraft;

/**
 * Клиентские события жизненного цикла NoctoFabricAPI.
 * Полная замена Fabric ClientTickEvents и ClientPlayConnectionEvents.
 */
public final class NoctoClientLifecycleEvents {
    private NoctoClientLifecycleEvents() {}

    @FunctionalInterface
    public interface ClientCallback {
        void onClient(Minecraft client);
    }

    public static final NoctoEvent<ClientCallback> CLIENT_TICK_START = create("CLIENT_TICK_START");
    public static final NoctoEvent<ClientCallback> CLIENT_TICK_END = create("CLIENT_TICK_END");
    public static final NoctoEvent<ClientCallback> CLIENT_JOIN = create("CLIENT_JOIN");
    public static final NoctoEvent<ClientCallback> CLIENT_DISCONNECT = create("CLIENT_DISCONNECT");

    private static NoctoEvent<ClientCallback> create(String name) {
        return NoctoEventFactory.createArrayBacked(ClientCallback.class, listeners -> client -> {
            for (ClientCallback l : listeners) {
                try {
                    l.onClient(client);
                } catch (Throwable t) {
                    NoctoFabricApiMod.LOGGER.error("[NoctoFabricAPI] Error in {}: {}", name, t.getMessage(), t);
                }
            }
        });
    }
}
