package com.moyumora.quantum_engineering.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.moyumora.quantum_engineering.client.PortAnimations;
import com.moyumora.quantum_engineering.client.WellVisuals;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderChunkRegion.class)
abstract class PortRenderMixin {
    // Hide the static model before the chunk compiler tests occlusion and neighbouring faces.
    // This changes only the renderer's view, never collision, interactions or the actual level.
    @ModifyReturnValue(method = "getBlockState", at = @At("RETURN"))
    private BlockState quantumEngineering$animatedBlock(BlockState state, BlockPos pos) {
        return PortAnimations.hidden(pos, state) ? Blocks.AIR.defaultBlockState() : WellVisuals.view(pos, state);
    }
}
