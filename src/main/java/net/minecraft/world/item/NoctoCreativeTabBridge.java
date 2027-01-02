package net.minecraft.world.item;

import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Внутренний мост в пакете net.minecraft.world.item для сборки CreativeModeTab
 * с доступом к CreativeModeTab.Output без зависимости от Fabric API.
 */
public final class NoctoCreativeTabBridge {
    private NoctoCreativeTabBridge() {}

    public static CreativeModeTab buildTab(
            CreativeModeTab.Row row,
            int column,
            Component title,
            Supplier<ItemStack> icon,
            Consumer<Consumer<ItemStack>> itemPopulator
    ) {
        return CreativeModeTab.builder(row, column)
                .title(title)
                .icon(icon)
                .displayItems((params, output) -> {
                    if (itemPopulator != null) {
                        itemPopulator.accept(stack -> {
                            if (stack != null && !stack.isEmpty()) {
                                output.accept(stack);
                            }
                        });
                    }
                })
                .build();
    }
}
