package com.noctolisium.noctofabricapi.util;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Стабильные утилиты игрока для MC 26.4.1+ без зависимости от Fabric API.
 */
public final class NoctoPlayerUtils {
    private NoctoPlayerUtils() {}

    /**
     * Добавляет предмет в инвентарь игрока; если инвентарь полон — безопасно выбрасывает остаток у ног игрока.
     */
    public static boolean giveOrDrop(Player player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) {
            return false;
        }
        ItemStack copy = stack.copy();
        boolean added = player.getInventory().add(copy);
        if (!added || !copy.isEmpty()) {
            player.drop(copy, false, Prediction.SERVER_ONLY);
            return false;
        }
        return true;
    }

    /**
     * Отправляет сообщение в action-bar (overlay) игрока в MC 26.4.1+.
     */
    public static void sendActionBar(Player player, Component message) {
        if (player != null && message != null) {
            player.sendOverlayMessage(message);
        }
    }
}
