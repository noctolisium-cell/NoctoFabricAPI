package com.noctolisium.noctofabricapi.client;

import com.noctolisium.noctofabricapi.loader.NoctoModBridge;
import net.fabricmc.api.ClientModInitializer;

/**
 * Клиентская точка входа NoctoFabricAPI: запускает клиентские entrypoints
 * чистых NoctoFabricMod.json-модов на обычном Fabric Loader.
 */
public final class NoctoFabricApiClientMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        NoctoModBridge.initializeClientMods();
    }
}
