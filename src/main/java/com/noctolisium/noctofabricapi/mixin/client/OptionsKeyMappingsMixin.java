package com.noctolisium.noctofabricapi.mixin.client;

import com.noctolisium.noctofabricapi.client.keybind.NoctoKeyMappingRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Подключает клавиши из NoctoKeyMappingRegistry в Options.keyMappings без Fabric KeyBindingHelper.
 */
@Mixin(Options.class)
public abstract class OptionsKeyMappingsMixin {

    @Shadow
    @Final
    @Mutable
    public KeyMapping[] keyMappings;

    @Inject(method = "load", at = @At("HEAD"), require = 0)
    private void noctoApi$mergeKeyMappings(CallbackInfo ci) {
        List<KeyMapping> extra = NoctoKeyMappingRegistry.all();
        if (extra.isEmpty() || this.keyMappings == null) return;
        List<KeyMapping> merged = new ArrayList<>(Arrays.asList(this.keyMappings));
        for (KeyMapping km : extra) {
            if (!merged.contains(km)) {
                merged.add(km);
            }
        }
        this.keyMappings = merged.toArray(new KeyMapping[0]);
    }
}
