package com.noctolisium.noctofabricapi.loader;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

/**
 * Точка входа preLaunch: обнаруживает чистые NoctoFabricMod.json-моды до старта Minecraft,
 * добавляет их JAR'ы в classpath и регистрирует их Mixin/AccessWidener на обычном Fabric Loader.
 */
public final class NoctoModBridgePreLaunch implements PreLaunchEntrypoint {
    @Override
    public void onPreLaunch() {
        NoctoModBridge.discoverInPreLaunch();
    }
}
