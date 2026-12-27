package com.noctolisium.noctofabricapi.mixin.client;

import com.noctolisium.noctofabricapi.client.hud.NoctoHudRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Рендерит все зарегистрированные HUD-слои NoctoHudRegistry в конце Gui#extractRenderState (MC 26.4.1).
 */
@Mixin(Gui.class)
public abstract class GuiHudMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"), require = 0)
    private void noctoApi$renderHudLayers(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        NoctoHudRegistry.renderAll(graphics, deltaTracker);
    }
}
