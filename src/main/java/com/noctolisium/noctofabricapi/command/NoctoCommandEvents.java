package com.noctolisium.noctofabricapi.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import com.noctolisium.noctofabricapi.NoctoFabricApiMod;
import com.noctolisium.noctofabricapi.event.NoctoEvent;
import com.noctolisium.noctofabricapi.event.NoctoEventFactory;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Собственная система регистрации и выполнения серверных команд Brigadier в NoctoFabricAPI.
 * Регистрирует команды напрямую в ванильный диспетчер Commands (для автодополнения и чата)
 * и держит собственный резервный CommandDispatcher ядра.
 */
public final class NoctoCommandEvents {
    private static volatile CommandDispatcher<CommandSourceStack> coreDispatcher = new CommandDispatcher<>();
    private static volatile boolean built = false;
    private static volatile boolean syncedToVanilla = false;

    private NoctoCommandEvents() {}

    public static boolean isSyncedToVanilla() {
        return syncedToVanilla;
    }

    @FunctionalInterface
    public interface RegisterCallback {
        void register(
                CommandDispatcher<CommandSourceStack> dispatcher,
                CommandBuildContext registryAccess,
                Commands.CommandSelection environment
        );
    }

    public static final NoctoEvent<RegisterCallback> REGISTER =
            NoctoEventFactory.createArrayBacked(RegisterCallback.class, listeners -> (dispatcher, access, env) -> {
                for (RegisterCallback l : listeners) {
                    try {
                        l.register(dispatcher, access, env);
                    } catch (Throwable t) {
                        NoctoFabricApiMod.LOGGER.error("[NoctoCommandEvents] Error registering server commands: {}", t.getMessage(), t);
                    }
                }
            });

    /**
     * Гарантирует, что собственный диспетчер команд ядра собран хотя бы один раз.
     */
    public static synchronized CommandDispatcher<CommandSourceStack> ensureBuilt() {
        if (!built || coreDispatcher.getRoot().getChildren().isEmpty()) {
            rebuildCoreDispatcher(null, Commands.CommandSelection.ALL);
        }
        return coreDispatcher;
    }

    /**
     * Пересобирает собственный диспетчер команд ядра при инициализации мира/сервера.
     */
    public static synchronized void rebuildCoreDispatcher(CommandBuildContext context, Commands.CommandSelection selection) {
        CommandDispatcher<CommandSourceStack> fresh = new CommandDispatcher<>();
        REGISTER.invoker().register(fresh, context, selection != null ? selection : Commands.CommandSelection.ALL);
        coreDispatcher = fresh;
        built = true;
        List<String> names = fresh.getRoot().getChildren().stream().map(CommandNode::getName).toList();
        NoctoFabricApiMod.LOGGER.info("[NoctoCommandEvents] Registered {} server root commands: {}", names.size(), names);
    }

    /**
     * Регистрирует команды и в собственный диспетчер ядра, и в ванильный Commands (если найден CommandDispatcher).
     * В MC 26.4.1 CommandBox требует PermissionProviderCheck вместо дефолтной лямбды Brigadier —
     * автоматически подставляем безопасный ванильный предикат (как у /help) на все узлы без явного PermissionProviderCheck.
     */
    @SuppressWarnings("unchecked")
    public static void registerIntoVanillaCommands(
            Commands commands,
            CommandBuildContext context,
            Commands.CommandSelection selection
    ) {
        rebuildCoreDispatcher(context, selection);
        if (commands == null) {
            return;
        }
        java.util.Set<CommandDispatcher<CommandSourceStack>> dispatchers = findAllVanillaDispatchers(commands);
        if (!dispatchers.isEmpty()) {
            java.util.function.Predicate<CommandSourceStack> defaultPerm = null;
            for (CommandDispatcher<CommandSourceStack> d : dispatchers) {
                defaultPerm = findDefaultPermissionPredicate(d);
                if (defaultPerm != null) break;
            }
            if (defaultPerm == null) {
                NoctoFabricApiMod.LOGGER.warn("[NoctoCommandEvents] Default PermissionProviderCheck not found in vanilla Commands (skipping vanilla sync to avoid CommandBox rejection).");
                return;
            }
            CommandDispatcher<CommandSourceStack> staged = new CommandDispatcher<>();
            REGISTER.invoker().register(staged, context, selection != null ? selection : Commands.CommandSelection.ALL);
            normalizeRequirements(staged.getRoot(), defaultPerm);
            for (CommandDispatcher<CommandSourceStack> vanilla : dispatchers) {
                for (CommandNode<CommandSourceStack> rootChild : staged.getRoot().getChildren()) {
                    vanilla.getRoot().addChild(rootChild);
                }
            }
            syncedToVanilla = true;
            List<String> synced = staged.getRoot().getChildren().stream().map(CommandNode::getName).toList();
            NoctoFabricApiMod.LOGGER.info("[NoctoCommandEvents] Synced {} server commands into {} vanilla Commands dispatcher(s): {}", synced.size(), dispatchers.size(), synced);
        } else {
            StringBuilder fields = new StringBuilder();
            for (Field f : commands.getClass().getDeclaredFields()) {
                if (!fields.isEmpty()) fields.append(", ");
                fields.append(f.getType().getSimpleName()).append(' ').append(f.getName());
            }
            NoctoFabricApiMod.LOGGER.warn("[NoctoCommandEvents] Vanilla Commands dispatcher not found via reflection (fields: [{}]; using coreDispatcher fallback).", fields);
        }
    }

    private static java.util.function.Predicate<CommandSourceStack> findDefaultPermissionPredicate(
            CommandDispatcher<CommandSourceStack> vanilla
    ) {
        for (String name : new String[]{"help", "me", "list", "trigger", "msg"}) {
            CommandNode<CommandSourceStack> node = vanilla.getRoot().getChild(name);
            if (node != null && node.getRequirement() != null
                    && node.getRequirement().getClass().getSimpleName().contains("Permission")) {
                return node.getRequirement();
            }
        }
        for (CommandNode<CommandSourceStack> node : vanilla.getRoot().getChildren()) {
            if (node.getRequirement() != null
                    && node.getRequirement().getClass().getSimpleName().contains("Permission")) {
                return node.getRequirement();
            }
        }
        return null;
    }

    private static void normalizeRequirements(
            CommandNode<CommandSourceStack> node,
            java.util.function.Predicate<CommandSourceStack> defaultPerm
    ) {
        Field reqField = null;
        for (Field f : CommandNode.class.getDeclaredFields()) {
            if (java.util.function.Predicate.class.isAssignableFrom(f.getType())) {
                f.setAccessible(true);
                reqField = f;
                break;
            }
        }
        if (reqField == null) return;
        normalizeRequirementsRecursive(node, defaultPerm, reqField);
    }

    private static void normalizeRequirementsRecursive(
            CommandNode<CommandSourceStack> node,
            java.util.function.Predicate<CommandSourceStack> defaultPerm,
            Field reqField
    ) {
        for (CommandNode<CommandSourceStack> child : node.getChildren()) {
            java.util.function.Predicate<CommandSourceStack> req = child.getRequirement();
            if (req == null || !req.getClass().getSimpleName().contains("Permission")) {
                try {
                    reqField.set(child, defaultPerm);
                } catch (Throwable ignored) {
                }
            }
            normalizeRequirementsRecursive(child, defaultPerm, reqField);
        }
    }

    /**
     * Подключает серверные команды ядра при старте MinecraftServer (страховка, если сигнатура Commands.<init> отличается).
     */
    public static void attachToServer(MinecraftServer server) {
        if (server == null) return;
        try {
            Commands commands = server.getCommands();
            registerIntoVanillaCommands(commands, null, Commands.CommandSelection.ALL);
        } catch (Throwable t) {
            NoctoFabricApiMod.LOGGER.error("[NoctoCommandEvents] Failed to attach server commands: {}", t.getMessage(), t);
            ensureBuilt();
        }
    }

    @SuppressWarnings("unchecked")
    private static java.util.Set<CommandDispatcher<CommandSourceStack>> findAllVanillaDispatchers(Commands commands) {
        java.util.Set<CommandDispatcher<CommandSourceStack>> result =
                java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        try {
            Method m = commands.getClass().getMethod("getDispatcher");
            Object res = m.invoke(commands);
            if (res instanceof CommandDispatcher<?> d) {
                result.add((CommandDispatcher<CommandSourceStack>) d);
            }
        } catch (Throwable ignored) {
        }
        collectDispatchersRecursive(commands, 2, result);
        return result;
    }

    @SuppressWarnings("unchecked")
    private static void collectDispatchersRecursive(
            Object target,
            int depth,
            java.util.Set<CommandDispatcher<CommandSourceStack>> out
    ) {
        if (target == null || depth < 0) return;
        if (target instanceof CommandDispatcher<?> d) {
            out.add((CommandDispatcher<CommandSourceStack>) d);
            return;
        }
        Class<?> cls = target.getClass();
        while (cls != null && cls != Object.class) {
            for (Field f : cls.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                Class<?> ft = f.getType();
                if (CommandDispatcher.class.isAssignableFrom(ft)) {
                    try {
                        f.setAccessible(true);
                        Object val = f.get(target);
                        if (val instanceof CommandDispatcher<?> d) {
                            out.add((CommandDispatcher<CommandSourceStack>) d);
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
                            collectDispatchersRecursive(nested, depth - 1, out);
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
            cls = cls.getSuperclass();
        }
    }

    /**
     * Возвращает текущий собственный диспетчер команд ядра NoctoFabricAPI.
     */
    public static CommandDispatcher<CommandSourceStack> getCoreDispatcher() {
        return ensureBuilt();
    }

    /**
     * Пытается выполнить команду через собственный диспетчер ядра.
     * Возвращает true, если корневая команда зарегистрирована в NoctoCommandEvents (дальше ваниль можно не дергать).
     */
    public static boolean tryDispatch(CommandSourceStack source, String rawCommand) {
        if (source == null || rawCommand == null || rawCommand.isBlank()) {
            return false;
        }
        String trimmed = rawCommand.startsWith("/") ? rawCommand.substring(1).trim() : rawCommand.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        int space = trimmed.indexOf(' ');
        String rootName = space >= 0 ? trimmed.substring(0, space) : trimmed;

        CommandDispatcher<CommandSourceStack> dispatcher = ensureBuilt();
        if (dispatcher.getRoot().getChild(rootName) == null) {
            return false;
        }

        try {
            dispatcher.execute(trimmed, source);
        } catch (CommandSyntaxException e) {
            source.sendFailure(Component.literal(e.getMessage()));
        } catch (Throwable t) {
            NoctoFabricApiMod.LOGGER.error("[NoctoCommandEvents] Failed to execute '/{}': {}", trimmed, t.getMessage(), t);
            source.sendFailure(Component.literal("Nocto command error: " + t.getMessage()));
        }
        return true;
    }
}
