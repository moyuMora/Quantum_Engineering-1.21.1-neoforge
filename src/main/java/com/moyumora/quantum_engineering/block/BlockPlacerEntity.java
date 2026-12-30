package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class BlockPlacerEntity extends DispenserBlockEntity {
    public BlockPlacerEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BLOCK_PLACER.get(), pos, state);
    }

    @Override protected Component getDefaultName() {
        return getBlockState().getBlock().getName();
    }
}
