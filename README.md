# NoctoFabricAPI

**Standalone, Zero-Fabric-API Runtime Library for Minecraft `26.4.1`**  
*Noctolisium Team • MIT License • Java 25 • Gradle 9.8.0 Kotlin DSL • Fabric Loader 0.20.1+*

[Русская версия](README.ru.md)

**NoctoFabricAPI** is a lightweight, self-contained runtime library built so **NoctoFabric Core** and content mods run completely independently of `fabric-api`, while staying 100% compatible with Fabric Loader and standard Fabric mods.

## Included Subsystems

| Package | Key Classes | Replaces |
| :--- | :--- | :--- |
| `event` | `NoctoEvent`, `NoctoEventFactory`, `EventPriority` | Fabric Base Events |
| `lifecycle` | `NoctoServerLifecycleEvents`, `NoctoClientLifecycleEvents` | `ServerLifecycleEvents`, `ServerTickEvents`, `ClientTickEvents`, `ServerEntityEvents`, `Server/ClientPlayConnectionEvents` |
| `networking` | `NoctoNetworking`, `NoctoClientNetworking` | `PayloadTypeRegistry`, `ServerPlayNetworking`, `ClientPlayNetworking` |
| `command` | `NoctoCommandEvents`, `NoctoClientCommandRegistry`, `NoctoClientCommandSource` | `CommandRegistrationCallback`, `ClientCommandRegistrationCallback`, `ClientCommands` (with native MC `26.4.1` `ParseBox` / `PermissionProviderCheck` & chat Tab-completion) |
| `client.hud` | `NoctoHudRegistry` | `HudElementRegistry` |
| `client.screen` | `NoctoScreenEvents` | `ScreenEvents` |
| `client.keybind` | `NoctoKeyMappingRegistry` | `KeyBindingHelper` |
| `interaction` | `NoctoInteractionEvents` | `UseItemCallback`, `UseBlockCallback`, `PlayerBlockBreakEvents` |
| `entity` | `NoctoEntityEvents` | `ServerLivingEntityEvents` |
| `registry` | `NoctoRegistries` | Built-in Registry & Data Component helpers (with automatic `26.4.1` registry unfreeze handling) |
| `resource` | `NoctoResourceRegistry` | Fabric Resource Loader (`RepositorySource` injection) |

## Quick Examples

### Server Command (native `26.4.1` `ParseBox` + Tab-completion)
```java
NoctoCommandEvents.REGISTER.register((dispatcher, registryAccess, env) -> {
    dispatcher.register(Commands.literal("hello")
        .executes(ctx -> {
            ctx.getSource().sendSuccess(() -> Component.literal("Hello from NoctoFabricAPI!"), false);
            return 1;
        }));
});
```

### Client Command (cheat-free, with chat Tab-completion)
```java
NoctoClientCommandRegistry.register(dispatcher -> {
    dispatcher.register(NoctoClientCommandRegistry.literal("myui")
        .executes(ctx -> {
            ctx.getSource().sendFeedback(Component.literal("Opening UI..."));
            return 1;
        }));
});
```

### HUD Overlay
```java
NoctoHudRegistry.addLast(
    Identifier.fromNamespaceAndPath("my_mod", "status_hud"),
    (guiGraphics, deltaTracker) -> {
        // Render HUD widget
    }
);
```

## Building (Windows CMD)

```bat
cd /d D:\NoctoFabricAPI
build-api.bat
```

This compiles `build\libs\NoctoFabricAPI-<ver>+26.4.1.jar` (retaining the latest 3 versions automatically) and publishes `com.noctolisium.noctofabricapi:noctofabric-api` to Maven Local (`mavenLocal()`).
