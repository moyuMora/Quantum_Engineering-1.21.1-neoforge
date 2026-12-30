package com.moyumora.quantum_engineering.mixin;

import com.moyumora.quantum_engineering.network.QuantumData;
import com.moyumora.quantum_engineering.block.MachineSilencing;
import com.moyumora.quantum_engineering.well.WellIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class LevelMixin {
    // Runs after the new state is visible, including piston, explosion and command removals.
    @Inject(method = "markAndNotifyBlock", at = @At("TAIL"))
    private void quantumEngineering$wellChanged(BlockPos pos, LevelChunk chunk, BlockState old, BlockState next,
                                                 int flags, int depth, CallbackInfo ci) {
        if (!old.isAir() && !old.is(next.getBlock()) && (Object) this instanceof ServerLevel server) {
            if (chunk != null) MachineSilencing.replaced(chunk, pos, old, next);
            WellIndex.rescan(server, pos);
        }
    }

    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z",
            at = @At("HEAD"))
    private void quantumEngineering$destroy(BlockPos pos, boolean drop, Entity source, int depth,
                                            CallbackInfoReturnable<Boolean> result) {
        QuantumData.observe((Level) (Object) this, pos);
    }
}
