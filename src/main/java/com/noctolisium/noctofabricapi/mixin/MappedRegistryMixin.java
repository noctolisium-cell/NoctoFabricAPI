package com.noctolisium.noctofabricapi.mixin;

import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Позволяет модам и NoctoFabric Core регистрировать DataComponentType, Item, Block, EntityType
 * и другие записи в ванильные BuiltInRegistries во время onInitialize() без зависимости от Fabric API.
 * В ванильном Minecraft 26.4.1 BuiltInRegistries.bootStrap() замораживает реестры до запуска модов,
 * а при повторной заморозке (RegistryAccess.freeze) ванилла бросает "Tags already present before freezing".
 */
@Mixin(MappedRegistry.class)
public abstract class MappedRegistryMixin<T> {

    @Shadow
    private boolean frozen;

    @Shadow
    private Map<T, Holder.Reference<T>> unregisteredIntrusiveHolders;

    @Unique
    private boolean nocto$hadIntrusiveHolders;

    @Unique
    private boolean nocto$frozenOnce;

    @SuppressWarnings("unchecked")
    @Inject(method = "freeze", at = @At("HEAD"), cancellable = true, require = 0)
    private void nocto$handleRefreeze(CallbackInfoReturnable<Registry<T>> cir) {
        if (this.nocto$frozenOnce) {
            this.frozen = true;
            cir.setReturnValue((Registry<T>) (Object) this);
            return;
        }
        if (this.unregisteredIntrusiveHolders != null) {
            this.nocto$hadIntrusiveHolders = true;
        }
        this.nocto$frozenOnce = true;
    }

    @Inject(method = "validateWrite(Lnet/minecraft/resources/ResourceKey;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void nocto$allowRegistrationWithKey(ResourceKey<?> key, CallbackInfo ci) {
        if (this.frozen) {
            nocto$unfreezeForModRegistration();
            ci.cancel();
        }
    }

    @Inject(method = "validateWrite()V", at = @At("HEAD"), cancellable = true, require = 0)
    private void nocto$allowRegistrationNoArg(CallbackInfo ci) {
        if (this.frozen) {
            nocto$unfreezeForModRegistration();
            ci.cancel();
        }
    }

    @Inject(method = "createIntrusiveHolder", at = @At("HEAD"), require = 0)
    private void nocto$ensureIntrusiveHolders(T value, CallbackInfoReturnable<Holder.Reference<T>> cir) {
        if (this.frozen || (this.nocto$hadIntrusiveHolders && this.unregisteredIntrusiveHolders == null)) {
            nocto$unfreezeForModRegistration();
        }
    }

    @Unique
    private void nocto$unfreezeForModRegistration() {
        this.frozen = false;
        if (this.nocto$hadIntrusiveHolders && this.unregisteredIntrusiveHolders == null) {
            this.unregisteredIntrusiveHolders = new IdentityHashMap<>();
        }
    }
}
