package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.client.DetectorGuides;
import com.moyumora.quantum_engineering.network.QuantumData;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class ProbabilityTransferBlock extends ProbabilityMachineBlock implements SwitchableBlock {
    public static final BooleanProperty REVERSED = BooleanProperty.create("reversed");

    public ProbabilityTransferBlock() {
        registerDefaultState(defaultBlockState().setValue(REVERSED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(REVERSED);
    }

    @Override public void switchMode(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.cycle(REVERSED), UPDATE_CLIENTS);
        level.playSound(null, pos, ModSounds.WRENCH_SWITCH.get(), SoundSource.BLOCKS, 0.65F, 1F);
    }

    @Override protected void activate(ServerLevel level, BlockPos pos, BlockState state) {
        boolean reversed = state.getValue(REVERSED);
        var direction = AdjustableBlock.right(state);
        // The front is viewed from outside. The machine's local right is the viewer's left.
        if (!reversed) direction = direction.getOpposite();
        if (QuantumData.get(level).transferHalf(level, pos.relative(direction.getOpposite()), pos.relative(direction))) {
            level.blockEvent(pos, this, 0, direction.get3DDataValue());
            level.playSound(null, pos, ModSounds.TRANSFER.get(), SoundSource.BLOCKS, 0.75F, 1F);
        }
    }

    @Override protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int data) {
        if (level.isClientSide) DetectorGuides.transfer(pos, Direction.from3DDataValue(data));
        return true;
    }
}
