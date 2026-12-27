package com.noctolisium.noctofabricapi.entity;

import com.noctolisium.noctofabricapi.NoctoFabricApiMod;
import com.noctolisium.noctofabricapi.event.NoctoEvent;
import com.noctolisium.noctofabricapi.event.NoctoEventFactory;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Боевые и жизненные события сущностей (замена Fabric ServerLivingEntityEvents).
 */
public final class NoctoEntityEvents {
    private NoctoEntityEvents() {}

    @FunctionalInterface
    public interface AllowDamageCallback {
        /**
         * Верните false, чтобы отменить получение урона.
         */
        boolean allowDamage(LivingEntity entity, DamageSource source, float amount);
    }

    @FunctionalInterface
    public interface AfterDeathCallback {
        void afterDeath(LivingEntity entity, DamageSource source);
    }

    public static final NoctoEvent<AllowDamageCallback> ALLOW_DAMAGE =
            NoctoEventFactory.createArrayBacked(AllowDamageCallback.class, listeners -> (entity, source, amount) -> {
                for (AllowDamageCallback l : listeners) {
                    try {
                        if (!l.allowDamage(entity, source, amount)) {
                            return false;
                        }
                    } catch (Throwable t) {
                        NoctoFabricApiMod.LOGGER.error("[NoctoEntityEvents] Error in ALLOW_DAMAGE: {}", t.getMessage(), t);
                    }
                }
                return true;
            });

    public static final NoctoEvent<AfterDeathCallback> AFTER_DEATH =
            NoctoEventFactory.createArrayBacked(AfterDeathCallback.class, listeners -> (entity, source) -> {
                for (AfterDeathCallback l : listeners) {
                    try {
                        l.afterDeath(entity, source);
                    } catch (Throwable t) {
                        NoctoFabricApiMod.LOGGER.error("[NoctoEntityEvents] Error in AFTER_DEATH: {}", t.getMessage(), t);
                    }
                }
            });
}
