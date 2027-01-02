package com.noctolisium.noctofabricapi.registry;

import net.minecraft.core.Holder;
import net.minecraft.core.NoctoHolderBridge;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Удобные типобезопасные хелперы регистрации контента напрямую в BuiltInRegistries (MC 26.4.1).
 * Автоматически привязывает Holder.Reference и финализирует BlockState/Item.BY_BLOCK без Fabric API.
 */
public final class NoctoRegistries {
    private NoctoRegistries() {}

    @SuppressWarnings("unchecked")
    public static <T> T register(Registry<? super T> registry, Identifier id, T entry) {
        Holder.Reference<Object> ref = Registry.registerForHolder((Registry<Object>) registry, id, entry);
        NoctoHolderBridge.bindIfUnbound(ref, entry);
        return entry;
    }

    public static <T extends Item> T registerItem(Identifier id, T item) {
        T registered = register(BuiltInRegistries.ITEM, id, item);
        if (registered instanceof BlockItem blockItem && blockItem.getBlock() != null) {
            Item.BY_BLOCK.put(blockItem.getBlock(), blockItem);
        }
        return registered;
    }

    public static <T extends Block> T registerBlock(Identifier id, T block) {
        T registered = register(BuiltInRegistries.BLOCK, id, block);
        finalizeBlockStates(registered);
        return registered;
    }

    /**
     * Регистрирует блок вместе с его BlockItem, привязывая все BlockState и Item.BY_BLOCK.
     */
    public static <T extends Block> T registerBlockWithItem(Identifier id, T block) {
        T registered = registerBlock(id, block);
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
        BlockItem blockItem = new BlockItem(registered, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix());
        registerItem(id, blockItem);
        return registered;
    }

    public static void finalizeBlockStates(Block block) {
        if (block == null) {
            return;
        }
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            if (Block.BLOCK_STATE_REGISTRY.getId(state) < 0) {
                Block.BLOCK_STATE_REGISTRY.add(state);
            }
            state.initCache();
        }
    }

    public static <T extends BlockEntity> BlockEntityType<T> registerBlockEntity(Identifier id, BlockEntityType<T> type) {
        return register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, type);
    }

    public static <T extends Entity> EntityType<T> registerEntityType(Identifier id, EntityType<T> type) {
        return register(BuiltInRegistries.ENTITY_TYPE, id, type);
    }

    public static <T extends MobEffect> T registerMobEffect(Identifier id, T effect) {
        return register(BuiltInRegistries.MOB_EFFECT, id, effect);
    }

    public static SoundEvent registerSound(Identifier id) {
        return register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static <T> DataComponentType<T> registerDataComponent(Identifier id, DataComponentType<T> type) {
        return register(BuiltInRegistries.DATA_COMPONENT_TYPE, id, type);
    }

    public static CreativeModeTab registerCreativeTab(Identifier id, CreativeModeTab tab) {
        return register(BuiltInRegistries.CREATIVE_MODE_TAB, id, tab);
    }

    public static <T extends AbstractContainerMenu> MenuType<T> registerMenuType(Identifier id, MenuType<T> menuType) {
        return register(BuiltInRegistries.MENU, id, menuType);
    }

    public static <T extends ParticleType<?>> T registerParticle(Identifier id, T particleType) {
        return register(BuiltInRegistries.PARTICLE_TYPE, id, particleType);
    }
}
