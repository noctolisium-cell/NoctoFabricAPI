package com.noctolisium.noctofabricapi.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Удобные типобезопасные хелперы регистрации контента напрямую в BuiltInRegistries (MC 26.4.1).
 * Заменяет Fabric Registry / ItemGroup / Component хелперы без лишних обёрток.
 */
public final class NoctoRegistries {
    private NoctoRegistries() {}

    public static <T> T register(Registry<? super T> registry, Identifier id, T entry) {
        return Registry.register(registry, id, entry);
    }

    public static <T extends Item> T registerItem(Identifier id, T item) {
        return Registry.register(BuiltInRegistries.ITEM, id, item);
    }

    public static <T extends Block> T registerBlock(Identifier id, T block) {
        return Registry.register(BuiltInRegistries.BLOCK, id, block);
    }

    public static <T extends BlockEntity> BlockEntityType<T> registerBlockEntity(Identifier id, BlockEntityType<T> type) {
        return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, type);
    }

    public static <T extends Entity> EntityType<T> registerEntityType(Identifier id, EntityType<T> type) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, id, type);
    }

    public static <T extends MobEffect> T registerMobEffect(Identifier id, T effect) {
        return Registry.register(BuiltInRegistries.MOB_EFFECT, id, effect);
    }

    public static SoundEvent registerSound(Identifier id) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static <T> DataComponentType<T> registerDataComponent(Identifier id, DataComponentType<T> type) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id, type);
    }

    public static CreativeModeTab registerCreativeTab(Identifier id, CreativeModeTab tab) {
        return Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id, tab);
    }

    public static <T extends AbstractContainerMenu> MenuType<T> registerMenuType(Identifier id, MenuType<T> menuType) {
        return Registry.register(BuiltInRegistries.MENU, id, menuType);
    }

    public static <T extends ParticleType<?>> T registerParticle(Identifier id, T particleType) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, id, particleType);
    }
}
