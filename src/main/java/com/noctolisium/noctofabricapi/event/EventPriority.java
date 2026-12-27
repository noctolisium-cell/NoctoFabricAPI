package com.noctolisium.noctofabricapi.event;

/**
 * Приоритеты вызова слушателей в {@link NoctoEvent}.
 * Меньшее значение {@link #order()} выполняется раньше.
 */
public enum EventPriority {
    HIGHEST(-1000),
    HIGH(-500),
    NORMAL(0),
    LOW(500),
    LOWEST(1000);

    private final int order;

    EventPriority(int order) {
        this.order = order;
    }

    public int order() {
        return order;
    }
}
