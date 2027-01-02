package com.noctolisium.noctofabricapi.loader;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.noctolisium.noctofabric.api.mod.NoctoClientModInitializer;
import com.noctolisium.noctofabric.api.mod.NoctoModContext;
import com.noctolisium.noctofabric.api.mod.NoctoModInitializer;
import com.noctolisium.noctofabric.api.mod.NoctoModManifest;
import com.noctolisium.noctofabric.api.mod.NoctoServerModInitializer;
import com.noctolisium.noctofabricapi.NoctoFabricApiMod;
import com.noctolisium.noctofabricapi.resource.NoctoResourceRegistry;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import net.minecraft.server.packs.PackType;
import org.spongepowered.asm.mixin.Mixins;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.JarURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Встроенный мост NoctoFabricAPI для запуска чистых NoctoFabric-модов (только с NoctoFabricMod.json,
 * без fabric.mod.json) на обычном Fabric Loader (включая IntelliJ IDEA runClient и клиентские/серверные сборки).
 *
 * Если установлено само ядро NoctoFabric (мод id = "noctofabric"), мост автоматически уступает
 * загрузку родному NoctoModLoader ядра, чтобы избежать двойной инициализации.
 */
public final class NoctoModBridge {
    public static final String MANIFEST_FILENAME = "NoctoFabricMod.json";
    private static final List<String> MANIFEST_NAMES = List.of(
            "NoctoFabricMod.json",
            "noctofabricmod.json",
            "noctofabric.mod.json"
    );

    private static final Map<String, NoctoModManifest> LOADED_MODS = new LinkedHashMap<>();
    private static final List<NoctoModManifest> PURE_NOCTO_MODS = new ArrayList<>();
    private static final List<String> MISSING_DEPENDENCY_WARNINGS = new ArrayList<>();

    private static volatile boolean discovered = false;
    private static volatile boolean commonInitialized = false;
    private static volatile boolean clientInitialized = false;

    private NoctoModBridge() {}

    public static boolean isDelegatedToCore() {
        return FabricLoader.getInstance().isModLoaded("noctofabric");
    }

    public static synchronized void discoverInPreLaunch() {
        if (discovered) {
            return;
        }
        discovered = true;

        if (isDelegatedToCore()) {
            NoctoFabricApiMod.LOGGER.info("[NoctoModBridge] Обнаружено ядро NoctoFabric — загрузка NoctoFabricMod.json передана NoctoModLoader.");
            return;
        }

        // 1. Сканируем classpath (IntelliJ IDEA runClient и JAR'ы на classpath)
        scanClasspath();

        // 2. Сканируем папки mods/ и nocto-mods/ для чистых NoctoFabricMod.json JAR'ов
        Path gameDir = FabricLoader.getInstance().getGameDir();
        scanDirectory(gameDir.resolve("mods"));
        scanDirectory(gameDir.resolve("nocto-mods"));

        validateAndSortByDependencies();

        if (!LOADED_MODS.isEmpty()) {
            NoctoFabricApiMod.LOGGER.info("[NoctoModBridge] Обнаружено NoctoFabricMod.json модов для Fabric: {} (чистых без fabric.mod.json: {})",
                    LOADED_MODS.size(), PURE_NOCTO_MODS.size());
        }
        for (String warn : MISSING_DEPENDENCY_WARNINGS) {
            NoctoFabricApiMod.LOGGER.warn("[NoctoModBridge] {}", warn);
        }
    }

    public static synchronized void initializeCommonMods() {
        if (commonInitialized || isDelegatedToCore()) {
            return;
        }
        commonInitialized = true;
        if (!discovered) {
            discoverInPreLaunch();
        }

        if (!PURE_NOCTO_MODS.isEmpty()) {
            NoctoResourceRegistry.registerPackSource(new NoctoModBridgeResourcePackSource(PackType.SERVER_DATA));
            if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
                NoctoResourceRegistry.registerPackSource(new NoctoModBridgeResourcePackSource(PackType.CLIENT_RESOURCES));
            }
        }

        Path gameDir = FabricLoader.getInstance().getGameDir();
        Path configDir = FabricLoader.getInstance().getConfigDir();
        boolean isClient = FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;

        for (NoctoModManifest mod : LOADED_MODS.values()) {
            if (NoctoFabricApiMod.MOD_ID.equals(mod.id())) {
                continue;
            }
            NoctoModContext ctx = new NoctoModContext(mod, gameDir, configDir, isClient);
            for (String className : mod.mainEntrypoints()) {
                invokeInitializer(mod.id(), className, NoctoModInitializer.class, init -> init.onNoctoInit(ctx));
            }
            if (!isClient) {
                for (String className : mod.serverEntrypoints()) {
                    invokeInitializer(mod.id(), className, NoctoServerModInitializer.class, init -> init.onNoctoServerInit(ctx));
                }
            }
        }
    }

    public static synchronized void initializeClientMods() {
        if (clientInitialized || isDelegatedToCore()) {
            return;
        }
        clientInitialized = true;
        if (!discovered) {
            discoverInPreLaunch();
        }

        Path gameDir = FabricLoader.getInstance().getGameDir();
        Path configDir = FabricLoader.getInstance().getConfigDir();

        for (NoctoModManifest mod : LOADED_MODS.values()) {
            if (NoctoFabricApiMod.MOD_ID.equals(mod.id())) {
                continue;
            }
            NoctoModContext ctx = new NoctoModContext(mod, gameDir, configDir, true);
            for (String className : mod.clientEntrypoints()) {
                invokeInitializer(mod.id(), className, NoctoClientModInitializer.class, init -> init.onNoctoClientInit(ctx));
            }
        }
    }

    public static Map<String, NoctoModManifest> loadedMods() {
        return Collections.unmodifiableMap(LOADED_MODS);
    }

    public static List<NoctoModManifest> pureNoctoMods() {
        return Collections.unmodifiableList(PURE_NOCTO_MODS);
    }

    private static void scanClasspath() {
        ClassLoader cl = NoctoModBridge.class.getClassLoader();
        for (String manifestName : MANIFEST_NAMES) {
            try {
                Enumeration<URL> urls = cl.getResources(manifestName);
                while (urls.hasMoreElements()) {
                    URL url = urls.nextElement();
                    inspectClasspathManifest(url, manifestName);
                }
            } catch (Exception e) {
                NoctoFabricApiMod.LOGGER.warn("[NoctoModBridge] Ошибка сканирования classpath ({}): {}", manifestName, e.getMessage());
            }
        }
    }

    private static void inspectClasspathManifest(URL url, String manifestName) {
        try {
            Path sourcePath = resolveSourcePath(url);
            boolean hasFabricManifest = false;

            if (sourcePath != null && Files.isDirectory(sourcePath)) {
                hasFabricManifest = Files.isRegularFile(sourcePath.resolve("fabric.mod.json"));
            } else if (sourcePath != null && Files.isRegularFile(sourcePath)) {
                try (ZipFile zip = new ZipFile(sourcePath.toFile())) {
                    hasFabricManifest = zip.getEntry("fabric.mod.json") != null;
                }
            }

            JsonObject obj;
            try (InputStream in = url.openStream()) {
                obj = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }
            NoctoModManifest manifest = parseManifest(obj, sourcePath);
            if (manifest == null || NoctoFabricApiMod.MOD_ID.equals(manifest.id()) || LOADED_MODS.containsKey(manifest.id())) {
                return;
            }

            if (!hasFabricManifest) {
                for (String mixinCfg : manifest.mixins()) {
                    if (mixinCfg != null && !mixinCfg.isBlank()) {
                        Mixins.addConfiguration(mixinCfg);
                    }
                }
                if (sourcePath != null) {
                    PURE_NOCTO_MODS.add(manifest);
                }
            }

            LOADED_MODS.put(manifest.id(), manifest);
            NoctoFabricApiMod.LOGGER.info("[NoctoModBridge] Загружен мод с classpath ({}): {} ({} {})",
                    manifestName, manifest.name(), manifest.id(), manifest.version());
        } catch (Exception e) {
            NoctoFabricApiMod.LOGGER.warn("[NoctoModBridge] Ошибка чтения манифеста {}: {}", url, e.getMessage());
        }
    }

    private static Path resolveSourcePath(URL manifestUrl) {
        try {
            String protocol = manifestUrl.getProtocol();
            if ("file".equalsIgnoreCase(protocol)) {
                Path manifestFile = Path.of(manifestUrl.toURI());
                return manifestFile.getParent();
            }
            if ("jar".equalsIgnoreCase(protocol)) {
                JarURLConnection conn = (JarURLConnection) manifestUrl.openConnection();
                URL jarUrl = conn.getJarFileURL();
                return Path.of(jarUrl.toURI());
            }
            String raw = manifestUrl.toString();
            int bang = raw.indexOf("!/");
            if (bang > 0 && raw.startsWith("jar:file:")) {
                return Path.of(URI.create(raw.substring(4, bang)));
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static void scanDirectory(Path dir) {
        if (dir == null || !Files.isDirectory(dir)) {
            return;
        }
        try (var stream = Files.list(dir)) {
            List<Path> jars = stream
                    .filter(p -> Files.isRegularFile(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .sorted()
                    .toList();
            for (Path jar : jars) {
                inspectJar(jar);
            }
        } catch (Exception e) {
            NoctoFabricApiMod.LOGGER.warn("[NoctoModBridge] Ошибка сканирования папки {}: {}", dir, e.getMessage());
        }
    }

    private static void inspectJar(Path jarPath) {
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            ZipEntry entry = findManifestEntry(zip);
            if (entry == null) {
                return;
            }
            boolean hasFabricManifest = zip.getEntry("fabric.mod.json") != null;
            JsonObject obj;
            try (InputStream in = zip.getInputStream(entry)) {
                obj = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }
            NoctoModManifest manifest = parseManifest(obj, jarPath);
            if (manifest == null || NoctoFabricApiMod.MOD_ID.equals(manifest.id()) || LOADED_MODS.containsKey(manifest.id())) {
                return;
            }

            if (!hasFabricManifest) {
                try {
                    FabricLauncherBase.getLauncher().addToClassPath(jarPath);
                } catch (Throwable t) {
                    NoctoFabricApiMod.LOGGER.error("[NoctoModBridge] Не удалось добавить {} в classpath: {}", jarPath.getFileName(), t.getMessage());
                    return;
                }
                applyAccessWidenerIfPresent(zip, manifest);
                for (String mixinCfg : manifest.mixins()) {
                    if (mixinCfg != null && !mixinCfg.isBlank()) {
                        Mixins.addConfiguration(mixinCfg);
                    }
                }
                PURE_NOCTO_MODS.add(manifest);
            }

            LOADED_MODS.put(manifest.id(), manifest);
            NoctoFabricApiMod.LOGGER.info("[NoctoModBridge] Загружен мод из {}: {} ({} {})",
                    jarPath.getFileName(), manifest.name(), manifest.id(), manifest.version());
        } catch (Exception e) {
            NoctoFabricApiMod.LOGGER.warn("[NoctoModBridge] Ошибка чтения {}: {}", jarPath.getFileName(), e.getMessage());
        }
    }

    private static void validateAndSortByDependencies() {
        MISSING_DEPENDENCY_WARNINGS.clear();
        FabricLoader fabric = FabricLoader.getInstance();

        for (NoctoModManifest mod : LOADED_MODS.values()) {
            for (var dep : mod.depends().entrySet()) {
                String depId = dep.getKey();
                if ("minecraft".equals(depId) || "java".equals(depId)
                        || "noctofabric".equals(depId) || NoctoFabricApiMod.MOD_ID.equals(depId)) {
                    continue;
                }
                if (!LOADED_MODS.containsKey(depId) && !fabric.isModLoaded(depId)) {
                    MISSING_DEPENDENCY_WARNINGS.add(
                            "Мод '" + mod.name() + "' (" + mod.id() + ") требует зависимость '" + depId + "' (" + dep.getValue() + "), которая не найдена!"
                    );
                }
            }
        }

        List<NoctoModManifest> sorted = new ArrayList<>(LOADED_MODS.size());
        Set<String> visited = new HashSet<>();
        Set<String> visiting = new HashSet<>();
        for (String id : LOADED_MODS.keySet()) {
            topoVisit(id, visited, visiting, sorted);
        }
        LOADED_MODS.clear();
        for (NoctoModManifest m : sorted) {
            LOADED_MODS.put(m.id(), m);
        }
    }

    private static void topoVisit(String id, Set<String> visited, Set<String> visiting, List<NoctoModManifest> out) {
        if (visited.contains(id) || visiting.contains(id)) {
            return;
        }
        NoctoModManifest mod = LOADED_MODS.get(id);
        if (mod == null) {
            return;
        }
        visiting.add(id);
        for (String depId : mod.depends().keySet()) {
            if (LOADED_MODS.containsKey(depId)) {
                topoVisit(depId, visited, visiting, out);
            }
        }
        visiting.remove(id);
        visited.add(id);
        out.add(mod);
    }

    private static void applyAccessWidenerIfPresent(ZipFile zip, NoctoModManifest manifest) {
        String awPath = manifest.accessWidener();
        if (awPath == null || awPath.isBlank()) {
            return;
        }
        ZipEntry awEntry = zip.getEntry(awPath);
        if (awEntry == null) {
            NoctoFabricApiMod.LOGGER.warn("[NoctoModBridge] AccessWidener '{}' не найден в моде {}", awPath, manifest.id());
            return;
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(zip.getInputStream(awEntry), StandardCharsets.UTF_8))) {
            Object loaderInstance = Class.forName("net.fabricmc.loader.impl.FabricLoaderImpl")
                    .getField("INSTANCE")
                    .get(null);
            Object launcher = FabricLauncherBase.getLauncher();
            String targetNs = "named";
            try {
                Object ns = launcher.getClass().getMethod("getTargetNamespace").invoke(launcher);
                if (ns instanceof String s && !s.isBlank()) {
                    targetNs = s;
                }
            } catch (NoSuchMethodException ignored) {
            }

            Object visitor = null;
            for (String methodName : new String[]{"getAccessWidener", "getClassTweaker"}) {
                try {
                    visitor = loaderInstance.getClass().getMethod(methodName).invoke(loaderInstance);
                    if (visitor != null) break;
                } catch (NoSuchMethodException ignored) {
                }
            }
            if (visitor == null) {
                return;
            }

            String[] readerClasses = {
                    "net.fabricmc.loader.impl.lib.accesswidener.AccessWidenerReader",
                    "net.fabricmc.classtweaker.api.visitor.AccessWidenerReader",
                    "net.fabricmc.classtweaker.impl.AccessWidenerReader"
            };
            for (String clsName : readerClasses) {
                try {
                    Class<?> readerCls = Class.forName(clsName);
                    for (var ctor : readerCls.getConstructors()) {
                        if (ctor.getParameterCount() == 1 && ctor.getParameterTypes()[0].isInstance(visitor)) {
                            Object awReader = ctor.newInstance(visitor);
                            try {
                                readerCls.getMethod("read", BufferedReader.class, String.class).invoke(awReader, reader, targetNs);
                            } catch (NoSuchMethodException e) {
                                readerCls.getMethod("read", BufferedReader.class).invoke(awReader, reader);
                            }
                            NoctoFabricApiMod.LOGGER.info("[NoctoModBridge] Применён AccessWidener '{}' для мода {}", awPath, manifest.id());
                            return;
                        }
                    }
                } catch (ClassNotFoundException ignored) {
                }
            }
        } catch (Throwable t) {
            NoctoFabricApiMod.LOGGER.warn("[NoctoModBridge] Ошибка AccessWidener '{}' для {}: {}", awPath, manifest.id(), t.getMessage());
        }
    }

    private static ZipEntry findManifestEntry(ZipFile zip) {
        for (String name : MANIFEST_NAMES) {
            ZipEntry e = zip.getEntry(name);
            if (e != null) return e;
        }
        return null;
    }

    private static NoctoModManifest parseManifest(JsonObject obj, Path sourcePath) {
        if (obj == null || !obj.has("id")) {
            return null;
        }
        int schema = obj.has("schemaVersion") ? obj.get("schemaVersion").getAsInt() : 1;
        String id = obj.get("id").getAsString().trim();
        if (id.isEmpty()) {
            return null;
        }
        String version = getStr(obj, "version", "0.1.0");
        String name = getStr(obj, "name", id);
        String desc = getStr(obj, "description", "");
        String license = getStr(obj, "license", "All-Rights-Reserved");
        String noctoApi = getStr(obj, "noctoApi", "*");
        String minecraft = getStr(obj, "minecraft", "*");
        String accessWidener = getStr(obj, "accessWidener", "");

        String homepage = "";
        String sources = "";
        String email = "";
        if (obj.has("contact") && obj.get("contact").isJsonObject()) {
            JsonObject c = obj.getAsJsonObject("contact");
            homepage = getStr(c, "homepage", "");
            sources = getStr(c, "sources", "");
            email = getStr(c, "email", "");
        }

        List<String> authors = readStringList(obj, "authors");
        List<String> mixins = readStringList(obj, "mixins");

        List<String> mainEp = List.of();
        List<String> clientEp = List.of();
        List<String> serverEp = List.of();
        if (obj.has("entrypoints") && obj.get("entrypoints").isJsonObject()) {
            JsonObject ep = obj.getAsJsonObject("entrypoints");
            mainEp = readStringList(ep, "main");
            clientEp = readStringList(ep, "client");
            serverEp = readStringList(ep, "server");
        }

        Map<String, String> depends = new LinkedHashMap<>();
        if (obj.has("depends") && obj.get("depends").isJsonObject()) {
            for (var e : obj.getAsJsonObject("depends").entrySet()) {
                depends.put(e.getKey(), e.getValue().getAsString());
            }
        }

        return new NoctoModManifest(
                schema, id, version, name, desc,
                authors, license, homepage, sources, email,
                noctoApi, minecraft,
                mainEp, clientEp, serverEp, mixins, accessWidener,
                Collections.unmodifiableMap(depends),
                sourcePath
        );
    }

    private static <T> void invokeInitializer(String modId, String className, Class<T> iface, Consumer<T> invoker) {
        if (className == null || className.isBlank()) {
            return;
        }
        try {
            Class<?> cls = Class.forName(className);
            Object instance = cls.getDeclaredConstructor().newInstance();
            if (!iface.isInstance(instance)) {
                NoctoFabricApiMod.LOGGER.error("[NoctoModBridge] Класс {} мода {} не реализует {}",
                        className, modId, iface.getSimpleName());
                return;
            }
            invoker.accept(iface.cast(instance));
        } catch (Throwable t) {
            NoctoFabricApiMod.LOGGER.error("[NoctoModBridge] Ошибка инициализации {} ({}): {}", modId, className, t.getMessage(), t);
        }
    }

    private static String getStr(JsonObject obj, String key, String def) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : def;
    }

    private static List<String> readStringList(JsonObject obj, String key) {
        if (!obj.has(key) || !obj.get(key).isJsonArray()) {
            return List.of();
        }
        JsonArray arr = obj.getAsJsonArray(key);
        List<String> list = new ArrayList<>(arr.size());
        for (JsonElement el : arr) {
            if (!el.isJsonNull()) {
                list.add(el.getAsString());
            }
        }
        return Collections.unmodifiableList(list);
    }
}
