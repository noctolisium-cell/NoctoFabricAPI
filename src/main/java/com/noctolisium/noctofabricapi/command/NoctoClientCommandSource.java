package com.noctolisium.noctofabricapi.command;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Method;

/**
 * Источник выполнения клиентской команды (замена FabricClientCommandSource).
 */
public final class NoctoClientCommandSource {
    private final Minecraft client;

    public NoctoClientCommandSource(Minecraft client) {
        this.client = client;
    }

    public Minecraft getClient() {
        return client;
    }

    public LocalPlayer getPlayer() {
        return client.player;
    }

    public void sendFeedback(Component message) {
        sendChat(message);
    }

    public void sendError(Component message) {
        sendChat(message);
    }

    private void sendChat(Component message) {
        if (client == null || message == null) return;
        if (client.gui != null) {
            for (String getter : new String[]{"getChat", "chat"}) {
                try {
                    Method m = client.gui.getClass().getMethod(getter);
                    Object chat = m.invoke(client.gui);
                    if (chat != null) {
                        Method add = chat.getClass().getMethod("addMessage", Component.class);
                        add.invoke(chat, message);
                        return;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        if (client.player != null) {
            try {
                Method m = client.player.getClass().getMethod("displayClientMessage", Component.class, boolean.class);
                m.invoke(client.player, message, false);
            } catch (Throwable ignored) {
            }
        }
    }
}
