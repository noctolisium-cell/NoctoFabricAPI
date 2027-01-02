package com.noctolisium.noctofabricapi.util;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Стабильные утилиты сущностей для MC 26.4.1+ (спавн и синхронизируемый импульс скорости).
 */
public final class NoctoEntities {
    private NoctoEntities() {}

    /**
     * Безопасно спавнит сущность в ServerLevel.
     */
    public static boolean spawn(ServerLevel level, Entity entity) {
        if (level == null || entity == null) {
            return false;
        }
        return level.addFreshEntity(entity);
    }

    /**
     * Устанавливает скорость сущности и помечает её для немедленной сетевой синхронизации (needsSync = true).
     */
    public static void setVelocity(Entity entity, Vec3 velocity) {
        if (entity == null || velocity == null) {
            return;
        }
        entity.setDeltaMovement(velocity);
        entity.needsSync = true;
    }

    public static void setVelocity(Entity entity, double vx, double vy, double vz) {
        if (entity == null) {
            return;
        }
        entity.setDeltaMovement(vx, vy, vz);
        entity.needsSync = true;
    }

    public static void addVelocity(Entity entity, double dx, double dy, double dz) {
        if (entity == null) {
            return;
        }
        entity.setDeltaMovement(entity.getDeltaMovement().add(dx, dy, dz));
        entity.needsSync = true;
    }
}
