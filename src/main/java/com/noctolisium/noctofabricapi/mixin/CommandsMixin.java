package com.noctolisium.noctofabricapi.mixin;

import com.noctolisium.noctofabricapi.command.NoctoCommandEvents;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.ParseBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Подключает собственный диспетчер команд NoctoCommandEvents к жизненному циклу Commands.
 * Когда команды синхронизированы в ванильный Commands (syncedToVanilla=true), выполнение идёт
 * нативно через ванильный ParseBox (корректно работают EntityArgument и все аргументы 26.4.1).
 * Резервный перехват включается только если ванильный диспетчер не найден.
 */
@Mixin(Commands.class)
public abstract class CommandsMixin {

    @Inject(
            method = "<init>(Lnet/minecraft/commands/Commands$CommandSelection;Lnet/minecraft/commands/CommandBuildContext;)V",
            at = @At("TAIL"),
            require = 0
    )
    private void noctoApi$onRegisterCommands(Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo ci) {
        NoctoCommandEvents.registerIntoVanillaCommands((Commands) (Object) this, context, selection);
    }

    @Inject(method = "performPrefixedCommand", at = @At("HEAD"), cancellable = true, require = 0)
    private void noctoApi$onPerformPrefixedCommand(CommandSourceStack source, String command, CallbackInfo ci) {
        if (!NoctoCommandEvents.isSyncedToVanilla() && NoctoCommandEvents.tryDispatch(source, command)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "performCommand(Lnet/minecraft/commands/CommandSourceStack;Lnet/minecraft/commands/ParseBox$Result;Ljava/lang/String;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void noctoApi$onPerformCommand(
            CommandSourceStack source,
            ParseBox.Result parseResult,
            String command,
            CallbackInfo ci
    ) {
        if (!NoctoCommandEvents.isSyncedToVanilla() && NoctoCommandEvents.tryDispatch(source, command)) {
            ci.cancel();
        }
    }
}
