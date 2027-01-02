package net.minecraft.core;

/**
 * Внутренний мост в пакете net.minecraft.core для привязки Holder.Reference
 * при регистрации записей в замороженные BuiltInRegistries после Bootstrap.bootStrap().
 */
public final class NoctoHolderBridge {
    private NoctoHolderBridge() {}

    public static <T> void bindIfUnbound(Holder.Reference<T> ref, T value) {
        if (ref != null && value != null && !ref.isBound()) {
            ref.bindValue(value);
        }
    }
}
