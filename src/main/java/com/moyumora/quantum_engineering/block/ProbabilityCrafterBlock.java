package com.moyumora.quantum_engineering.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ProbabilityCrafterBlock extends ProbabilityMachineBlock {
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ProbabilityCrafterEntity(pos, state);
    }

    @Override protected void activate(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof ProbabilityCrafterEntity machine) machine.activate(level);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof ProbabilityCrafterEntity machine) machine.finishObservations(level);
        super.tick(state, level, pos, random);
    }
}
