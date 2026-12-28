package com.moyumora.quantum_engineering.mixin;

import com.moyumora.quantum_engineering.block.RemoteRepeaterBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SignalGetter.class)
public interface SignalGetterMixin {
    // The second receiver queries the intervening cell, even when it is air.
    // Only weak power is extended. Never emit a direct signal from that cell.
    @Inject(method = "getSignal", at = @At("RETURN"), cancellable = true)
    private void quantumEngineering$remote(BlockPos pos, Direction side, CallbackInfoReturnable<Integer> result) {
        if (result.getReturnValueI() == 15 || !(this instanceof Level level)) return;
        if (side.getAxis().isHorizontal() && RemoteRepeaterBlock.feeds(level, pos.relative(side), side)) {
            result.setReturnValue(15);
            return;
        }
        // A weakly powered conductor operates adjacent mechanisms but cannot feed dust.
        if (!Blocks.REDSTONE_WIRE.defaultBlockState().isSignalSource()
                || !level.getBlockState(pos).isRedstoneConductor(level, pos)) return;
        for (Direction rear : Direction.Plane.HORIZONTAL) {
            if (RemoteRepeaterBlock.feeds(level, pos.relative(rear, 2), rear)) {
                result.setReturnValue(15);
                return;
            }
        }
    }
}
