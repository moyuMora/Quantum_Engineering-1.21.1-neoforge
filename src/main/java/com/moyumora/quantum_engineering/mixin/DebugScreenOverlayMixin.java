package com.moyumora.quantum_engineering.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moyumora.quantum_engineering.block.PipeBlock;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DebugScreenOverlay.class)
abstract class DebugScreenOverlayMixin {
    // F3 uses its own longer ray, independent of the player's interaction range.
    @Shadow private HitResult block;

    @ModifyExpressionValue(method = "getSystemInformation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState quantumEngineering$targetedPart(BlockState state) {
        return PipeBlock.targetedState(state, block);
    }
}
