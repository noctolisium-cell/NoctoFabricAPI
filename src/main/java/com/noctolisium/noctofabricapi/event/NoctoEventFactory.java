package com.noctolisium.noctofabricapi.event;

import java.util.function.Function;

/**
 * Фабрика событий {@link NoctoEvent}.
 */
public final class NoctoEventFactory {
    private NoctoEventFactory() {}

    public static <T> NoctoEvent<T> createArrayBacked(Class<? super T> type, Function<T[], T> invokerFactory) {
        return new NoctoEvent<>(type, invokerFactory);
    }
}
