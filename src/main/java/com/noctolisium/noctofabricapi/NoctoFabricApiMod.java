package com.noctolisium.noctofabricapi;

import com.noctolisium.noctofabricapi.command.NoctoCommandEvents;
import com.noctolisium.noctofabricapi.lifecycle.NoctoServerLifecycleEvents;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Точка входа NoctoFabricAPI — полностью независимой от Fabric API библиотеки
 * для Minecraft 26.4.1 (Java 25 / MIT).
 */
public final class NoctoFabricApiMod implements ModInitializer {
    public static final String MOD_ID = "noctofabric-api";
    public static final Logger LOGGER = LoggerFactory.getLogger("NoctoFabricAPI");

    @Override
    public void onInitialize() {
        NoctoServerLifecycleEvents.SERVER_STARTING.register(NoctoCommandEvents::attachToServer);
        LOGGER.info("NoctoFabricAPI initialized (MC 26.4.1 / Zero Fabric API mode).");
    }
}
