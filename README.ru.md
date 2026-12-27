# NoctoFabricAPI

**Полностью самостоятельная библиотека-API для Minecraft `26.4.1` без привязки к Fabric API**  
*Noctolisium Team • Лицензия MIT • Java 25 • Gradle 9.8.0 Kotlin DSL • Fabric Loader 0.20.1+*

[English version](README.md)

**NoctoFabricAPI** создана для того, чтобы ядро **NoctoFabric** и любые контент-моды работали на собственных системах без зависимости от `fabric-api`, при этом сохраняя 100% совместимость с `fabric-loader` и обычными Fabric-модами.

## Подсистемы

| Пакет | Основные классы | Что заменяет |
| :--- | :--- | :--- |
| `event` | `NoctoEvent`, `NoctoEventFactory`, `EventPriority` | Событийная шина Fabric с приоритетами |
| `lifecycle` | `NoctoServerLifecycleEvents`, `NoctoClientLifecycleEvents` | `ServerLifecycleEvents`, `Server/ClientTickEvents`, `ServerEntityEvents`, `PlayConnectionEvents` |
| `networking` | `NoctoNetworking`, `NoctoClientNetworking` | `PayloadTypeRegistry`, `ServerPlayNetworking`, `ClientPlayNetworking` (напрямую поверх `CustomPacketPayload`) |
| `command` | `NoctoCommandEvents`, `NoctoClientCommandRegistry`, `NoctoClientCommandSource` | `CommandRegistrationCallback` и клиентские команды (`ClientCommands`) с нативной поддержкой `ParseBox` / `PermissionProviderCheck` и Tab-дополнением в чате `26.4.1` |
| `client.hud` | `NoctoHudRegistry` | `HudElementRegistry` (слои поверх `Gui#extractRenderState`) |
| `client.screen` | `NoctoScreenEvents` | `ScreenEvents` (`BEFORE_INIT`, `AFTER_INIT`, `AFTER_RENDER`) |
| `client.keybind` | `NoctoKeyMappingRegistry` | `KeyBindingHelper` |
| `interaction` | `NoctoInteractionEvents` | `UseItemCallback`, `UseBlockCallback`, `BEFORE_BLOCK_BREAK` |
| `entity` | `NoctoEntityEvents` | `ALLOW_DAMAGE`, `AFTER_DEATH` |
| `registry` | `NoctoRegistries` | Хелперы регистрации предметов, блоков, сущностей, эффектов, звуков, Data Components (авто-разморозка реестров в `26.4.1`) |
| `resource` | `NoctoResourceRegistry` | Подключение собственных ресурс-паков и дата-паков (`RepositorySource`) |

## Быстрые примеры использования

### Серверная команда (с авто-поддержкой `ParseBox` и Tab-дополнения `26.4.1`)
```java
NoctoCommandEvents.REGISTER.register((dispatcher, registryAccess, env) -> {
    dispatcher.register(Commands.literal("hello")
        .executes(ctx -> {
            ctx.getSource().sendSuccess(() -> Component.literal("Привет из NoctoFabricAPI!"), false);
            return 1;
        }));
});
```

### Клиентская команда (работает локально без читов, с Tab-дополнением)
```java
NoctoClientCommandRegistry.register(dispatcher -> {
    dispatcher.register(NoctoClientCommandRegistry.literal("myui")
        .executes(ctx -> {
            ctx.getSource().sendFeedback(Component.literal("Открываем UI..."));
            return 1;
        }));
});
```

### Слой HUD
```java
NoctoHudRegistry.addLast(
    Identifier.fromNamespaceAndPath("my_mod", "status_hud"),
    (guiGraphics, deltaTracker) -> {
        // Отрисовка виджета
    }
);
```

## Сборка (Windows CMD)

```bat
cd /d D:\NoctoFabricAPI
build-api.bat
```

Скрипт собирает `build\libs\NoctoFabricAPI-<ver>+26.4.1.jar` (с автоматическим хранением 3 последних версий) и публикует артефакт в локальный Maven (`mavenLocal()`).
