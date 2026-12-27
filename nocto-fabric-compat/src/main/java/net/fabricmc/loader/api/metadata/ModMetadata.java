package net.fabricmc.loader.api.metadata;

import net.fabricmc.loader.api.Version;

import java.util.Collection;

public interface ModMetadata {
    String getId();
    Version getVersion();
    String getName();
    String getDescription();
    Collection<String> getLicense();
}
