package com.moyumora.quantum_engineering.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Each confined axis has a pair of two-pixel-thick walls. */
public final class LevelOneWellBlock extends OrientedMachineBlock {
    private static final VoxelShape[] SHAPES = new VoxelShape[8];
    static {
        var x = Shapes.or(box(0, 0, 0, 2, 16, 16), box(14, 0, 0, 16, 16, 16));
        var y = Shapes.or(box(0, 0, 0, 16, 2, 16), box(0, 14, 0, 16, 16, 16));
        var z = Shapes.or(box(0, 0, 0, 16, 16, 2), box(0, 0, 14, 16, 16, 16));
        for (int axes = 1; axes <= 7; axes++) {
            SHAPES[axes] = Shapes.or((axes & 1) == 0 ? Shapes.empty() : x,
                    (axes & 2) == 0 ? Shapes.empty() : y, (axes & 4) == 0 ? Shapes.empty() : z);
        }
    }

    private final int dimensions;

    public LevelOneWellBlock(int dimensions) {
        super(Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion().pushReaction(PushReaction.BLOCK));
        this.dimensions = dimensions;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false));
    }

    public int dimensions() { return dimensions; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.LIT);
    }

    private int axes(BlockState state) {
        return switch (dimensions) {
            case 1 -> 1 << AdjustableBlock.right(state).getAxis().ordinal();
            case 2 -> 7 ^ (1 << state.getValue(FACING).getAxis().ordinal());
            default -> 7;
        };
    }

    // Keep the full-block selection outline, but collide only with the panels.
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[axes(state)];
    }

    public Direction displayFace(BlockState state, BlockGetter level, BlockPos pos) {
        if (dimensions == 3) return null;
        var front = state.getValue(FACING);
        if (front.getAxis().isHorizontal()) {
            if (visible(level, pos, front)) return front;
            if (visible(level, pos, front.getOpposite())) return front.getOpposite();
        }
        int mask = axes(state);
        for (var face : Direction.Plane.HORIZONTAL) {
            if ((mask & (1 << face.getAxis().ordinal())) == 0 && visible(level, pos, face)) return face;
        }
        if ((mask & 2) == 0) {
            if (visible(level, pos, Direction.UP)) return Direction.UP;
            if (visible(level, pos, Direction.DOWN)) return Direction.DOWN;
        }
        return null;
    }

    private static boolean visible(BlockGetter level, BlockPos pos, Direction face) {
        var neighbor = pos.relative(face);
        var other = level.getBlockState(neighbor);
        if (other.getBlock() instanceof LevelOneWellBlock block) {
            return (block.axes(other) & (1 << face.getAxis().ordinal())) == 0;
        }
        return !(other.canOcclude() && Block.isFaceFull(other.getOcclusionShape(level, neighbor), face.getOpposite())) && !(other.getBlock() instanceof SquareWellExciterBlock)
                && !(other.getBlock() instanceof PotentialBarrierWallBlock)
                && !(other.getBlock() instanceof LogisticsInterfaceBlock);
    }
}
