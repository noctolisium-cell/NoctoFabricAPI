package com.noctolisium.noctofabricapi.mixin;

import com.noctolisium.noctofabricapi.entity.NoctoEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * События урона и смерти живых сущностей (ALLOW_DAMAGE, AFTER_DEATH).
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityEventsMixin {

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true, require = 0)
    private void noctoApi$onAllowDamage(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!NoctoEntityEvents.ALLOW_DAMAGE.invoker().allowDamage(self, source, amount)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "die", at = @At("TAIL"), require = 0)
    private void noctoApi$onAfterDeath(DamageSource source, CallbackInfo ci) {
        NoctoEntityEvents.AFTER_DEATH.invoker().afterDeath((LivingEntity) (Object) this, source);
    }
}
