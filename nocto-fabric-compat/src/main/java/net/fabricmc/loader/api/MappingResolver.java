package net.fabricmc.loader.api;

import java.util.Collection;
import java.util.List;

/**
 * Pass-through MappingResolver для необфусцированного Minecraft 26.4.1.
 */
public interface MappingResolver {
    default Collection<String> getNamespaces() {
        return List.of("named", "official");
    }

    default String getCurrentRuntimeNamespace() {
        return "named";
    }

    default String mapClassName(String namespace, String className) {
        return className;
    }

    default String unmapClassName(String targetNamespace, String className) {
        return className;
    }

    default String mapFieldName(String namespace, String owner, String name, String descriptor) {
        return name;
    }

    default String mapMethodName(String namespace, String owner, String name, String descriptor) {
        return name;
    }
}
