package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.client.MotorAnimations;
import com.moyumora.quantum_engineering.network.PistonTransfer;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.LinkedHashMap;

public final class StepperMotorBlock extends Block implements AdjustableBlock, SwitchableBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty CLOCKWISE = BooleanProperty.create("clockwise");
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final int LIMIT = 12;
    private static final VoxelShape X = box(0, 1, 1, 16, 15, 15);
    private static final VoxelShape Y = box(1, 0, 1, 15, 16, 15);
    private static final VoxelShape Z = box(1, 1, 0, 15, 15, 16);

    public StepperMotorBlock() {
        super(Properties.of().strength(3.5F).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)
                .setValue(CLOCKWISE, true).setValue(POWERED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CLOCKWISE, POWERED);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING).getAxis()) {
            case X -> X;
            case Y -> Y;
            case Z -> Z;
        };
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var side = context.getClickedFace();
        var support = context.getLevel().getBlockState(context.getClickedPos().relative(side.getOpposite()));
        var shaft = context.getNearestLookingDirection().getOpposite();
        if (support.getBlock() instanceof RollerBlock) {
            var axle = RollerBlock.axle(support);
            if (axle.getAxis() == side.getAxis()) shaft = side.getOpposite();
            else if (shaft.getAxis() != axle.getAxis()) shaft = axle;
        }
        return defaultBlockState().setValue(FACING, shaft);
    }

    @Override public BlockState turnWithWrench(BlockState state, Direction face) {
        return state.setValue(FACING, AdjustableBlock.turn(state.getValue(FACING), face));
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                         Player player, BlockHitResult hit) {
        if (!player.mayBuild() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) switchMode(server, pos, state);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void switchMode(ServerLevel level, BlockPos pos, BlockState state) {
        var next = state.cycle(CLOCKWISE);
        level.setBlock(pos, next, UPDATE_CLIENTS);
        ModSounds.modeClick(level, pos, SoundEvents.COMPARATOR_CLICK, next.getValue(CLOCKWISE));
    }

    @Override public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return side != null;
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this)) checkPower(state, level, pos);
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        checkPower(state, level, pos);
    }

    private void checkPower(BlockState state, Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return;
        boolean powered = server.hasNeighborSignal(pos);
        if (powered == state.getValue(POWERED)) return;
        server.setBlock(pos, state.setValue(POWERED, powered), UPDATE_CLIENTS);
        // Use one vanilla block event for the entire shaft, including client-side animation.
        if (powered) server.blockEvent(pos, this, state.getValue(FACING).get3DDataValue(), state.getValue(CLOCKWISE) ? 1 : 0);
    }

    @Override protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        var shaft = state.getValue(FACING);
        if (id != shaft.get3DDataValue()) return false;
        // Looking into the motor from its shaft end, clockwise turns around the negative shaft vector.
        var axis = param == 1 ? shaft.getOpposite() : shaft;
        if (level.isClientSide) MotorAnimations.start(pos, shaft, param == 1);
        var loads = new LinkedHashMap<BlockPos, Direction>();
        for (int i = 1; i <= LIMIT; i++) {
            var at = pos.relative(shaft, i);
            if (!level.hasChunkAt(at)) break;
            var roller = level.getBlockState(at);
            if (!(roller.getBlock() instanceof RollerBlock) || RollerBlock.axle(roller).getAxis() != shaft.getAxis()) break;
            if (level.isClientSide) {
                if (level.getBlockEntity(at) instanceof RollerEntity entity) {
                    entity.spin(level.getGameTime(), axis.getAxisDirection().getStep());
                }
            } else {
                var contact = roller.getValue(RollerBlock.FACING);
                loads.put(at.relative(contact), AdjustableBlock.turn(contact, axis));
            }
        }
        if (level instanceof ServerLevel server) {
            server.playSound(null, pos, ModSounds.MOTOR_ROTATE.get(), SoundSource.BLOCKS, 0.8F, 1F);
            if (!loads.isEmpty()) {
                float volume = 0.46F / (float) Math.sqrt(loads.size());
                for (int i = 1; i <= loads.size(); i++) {
                    server.playSound(null, pos.relative(shaft, i), ModSounds.ROLLER_ROTATE.get(),
                            SoundSource.BLOCKS, volume, 0.97F + server.random.nextFloat() * 0.06F);
                }
                PistonTransfer.roll(server, loads);
            }
        }
        return true;
    }
}
