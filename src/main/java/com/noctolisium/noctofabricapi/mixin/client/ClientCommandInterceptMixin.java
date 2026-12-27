package com.noctolisium.noctofabricapi.mixin.client;

import com.noctolisium.noctofabricapi.command.NoctoClientCommandRegistry;
import com.noctolisium.noctofabricapi.lifecycle.NoctoClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Перехватывает клиентские команды в ClientPacketListener#sendCommand,
 * синхронизирует дерево команд в чат при handleCommands/handleLogin и шлёт CLIENT_JOIN.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientCommandInterceptMixin {

    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true, require = 0)
    private void noctoApi$onSendCommand(String command, CallbackInfo ci) {
        if (NoctoClientCommandRegistry.tryExecute(command)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleCommands", at = @At("TAIL"), require = 0)
    private void noctoApi$onHandleCommands(ClientboundCommandsPacket packet, CallbackInfo ci) {
        NoctoClientCommandRegistry.injectSuggestionsIntoClient((ClientPacketListener) (Object) this);
    }

    @Inject(method = "handleLogin", at = @At("RETURN"), require = 0)
    private void noctoApi$onHandleLogin(ClientboundLoginPacket packet, CallbackInfo ci) {
        NoctoClientCommandRegistry.injectSuggestionsIntoClient((ClientPacketListener) (Object) this);
        NoctoClientLifecycleEvents.CLIENT_JOIN.invoker().onClient(Minecraft.getInstance());
    }
}
