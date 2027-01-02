package com.noctolisium.noctofabricapi.loader;

import com.noctolisium.noctofabric.api.mod.NoctoModManifest;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.AbstractPackMetadataResources;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.server.packs.resources.IoSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Автоматически подключает assets/ и data/ всех чистых NoctoFabricMod.json-модов
 * (как JAR-файлов из mods/, так и папок ресурсов в dev-режиме IDEA) в PackRepository.
 * Синтезирует виртуальный pack.mcmeta (min_format: 82, max_format: 999), если файл отсутствует
 * или несовместим с Minecraft 26.4.1+.
 */
public final class NoctoModBridgeResourcePackSource implements RepositorySource {
    private static final Logger LOGGER = LoggerFactory.getLogger("NoctoFabricAPI");
    private static final int MIN_MC_26_4_PACK_FORMAT = 82;
    private static final int MAX_SUPPORTED_PACK_FORMAT = 999;

    private final PackType packType;

    public NoctoModBridgeResourcePackSource(PackType packType) {
        this.packType = packType;
    }

    @Override
    public void loadPacks(Consumer<Pack> packConsumer) {
        for (NoctoModManifest mod : NoctoModBridge.pureNoctoMods()) {
            Path sourcePath = mod.sourcePath();
            if (sourcePath == null) {
                continue;
            }
            Pack.ResourcesSupplier baseSupplier;
            if (Files.isRegularFile(sourcePath)) {
                baseSupplier = new FilePackResources.FileResourcesSupplier(sourcePath);
            } else if (Files.isDirectory(sourcePath)) {
                baseSupplier = new PathPackResources.PathResourcesSupplier(sourcePath);
            } else {
                continue;
            }

            byte[] virtualMetaBytes = buildVirtualPackMcmeta(mod);
            Pack.ResourcesSupplier wrappedSupplier = new Pack.ResourcesSupplier() {
                @Override
                public PackMetadataResources openMetadata(PackLocationInfo info) {
                    return new VirtualMetaResources(baseSupplier.openMetadata(info), virtualMetaBytes, mod.id());
                }

                @Override
                public Stream<PackResources> openResources(PackLocationInfo info, Pack.Metadata metadata) {
                    return baseSupplier.openResources(info, metadata);
                }
            };

            try {
                String packId = "noctomod:" + mod.id();
                PackLocationInfo info = new PackLocationInfo(
                        packId,
                        Component.literal(mod.name() + " (NoctoFabric)"),
                        PackSource.BUILT_IN,
                        Optional.empty()
                );
                PackSelectionConfig selection = new PackSelectionConfig(true, Pack.Position.BOTTOM, false);
                Pack pack = Pack.readMetaAndCreate(info, wrappedSupplier, packType, selection);
                if (pack != null) {
                    packConsumer.accept(pack);
                } else {
                    LOGGER.warn("[NoctoModBridge] Pack.readMetaAndCreate вернул null для мода '{}' ({}, type={})",
                            mod.id(), sourcePath, packType);
                }
            } catch (Throwable t) {
                LOGGER.error("[NoctoModBridge] Ошибка монтирования ресурсов мода '{}' ({}): {}",
                        mod.id(), sourcePath, t.getMessage(), t);
            }
        }
    }

    private static byte[] buildVirtualPackMcmeta(NoctoModManifest mod) {
        String desc = (mod.name() != null && !mod.name().isBlank() ? mod.name() : mod.id())
                + " (NoctoFabric " + (mod.version() != null ? mod.version() : "") + ")";
        String escaped = desc.replace("\\", "\\\\").replace("\"", "\\\"");
        String json = "{\n"
                + "  \"pack\": {\n"
                + "    \"pack_format\": " + MIN_MC_26_4_PACK_FORMAT + ",\n"
                + "    \"min_format\": " + MIN_MC_26_4_PACK_FORMAT + ",\n"
                + "    \"max_format\": " + MAX_SUPPORTED_PACK_FORMAT + ",\n"
                + "    \"supported_formats\": [" + MIN_MC_26_4_PACK_FORMAT + ", " + MAX_SUPPORTED_PACK_FORMAT + "],\n"
                + "    \"description\": \"" + escaped + "\"\n"
                + "  }\n"
                + "}\n";
        return json.getBytes(StandardCharsets.UTF_8);
    }

    private static final class VirtualMetaResources extends AbstractPackMetadataResources {
        private final PackMetadataResources delegate;
        private final byte[] virtualPackMcmeta;
        private final String modId;

        VirtualMetaResources(PackMetadataResources delegate, byte[] virtualPackMcmeta, String modId) {
            super(delegate.location());
            this.delegate = delegate;
            this.virtualPackMcmeta = virtualPackMcmeta;
            this.modId = modId;
        }

        @Override
        public IoSupplier<InputStream> getRootResource(String... elements) {
            if (elements != null && elements.length == 1 && "pack.mcmeta".equals(elements[0])) {
                IoSupplier<InputStream> real = delegate.getRootResource(elements);
                if (real == null) {
                    return () -> new ByteArrayInputStream(virtualPackMcmeta);
                }
                try (InputStream in = real.get()) {
                    String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    if (content.contains("\"min_format\"") && !content.contains("\"min_format\": 0")) {
                        byte[] realBytes = content.getBytes(StandardCharsets.UTF_8);
                        return () -> new ByteArrayInputStream(realBytes);
                    }
                    LOGGER.info("[NoctoModBridge] Мод '{}': устаревший pack.mcmeta заменён виртуальным (min_format={}, max_format={})",
                            modId, MIN_MC_26_4_PACK_FORMAT, MAX_SUPPORTED_PACK_FORMAT);
                    return () -> new ByteArrayInputStream(virtualPackMcmeta);
                } catch (IOException e) {
                    LOGGER.warn("[NoctoModBridge] Ошибка чтения pack.mcmeta мода '{}': {} — используется виртуальный.",
                            modId, e.getMessage());
                    return () -> new ByteArrayInputStream(virtualPackMcmeta);
                }
            }
            return delegate.getRootResource(elements);
        }

        @Override
        public void close() {
            delegate.close();
        }
    }
}
