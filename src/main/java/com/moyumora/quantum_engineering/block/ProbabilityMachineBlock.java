package com.moyumora.quantum_engineering.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public abstract class ProbabilityMachineBlock extends TriggeredMachineBlock {
    public static BlockPos input(BlockState state, BlockPos pos, boolean left) {
        Direction side = AdjustableBlock.right(state);
        return pos.relative(left ? side.getOpposite() : side);
    }
}
