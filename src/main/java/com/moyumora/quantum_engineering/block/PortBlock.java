package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.network.PipeNetwork;
import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;

/** Standalone panels retain their faces but are inactive until a pipe is installed in this cell. */
public final class PortBlock extends Block {
    public PortBlock() {
        super(Properties.of().strength(1.5F).sound(ModSounds.PORT).noOcclusion().pushReaction(PushReaction.BLOCK));
        var state = stateDefinition.any();
        for (Direction d : Direction.values()) state = state.setValue(face(d), false);
        registerDefaultState(state.setValue(face(Direction.NORTH), true));
    }

    public static BooleanProperty face(Direction direction) {
        return MultifaceBlock.getFaceProperty(direction);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        for (Direction d : Direction.values()) builder.add(face(d));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(face(Direction.NORTH), false)
                .setValue(face(context.getClickedFace().getOpposite()), true);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter view, BlockPos pos, CollisionContext context) {
        VoxelShape shape = Shapes.empty();
        for (Direction d : Direction.values()) {
            if (state.getValue(face(d))) shape = Shapes.or(shape, PipeBlock.panel(d));
        }
        return shape;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        // Sneak-clicking a panel targets the adjacent cell, which may itself contain panels.
        return context.getItemInHand().is(ModItems.PIPE.get())
                && (!context.isSecondaryUseActive() || !context.replacingClickedOnBlock());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (level instanceof ServerLevel server) PipeNetwork.invalidate(server, pos);
        super.onRemove(state, level, pos, next, moving);
    }
}
