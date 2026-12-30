package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.registry.ModSounds;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.client.ProcessingSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.function.Supplier;

public class ProcessingBlock extends InventoryMachineBlock {
    private final Supplier<BlockEntityType<? extends ProcessingEntity>> type;

    public ProcessingBlock(Supplier<BlockEntityType<? extends ProcessingEntity>> type) {
        this.type = type;
        registerDefaultState(defaultBlockState().setValue(ModSounds.MUFFLED, false).setValue(BlockStateProperties.LIT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ModSounds.MUFFLED, BlockStateProperties.LIT);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return type.get().create(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> entityType) {
        if (entityType != type.get()) return null;
        if (level instanceof ServerLevel server) return (world, pos, current, entity) -> ((ProcessingEntity) entity).tick(server);
        if (entityType != ModBlockEntities.HARVEST.get() || !state.getValue(BlockStateProperties.LIT)) return null;
        return (world, pos, current, entity) -> ProcessingSounds.play((ProcessingEntity) entity);
    }
}
