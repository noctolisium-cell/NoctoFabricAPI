package com.noctolisium.noctofabricapi.client.keybind;

import net.minecraft.client.KeyMapping;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Реестр клиентских привязок клавиш (замена Fabric KeyBindingHelper).
 */
public final class NoctoKeyMappingRegistry {
    private static final List<KeyMapping> REGISTERED = new CopyOnWriteArrayList<>();

    private NoctoKeyMappingRegistry() {}

    public static KeyMapping registerKeyMapping(KeyMapping mapping) {
        Objects.requireNonNull(mapping, "mapping");
        if (!REGISTERED.contains(mapping)) {
            REGISTERED.add(mapping);
        }
        return mapping;
    }

    public static List<KeyMapping> all() {
        return Collections.unmodifiableList(REGISTERED);
    }
}
