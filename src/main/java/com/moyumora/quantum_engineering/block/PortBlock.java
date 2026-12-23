package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.network.PipeNetwork;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** Panels sharing a cell form a local network. Installing a pipe joins it to adjacent pipes. */
public final class PortBlock extends Block {
    public PortBlock() {
        super(Properties.of().strength(1.5F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK));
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.PIPE.get()) || player.isShiftKeyDown() || !player.mayBuild()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        var pipe = ModBlocks.PIPE.get().defaultBlockState();
        for (Direction d : Direction.values()) {
            var side = state.getValue(face(d)) ? PipeBlock.Face.PORT
                    : PipeBlock.connection(level.getBlockState(pos.relative(d)), d);
            pipe = pipe.setValue(PipeBlock.FACES.get(d), side);
        }
        if (!level.isClientSide && level.setBlockAndUpdate(pos, pipe)) stack.consume(1, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (level instanceof ServerLevel server) PipeNetwork.invalidate(server, pos);
        super.onRemove(state, level, pos, next, moving);
    }
}
