package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public abstract class TriggeredMachineBlock extends InventoryMachineBlock {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    protected TriggeredMachineBlock() {
        registerDefaultState(defaultBlockState().setValue(ModSounds.MUFFLED, false).setValue(POWERED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ModSounds.MUFFLED, POWERED);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this) && !level.isClientSide && level.hasNeighborSignal(pos)) level.scheduleTick(pos, this, 1);
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (level instanceof ServerLevel server) checkPower(server, pos, state);
    }

    private void checkPower(ServerLevel level, BlockPos pos, BlockState state) {
        boolean signal = level.hasNeighborSignal(pos);
        if (signal == state.getValue(POWERED)) return;
        level.setBlock(pos, state.setValue(POWERED, signal), UPDATE_CLIENTS);
        if (signal) activate(level, pos, state);
    }

    protected abstract void activate(ServerLevel level, BlockPos pos, BlockState state);

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        checkPower(level, pos, level.getBlockState(pos));
    }
}
