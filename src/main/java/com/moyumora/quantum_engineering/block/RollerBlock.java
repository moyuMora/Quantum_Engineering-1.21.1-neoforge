package com.moyumora.quantum_engineering.block;

import com.moyumora.quantum_engineering.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

public final class RollerBlock extends Block implements EntityBlock, AdjustableBlock {
    // FACING is the contact face. The two shaft ends share a model, but placement retains the signed direction.
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty ROTATED = BooleanProperty.create("rotated");

    private static final BooleanProperty REVERSED = BooleanProperty.create("reversed");

    public RollerBlock() {
        super(Properties.of().strength(2.5F).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(ModSounds.MUFFLED, false).setValue(FACING, Direction.UP).setValue(ROTATED, false).setValue(REVERSED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ModSounds.MUFFLED, FACING, ROTATED, REVERSED);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RollerEntity(pos, state);
    }

    public static Direction axle(BlockState state) {
        var normal = state.getValue(FACING).getAxis();
        var axis = state.getValue(ROTATED) ? (normal == Axis.Y ? Axis.Z : Axis.Y)
                : (normal == Axis.X ? Axis.Z : Axis.X);
        return Direction.get(state.getValue(REVERSED) ? Direction.AxisDirection.NEGATIVE
                : Direction.AxisDirection.POSITIVE, axis);
    }

    public static BlockState orient(BlockState state, Direction contact, Direction shaft) {
        if (contact.getAxis() == shaft.getAxis()) throw new IllegalArgumentException("Contact face parallel to shaft");
        var base = state.setValue(FACING, contact).setValue(ROTATED, false);
        return base.setValue(ROTATED, axle(base).getAxis() != shaft.getAxis())
                .setValue(REVERSED, shaft.getAxisDirection() == Direction.AxisDirection.NEGATIVE);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var face = context.getClickedFace();
        if (!context.replacingClickedOnBlock()) {
            var clicked = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
            if (clicked.is(this)) return clicked;
        }
        // Exactly the same choice as PistonBaseBlock, including steep views and motor faces.
        var shaft = context.getNearestLookingDirection().getOpposite();
        var contact = face;
        if (contact.getAxis() == shaft.getAxis()) {
            contact = shaft.getAxis().isVertical() ? context.getHorizontalDirection().getOpposite() : Direction.UP;
        }
        return orient(defaultBlockState(), contact, shaft);
    }

    @Override public BlockState turnWithWrench(BlockState state, Direction face) {
        return orient(state, AdjustableBlock.turn(state.getValue(FACING), face),
                AdjustableBlock.turn(axle(state), face));
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return orient(state, rotation.rotate(state.getValue(FACING)), rotation.rotate(axle(state)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return orient(state, mirror.mirror(state.getValue(FACING)), mirror.mirror(axle(state)));
    }
}
