package com.noctolisium.noctofabricapi.resource;

import net.minecraft.server.packs.repository.RepositorySource;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Реестр пользовательских источников ресурс-паков и дата-паков (замена Fabric ResourceLoader).
 */
public final class NoctoResourceRegistry {
    private static final List<RepositorySource> EXTRA_SOURCES = new CopyOnWriteArrayList<>();

    private NoctoResourceRegistry() {}

    public static void registerPackSource(RepositorySource source) {
        if (source != null && !EXTRA_SOURCES.contains(source)) {
            EXTRA_SOURCES.add(source);
        }
    }

    public static List<RepositorySource> extraSources() {
        return Collections.unmodifiableList(EXTRA_SOURCES);
    }
}
