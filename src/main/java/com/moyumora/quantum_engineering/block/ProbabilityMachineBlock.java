package com.moyumora.quantum_engineering.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.PushReaction;

import static com.moyumora.quantum_engineering.block.AdjustableBlock.*;

public abstract class ProbabilityMachineBlock extends Block implements AdjustableBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    protected ProbabilityMachineBlock() {
        super(Properties.of().requiresCorrectToolForDrops().strength(3.5F).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(ROLL, 0).setValue(POWERED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ROLL, POWERED);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (face.getAxis().isHorizontal()) return defaultBlockState().setValue(FACING, face).setValue(ROLL, 1);
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    public static BlockPos input(BlockState state, BlockPos pos, boolean left) {
        Direction side = right(state);
        return pos.relative(left ? side.getOpposite() : side);
    }

    public static BlockState adjust(BlockState state, Direction face) {
        return oriented(state, turn(state.getValue(FACING), face), turn(right(state), face));
    }

    @Override public BlockState turnWithWrench(BlockState state, Direction face) {
        return adjust(state, face);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return oriented(state, rotation.rotate(state.getValue(FACING)), rotation.rotate(right(state)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return oriented(state, mirror.mirror(state.getValue(FACING)), mirror.mirror(right(state)));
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
