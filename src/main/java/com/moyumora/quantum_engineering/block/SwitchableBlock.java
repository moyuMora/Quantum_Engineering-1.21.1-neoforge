package com.moyumora.quantum_engineering.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public interface SwitchableBlock {
    void switchMode(ServerLevel level, BlockPos pos, BlockState state);
}
