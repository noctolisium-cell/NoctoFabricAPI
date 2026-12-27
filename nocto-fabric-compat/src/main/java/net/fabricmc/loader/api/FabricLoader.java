package net.fabricmc.loader.api;

import com.noctolisium.noctoloader.NoctoDiscoveredMod;
import com.noctolisium.noctoloader.NoctoEnvironment;
import com.noctolisium.noctoloader.NoctoLoaderRuntime;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.metadata.ModMetadata;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Прослойка совместимости FabricLoader -> NoctoLoaderRuntime.
 * Позволяет Fabric-модам работать на чистом NoctoLoader без установки fabric-loader.
 */
public interface FabricLoader {
    static FabricLoader getInstance() {
        return Impl.INSTANCE;
    }

    Optional<ModContainer> getModContainer(String id);
    Collection<ModContainer> getAllMods();
    boolean isModLoaded(String id);
    boolean isDevelopmentEnvironment();
    EnvType getEnvironmentType();
    Path getGameDir();
    Path getConfigDir();
    MappingResolver getMappingResolver();

    final class Impl implements FabricLoader {
        static final Impl INSTANCE = new Impl();
        private static final MappingResolver RESOLVER = new MappingResolver() {};

        private Impl() {}

        @Override
        public Optional<ModContainer> getModContainer(String id) {
            return NoctoLoaderRuntime.getInstance().getMod(id).map(Impl::wrap);
        }

        @Override
        public Collection<ModContainer> getAllMods() {
            List<ModContainer> list = new ArrayList<>();
            for (NoctoDiscoveredMod mod : NoctoLoaderRuntime.getInstance().allMods()) {
                list.add(wrap(mod));
            }
            return list;
        }

        @Override
        public boolean isModLoaded(String id) {
            return NoctoLoaderRuntime.getInstance().isModLoaded(id);
        }

        @Override
        public boolean isDevelopmentEnvironment() {
            return Boolean.getBoolean("noctoloader.dev");
        }

        @Override
        public EnvType getEnvironmentType() {
            return NoctoLoaderRuntime.getInstance().environment() == NoctoEnvironment.SERVER
                    ? EnvType.SERVER
                    : EnvType.CLIENT;
        }

        @Override
        public Path getGameDir() {
            return NoctoLoaderRuntime.getInstance().gameDir();
        }

        @Override
        public Path getConfigDir() {
            return NoctoLoaderRuntime.getInstance().configDir();
        }

        @Override
        public MappingResolver getMappingResolver() {
            return RESOLVER;
        }

        private static ModContainer wrap(NoctoDiscoveredMod mod) {
            ModMetadata meta = new ModMetadata() {
                @Override public String getId() { return mod.id(); }
                @Override public Version getVersion() { return Version.parse(mod.version()); }
                @Override public String getName() { return mod.name(); }
                @Override public String getDescription() { return mod.description(); }
                @Override public Collection<String> getLicense() { return List.of(mod.license()); }
            };
            List<Path> roots = mod.jarPath() != null ? List.of(mod.jarPath()) : List.of();
            return new ModContainer() {
                @Override public ModMetadata getMetadata() { return meta; }
                @Override public List<Path> getRootPaths() { return roots; }
            };
        }
    }
}
