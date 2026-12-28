package com.moyumora.quantum_engineering.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public interface AdjustableBlock {
    IntegerProperty ROLL = IntegerProperty.create("roll", 0, 3);

    BlockState turnWithWrench(BlockState state, Direction face);

    // Counterclockwise looking at the selected face.
    static Direction turn(Direction vector, Direction axis) {
        return axis.getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? vector.getCounterClockWise(axis.getAxis()) : vector.getClockWise(axis.getAxis());
    }

    // FACING plus a quarter-turn around the front represents all 24 machine poses.
    static Direction right(BlockState state) {
        Direction front = state.getValue(BlockStateProperties.FACING);
        Direction side = front.getAxis().isVertical() ? Direction.EAST : front.getClockWise();
        for (int i = 0; i < state.getValue(ROLL); i++) side = turn(side, front);
        return side;
    }

    static BlockState oriented(BlockState state, Direction front, Direction side) {
        state = state.setValue(BlockStateProperties.FACING, front);
        for (int roll = 0; roll < 4; roll++) {
            var candidate = state.setValue(ROLL, roll);
            if (right(candidate) == side) return candidate;
        }
        throw new IllegalArgumentException("Front and side must be perpendicular");
    }
}
