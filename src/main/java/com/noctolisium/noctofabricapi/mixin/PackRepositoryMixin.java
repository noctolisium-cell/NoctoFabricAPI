package com.noctolisium.noctofabricapi.mixin;

import com.noctolisium.noctofabricapi.resource.NoctoResourceRegistry;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.RepositorySource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Подключает пользовательские RepositorySource из NoctoResourceRegistry в PackRepository.
 */
@Mixin(PackRepository.class)
public abstract class PackRepositoryMixin {

    @Shadow
    @Final
    @Mutable
    private Set<RepositorySource> sources;

    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void noctoApi$injectSources(RepositorySource[] providers, CallbackInfo ci) {
        var extra = NoctoResourceRegistry.extraSources();
        if (extra.isEmpty()) return;
        Set<RepositorySource> merged = new LinkedHashSet<>(this.sources);
        merged.addAll(extra);
        this.sources = merged;
    }
}
