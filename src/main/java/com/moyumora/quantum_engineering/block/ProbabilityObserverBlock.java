package com.moyumora.quantum_engineering.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

public final class ProbabilityObserverBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final IntegerProperty ROLL = IntegerProperty.create("roll", 0, 3);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public ProbabilityObserverBlock() {
        super(Properties.of().strength(3.5F).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK));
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

    // Positive rotation is counterclockwise when looking directly at the clicked face.
    private static Direction turn(Direction vector, Direction axis) {
        return axis.getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? vector.getCounterClockWise(axis.getAxis()) : vector.getClockWise(axis.getAxis());
    }

    private static Direction right(BlockState state) {
        Direction front = state.getValue(FACING);
        Direction side = front.getAxis().isVertical() ? Direction.EAST : front.getClockWise();
        for (int i = 0; i < state.getValue(ROLL); i++) side = turn(side, front);
        return side;
    }

    private static BlockState oriented(BlockState state, Direction front, Direction side) {
        state = state.setValue(FACING, front);
        for (int roll = 0; roll < 4; roll++) {
            var candidate = state.setValue(ROLL, roll);
            if (right(candidate) == side) return candidate;
        }
        throw new IllegalArgumentException("Observer front and input axes must be perpendicular");
    }

    public static BlockPos input(BlockState state, BlockPos pos, boolean left) {
        Direction side = right(state);
        return pos.relative(left ? side.getOpposite() : side);
    }

    public static BlockState adjust(BlockState state, Direction face) {
        return oriented(state, turn(state.getValue(FACING), face), turn(right(state), face));
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return oriented(state, rotation.rotate(state.getValue(FACING)), rotation.rotate(right(state)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return oriented(state, mirror.mirror(state.getValue(FACING)), mirror.mirror(right(state)));
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ProbabilityObserverEntity(pos, state);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ProbabilityObserverEntity machine) {
            player.openMenu(machine);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        Containers.dropContentsOnDestroy(state, next, level, pos);
        super.onRemove(state, level, pos, next, moving);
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
        if (signal && level.getBlockEntity(pos) instanceof ProbabilityObserverEntity machine) {
            machine.activate(level);
        }
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof ProbabilityObserverEntity machine) machine.finishObservations(level);
        checkPower(level, pos, level.getBlockState(pos));
    }
}
