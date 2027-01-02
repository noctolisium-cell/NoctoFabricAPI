package com.noctolisium.noctofabricapi.registry;

import net.minecraft.core.Holder;
import net.minecraft.core.NoctoHolderBridge;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.NoctoCreativeTabBridge;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Система регистрации пользовательских вкладок креатива без зависимости от Fabric API.
 * Автоматически распределяет вкладки по свободным колонкам (Row.BOTTOM/Row.TOP)
 * и корректно привязывает Holder.Reference в BuiltInRegistries.CREATIVE_MODE_TAB.
 */
public final class NoctoCreativeTabs {
    private static final Map<Identifier, CreativeModeTab> REGISTERED_TABS = new LinkedHashMap<>();
    private static final AtomicInteger NEXT_SLOT = new AtomicInteger(0);

    private NoctoCreativeTabs() {}

    /**
     * Регистрирует новую вкладку креатива с автоматической раскладкой и привязкой Holder.Reference.
     */
    public static synchronized CreativeModeTab register(
            Identifier id,
            Component title,
            Supplier<ItemStack> icon,
            Consumer<Consumer<ItemStack>> itemPopulator
    ) {
        int slot = NEXT_SLOT.getAndIncrement();
        // Начинаем с свободного слота нижней панели (5), затем распределяем по колонкам 0..5
        CreativeModeTab.Row row = (slot % 2 == 0) ? CreativeModeTab.Row.BOTTOM : CreativeModeTab.Row.TOP;
        int column = (slot == 0) ? 5 : ((slot / 2) % 6);

        CreativeModeTab tab = NoctoCreativeTabBridge.buildTab(row, column, title, icon, itemPopulator);
        Holder.Reference<CreativeModeTab> ref = Registry.registerForHolder(BuiltInRegistries.CREATIVE_MODE_TAB, id, tab);
        NoctoHolderBridge.bindIfUnbound(ref, tab);
        REGISTERED_TABS.put(id, tab);
        return tab;
    }

    /**
     * Упрощённая регистрация вкладки креатива из списка предметов.
     */
    public static CreativeModeTab registerItems(
            Identifier id,
            Component title,
            Supplier<ItemStack> icon,
            Collection<? extends Item> items
    ) {
        return register(id, title, icon, out -> {
            if (items != null) {
                for (Item item : items) {
                    if (item != null) {
                        out.accept(new ItemStack(item));
                    }
                }
            }
        });
    }

    public static Map<Identifier, CreativeModeTab> registeredTabs() {
        return Collections.unmodifiableMap(REGISTERED_TABS);
    }
}
