package com.noctolisium.noctofabricapi.compat.fabric;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.noctolisium.noctoloader.NoctoDiscoveredMod;
import com.noctolisium.noctoloader.NoctoEnvironment;
import com.noctolisium.noctoloader.NoctoLoaderPlugin;
import com.noctolisium.noctoloader.NoctoLoaderRuntime;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * SPI-плагин совместимости NoctoFabricAPI: позволяет чистому NoctoLoader
 * загружать обычные Fabric-моды (fabric.mod.json), их Mixin-конфиги, AccessWidener
 * и точки входа (ModInitializer / ClientModInitializer / DedicatedServerModInitializer).
 */
public final class FabricCompatLoaderPlugin implements NoctoLoaderPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("NoctoFabricCompat");

    @Override
    public String pluginId() {
        return "fabric-compat";
    }

    @Override
    public List<NoctoDiscoveredMod> discoverMods(Path jarPath, NoctoEnvironment environment) {
        try (JarFile jf = new JarFile(jarPath.toFile())) {
            JarEntry entry = jf.getJarEntry("fabric.mod.json");
            if (entry == null) return List.of();

            try (InputStreamReader reader = new InputStreamReader(jf.getInputStream(entry), StandardCharsets.UTF_8)) {
                JsonObject obj = JsonParser.parseReader(reader).getAsJsonObject();
                String env = str(obj, "environment", "*");
                if ("client".equalsIgnoreCase(env) && environment == NoctoEnvironment.SERVER) return List.of();
                if ("server".equalsIgnoreCase(env) && environment == NoctoEnvironment.CLIENT) return List.of();

                String id = str(obj, "id", jarPath.getFileName().toString().replace(".jar", ""));
                String version = str(obj, "version", "0.0.0");
                String name = str(obj, "name", id);
                String desc = str(obj, "description", "");
                String license = readLicense(obj.get("license"));
                String aw = str(obj, "accessWidener", "");

                List<String> authors = readAuthors(obj.get("authors"));
                List<String> mixins = readMixins(obj.get("mixins"), environment);
                Map<String, List<String>> entrypoints = readEntrypoints(obj.getAsJsonObject("entrypoints"));
                Map<String, String> depends = readDepends(obj.getAsJsonObject("depends"));

                return List.of(new NoctoDiscoveredMod(
                        id, version, name, desc, "fabric", license,
                        authors, jarPath, mixins, aw, entrypoints, depends
                ));
            }
        } catch (Throwable t) {
            LOGGER.warn("[FabricCompat] Не удалось прочитать fabric.mod.json из {}: {}", jarPath.getFileName(), t.getMessage());
            return List.of();
        }
    }

    @Override
    public void invokeForeignEntrypoints(NoctoLoaderRuntime runtime, String phase, ClassLoader gameClassLoader) {
        for (NoctoDiscoveredMod mod : runtime.allMods()) {
            if (!"fabric".equalsIgnoreCase(mod.format())) continue;
            List<String> targets = mod.entrypoints().getOrDefault(phase, List.of());
            for (String className : targets) {
                invokeFabricEntrypoint(mod.id(), phase, className, gameClassLoader);
            }
        }
    }

    private void invokeFabricEntrypoint(String modId, String phase, String className, ClassLoader cl) {
        try {
            Class<?> cls = Class.forName(className, true, cl);
            Object instance = cls.getDeclaredConstructor().newInstance();
            switch (phase) {
                case "main" -> {
                    if (instance instanceof ModInitializer mi) {
                        mi.onInitialize();
                        return;
                    }
                }
                case "client" -> {
                    if (instance instanceof ClientModInitializer cmi) {
                        cmi.onInitializeClient();
                        return;
                    }
                }
                case "server" -> {
                    if (instance instanceof DedicatedServerModInitializer smi) {
                        smi.onInitializeServer();
                        return;
                    }
                }
                default -> {}
            }
            String methodName = switch (phase) {
                case "client" -> "onInitializeClient";
                case "server" -> "onInitializeServer";
                case "preLaunch" -> "onPreLaunch";
                default -> "onInitialize";
            };
            for (Method m : cls.getMethods()) {
                if (m.getName().equals(methodName) && m.getParameterCount() == 0) {
                    m.invoke(instance);
                    return;
                }
            }
        } catch (Throwable t) {
            LOGGER.error("[FabricCompat] Ошибка entrypoint {} ({}) мода {}: {}", className, phase, modId, t.getMessage(), t);
        }
    }

    private static String str(JsonObject obj, String key, String def) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return def;
        return obj.get(key).getAsString();
    }

    private static String readLicense(JsonElement el) {
        if (el == null || el.isJsonNull()) return "Unknown";
        if (el.isJsonPrimitive()) return el.getAsString();
        if (el.isJsonArray() && !el.getAsJsonArray().isEmpty()) {
            return el.getAsJsonArray().get(0).getAsString();
        }
        return "Unknown";
    }

    private static List<String> readAuthors(JsonElement el) {
        if (el == null || !el.isJsonArray()) return List.of();
        List<String> list = new ArrayList<>();
        for (JsonElement item : el.getAsJsonArray()) {
            if (item.isJsonPrimitive()) {
                list.add(item.getAsString());
            } else if (item.isJsonObject() && item.getAsJsonObject().has("name")) {
                list.add(item.getAsJsonObject().get("name").getAsString());
            }
        }
        return list;
    }

    private static List<String> readMixins(JsonElement el, NoctoEnvironment env) {
        if (el == null || !el.isJsonArray()) return List.of();
        List<String> list = new ArrayList<>();
        for (JsonElement item : el.getAsJsonArray()) {
            if (item.isJsonPrimitive()) {
                list.add(item.getAsString());
            } else if (item.isJsonObject()) {
                JsonObject m = item.getAsJsonObject();
                String mEnv = str(m, "environment", "*");
                if ("client".equalsIgnoreCase(mEnv) && env == NoctoEnvironment.SERVER) continue;
                if ("server".equalsIgnoreCase(mEnv) && env == NoctoEnvironment.CLIENT) continue;
                String cfg = str(m, "config", "");
                if (!cfg.isBlank()) list.add(cfg);
            }
        }
        return list;
    }

    private static Map<String, List<String>> readEntrypoints(JsonObject obj) {
        if (obj == null) return Map.of();
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (String key : obj.keySet()) {
            JsonElement el = obj.get(key);
            if (el == null || !el.isJsonArray()) continue;
            JsonArray arr = el.getAsJsonArray();
            List<String> vals = new ArrayList<>();
            for (JsonElement item : arr) {
                if (item.isJsonPrimitive()) {
                    vals.add(item.getAsString());
                } else if (item.isJsonObject() && item.getAsJsonObject().has("value")) {
                    vals.add(item.getAsJsonObject().get("value").getAsString());
                }
            }
            map.put(key, vals);
        }
        return map;
    }

    private static Map<String, String> readDepends(JsonObject obj) {
        if (obj == null) return Map.of();
        Map<String, String> map = new LinkedHashMap<>();
        for (String key : obj.keySet()) {
            JsonElement el = obj.get(key);
            if (el != null && el.isJsonPrimitive()) {
                map.put(key, el.getAsString());
            }
        }
        return map;
    }
}
