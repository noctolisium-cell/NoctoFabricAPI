package com.noctolisium.noctofabricapi.event;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Высокопроизводительное событие NoctoFabricAPI (замена Fabric Event&lt;T&gt;).
 * Поддерживает приоритеты, потокобезопасную регистрацию и zero-allocation вызов invoker'а.
 */
public final class NoctoEvent<T> {
    private record Entry<T>(EventPriority priority, int seq, T listener) {}

    private final Class<? super T> type;
    private final Function<T[], T> invokerFactory;
    private final List<Entry<T>> entries = new ArrayList<>();
    private int sequence = 0;
    private volatile T invoker;

    NoctoEvent(Class<? super T> type, Function<T[], T> invokerFactory) {
        this.type = Objects.requireNonNull(type, "type");
        this.invokerFactory = Objects.requireNonNull(invokerFactory, "invokerFactory");
        rebuildInvoker();
    }

    public synchronized void register(T listener) {
        register(EventPriority.NORMAL, listener);
    }

    public synchronized void register(EventPriority priority, T listener) {
        Objects.requireNonNull(listener, "listener");
        EventPriority prio = priority == null ? EventPriority.NORMAL : priority;
        entries.add(new Entry<>(prio, sequence++, listener));
        entries.sort(Comparator.<Entry<T>>comparingInt(e -> e.priority().order()).thenComparingInt(Entry::seq));
        rebuildInvoker();
    }

    public T invoker() {
        return invoker;
    }

    public synchronized int listenerCount() {
        return entries.size();
    }

    @SuppressWarnings("unchecked")
    private void rebuildInvoker() {
        T[] array = (T[]) Array.newInstance(type, entries.size());
        for (int i = 0; i < entries.size(); i++) {
            array[i] = entries.get(i).listener();
        }
        this.invoker = invokerFactory.apply(array);
    }
}
