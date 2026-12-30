package com.moyumora.quantum_engineering.block;

import com.mojang.serialization.MapCodec;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PulseGeneratorBlock extends DiodeBlock implements SwitchableBlock {
    public static final MapCodec<PulseGeneratorBlock> CODEC = simpleCodec(PulseGeneratorBlock::new);
    public static final BooleanProperty AUTOMATIC = BooleanProperty.create("automatic");
    public static final IntegerProperty DELAY = BlockStateProperties.DELAY;
    public static final IntegerProperty POWER = BlockStateProperties.POWER;
    private static final int WIDTH = 2;
    private static final VoxelShape[] OUTLINES = new VoxelShape[4];

    static {
        for (Direction rear : Direction.Plane.HORIZONTAL) {
            OUTLINES[rear.get2DDataValue()] = Shapes.or(SHAPE, control(rear, 7, 2, 9, 4),
                    control(rear, 1, 11, 3, 13), control(rear, 4, 10, 15, 14));
        }
    }

    public PulseGeneratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ModSounds.MUFFLED, false).setValue(FACING, Direction.SOUTH)
                .setValue(AUTOMATIC, true).setValue(DELAY, 1).setValue(POWER, 0));
    }

    @Override public MapCodec<PulseGeneratorBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ModSounds.MUFFLED, FACING, AUTOMATIC, DELAY, POWER);
    }

    // As with a comparator, FACING points to the rear input. Model coordinates face north.
    static VoxelShape control(Direction rear, int x0, int z0, int x1, int z1) {
        Direction right = rear.getCounterClockWise();
        int u0 = 8 + (x0 - 8) * right.getStepX() + (z0 - 8) * rear.getStepX();
        int v0 = 8 + (x0 - 8) * right.getStepZ() + (z0 - 8) * rear.getStepZ();
        int u1 = 8 + (x1 - 8) * right.getStepX() + (z1 - 8) * rear.getStepX();
        int v1 = 8 + (x1 - 8) * right.getStepZ() + (z1 - 8) * rear.getStepZ();
        return box(Math.min(u0, u1), 2, Math.min(v0, v1), Math.max(u0, u1), 7, Math.max(v0, v1));
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES[state.getValue(FACING).get2DDataValue()];
    }

    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                         Player player, BlockHitResult hit) {
        if (!player.getAbilities().mayBuild) return InteractionResult.PASS;
        var point = hit.getLocation().subtract(pos.getCenter()).scale(16);
        var rear = state.getValue(FACING);
        Direction right = rear.getCounterClockWise();
        double x = 8 + point.x * right.getStepX() + point.z * right.getStepZ();
        double z = 8 + point.x * rear.getStepX() + point.z * rear.getStepZ();
        if (Math.abs(x - 8) <= 2 && Math.abs(z - 3) <= 2) {
            if (level instanceof ServerLevel server) switchMode(server, pos, state);
        } else if (x >= 4 && x <= 15 && z >= 10 && z <= 14) {
            if (level instanceof ServerLevel server) change(server, pos, state, state.cycle(DELAY));
        } else return InteractionResult.PASS;
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void switchMode(ServerLevel level, BlockPos pos, BlockState state) {
        change(level, pos, state, state.cycle(AUTOMATIC));
        ModSounds.modeClick(level, pos, ModSounds.PULSE_SWITCH.get(), !state.getValue(AUTOMATIC));
    }

    private void change(ServerLevel level, BlockPos pos, BlockState state, BlockState next) {
        next = next.setValue(POWER, 0);
        level.setBlock(pos, next, UPDATE_CLIENTS);
        restart(level, pos, next);
        if (state.getValue(POWER) != 0) updateNeighborsInFront(level, pos, next);
    }

    @Override public int getDelay(BlockState state) {
        return 10 << (state.getValue(DELAY) - 1);
    }

    @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return side == state.getValue(FACING) ? state.getValue(POWER) : 0;
    }

    @Override public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return side != null && side.getAxis() == state.getValue(FACING).getAxis();
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (old.is(this)) return;
        super.onPlace(state, level, pos, old, moving);
        if (level instanceof ServerLevel server) restart(server, pos, state);
    }

    private void restart(ServerLevel level, BlockPos pos, BlockState state) {
        // Scheduled ticks deduplicate by block and position. Discard the previous setting's deadline.
        if (level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.getBlockTicks().clearArea(new BoundingBox(pos));
        }
        if (state.getValue(POWER) > 0) level.scheduleTick(pos, this, WIDTH);
        else if (state.getValue(AUTOMATIC)) level.scheduleTick(pos, this, getDelay(state));
        else checkTickOnNeighbor(level, pos, state);
    }

    @Override protected void checkTickOnNeighbor(Level level, BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server && !state.getValue(AUTOMATIC) && state.getValue(POWER) == 0
                && !server.getBlockTicks().hasScheduledTick(pos, this) && shouldTurnOn(level, pos, state)) {
            server.scheduleTick(pos, this, 1);
        }
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Sample at the rising edge and hold that strength for the whole two-tick pulse.
        boolean automatic = state.getValue(AUTOMATIC);
        int input = automatic ? 15 : getInputSignal(level, pos, state);
        int power = state.getValue(POWER) == 0 ? input : 0;
        if (power == state.getValue(POWER)) return;
        if (power != 0) level.scheduleTick(pos, this, WIDTH);
        else if (input != 0) level.scheduleTick(pos, this, getDelay(state) - WIDTH);
        var next = state.setValue(POWER, power);
        level.setBlock(pos, next, UPDATE_CLIENTS);
        updateNeighborsInFront(level, pos, next);
    }
}
