package com.moyumora.quantum_engineering.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PistonBaseBlock.class)
public interface PistonAccess {
    @Invoker("getNeighborSignal")
    boolean quantumEngineering$powered(SignalGetter level, BlockPos pos, Direction facing);
}
