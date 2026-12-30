package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class RandomAcceleratorBlock extends ProcessingBlock {
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, RandomAcceleratorEntity.CAPACITY);

    public RandomAcceleratorBlock() {
        super(() -> ModBlockEntities.ACCELERATOR.get());
        registerDefaultState(defaultBlockState().setValue(CHARGE, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CHARGE);
    }
}
