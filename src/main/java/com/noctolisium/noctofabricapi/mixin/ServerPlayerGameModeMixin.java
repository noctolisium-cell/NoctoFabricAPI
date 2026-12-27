package com.noctolisium.noctofabricapi.mixin;

import com.noctolisium.noctofabricapi.interaction.NoctoInteractionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * События взаимодействия игрока (USE_ITEM, USE_BLOCK, BEFORE_BLOCK_BREAK).
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {

    @Shadow
    protected ServerLevel level;

    @Shadow
    @Final
    protected ServerPlayer player;

    @Inject(method = "useItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void noctoApi$onUseItem(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (level instanceof ServerLevel sl) {
            InteractionResult res = NoctoInteractionEvents.USE_ITEM.invoker().interact(player, sl, stack, hand);
            if (res != null && res != InteractionResult.PASS) {
                cir.setReturnValue(res);
            }
        }
    }

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true, require = 0)
    private void noctoApi$onUseBlock(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand, BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
        if (level instanceof ServerLevel sl) {
            InteractionResult res = NoctoInteractionEvents.USE_BLOCK.invoker().interact(player, sl, stack, hand, hitResult);
            if (res != null && res != InteractionResult.PASS) {
                cir.setReturnValue(res);
            }
        }
    }

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true, require = 0)
    private void noctoApi$onDestroyBlock(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (this.level != null && this.player != null) {
            boolean allowed = NoctoInteractionEvents.BEFORE_BLOCK_BREAK.invoker()
                    .allowBlockBreak(this.level, this.player, pos, this.level.getBlockState(pos));
            if (!allowed) {
                cir.setReturnValue(false);
            }
        }
    }
}
