package com.noctolisium.noctofabricapi.mixin;

import com.noctolisium.noctofabricapi.lifecycle.NoctoServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Миксин выгрузки/удаления сущностей на сервере (замена ServerEntityEvents.ENTITY_UNLOAD).
 */
@Mixin(Entity.class)
public abstract class EntityUnloadMixin {

    @Inject(method = "setRemoved", at = @At("TAIL"), require = 0)
    private void noctoApi$onEntityRemoved(Entity.RemovalReason reason, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (self.level() instanceof ServerLevel sl) {
            NoctoServerLifecycleEvents.ENTITY_UNLOAD.invoker().onEntityUnload(self, sl);
        }
    }
}
