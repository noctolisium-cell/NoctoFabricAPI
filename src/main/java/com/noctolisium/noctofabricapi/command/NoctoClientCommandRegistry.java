package com.noctolisium.noctofabricapi.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.noctolisium.noctofabricapi.NoctoFabricApiMod;
import com.noctolisium.noctofabricapi.event.NoctoEvent;
import com.noctolisium.noctofabricapi.event.NoctoEventFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Consumer;

/**
 * Самостоятельный клиентский Brigadier-диспетчер команд (полная замена Fabric ClientCommandRegistrationCallback + ClientCommands).
 */
public final class NoctoClientCommandRegistry {
    private static final CommandDispatcher<NoctoClientCommandSource> DISPATCHER = new CommandDispatcher<>();
    private static volatile boolean built = false;

    private NoctoClientCommandRegistry() {}

    @FunctionalInterface
    public interface RegisterCallback {
        void register(CommandDispatcher<NoctoClientCommandSource> dispatcher);
    }

    public static final NoctoEvent<RegisterCallback> REGISTER =
            NoctoEventFactory.createArrayBacked(RegisterCallback.class, listeners -> dispatcher -> {
                for (RegisterCallback l : listeners) {
                    try {
                        l.register(dispatcher);
                    } catch (Throwable t) {
                        NoctoFabricApiMod.LOGGER.error("[NoctoClientCommandRegistry] Error registering client command: {}", t.getMessage(), t);
                    }
                }
            });

    public static LiteralArgumentBuilder<NoctoClientCommandSource> literal(String name) {
        return LiteralArgumentBuilder.literal(name);
    }

    public static <T> RequiredArgumentBuilder<NoctoClientCommandSource, T> argument(String name, ArgumentType<T> type) {
        return RequiredArgumentBuilder.argument(name, type);
    }

    public static void register(Consumer<CommandDispatcher<NoctoClientCommandSource>> callback) {
        if (callback == null) return;
        REGISTER.register(callback::accept);
        if (built) {
            callback.accept(DISPATCHER);
        }
    }

    public static synchronized void ensureBuilt() {
        if (built) return;
        built = true;
        REGISTER.invoker().register(DISPATCHER);
        List<String> names = DISPATCHER.getRoot().getChildren().stream().map(CommandNode::getName).toList();
        NoctoFabricApiMod.LOGGER.info("[NoctoClientCommandRegistry] Registered {} client root commands: {}", names.size(), names);
    }

    public static CommandDispatcher<NoctoClientCommandSource> dispatcher() {
        ensureBuilt();
        return DISPATCHER;
    }

    /**
     * Добавляет дерево клиентских (и резервно серверных) команд в ClientPacketListener.commands,
     * чтобы в чате работали подсказки (Tab) и корректная подсветка синтаксиса вместо красной ошибки.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void injectSuggestionsIntoClient(ClientPacketListener listener) {
        if (listener == null) return;
        ensureBuilt();
        CommandDispatcher clientDispatcher = findClientDispatcher(listener);
        if (clientDispatcher == null) {
            StringBuilder fields = new StringBuilder();
            for (Field f : listener.getClass().getDeclaredFields()) {
                String t = f.getType().getSimpleName();
                if (t.toLowerCase().contains("command") || t.toLowerCase().contains("box") || t.toLowerCase().contains("suggest")) {
                    if (!fields.isEmpty()) fields.append(", ");
                    fields.append(t).append(' ').append(f.getName());
                }
            }
            NoctoFabricApiMod.LOGGER.warn("[NoctoClientCommandRegistry] ClientPacketListener CommandDispatcher not found for autocomplete (candidate fields: [{}]).", fields);
            return;
        }
        java.util.function.Predicate defaultReq = findClientPermissionPredicate(clientDispatcher);
        int added = 0;
        added += copyChildren(DISPATCHER.getRoot(), clientDispatcher.getRoot(), defaultReq);
        added += copyChildren(NoctoCommandEvents.getCoreDispatcher().getRoot(), clientDispatcher.getRoot(), defaultReq);
        if (added > 0) {
            NoctoFabricApiMod.LOGGER.info("[NoctoClientCommandRegistry] Injected {} command roots into client chat autocomplete.", added);
        }
    }

    @SuppressWarnings("rawtypes")
    private static java.util.function.Predicate findClientPermissionPredicate(CommandDispatcher clientDispatcher) {
        for (String name : new String[]{"help", "me", "list", "msg"}) {
            CommandNode node = clientDispatcher.getRoot().getChild(name);
            if (node != null && node.getRequirement() != null) {
                return node.getRequirement();
            }
        }
        for (Object obj : clientDispatcher.getRoot().getChildren()) {
            if (obj instanceof CommandNode node && node.getRequirement() != null) {
                return node.getRequirement();
            }
        }
        return null;
    }

    @SuppressWarnings("rawtypes")
    private static CommandDispatcher findClientDispatcher(ClientPacketListener listener) {
        try {
            Method m = listener.getClass().getMethod("getCommands");
            Object res = m.invoke(listener);
            if (res instanceof CommandDispatcher d) {
                return d;
            }
        } catch (Throwable ignored) {
        }
        return findClientDispatcherRecursive(listener, 2);
    }

    @SuppressWarnings("rawtypes")
    private static CommandDispatcher findClientDispatcherRecursive(Object target, int depth) {
        if (target == null || depth < 0) return null;
        if (target instanceof CommandDispatcher d) {
            return d;
        }
        Class<?> cls = target.getClass();
        while (cls != null && cls != Object.class) {
            for (Field f : cls.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                if (CommandDispatcher.class.isAssignableFrom(f.getType())) {
                    try {
                        f.setAccessible(true);
                        Object val = f.get(target);
                        if (val instanceof CommandDispatcher d) {
                            return d;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
            if (depth > 0) {
                for (Field f : cls.getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                    String tn = f.getType().getSimpleName().toLowerCase();
                    if (tn.contains("box") || tn.contains("command") || tn.contains("suggest") || tn.contains("parse") || tn.contains("dispatch")) {
                        try {
                            f.setAccessible(true);
                            Object nested = f.get(target);
                            CommandDispatcher found = findClientDispatcherRecursive(nested, depth - 1);
                            if (found != null) return found;
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
            cls = cls.getSuperclass();
        }
        return null;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int copyChildren(CommandNode<?> sourceParent, CommandNode targetParent, java.util.function.Predicate defaultReq) {
        int count = 0;
        for (CommandNode<?> child : sourceParent.getChildren()) {
            if (targetParent.getChild(child.getName()) != null) {
                continue;
            }
            CommandNode cloned;
            if (child instanceof LiteralCommandNode<?> lit) {
                LiteralArgumentBuilder builder = LiteralArgumentBuilder.literal(lit.getLiteral());
                if (defaultReq != null) {
                    builder.requires(defaultReq);
                }
                if (lit.getCommand() != null) {
                    builder.executes(ctx -> 1);
                }
                cloned = builder.build();
            } else if (child instanceof ArgumentCommandNode<?, ?> arg) {
                RequiredArgumentBuilder builder = RequiredArgumentBuilder.argument(arg.getName(), arg.getType());
                if (defaultReq != null) {
                    builder.requires(defaultReq);
                }
                if (arg.getCommand() != null) {
                    builder.executes(ctx -> 1);
                }
                cloned = builder.build();
            } else {
                continue;
            }
            copyChildren(child, cloned, defaultReq);
            targetParent.addChild(cloned);
            count++;
        }
        return count;
    }

    /**
     * Пытается выполнить клиентскую команду (без ведущего '/').
     * Возвращает true, если корневая команда зарегистрирована в NoctoClientCommandRegistry и перехвачена локально.
     */
    public static boolean tryExecute(String rawCommand) {
        if (rawCommand == null || rawCommand.isBlank()) return false;
        ensureBuilt();
        String trimmed = rawCommand.startsWith("/") ? rawCommand.substring(1).trim() : rawCommand.trim();
        if (trimmed.isEmpty()) return false;

        int space = trimmed.indexOf(' ');
        String rootName = space >= 0 ? trimmed.substring(0, space) : trimmed;
        if (DISPATCHER.getRoot().getChild(rootName) == null) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        NoctoClientCommandSource source = new NoctoClientCommandSource(mc);
        try {
            ParseResults<NoctoClientCommandSource> parsed = DISPATCHER.parse(trimmed, source);
            DISPATCHER.execute(parsed);
        } catch (CommandSyntaxException ex) {
            source.sendError(Component.literal("§c" + ex.getMessage()));
        } catch (Throwable t) {
            NoctoFabricApiMod.LOGGER.error("[NoctoClientCommandRegistry] Command /{} failed: {}", trimmed, t.getMessage(), t);
            source.sendError(Component.literal("§c[NoctoFabricAPI] Ошибка команды: " + t.getMessage()));
        }
        return true;
    }
}
