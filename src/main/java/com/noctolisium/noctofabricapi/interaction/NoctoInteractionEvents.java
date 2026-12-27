package com.noctolisium.noctofabricapi.interaction;

import com.noctolisium.noctofabricapi.NoctoFabricApiMod;
import com.noctolisium.noctofabricapi.event.NoctoEvent;
import com.noctolisium.noctofabricapi.event.NoctoEventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * События взаимодействия игрока с миром, предметами и блоками (замена Fabric UseItemCallback, UseBlockCallback, PlayerBlockBreakEvents).
 */
public final class NoctoInteractionEvents {
    private NoctoInteractionEvents() {}

    @FunctionalInterface
    public interface UseItemCallback {
        InteractionResult interact(ServerPlayer player, ServerLevel level, ItemStack stack, InteractionHand hand);
    }

    @FunctionalInterface
    public interface UseBlockCallback {
        InteractionResult interact(ServerPlayer player, ServerLevel level, ItemStack stack, InteractionHand hand, BlockHitResult hitResult);
    }

    @FunctionalInterface
    public interface BeforeBlockBreakCallback {
        /**
         * Верните false, чтобы отменить разрушение блока.
         */
        boolean allowBlockBreak(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state);
    }

    public static final NoctoEvent<UseItemCallback> USE_ITEM =
            NoctoEventFactory.createArrayBacked(UseItemCallback.class, listeners -> (player, level, stack, hand) -> {
                for (UseItemCallback l : listeners) {
                    try {
                        InteractionResult res = l.interact(player, level, stack, hand);
                        if (res != null && res != InteractionResult.PASS) {
                            return res;
                        }
                    } catch (Throwable t) {
                        NoctoFabricApiMod.LOGGER.error("[NoctoInteractionEvents] Error in USE_ITEM: {}", t.getMessage(), t);
                    }
                }
                return InteractionResult.PASS;
            });

    public static final NoctoEvent<UseBlockCallback> USE_BLOCK =
            NoctoEventFactory.createArrayBacked(UseBlockCallback.class, listeners -> (player, level, stack, hand, hit) -> {
                for (UseBlockCallback l : listeners) {
                    try {
                        InteractionResult res = l.interact(player, level, stack, hand, hit);
                        if (res != null && res != InteractionResult.PASS) {
                            return res;
                        }
                    } catch (Throwable t) {
                        NoctoFabricApiMod.LOGGER.error("[NoctoInteractionEvents] Error in USE_BLOCK: {}", t.getMessage(), t);
                    }
                }
                return InteractionResult.PASS;
            });

    public static final NoctoEvent<BeforeBlockBreakCallback> BEFORE_BLOCK_BREAK =
            NoctoEventFactory.createArrayBacked(BeforeBlockBreakCallback.class, listeners -> (level, player, pos, state) -> {
                for (BeforeBlockBreakCallback l : listeners) {
                    try {
                        if (!l.allowBlockBreak(level, player, pos, state)) {
                            return false;
                        }
                    } catch (Throwable t) {
                        NoctoFabricApiMod.LOGGER.error("[NoctoInteractionEvents] Error in BEFORE_BLOCK_BREAK: {}", t.getMessage(), t);
                    }
                }
                return true;
            });
}
