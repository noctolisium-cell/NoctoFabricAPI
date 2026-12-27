package com.noctolisium.noctofabricapi.mixin;

import com.noctolisium.noctofabricapi.lifecycle.NoctoServerLifecycleEvents;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Миксин входа/выхода игроков PlayerList для NoctoFabricAPI.
 */
@Mixin(PlayerList.class)
public abstract class PlayerListMixin {

    @Inject(method = "placeNewPlayer", at = @At("RETURN"), require = 0)
    private void noctoApi$onPlayerJoin(Connection connection, ServerPlayer player, CommonListenerCookie cookie, CallbackInfo ci) {
        NoctoServerLifecycleEvents.PLAYER_JOIN.invoker().onPlayer(player);
    }

    @Inject(method = "remove", at = @At("HEAD"), require = 0)
    private void noctoApi$onPlayerDisconnect(ServerPlayer player, CallbackInfo ci) {
        NoctoServerLifecycleEvents.PLAYER_DISCONNECT.invoker().onPlayer(player);
    }
}
