package com.moyumora.quantum_engineering.block;

import com.mojang.serialization.MapCodec;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** POWERED is the delayed front output. POWER is an independent transverse wire. */
public final class RemoteRepeaterBlock extends DiodeBlock implements SwitchableBlock {
    private static final MapCodec<RemoteRepeaterBlock> CODEC = simpleCodec(RemoteRepeaterBlock::new);
    public static final BooleanProperty SIDE_INPUT = BooleanProperty.create("side_input");
    public static final IntegerProperty POWER = BlockStateProperties.POWER;
    public static final IntegerProperty DELAY = BlockStateProperties.DELAY;
    private static final VoxelShape[] OUTLINES = new VoxelShape[4];

    static {
        for (var rear : Direction.Plane.HORIZONTAL) {
            OUTLINES[rear.get2DDataValue()] = Shapes.or(SHAPE, PulseGeneratorBlock.control(rear, 7, 2, 9, 4),
                    PulseGeneratorBlock.control(rear, 7, 6, 9, 14));
        }
    }

    public RemoteRepeaterBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ModSounds.MUFFLED, false).setValue(FACING, Direction.SOUTH).setValue(POWERED, false)
                .setValue(POWER, 0).setValue(DELAY, 1).setValue(SIDE_INPUT, false));
    }

    @Override protected MapCodec<RemoteRepeaterBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ModSounds.MUFFLED, FACING, POWERED, POWER, DELAY, SIDE_INPUT);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES[state.getValue(FACING).get2DDataValue()];
    }

    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return side != null && side.getAxis().isHorizontal();
    }

    public static boolean feeds(Level level, BlockPos pos, Direction rear) {
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof RemoteRepeaterBlock && state.getValue(FACING) == rear && state.getValue(POWERED);
    }

    @Override protected void updateNeighborsInFront(Level level, BlockPos pos, BlockState state) {
        super.updateNeighborsInFront(level, pos, state);
        var second = pos.relative(state.getValue(FACING).getOpposite(), 2);
        if (level.getBlockState(second).isRedstoneConductor(level, second)) level.updateNeighborsAt(second, this);
    }

    @Override protected int getDelay(BlockState state) { return 2 * state.getValue(DELAY); }

    @Override protected boolean shouldTurnOn(Level level, BlockPos pos, BlockState state) {
        if (super.shouldTurnOn(level, pos, state)) return true;
        if (!state.getValue(SIDE_INPUT)) return false;
        var side = state.getValue(FACING).getClockWise();
        return level.hasSignal(pos.relative(side), side)
                || level.hasSignal(pos.relative(side.getOpposite()), side.getOpposite());
    }

    @Override protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return super.getSignal(state, level, pos, side);
    }

    @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        if (side.getAxis().isVertical() || side.getAxis() == state.getValue(FACING).getAxis())
            return super.getSignal(state, level, pos, side);
        int power = state.getValue(POWER);
        // Dust disables its own signal while sampling non-wire neighbours. Count its step too.
        return Blocks.REDSTONE_WIRE.defaultBlockState().isSignalSource() ? power : Math.max(0, power - 1);
    }

    private int transverse(Level level, BlockPos pos, Direction side) {
        var neighbor = pos.relative(side);
        var state = level.getBlockState(neighbor);
        int power = level.getSignal(neighbor, side);
        if (state.is(Blocks.REDSTONE_WIRE) || state.is(this) && state.getValue(FACING).getAxis() != side.getAxis())
            return Math.max(0, power - 1);
        return power;
    }

    private void updateWire(Level level, BlockPos pos, BlockState state) {
        var side = state.getValue(FACING).getClockWise();
        int power = Math.max(transverse(level, pos, side), transverse(level, pos, side.getOpposite()));
        if (power != state.getValue(POWER)) {
            level.setBlock(pos, state.setValue(POWER, power), UPDATE_CLIENTS);
            level.neighborChanged(pos.relative(side), this, pos);
            level.neighborChanged(pos.relative(side.getOpposite()), this, pos);
        }
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && !old.is(this)) updateWire(level, pos, state);
        if (!old.is(this) || state.getValue(POWERED) != old.getValue(POWERED))
            super.onPlace(state, level, pos, old, moving);
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!level.isClientSide && state.canSurvive(level, pos)) updateWire(level, pos, state);
        super.neighborChanged(state, level, pos, block, from, moving);
    }

    @Override public void switchMode(ServerLevel level, BlockPos pos, BlockState state) {
        var next = state.cycle(SIDE_INPUT);
        level.setBlock(pos, next, UPDATE_CLIENTS);
        checkTickOnNeighbor(level, pos, next);
        ModSounds.modeClick(level, pos, ModSounds.REPEATER_SWITCH.get(), next.getValue(SIDE_INPUT));
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            var point = hit.getLocation().subtract(pos.getCenter()).scale(16);
            var rear = state.getValue(FACING);
            double z = 8 + point.x * rear.getStepX() + point.z * rear.getStepZ();
            double x = point.x * rear.getStepZ() - point.z * rear.getStepX();
            if (Math.abs(x) <= 2 && Math.abs(z - 3) <= 2) switchMode(server, pos, state);
            else server.setBlock(pos, state.cycle(DELAY), UPDATE_CLIENTS);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
