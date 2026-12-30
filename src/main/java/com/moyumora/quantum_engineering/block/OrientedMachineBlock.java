package com.moyumora.quantum_engineering.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

import static com.moyumora.quantum_engineering.block.AdjustableBlock.*;

/** Machines with a front panel and four orientations around its normal. */
public abstract class OrientedMachineBlock extends Block implements AdjustableBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    protected OrientedMachineBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(ROLL, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ROLL);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override public BlockState turnWithWrench(BlockState state, Direction face) {
        return oriented(state, turn(state.getValue(FACING), face), turn(right(state), face));
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return oriented(state, rotation.rotate(state.getValue(FACING)), rotation.rotate(right(state)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return oriented(state, mirror.mirror(state.getValue(FACING)), mirror.mirror(right(state)));
    }
}
