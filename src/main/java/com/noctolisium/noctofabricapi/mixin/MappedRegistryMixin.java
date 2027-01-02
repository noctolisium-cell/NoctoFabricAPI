package com.noctolisium.noctofabricapi.mixin;

import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.NoctoHolderBridge;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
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
 * Позволяет модам и NoctoFabric Core регистрировать DataComponentType, Item, Block, EntityType,
 * CreativeModeTab и другие записи в ванильные BuiltInRegistries во время onInitialize() без Fabric API.
 * Автоматически финализирует:
 *  - Holder.Reference.bindValue(value) (устраняет краш "Trying to access unbound value");
 *  - Block.BLOCK_STATE_REGISTRY.add(state) и state.initCache() (устраняет кик IdMapper и краш рендера);
 *  - Item.BY_BLOCK.put(block, blockItem).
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

    @Inject(method = "register", at = @At("RETURN"), require = 0)
    private void nocto$finalizeLateRegistration(
            ResourceKey<T> key,
            T value,
            RegistrationInfo registrationInfo,
            CallbackInfoReturnable<Holder.Reference<T>> cir
    ) {
        if (!this.nocto$frozenOnce || value == null) {
            return;
        }
        Holder.Reference<T> ref = cir.getReturnValue();
        NoctoHolderBridge.bindIfUnbound(ref, value);

        if (value instanceof Block block) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (Block.BLOCK_STATE_REGISTRY.getId(state) < 0) {
                    Block.BLOCK_STATE_REGISTRY.add(state);
                }
                state.initCache();
            }
        } else if (value instanceof BlockItem blockItem) {
            Block block = blockItem.getBlock();
            if (block != null) {
                Item.BY_BLOCK.putIfAbsent(block, blockItem);
            }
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
