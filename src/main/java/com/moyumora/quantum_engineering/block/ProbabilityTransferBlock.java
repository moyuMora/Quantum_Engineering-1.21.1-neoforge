package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.client.DetectorGuides;
import com.moyumora.quantum_engineering.network.QuantumData;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class ProbabilityTransferBlock extends ProbabilityMachineBlock implements SwitchableBlock {
    public static final BooleanProperty REVERSED = BooleanProperty.create("reversed");

    public static final int CAPACITY = 3;
    public static final BooleanProperty QUANTIZING = BooleanProperty.create("quantizing");
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, CAPACITY);

    public ProbabilityTransferBlock() {
        registerDefaultState(defaultBlockState().setValue(REVERSED, false).setValue(QUANTIZING, false).setValue(CHARGE, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(REVERSED, QUANTIZING, CHARGE);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ProbabilityTransferEntity(pos, state);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof ProbabilityTransferEntity machine) machine.refill();
        super.tick(state, level, pos, random);
    }

    @Override public void switchMode(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.cycle(REVERSED), UPDATE_CLIENTS);
        ModSounds.machine(level, pos, ModSounds.WRENCH_SWITCH.get(), 0.65F, 1F);
    }

    @Override protected void activate(ServerLevel level, BlockPos pos, BlockState state) {
        boolean reversed = state.getValue(REVERSED);
        var direction = AdjustableBlock.right(state);
        // The front is viewed from outside. The machine's local right is the viewer's left.
        if (!reversed) direction = direction.getOpposite();
        var source = pos.relative(direction.getOpposite());
        var target = pos.relative(direction);
        if (QuantumData.get(level).transferHalf(level, source, target)
                || level.getBlockEntity(pos) instanceof ProbabilityTransferEntity machine && machine.quantize(level, source, target)) {
            level.blockEvent(pos, this, 0, direction.get3DDataValue());
            ModSounds.machine(level, pos, ModSounds.TRANSFER.get(), 0.75F, 1F);
        }
    }

    @Override protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int data) {
        if (level.isClientSide) DetectorGuides.transfer(pos, Direction.from3DDataValue(data));
        return true;
    }
}
